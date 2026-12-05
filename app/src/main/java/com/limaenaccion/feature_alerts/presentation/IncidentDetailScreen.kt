package com.limaenaccion.feature_alerts.presentation

import com.limaenaccion.core.ui.theme.LocalSemanticColors
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.limaenaccion.core.ui.components.PrimaryButton
import com.limaenaccion.core.util.UiState
import com.limaenaccion.feature_alerts.data.model.IncidentStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentDetailScreen(
    onNavigateBack: () -> Unit,
    viewModel: IncidentDetailViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalle del incidente cívico") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { paddingValues ->
        when (val state = uiState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(paddingValues).padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val incident = state.data
                Column(modifier = Modifier.fillMaxSize().padding(paddingValues).verticalScroll(rememberScrollState())) {
                    // Solo se muestra evidencia si el reporte realmente trae una foto
                    val photo = remember(incident.photoBase64) {
                        incident.photoBase64?.takeIf { it.isNotBlank() }?.let { raw ->
                            try {
                                val bytes = Base64.decode(raw.substringAfter(","), Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            } catch (_: Exception) { null }
                        }
                    }
                    if (photo != null) {
                        Image(
                            bitmap = photo.asImageBitmap(),
                            contentDescription = "Evidencia fotográfica del incidente",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(220.dp)
                        )
                    }

                    Column(modifier = Modifier.padding(20.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(50), color = incident.type.color().copy(alpha = 0.15f)) {
                                Text(
                                    incident.type.label.uppercase(),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    color = incident.type.color(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold
                                )
                            }

                            val (badgeBg, badgeFg) = when (incident.incidentStatus) {
                                IncidentStatus.REPORTADO -> LocalSemanticColors.current.statusReportado.copy(alpha = 0.16f) to LocalSemanticColors.current.statusReportado
                                IncidentStatus.EN_ATENCION -> LocalSemanticColors.current.statusEnAtencion.copy(alpha = 0.16f) to LocalSemanticColors.current.statusEnAtencion
                                IncidentStatus.RESUELTO -> LocalSemanticColors.current.statusResuelto.copy(alpha = 0.16f) to LocalSemanticColors.current.statusResuelto
                            }
                            Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                                Text(
                                    "${incident.incidentStatus.iconEmoji} ${incident.incidentStatus.label}",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    color = badgeFg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Text("· ${incident.distanceMeters}m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(incident.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(incident.description, style = MaterialTheme.typography.bodyMedium)

                        Spacer(modifier = Modifier.height(16.dp))
                        InfoRow(Icons.Filled.Schedule, incident.reportedAt)
                        Spacer(modifier = Modifier.height(4.dp))
                        InfoRow(Icons.Filled.LocationOn, incident.location)
                        Spacer(modifier = Modifier.height(4.dp))
                        InfoRow(Icons.Filled.Person, "Reportado por ${incident.reportedBy}")
                        incident.contactPhone?.let { phone ->
                            Spacer(modifier = Modifier.height(4.dp))
                            InfoRow(Icons.Filled.Phone, "Contacto: $phone")
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                            Text("ℹ Estado vecinal: ${incident.status}", modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.labelSmall)
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            "${incident.witnessCount} vecino(s) confirmaron haberlo visto",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (incident.hasWitnessed) {
                            OutlinedButton(onClick = viewModel::onToggleWitness, modifier = Modifier.fillMaxWidth()) {
                                Text("Retirar mi confirmación")
                            }
                        } else {
                            PrimaryButton(text = "Yo también lo vi", onClick = viewModel::onToggleWitness)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
