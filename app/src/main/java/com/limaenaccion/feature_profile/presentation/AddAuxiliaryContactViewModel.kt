package com.limaenaccion.feature_profile.presentation

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.core.data.local.dao.ContactoDao
import com.limaenaccion.core.data.local.entities.ContactoEntity
import com.limaenaccion.core.data.network.RetrofitClient
import com.limaenaccion.core.data.network.model.ContactoDto
import com.limaenaccion.core.data.network.model.RegisterRequest
import com.limaenaccion.core.data.session.SessionManager
import com.limaenaccion.core.util.PeruvianPhoneValidator
import com.limaenaccion.feature_auth.data.repository.UsuarioRepository
import com.limaenaccion.feature_auth.data.repository.UsuarioRepositoryImpl
import com.limaenaccion.feature_profile.data.model.ContactRelationship
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CONTACT_EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

data class AddAuxiliaryContactUiState(
    val fullName: String = "",
    val relationship: ContactRelationship = ContactRelationship.FAMILIAR,
    val phoneNumber: String = "",
    val email: String = "",
    /** Id del contacto que se está editando; null = contacto nuevo. */
    val editingId: Long? = null,
    val isPrimaryContact: Boolean = true,
    val contactSaved: Boolean = false,
    val maxContactsReached: Boolean = false,
    val phoneError: String? = null,
    val errorMessage: String? = null
) {
    // RNF / Criterio de aceptación: Nombre válido, número móvil peruano real de 9 dígitos y correo opcional válido
    val isFormValid: Boolean
        get() {
            val trimmedEmail = email.trim()
            val emailValid = trimmedEmail.isEmpty() || CONTACT_EMAIL_REGEX.matches(trimmedEmail)
            return fullName.trim().length >= 3 &&
                PeruvianPhoneValidator.isValid(phoneNumber) &&
                emailValid
        }
}

class AddAuxiliaryContactViewModel @JvmOverloads constructor(
    application: Application,
    private val contactoDao: ContactoDao = AppDatabase.getInstance(application).contactoDao(),
    private val usuarioRepository: UsuarioRepository = UsuarioRepositoryImpl(
        usuarioDao = AppDatabase.getInstance(application).usuarioDao(),
        contactoDao = AppDatabase.getInstance(application).contactoDao()
    )
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AddAuxiliaryContactUiState())
    val uiState: StateFlow<AddAuxiliaryContactUiState> = _uiState.asStateFlow()

    init {
        checkContactLimit()
    }

    private fun checkContactLimit() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = contactoDao.contarDeUsuario(SessionManager.currentUser.value?.correo?.trim()?.lowercase() ?: "")
            if (count >= 3) {
                withContext(Dispatchers.Main) {
                    // Al editar no se agrega un contacto nuevo: el límite no aplica
                    if (_uiState.value.editingId != null) return@withContext
                    _uiState.value = _uiState.value.copy(
                        maxContactsReached = true,
                        errorMessage = "Has alcanzado el límite de 3 contactos de confianza (Pref #12)."
                    )
                }
            }
        }
    }

    /** Carga un contacto existente para editarlo (correo, teléfono, parentesco, principal). */
    fun loadContact(id: Long) {
        if (_uiState.value.editingId == id) return
        viewModelScope.launch(Dispatchers.IO) {
            val c = contactoDao.obtenerPorId(id) ?: return@launch
            val relationship = ContactRelationship.entries.firstOrNull { it.label.equals(c.parentesco, ignoreCase = true) }
                ?: ContactRelationship.FAMILIAR
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    editingId = c.id,
                    fullName = c.nombre,
                    relationship = relationship,
                    phoneNumber = c.telefono,
                    email = c.correo,
                    isPrimaryContact = c.esPrincipal,
                    maxContactsReached = false,
                    errorMessage = null
                )
            }
        }
    }

    fun onFullNameChange(value: String) {
        _uiState.value = _uiState.value.copy(fullName = value, errorMessage = null)
    }

    fun onRelationshipChange(value: ContactRelationship) {
        _uiState.value = _uiState.value.copy(relationship = value)
    }

    fun onPhoneNumberChange(value: String) {
        val digitsOnly = PeruvianPhoneValidator.normalize(value).take(9)
        val phoneErr = if (digitsOnly.isEmpty()) null else PeruvianPhoneValidator.validate(digitsOnly)
        _uiState.value = _uiState.value.copy(
            phoneNumber = digitsOnly,
            phoneError = phoneErr,
            errorMessage = null
        )
    }

    fun onEmailChange(value: String) {
        _uiState.value = _uiState.value.copy(email = value, errorMessage = null)
    }

    fun onIsPrimaryContactChange(value: Boolean) {
        _uiState.value = _uiState.value.copy(isPrimaryContact = value)
    }

    fun onSaveClicked() {
        val state = _uiState.value
        if (!state.isFormValid || state.maxContactsReached) return

        viewModelScope.launch(Dispatchers.IO) {
            val count = contactoDao.contarDeUsuario(SessionManager.currentUser.value?.correo?.trim()?.lowercase() ?: "")
            if (state.editingId == null && count >= 3) {
                withContext(Dispatchers.Main) {
                    _uiState.value = state.copy(
                        maxContactsReached = true,
                        errorMessage = "Límite alcanzado: máximo 3 contactos de auxilio."
                    )
                }
                return@launch
            }

            val currentUser = SessionManager.currentUser.value
            val userEmail = currentUser?.correo?.trim()?.lowercase() ?: ""
            val existingContacts = contactoDao.obtenerListaDeUsuario(userEmail)
            val contactPhoneError = PeruvianPhoneValidator.validateContactPhone(
                raw = state.phoneNumber,
                ownPhone = currentUser?.telefono,
                existingPhones = existingContacts
                    .filter { it.id != state.editingId }
                    .map { it.telefono }
            )
            if (contactPhoneError != null) {
                withContext(Dispatchers.Main) {
                    _uiState.value = state.copy(
                        phoneError = contactPhoneError,
                        errorMessage = contactPhoneError
                    )
                }
                return@launch
            }

            val normalizedPhone = PeruvianPhoneValidator.normalize(state.phoneNumber)
            val entity = ContactoEntity(
                id = state.editingId ?: 0L, // mismo id = REPLACE actualiza el contacto existente
                nombre = state.fullName.trim(),
                telefono = normalizedPhone,
                parentesco = state.relationship.label,
                esPrincipal = state.isPrimaryContact,
                correo = state.email.trim().lowercase(),
                correoUsuario = userEmail
            )

            // 1. Persistencia local en Room (SQLite)
            if (state.isPrimaryContact) {
                contactoDao.desmarcarPrincipales()
            }
            contactoDao.guardarContacto(entity)

            // 2. Sincronización en Firebase Cloud Firestore y Azure Backend
            val allContacts = contactoDao.obtenerListaDeUsuario(userEmail)
            if (userEmail.isNotBlank()) {
                try {
                    usuarioRepository.actualizarContactosAuxilio(userEmail, allContacts)
                    Log.d("ADD_CONTACT", "✅ Contacto guardado y sincronizado con Firebase Firestore")
                } catch (e: Exception) {
                    Log.w("ADD_CONTACT", "Error al sincronizar con Firestore: ${e.message}")
                }

                try {
                    RetrofitClient.instance.updateProfile(
                        RegisterRequest(
                            email = userEmail,
                            correo = userEmail,
                            contactosAuxilio = allContacts.map {
                                ContactoDto(
                                    id = it.id.toString(),
                                    nombre = it.nombre,
                                    telefono = it.telefono,
                                    parentesco = it.parentesco,
                                    esPrincipal = it.esPrincipal,
                                    correo = it.correo
                                )
                            }
                        )
                    )
                    Log.d("ADD_CONTACT", "✅ Contacto guardado y sincronizado con Azure Backend")
                } catch (e: Exception) {
                    Log.w("ADD_CONTACT", "Error al sincronizar con Backend: ${e.message}")
                }
            }

            withContext(Dispatchers.Main) {
                _uiState.value = state.copy(contactSaved = true)
            }
        }
    }
}
