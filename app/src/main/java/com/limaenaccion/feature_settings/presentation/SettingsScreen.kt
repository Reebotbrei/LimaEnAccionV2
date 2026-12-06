package com.limaenaccion.feature_settings.presentation

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.limaenaccion.core.ui.theme.LocalSemanticColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.limaenaccion.core.ui.components.DangerButton
import com.limaenaccion.core.ui.components.MenuRow
import com.limaenaccion.core.ui.components.SettingSegmentedRow
import com.limaenaccion.core.ui.components.SettingSliderRow
import com.limaenaccion.core.ui.components.SettingSwitchRow
import com.limaenaccion.core.ui.components.TermsAndConditionsSheet
import com.limaenaccion.core.util.LocalAppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onLogoutConfirmed: () -> Unit,
    onManageContacts: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val strings = LocalAppStrings.current
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))

        // Mensaje de caché liberada si aplica (Pref #11)
        if (uiState.cacheClearedMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        uiState.cacheClearedMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = viewModel::onDismissCacheMessage) {
                        Text("OK")
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // ==========================================
        // 1. APARIENCIA Y ACCESIBILIDAD (Pref #1, #2, #3, #4)
        // ==========================================
        SectionHeader(strings.sectionAppearance)

        // Pref #1: Tema (Claro, Oscuro, Daltónico, Alto contraste, Sistema)
        SettingSegmentedRow(
            title = strings.appTheme,
            options = listOf("Sistema", "Claro", "Oscuro", "Daltonico", "AltoContraste"),
            selectedOption = uiState.theme,
            onOptionSelected = viewModel::onThemeChange,
            labelProvider = {
                when (it) {
                    "Sistema" -> strings.themeSystem
                    "Claro" -> strings.themeLight
                    "Oscuro" -> strings.themeDark
                    "Daltonico" -> strings.themeColorblind
                    "AltoContraste" -> strings.themeHighContrast
                    else -> it
                }
            }
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #2: Idioma
        SettingSegmentedRow(
            title = strings.interfaceLanguage,
            options = listOf("ES", "EN"),
            selectedOption = uiState.language,
            onOptionSelected = viewModel::onLanguageChange,
            labelProvider = { if (it == "ES") strings.langSpanish else strings.langEnglish }
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #3: Tamaño de Fuente (Slider de 12sp a 30sp)
        SettingSliderRow(
            title = strings.fontSize,
            valueLabel = "${uiState.fontSizeSp.toInt()} sp",
            value = uiState.fontSizeSp,
            valueRange = 12f..30f,
            steps = 17,
            onValueChange = viewModel::onFontSizeChange
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #4: Omitir Pantalla de Carga
        SettingSwitchRow(
            title = strings.skipWelcome,
            subtitle = strings.skipWelcomeDesc,
            checked = uiState.skipLoadingScreen,
            onCheckedChange = viewModel::onToggleSkipLoadingScreen
        )

        Spacer(modifier = Modifier.height(24.dp))

        // ==========================================
        // 2. ALERTAS Y NOTIFICACIONES (Pref #7, #8, #9, #10)
        // ==========================================
        SectionHeader(strings.sectionAlerts)

        // Pref #7: Notificaciones push maestras
        SettingSwitchRow(
            title = strings.pushNotifications,
            subtitle = strings.pushNotificationsDesc,
            checked = uiState.pushNotificationsEnabled,
            onCheckedChange = viewModel::onTogglePushNotifications
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #8: Radio de Alertas (500m, 1km, 3km)
        SettingSegmentedRow(
            title = strings.alertRadius,
            options = listOf(500, 1000, 3000),
            selectedOption = uiState.alertRadiusMeters,
            onOptionSelected = viewModel::onAlertRadiusChange,
            labelProvider = { if (it < 1000) "${it}m" else "${it / 1000}km" }
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #9: Filtro por Incidente (Casillas de verificación)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Text(strings.incidentFilterTitle, style = MaterialTheme.typography.bodyLarge)
                Text(
                    strings.incidentFilterDesc,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                val incidentTypes = listOf(
                    "ROBO" to strings.incidentRobbery,
                    "SOSPECHOSO" to strings.incidentSuspicious,
                    "EMERGENCIA_MEDICA" to strings.incidentMedical,
                    "INCENDIO" to strings.incidentFire,
                    "ACCIDENTE" to strings.incidentAccident,
                    "VANDALISMO" to strings.incidentVandalism
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    incidentTypes.forEach { (typeKey, label) ->
                        val selected = uiState.incidentTypesFilter.contains(typeKey)
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.onToggleIncidentType(typeKey) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #10: Modo "No Molestar" (Horario programado)
        SettingSwitchRow(
            title = strings.dndTitle,
            subtitle = if (uiState.doNotDisturb.enabled) {
                strings.dndActiveSchedule(uiState.doNotDisturb.startHour, uiState.doNotDisturb.endHour)
            } else {
                strings.dndDesc
            },
            checked = uiState.doNotDisturb.enabled,
            onCheckedChange = viewModel::onToggleDoNotDisturb
        )

        Spacer(modifier = Modifier.height(24.dp))

        // ==========================================
        // 3. SEGURIDAD Y SOS (Pref #6, #13, #14, #5)
        // ==========================================
        SectionHeader(strings.sectionSecurity)

        // Pref #6: Visibilidad del Teléfono
        SettingSwitchRow(
            title = strings.phoneVisibility,
            subtitle = strings.phoneVisibilityDesc,
            checked = uiState.phoneVisible,
            onCheckedChange = viewModel::onTogglePhoneVisible
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #13: Anular Modo Silencioso para SOS
        SettingSwitchRow(
            title = strings.overrideSilentSos,
            subtitle = strings.overrideSilentSosDesc,
            checked = uiState.overrideSilentModeForSos,
            onCheckedChange = viewModel::onToggleOverrideSilentMode
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #14 & #12: Contacto de auxilio principal y directorio
        MenuRow(
            icon = Icons.Filled.ContactPhone,
            title = strings.primaryContactLabel,
            subtitle = uiState.primaryContactName ?: strings.primaryContactNone,
            onClick = onManageContacts
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Pref #5: Permiso de Ubicación GPS
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.locationPermission, style = MaterialTheme.typography.bodyLarge)
                    Text(strings.locationDesc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (uiState.locationPermissionGranted) strings.locationGranted else strings.locationPending,
                    color = if (uiState.locationPermissionGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ==========================================
        // 4. ALMACENAMIENTO Y CACHÉ (Pref #11)
        // ==========================================
        SectionHeader(strings.sectionStorage)

        MenuRow(
            icon = Icons.Filled.CleaningServices,
            title = strings.clearCacheTitle,
            subtitle = strings.clearCacheDesc,
            onClick = viewModel::onShowClearCacheDialog
        )

        Spacer(modifier = Modifier.height(24.dp))

        Spacer(modifier = Modifier.height(24.dp))

        // ==========================================
        // 6. CUENTA Y DATOS PERSONALES (Ley N° 29733) (Pref #16)
        // ==========================================
        SectionHeader(strings.sectionAccount)

        InfoRow(strings.registeredZoneLabel, uiState.registeredZone)
        InfoRow(strings.appVersionLabel, uiState.appVersion)

        Spacer(modifier = Modifier.height(10.dp))

        // Derecho de Acceso ARCO: Mis datos personales
        MenuRow(
            icon = Icons.Filled.Badge,
            title = strings.myPersonalDataTitle,
            subtitle = strings.myPersonalDataSubtitle,
            onClick = viewModel::onShowPersonalDataClicked
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Términos y Condiciones y Privacidad
        MenuRow(
            icon = Icons.Filled.Gavel,
            title = strings.termsMenuTitle,
            subtitle = strings.termsMenuSubtitle,
            onClick = viewModel::onShowTermsClicked
        )

        Spacer(modifier = Modifier.height(14.dp))
        DangerButton(
            text = strings.logoutBtn,
            onClick = viewModel::onLogoutClicked
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Pref #16: Eliminación de Cuenta Ley N° 29733
        DangerButton(
            text = strings.deleteAccountBtn,
            onClick = viewModel::onDeleteAccountClicked,
            containerColor = LocalSemanticColors.current.dangerContainer,
            contentColor = LocalSemanticColors.current.onDangerContainer
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    // DIÁLOGOS DE CONFIRMACIÓN

    // Diálogo Cerrar Sesión
    if (uiState.showLogoutDialog) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissLogoutDialog,
            title = { Text(strings.logoutDialogTitle) },
            text = { Text(strings.logoutDialogText) },
            confirmButton = {
                TextButton(onClick = { viewModel.onDismissLogoutDialog(); onLogoutConfirmed() }) {
                    Text(strings.logoutConfirmBtn, color = LocalSemanticColors.current.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::onDismissLogoutDialog) { Text(strings.cancelBtn) } }
        )
    }

    // Diálogo Borrar Caché (Pref #11)
    if (uiState.showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissClearCacheDialog,
            title = { Text(strings.clearCacheDialogTitle) },
            text = { Text(strings.clearCacheDialogText) },
            confirmButton = {
                TextButton(onClick = viewModel::onConfirmClearCache) {
                    Text(strings.clearCacheBtn, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::onDismissClearCacheDialog) { Text(strings.cancelBtn) } }
        )
    }

    // Diálogo Eliminación de Cuenta - Ley N° 29733 (Pref #16)
    if (uiState.showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissDeleteAccountDialog,
            title = { Text(strings.deleteDialogTitle, color = LocalSemanticColors.current.onDangerContainer, fontWeight = FontWeight.Bold) },
            text = { Text(strings.deleteDialogText) },
            confirmButton = {
                TextButton(onClick = { viewModel.onConfirmDeleteAccount(onLogoutConfirmed) }) {
                    Text(strings.deleteConfirmBtn, color = LocalSemanticColors.current.onDangerContainer, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::onDismissDeleteAccountDialog) { Text(strings.cancelBtn) } }
        )
    }

    // Diálogo Derecho de Acceso ARCO (Mis datos personales)
    if (uiState.showPersonalDataDialog) {
        val data = uiState.personalData
        AlertDialog(
            onDismissRequest = viewModel::onDismissPersonalDataDialog,
            title = { Text(strings.myPersonalDataDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PersonalDataField("Nombre completo", data.fullName)
                    PersonalDataField("DNI", data.dni)
                    PersonalDataField("Género", data.gender)
                    PersonalDataField("Correo", data.email)
                    PersonalDataField("Celular", data.phoneNumber)
                    PersonalDataField("Distrito", data.district)
                    PersonalDataField("Urbanización", data.neighborhood)
                    PersonalDataField("Reportes en caché local", data.localReportsCount.toString())

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Contactos de confianza en el dispositivo",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (data.trustedContacts.isEmpty()) {
                        Text(
                            text = "Sin contactos registrados",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        data.trustedContacts.forEach { contactLine ->
                            Text(
                                text = "• $contactLine",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Conforme a la Ley N° 29733 y el D.S. N° 016-2024-JUS, puedes solicitar una copia completa de tus datos escribiendo a $SUPPORT_ARCO_EMAIL.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val subject = buildArcoAccessEmailSubject()
                        val body = buildArcoAccessEmailBody(data)
                        val mailUri = Uri.parse(
                            "mailto:$SUPPORT_ARCO_EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
                        )
                        val intent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
                            putExtra(Intent.EXTRA_SUBJECT, subject)
                            putExtra(Intent.EXTRA_TEXT, body)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                "No se encontró una app de correo. Escribe a $SUPPORT_ARCO_EMAIL",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                ) {
                    Text(strings.myPersonalDataRequestCopyBtn, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::onDismissPersonalDataDialog) {
                    Text(strings.myPersonalDataCloseBtn)
                }
            }
        )
    }

    // Modal BottomSheet de Términos y Condiciones
    if (uiState.showTermsSheet) {
        TermsAndConditionsSheet(
            onDismissRequest = viewModel::onDismissTermsSheet,
            acceptButtonText = "Entendido"
        )
    }
}

@Composable
private fun PersonalDataField(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value.ifBlank { "No registrado" },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold)
    }
}
