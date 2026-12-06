package com.limaenaccion.feature_profile.presentation

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.core.data.local.SqliteDatabaseHelper
import com.limaenaccion.core.data.session.SessionManager
import com.limaenaccion.core.util.PeruvianPhoneValidator
import com.limaenaccion.feature_auth.data.model.Usuario
import com.limaenaccion.feature_auth.data.repository.UsuarioRepository
import com.limaenaccion.feature_auth.data.repository.UsuarioRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditPersonalDataUiState(
    val fullName: String = "",
    val dni: String = "",
    val gender: String = "Masculino",
    val email: String = "",
    val phoneNumber: String = "",
    val fullNameError: String? = null,
    val phoneError: String? = null,
    val generalError: String? = null,
    val isLoading: Boolean = false,
    val savedChanges: Boolean = false
) {
    val isFormValid: Boolean
        get() = fullName.trim().length >= 3 && PeruvianPhoneValidator.isValid(phoneNumber)
}

class EditPersonalDataViewModel @JvmOverloads constructor(
    application: Application,
    private val usuarioRepository: UsuarioRepository = UsuarioRepositoryImpl(
        usuarioDao = AppDatabase.getInstance(application).usuarioDao()
    )
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(EditPersonalDataUiState())
    val uiState: StateFlow<EditPersonalDataUiState> = _uiState.asStateFlow()

    private val usuarioDao = AppDatabase.getInstance(application).usuarioDao()
    private val sqliteHelper = SqliteDatabaseHelper.getInstance(application)

    init {
        viewModelScope.launch {
            SessionManager.currentUser.collect { user ->
                if (user != null) {
                    _uiState.value = _uiState.value.copy(
                        fullName = user.nombreCompleto,
                        dni = user.dni,
                        gender = user.genero.ifBlank { "Masculino" },
                        email = user.correo,
                        phoneNumber = PeruvianPhoneValidator.normalize(user.telefono).take(9),
                        fullNameError = null,
                        phoneError = null,
                        generalError = null
                    )
                }
            }
        }
    }

    fun onFullNameChange(v: String) {
        _uiState.value = _uiState.value.copy(
            fullName = v,
            fullNameError = if (v.trim().length < 3) "Ingresa tu nombre completo (mínimo 3 caracteres)" else null,
            generalError = null
        )
    }

    fun onGenderChange(v: String) {
        _uiState.value = _uiState.value.copy(gender = v, generalError = null)
    }

    // El correo verificado actúa como identificador principal; no se altera sin flujo OTP.
    fun onEmailChange(@Suppress("UNUSED_PARAMETER") v: String) = Unit

    fun onPhoneNumberChange(v: String) {
        val digits = PeruvianPhoneValidator.normalize(v).take(9)
        _uiState.value = _uiState.value.copy(
            phoneNumber = digits,
            phoneError = PeruvianPhoneValidator.validate(digits),
            generalError = null
        )
    }

    fun onSaveClicked() {
        val currentUser = SessionManager.currentUser.value ?: return
        val state = _uiState.value

        val fullNameError = if (state.fullName.trim().length < 3) {
            "Ingresa tu nombre completo (mínimo 3 caracteres)"
        } else {
            null
        }
        val phoneError = PeruvianPhoneValidator.validate(state.phoneNumber)

        if (fullNameError != null || phoneError != null) {
            _uiState.value = state.copy(
                fullNameError = fullNameError,
                phoneError = phoneError,
                generalError = "Corrige los campos marcados antes de guardar."
            )
            return
        }

        val phoneClean = PeruvianPhoneValidator.normalize(state.phoneNumber)
        val updatedUser = currentUser.copy(
            nombreCompleto = state.fullName.trim(),
            genero = state.gender,
            correo = currentUser.correo,
            telefono = phoneClean
        )

        _uiState.value = state.copy(isLoading = true, generalError = null)

        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                // 1. Guardar en SQLite Local (Room + SqliteOpenHelper)
                try {
                    usuarioDao.guardarUsuario(updatedUser)
                    sqliteHelper.guardarUsuario(updatedUser)
                    Log.d("EDIT_PROFILE", "✅ Guardado en SQLite local")
                } catch (e: Exception) {
                    Log.e("EDIT_PROFILE", "Error al guardar en SQLite: ${e.message}")
                }

                // 2. Sincronizar una sola vez con Backend Node.js y Firebase Firestore
                try {
                    val fbUser = Usuario(
                        uid = updatedUser.correo,
                        fullName = updatedUser.nombreCompleto,
                        dni = updatedUser.dni,
                        gender = updatedUser.genero,
                        email = updatedUser.correo,
                        phoneNumber = updatedUser.telefono,
                        district = updatedUser.distrito,
                        neighborhood = updatedUser.urbanizacion,
                        profilePhotoUrl = updatedUser.fotoPerfil
                    )
                    usuarioRepository.actualizarUsuario(fbUser)
                    Log.d("EDIT_PROFILE", "✅ Perfil sincronizado con Backend y Firestore")
                } catch (e: Exception) {
                    Log.w("EDIT_PROFILE", "Error al sincronizar perfil: ${e.message}")
                }
            }

            // 3. Actualizar sesión en RAM y notificar pantalla
            SessionManager.setCurrentUser(updatedUser)
            _uiState.value = _uiState.value.copy(isLoading = false, savedChanges = true)
        }
    }
}
