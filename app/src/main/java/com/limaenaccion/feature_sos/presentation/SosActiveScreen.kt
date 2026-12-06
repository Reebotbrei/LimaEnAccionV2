package com.limaenaccion.feature_sos.presentation

import com.limaenaccion.core.ui.theme.LocalSemanticColors
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.limaenaccion.core.util.LocalAppStrings
import com.limaenaccion.feature_sos.domain.model.SosDeliveryState

@Composable
fun SosActiveScreen(
    onNavigateToEmergencyDirectory: () -> Unit,
    onDeactivated: () -> Unit,
    viewModel: SosActiveViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    LaunchedEffect(uiState.deactivated) {
        if (uiState.deactivated) onDeactivated()
    }

    // Alarma sonora + vibración: solo si no está en modo silencioso, ni en prueba, ni desactivado
    val alarm = remember { SosAlarm(context.applicationContext) }
    // También se detiene al salir de la pantalla (p. ej. al abrir el marcador para llamar al 105) y se reanuda al volver.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val override = uiState.overrideSilentMode
    DisposableEffect(lifecycleOwner, uiState.isSilentMode, uiState.isDemoMode, uiState.deactivated, override) {
        val shouldRing = override != null && !uiState.isSilentMode && !uiState.isDemoMode && !uiState.deactivated
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (shouldRing) alarm.start(override == true)
                Lifecycle.Event.ON_STOP -> alarm.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            alarm.stop()
        }
    }

    // Adaptación a Modo Silencioso (Pantalla oscura atenuada anti-delación)
    val sem = LocalSemanticColors.current
    val rootBackground = if (uiState.isSilentMode) Color(0xFF0F172A) else sem.sosBackground
    val cardBackground = if (uiState.isSilentMode) Color(0xFF1E293B) else sem.sosCard
    val cardBorder = if (uiState.isSilentMode) Color(0xFF334155) else sem.sosCardBorder

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(rootBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Fila Superior de Modos (Silencioso y Prueba)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Chip Modo Silencioso
                Surface(
                    color = if (uiState.isSilentMode) Color(0xFF38BDF8).copy(alpha = 0.2f) else Color.White.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (uiState.isSilentMode) Color(0xFF38BDF8) else Color.Transparent
                    ),
                    modifier = Modifier.clickable { viewModel.toggleSilentMode() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = null,
                            tint = if (uiState.isSilentMode) Color(0xFF38BDF8) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (uiState.isSilentMode) "Modo Silencioso ACTIVO" else "Modo Silencioso",
                            color = if (uiState.isSilentMode) Color(0xFF38BDF8) else Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Chip Modo Prueba
                Surface(
                    color = if (uiState.isDemoMode) Color(0xFFF59E0B) else Color.White.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable { viewModel.toggleDemoMode() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Filled.Science,
                            contentDescription = null,
                            tint = if (uiState.isDemoMode) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (uiState.isDemoMode) "Modo Prueba" else "Simulación",
                            color = if (uiState.isDemoMode) Color.Black else Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Banner explicativo si Modo Silencioso está activo
            if (uiState.isSilentMode) {
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            strings.sosSilentModeDesc,
                            color = Color(0xFFE2E8F0),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Banner explicativo si Modo Demo está activo
            if (uiState.isDemoMode) {
                Surface(
                    color = Color(0xFF78350F),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Science, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            strings.sosDemoNotice,
                            color = Color(0xFFFEF3C7),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Cabecera Principal SOS
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (uiState.isSilentMode) Color(0xFF334155) else Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (uiState.isSilentMode) Color(0xFF38BDF8) else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        "¡ALERTA SOS EN CURSO!",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        strings.sosDistrictFreeNotice,
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Tarjeta de Estados Explícitos y Honestos (Entrega Real)
            Card(
                colors = CardDefaults.cardColors(containerColor = cardBackground),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "ESTADO HONESTO DE LA ENTREGA",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Paso 1: Fijación GPS
                    SosStatusStepRow(
                        icon = Icons.Filled.LocationOn,
                        title = strings.sosStepGps,
                        description = "Coordenadas: ${uiState.latitude}, ${uiState.longitude} (${uiState.addressDesc})" + when {
                            uiState.liveTrackingActive -> "\n📡 Ubicación EN VIVO activa: tus contactos ven cómo te mueves (se actualiza cada ~10 s)."
                            uiState.liveTrackingUrl != null -> "\n⚠️ Sin permiso de ubicación: el enlace en vivo solo muestra el punto inicial."
                            else -> ""
                        },
                        isCompleted = true,
                        isLoading = false,
                        accentColor = sem.sosOk
                    )

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.15f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    // Paso 2: Central de Emergencias
                    val serverCompleted = uiState.deliveryState == SosDeliveryState.RECIBIDA_SISTEMA
                    val serverLoading = uiState.deliveryState == SosDeliveryState.ENVIANDO
                    val serverError = uiState.deliveryState == SosDeliveryState.ERROR_ENVIO

                    val serverDesc = when {
                        serverError -> uiState.errorMessage ?: strings.sosStatusError
                        serverCompleted -> strings.sosStatusReceived
                        serverLoading -> strings.sosStatusSending
                        else -> strings.sosStatusPreparing
                    }

                    SosStatusStepRow(
                        icon = if (serverError) Icons.Filled.Warning else Icons.Filled.Shield,
                        title = strings.sosStepServer,
                        description = serverDesc,
                        isCompleted = serverCompleted,
                        isLoading = serverLoading,
                        isError = serverError,
                        accentColor = if (serverError) sem.sosError else sem.sosInfo
                    )

                    if (serverError) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = viewModel::retryDispatch,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.sosRetryBtn, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.15f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    // Paso 3: Contactos de Auxilio Notificados (Correo automático + Respaldo SMS)
                    val contactCount = uiState.contactPhones.size
                    val noContacts = contactCount == 0
                    val emailSent = uiState.emailsNotifiedCount > 0
                    val emailPending = uiState.emailsPendingCount > 0
                    val contactsCompleted = (emailSent || emailPending || uiState.smsSentNotice) && !noContacts
                    val contactsLoading = (uiState.deliveryState == SosDeliveryState.PREPARANDO || uiState.deliveryState == SosDeliveryState.ENVIANDO) &&
                        uiState.contactsWithEmailCount > 0 && !uiState.isDemoMode
                    SosStatusStepRow(
                        icon = if (noContacts) Icons.Filled.Warning else Icons.AutoMirrored.Filled.Message,
                        title = strings.sosStepContacts,
                        description = when {
                            noContacts -> "No tienes contactos de auxilio registrados. Nadie será avisado automáticamente."
                            uiState.isDemoMode && uiState.contactsWithEmailCount > 0 -> "Modo prueba: en un SOS real se enviará correo automático a ${uiState.contactsWithEmailCount} contacto(s)."
                            uiState.isDemoMode -> "Modo prueba: sin envío real. Agrega correo a tus contactos para aviso automático."
                            contactsLoading -> "Enviando alerta SOS automática por correo a ${uiState.contactsWithEmailCount} contacto(s)..."
                            uiState.emailLimitReached && !uiState.smsSentNotice -> "Límite de alertas por correo alcanzado (máx. 3 cada 10 min). Usa el respaldo SMS GPS."
                            emailPending && !emailSent -> "Alerta SOS en camino por correo a ${uiState.emailsPendingCount} contacto(s). Puede tardar unos segundos."
                            emailPending -> "Correo SOS enviado a ${uiState.emailsNotifiedCount} contacto(s); ${uiState.emailsPendingCount} más en camino."
                            emailSent && uiState.smsSentNotice -> "Correo SOS enviado automáticamente a ${uiState.emailsNotifiedCount} contacto(s) y respaldo SMS abierto."
                            emailSent -> "✅ Correo SOS enviado automáticamente a ${uiState.emailsNotifiedCount} contacto(s) con tu ubicación GPS."
                            uiState.smsSentNotice -> "Respaldo SMS abierto para $contactCount contacto(s). Verifica que se haya enviado."
                            uiState.deliveryState == SosDeliveryState.ERROR_ENVIO -> "Sin señal para correo automático. Usa el respaldo SMS GPS ahora."
                            uiState.contactsWithEmailCount == 0 -> "Tus $contactCount contacto(s) no tienen correo registrado. Usa el respaldo SMS o agrega su correo."
                            else -> "No se pudo confirmar el correo automático. Usa el botón de respaldo SMS GPS."
                        },
                        isCompleted = contactsCompleted,
                        isLoading = contactsLoading,
                        isError = noContacts,
                        accentColor = when {
                            noContacts -> sem.sosError
                            contactsCompleted -> sem.sosOk
                            else -> sem.sosPending
                        }
                    )

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.15f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    // Paso 4: Estado de Atención (Diferenciación honesta)
                    SosStatusStepRow(
                        icon = Icons.Filled.Info,
                        title = strings.sosStepAttention,
                        description = strings.sosStatusAttentionWait,
                        isCompleted = false,
                        isLoading = false,
                        accentColor = Color(0xFF94A3B8)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // SECCIÓN: ACCESO DIRECTO A LLAMAR (SIN PASAR POR DIRECTORIO)
            Text(
                "MARCACIÓN RÁPIDA DE EMERGENCIA",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )

            // Botón Prioritario: Llamar a Contacto Principal
            val primary = uiState.primaryContact
            val primaryPhone = primary?.telefono ?: ""
            val primaryName = primary?.nombre ?: "Contacto de Auxilio"

            Button(
                onClick = {
                    val phoneToDial = if (primaryPhone.isNotBlank()) primaryPhone else "105"
                    val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                        data = Uri.parse("tel:$phoneToDial")
                    }
                    try {
                        context.startActivity(dialIntent)
                    } catch (_: Exception) {}
                },
                colors = ButtonDefaults.buttonColors(containerColor = sem.sosCallContactButton),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.sosDirectCallContact(primaryName),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (primaryPhone.isNotBlank()) "$primaryPhone · Principal" else "Toca para marcar",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Botón Prioritario: Llamar al 105 (Policía Nacional)
            Button(
                onClick = {
                    val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                        data = Uri.parse("tel:105")
                    }
                    try {
                        context.startActivity(dialIntent)
                    } catch (_: Exception) {}
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isSilentMode) Color(0xFFB91C1C) else sem.sosPoliceButton
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.sosDirectCallPnp,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Central de Radio Patrulla PNP",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Fila de Llamada Rápida: SAMU 106 y Bomberos 116
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL).apply { data = Uri.parse("tel:106") }
                        try { context.startActivity(dialIntent) } catch (_: Exception) {}
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = sem.sosSamuButton),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SAMU 106", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL).apply { data = Uri.parse("tel:116") }
                        try { context.startActivity(dialIntent) } catch (_: Exception) {}
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = sem.sosFireButton),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bomberos 116", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Botón Envío SMS con Ubicación GPS
            Button(
                onClick = {
                    val recipients = uiState.contactPhones.joinToString(";")
                    val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("smsto:$recipients")
                        putExtra("sms_body", uiState.smsText)
                    }
                    try {
                        context.startActivity(smsIntent)
                        viewModel.onSmsSent()
                    } catch (_: Exception) {}
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isSilentMode) Color(0xFF334155) else sem.sosDeactivateDemoButton
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Respaldo offline: Enviar SMS GPS (${uiState.contactPhones.size})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Enlace al directorio completo si el usuario desea buscar serenazgo distrital
            TextButton(
                onClick = onNavigateToEmergencyDirectory,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    strings.sosFullDirectoryLink,
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Botón Desactivar Alerta SOS
            Button(
                onClick = viewModel::onDeactivateClicked,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    strings.deactivateAlertBtn,
                    color = sem.danger,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SosStatusStepRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    isCompleted: Boolean,
    isLoading: Boolean,
    isError: Boolean = false,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            } else if (isCompleted) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                description,
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
