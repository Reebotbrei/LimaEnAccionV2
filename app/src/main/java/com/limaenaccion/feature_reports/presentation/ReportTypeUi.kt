package com.limaenaccion.feature_reports.presentation

import com.limaenaccion.core.ui.theme.LocalSemanticColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CarCrash
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.limaenaccion.feature_reports.data.model.ReportType

fun ReportType.icon(): ImageVector = when (this) {
    ReportType.ROBO -> Icons.Filled.DirectionsRun
    ReportType.SOSPECHOSO -> Icons.Filled.PersonSearch
    ReportType.EMERGENCIA_MEDICA -> Icons.Filled.LocalHospital
    ReportType.INCENDIO -> Icons.Filled.LocalFireDepartment
    ReportType.ACCIDENTE -> Icons.Filled.CarCrash
    ReportType.VANDALISMO -> Icons.Filled.Handyman
}

/** Color del tipo según el tema activo; mismos colores que IncidentType para que el reporte y la alerta coincidan. */
@Composable
@ReadOnlyComposable
fun ReportType.color(): Color {
    val c = LocalSemanticColors.current
    return when (this) {
        ReportType.ROBO -> c.robo
        ReportType.SOSPECHOSO -> c.sospechoso
        ReportType.EMERGENCIA_MEDICA -> c.medico
        ReportType.INCENDIO -> c.incendio
        ReportType.ACCIDENTE -> c.accidente
        ReportType.VANDALISMO -> c.vandalismo
    }
}