package com.limaenaccion.main

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.core.data.local.dao.ColaEnvioDao
import com.limaenaccion.core.util.NetworkConnectivityObserver
import com.limaenaccion.feature_reports.data.repository.ReportRepository
import com.limaenaccion.feature_reports.data.repository.ReportRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Observa la cola de reportes pendientes en Room y sincroniza automáticamente al recuperar Internet.
 */
class OfflineQueueViewModel @JvmOverloads constructor(
    application: Application,
    private val colaEnvioDao: ColaEnvioDao = AppDatabase.getInstance(application).colaEnvioDao(),
    private val reportRepository: ReportRepository = ReportRepositoryImpl(application)
) : AndroidViewModel(application) {

    val pendingCount: StateFlow<Int> = colaEnvioDao.observarCantidadPendientes().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    init {
        viewModelScope.launch {
            NetworkConnectivityObserver(getApplication()).observe().collect { connected ->
                if (connected) {
                    syncNow()
                }
            }
        }
    }

    fun syncNow() {
        if (_isSyncing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            try {
                val synced = reportRepository.syncPendingReports()
                if (synced > 0) {
                    Log.d("OFFLINE_QUEUE", "✅ Sincronizados $synced reporte(s) pendientes")
                }
            } catch (e: Exception) {
                Log.w("OFFLINE_QUEUE", "Error al sincronizar cola offline: ${e.message}")
            } finally {
                _isSyncing.value = false
            }
        }
    }
}
