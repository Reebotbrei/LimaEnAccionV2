package com.limaenaccion.core.ui.components

import com.limaenaccion.core.ui.theme.LocalSemanticColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Modal BottomSheet oficial de Términos y Condiciones y Política de Privacidad de Lima en Acción.
 * Diseñado bajo directrices de Material 3 para ser reutilizado tanto en el registro de usuarios
 * como en la sección de configuración y soporte legal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsAndConditionsSheet(
    onDismissRequest: () -> Unit,
    onAcceptClicked: (() -> Unit)? = null,
    acceptButtonText: String = "Entendido y Conforme"
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp)
        ) {
            // Cabecera Principal
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Gavel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Términos y Condiciones",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Lima en Acción · Red Cívica y Comunitaria",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Badge de jurisdicción legal
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "🇵🇪 Lima Metropolitana · Ley N° 29733 y D.S. N° 016-2024-JUS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // Contenido con Scroll de Términos
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TermsSection(
                    icon = Icons.Filled.Info,
                    title = "1. Responsable del Tratamiento y Contacto",
                    content = "La plataforma ciudadana Lima en Acción (Lima Metropolitana, Perú) es responsable del tratamiento de los datos personales recabados a través de esta aplicación móvil y su API REST asociada.\n\n" +
                            "Para cualquier consulta, reclamo o solicitud vinculada a tus datos personales y privacidad, puedes comunicarte al correo oficial de contacto: soportelimaenaccion@gmail.com.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.Shield,
                    title = "2. Naturaleza Cívica y Deslinde de Emergencia",
                    content = "Lima en Acción es una plataforma comunitaria diseñada para fomentar la vigilancia ciudadana y la alerta temprana entre vecinos de Lima Metropolitana.\n\n" +
                            "⚠️ IMPORTANTE: Esta aplicación NO sustituye a los servicios públicos oficiales de respuesta del Estado. Ante emergencias graves con riesgo de vida, debes llamar inmediatamente a la Central 105 de la Policía Nacional del Perú, al 116 de los Bomberos o al 106 del SAMU.",
                    cardColor = LocalSemanticColors.current.warningContainer,
                    borderColor = LocalSemanticColors.current.warningBorder,
                    textColor = LocalSemanticColors.current.onWarningContainer
                )

                TermsSection(
                    icon = Icons.Filled.Badge,
                    title = "3. Datos Personales Recopilados y Finalidades",
                    content = "Para operar de forma segura y verificable, Lima en Acción recaba los siguientes datos:\n" +
                            "• Datos de identificación y contacto: nombre completo, DNI, género, correo electrónico, número de celular, distrito, urbanización y fotografía de perfil opcional.\n" +
                            "• Red de auxilio: nombre, parentesco, teléfono y correo opcional de hasta 3 contactos de confianza registrados por el titular.\n" +
                            "• Datos de incidentes y operación: coordenadas GPS, fecha/hora, categoría, descripción y fotografías opcionales de los reportes o alertas SOS.\n\n" +
                            "Finalidades exclusivas: validar identidad y cuenta mediante código OTP, publicar y georreferenciar alertas vecinales, notificar a tus contactos ante una activación SOS y ejecutar moderación comunitaria.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.NotificationsActive,
                    title = "4. Uso Responsable del Botón SOS y Reportes",
                    content = "El usuario se compromete a utilizar el botón SOS y el formulario de alertas de manera verídica, ética y responsable. Queda terminantemente prohibido:\n" +
                            "• Emitir reportes falsos o engañosos.\n" +
                            "• Activar alertas de pánico a modo de prueba no autorizada o juego.\n" +
                            "• Publicar acusaciones sin fundamento contra personas particulares.\n\n" +
                            "La comunidad cuenta con herramientas de moderación vecinal. Cuentas con reportes catalogados reiteradamente como falsos serán suspendidas de manera definitiva.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.LocationOn,
                    title = "5. Geolocalización, Privacidad y Anonimato (Ley N° 29733)",
                    content = "En estricto cumplimiento de la Ley N° 29733 (Ley de Protección de Datos Personales del Perú):\n\n" +
                            "• Finalidad Exclusiva de Geolocalización: La geolocalización se utilizará exclusivamente para posicionar denuncias de seguridad urbana y emergencias en el mapa vecinal.\n\n" +
                            "• Protección de Datos Sensibles: Los datos personales y sensibles no serán comercializados ni transferidos a terceros no autorizados bajo ninguna circunstancia.\n\n" +
                            "• Garantía de Anonimato y Visibilidad: Al publicar un incidente, puedes activar el switch 'Reporte Anónimo' para proteger tu identidad ante la comunidad y controlar desde Ajustes si tu teléfono es visible en reportes públicos.\n\n" +
                            "• Seguimiento en Vivo SOS: Al activar el botón SOS, la ubicación continua en primer plano se comparte únicamente mientras la emergencia permanezca activa mediante un enlace temporal para tus contactos.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.CameraAlt,
                    title = "6. Evidencia Fotográfica, Menores y Cesión de Datos Generados",
                    content = "Las fotografías adjuntas a los incidentes deben servir exclusivamente como evidencia cívica del hecho (daños materiales, focos de riesgo o contexto del suceso).\n\n" +
                            "Está prohibido subir imágenes que atenten contra la intimidad, que muestren menores de edad o que contengan contenido explícito o denigrante. Todo material contrario a estas normas será depurado.\n\n" +
                            "Cesión de datos generados: Al publicar reportes, descripciones, fotografías y coordenadas, el usuario otorga a Lima en Acción una licencia gratuita, no exclusiva y revocable mediante eliminación, estrictamente limitada a su difusión en el feed/mapa vecinal, moderación colaborativa y eventual apoyo informativo a autoridades competentes.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.Public,
                    title = "7. Flujo Transfronterizo y Proveedores Tecnológicos",
                    content = "Para garantizar la disponibilidad en tiempo real, cartografía y mensajería de seguridad, los datos operativos se almacenan y procesan en infraestructura tecnológica ubicada fuera del territorio peruano:\n" +
                            "• Google LLC (EE. UU.): servicios de base de datos en tiempo real (Firebase Cloud Firestore) y cartografía/geocodificación (Google Maps Platform).\n" +
                            "• Microsoft Corporation (EE. UU.): alojamiento de la API REST en Microsoft Azure App Service.\n\n" +
                            "Las comunicaciones viajan cifradas en tránsito (HTTPS/TLS) y los proveedores procesan los datos únicamente para la operación técnica de la plataforma.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.Schedule,
                    title = "8. Plazos de Conservación de los Datos",
                    content = "Los datos personales y operativos se conservan únicamente por los plazos necesarios para su finalidad:\n" +
                            "• Cuenta, perfil y contactos de auxilio: mientras la cuenta permanezca activa y hasta que el titular solicite su cancelación definitiva.\n" +
                            "• Reportes comunitarios y caché local: ventana activa de 12 horas en el mapa y caché del dispositivo; el historial vinculado a tu cuenta se conserva hasta su eliminación o depuración.\n" +
                            "• Seguimiento SOS en vivo: activo solo durante la alerta de emergencia (máximo 3 horas o hasta desactivar el SOS).\n" +
                            "• Códigos OTP de verificación o recuperación: almacenamiento temporal efímero en memoria (5 a 10 minutos).",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.VerifiedUser,
                    title = "9. Derechos ARCO (Acceso, Rectificación, Cancelación y Oposición)",
                    content = "Como titular de tus datos personales, puedes ejercer en todo momento tus derechos ARCO:\n" +
                            "• Acceso: consultar los datos que la aplicación conserva en Ajustes → Mis datos personales, o solicitar una copia completa al correo soportelimaenaccion@gmail.com.\n" +
                            "• Rectificación: actualizar tus datos personales, fotografía, domicilio y contactos de auxilio desde la sección Perfil.\n" +
                            "• Cancelación: eliminar de forma permanente e irreversible tu cuenta, perfil, historial, contactos y caché local desde Ajustes → Eliminar cuenta permanentemente (Ley N° 29733).\n" +
                            "• Oposición: desactivar notificaciones push, activar el modo No Molestar, ocultar tu teléfono en reportes o publicar bajo la modalidad de Reporte Anónimo.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.WifiOff,
                    title = "10. Disponibilidad, Conectividad y Cola Offline",
                    content = "La transmisión en tiempo real de los reportes y la difusión de mensajes de auxilio dependen de la cobertura del operador móvil y de la conectividad a internet de tu dispositivo. Lima en Acción no se responsabiliza por fallas ajenas derivadas de la red de telecomunicaciones.\n\n" +
                            "Cuando no exista conexión al intentar publicar un reporte, la aplicación resguardará el registro en una cola local del dispositivo para reintentar su envío automático apenas se recupere la conectividad.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.Sync,
                    title = "11. Continuidad del Servicio",
                    content = "Lima en Acción podrá realizar ventanas de mantenimiento, actualizaciones de seguridad o ajustes técnicos para preservar la estabilidad del sistema. Ante un eventual cese definitivo del servicio o cambio de administración, se comunicará con anticipación razonable a los usuarios registrados para que puedan resguardar o solicitar la cancelación de sus datos.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                TermsSection(
                    icon = Icons.Filled.Gavel,
                    title = "12. Modificaciones y Ley Aplicable (D.S. N° 016-2024-JUS)",
                    content = "Lima en Acción podrá actualizar estos Términos y Condiciones para adecuarse a mejoras operativas o cambios normativos, notificando cualquier modificación relevante dentro de la propia aplicación.\n\n" +
                            "Estos términos se rigen integralmente por las leyes de la República del Perú, en especial la Ley N° 29733 (Ley de Protección de Datos Personales) y su Reglamento aprobado mediante Decreto Supremo N° 016-2024-JUS. Toda controversia se someterá a la competencia de los jueces y tribunales de Lima Metropolitana.",
                    cardColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )

                Spacer(modifier = Modifier.height(10.dp))
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Botón de Aceptación / Confirmación
            PrimaryButton(
                text = acceptButtonText,
                onClick = {
                    onAcceptClicked?.invoke()
                    onDismissRequest()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
            )
        }
    }
}

@Composable
private fun TermsSection(
    icon: ImageVector,
    title: String,
    content: String,
    cardColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall,
                color = textColor,
                lineHeight = MaterialTheme.typography.bodySmall.lineHeight
            )
        }
    }
}
