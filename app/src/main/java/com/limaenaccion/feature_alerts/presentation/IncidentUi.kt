package com.limaenaccion.feature_alerts.presentation

import com.limaenaccion.core.ui.theme.LocalSemanticColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.limaenaccion.feature_alerts.data.model.IncidentType

/** Color del tipo según el tema activo (en modo daltónico usa la paleta accesible WCAG 2.2). */
@Composable
@ReadOnlyComposable
fun IncidentType.color(): Color {
    val c = LocalSemanticColors.current
    return when (this) {
        IncidentType.ROBO -> c.robo
        IncidentType.ACTIVIDAD_INUSUAL -> c.sospechoso
        IncidentType.INCENDIO -> c.incendio
        IncidentType.MEDICO, IncidentType.EMERGENCIA_MEDICA -> c.medico
        IncidentType.ACCIDENTE -> c.accidente
        IncidentType.VANDALISMO -> c.vandalismo
    }
}

fun IncidentType.icon(): ImageVector = when (this) {
    IncidentType.ROBO -> Icons.Filled.Warning
    IncidentType.ACTIVIDAD_INUSUAL -> Icons.Filled.PersonSearch
    IncidentType.INCENDIO -> Icons.Filled.LocalFireDepartment
    IncidentType.MEDICO, IncidentType.EMERGENCIA_MEDICA -> Icons.Filled.LocalHospital
    IncidentType.ACCIDENTE -> Icons.Filled.DirectionsCar
    IncidentType.VANDALISMO -> Icons.Filled.ReportProblem
}
