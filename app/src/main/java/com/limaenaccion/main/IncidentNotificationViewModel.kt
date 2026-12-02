package com.limaenaccion.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.limaenaccion.core.data.preferences.PreferencesRepository
import com.limaenaccion.core.data.preferences.PreferencesRepositoryImpl
import com.limaenaccion.core.util.DeviceLocationProvider
import com.limaenaccion.core.util.IncidentNotifier
import com.limaenaccion.core.util.OwnIncidentRegistry
import com.limaenaccion.feature_alerts.data.repository.IncidentRepository
import com.limaenaccion.feature_alerts.data.repository.IncidentRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Observa incidentes en tiempo real mientras la app está abierta y lanza notificaciones locales según los Ajustes. */
class IncidentNotificationViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: IncidentRepository = IncidentRepositoryImpl(application),
    private val prefs: PreferencesRepository = PreferencesRepositoryImpl(application)
) : AndroidViewModel(application) {

    // IDs ya vistos: se ACUMULAN para que un reporte no se notifique dos veces si el flujo oscila Room/Firestore
    private val seenIds = mutableSetOf<String>()
    private var firstEmission = true // la primera emisión es el histórico: no se notifica
    private val startedAt = System.currentTimeMillis()

    init {
        viewModelScope.launch {
            // Para que la distancia de cada incidente sea real, se fija primero la posición del usuario
            try { DeviceLocationProvider.getBestLocation(getApplication()) } catch (_: Exception) { }

            repository.observeIncidents().collect { list ->
                val previous = seenIds.toSet()
                seenIds.addAll(list.map { it.id })
                if (firstEmission) { firstEmission = false; return@collect }

                val pushEnabled = prefs.notificationsActive.first()
                val radius = prefs.alertRadiusMeters.first()
                val types = prefs.incidentTypesFilter.first()
                val dnd = prefs.doNotDisturb.first()

                list.filter {
                    it.id !in previous && it.timestamp >= startedAt - 60_000L && !OwnIncidentRegistry.contains(it.id)
                }
                    .forEach { incident ->
                        if (IncidentNotifier.shouldNotify(incident, pushEnabled, radius, types, dnd)) {
                            IncidentNotifier.notify(getApplication(), incident)
                        }
                    }
            }
        }
    }
}
