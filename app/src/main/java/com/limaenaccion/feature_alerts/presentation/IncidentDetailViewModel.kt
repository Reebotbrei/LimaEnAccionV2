package com.limaenaccion.feature_alerts.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.limaenaccion.core.util.UiState
import com.limaenaccion.core.util.WitnessedRegistry
import com.limaenaccion.feature_alerts.data.model.Incident
import com.limaenaccion.feature_alerts.data.repository.IncidentRepository
import com.limaenaccion.feature_alerts.data.repository.IncidentRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * `savedStateHandle["incidentId"]` se llena automáticamente por Navigation
 * Compose a partir del argumento de ruta — no hace falta pasarlo a mano.
 */
class IncidentDetailViewModel @JvmOverloads constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val repository: IncidentRepository = IncidentRepositoryImpl(application)
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow<UiState<Incident>>(UiState.Loading)
    val uiState: StateFlow<UiState<Incident>> = _uiState.asStateFlow()

    init {
        val incidentId: String? = savedStateHandle["incidentId"]
        viewModelScope.launch {
            val incident = incidentId?.let { repository.getIncidentById(it) }
                ?.let { it.copy(hasWitnessed = WitnessedRegistry.contains(it.id)) }
            _uiState.value = if (incident != null) UiState.Success(incident) else UiState.Error("No se encontró el incidente")
        }
    }

    /** "Yo también lo vi": suma/resta un testigo en Firestore y actualiza la vista al instante. */
    fun onToggleWitness() {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        val wasWitnessed = WitnessedRegistry.contains(current.id) || current.hasWitnessed
        val updated = current.copy(
            hasWitnessed = !wasWitnessed,
            witnessCount = (current.witnessCount + if (wasWitnessed) -1 else 1).coerceAtLeast(0)
        )
        WitnessedRegistry.setWitnessed(current.id, !wasWitnessed)
        _uiState.value = UiState.Success(updated)
        viewModelScope.launch {
            val result = repository.toggleWitness(current.id, wasWitnessed)
            if (result.isFailure) {
                WitnessedRegistry.setWitnessed(current.id, wasWitnessed)
                _uiState.value = UiState.Success(current) // revertir si falló
            }
        }
    }
}
