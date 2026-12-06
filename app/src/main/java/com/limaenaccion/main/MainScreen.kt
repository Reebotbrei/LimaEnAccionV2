package com.limaenaccion.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.limaenaccion.core.ui.theme.LocalSemanticColors
import com.limaenaccion.core.util.LocalAppStrings
import com.limaenaccion.feature_alerts.presentation.AlertsListScreen
import com.limaenaccion.feature_emergency.presentation.EmergencyScreen
import com.limaenaccion.feature_map.presentation.DashboardScreen
import com.limaenaccion.feature_profile.presentation.ProfileScreen
import com.limaenaccion.feature_settings.presentation.SettingsScreen

private data class BottomNavItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun MainScreen(
    onSosClick: () -> Unit,
    onNavigateToIncidentDetail: (String) -> Unit,
    onReportClick: () -> Unit,
    onEditPersonalData: () -> Unit,
    onChangePhoto: () -> Unit,
    onUpdateAddress: () -> Unit,
    onReportHistory: () -> Unit,
    onManageContacts: () -> Unit,
    onLogout: () -> Unit
) {
    val innerNavController = rememberNavController()
    // Activa las notificaciones locales de incidentes mientras el usuario está dentro de la app
    androidx.lifecycle.viewmodel.compose.viewModel<IncidentNotificationViewModel>()
    // Observa la cola offline en Room y reintenta al recuperar Internet
    val offlineQueueViewModel: OfflineQueueViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val pendingReportsCount by offlineQueueViewModel.pendingCount.collectAsState()
    val isSyncingQueue by offlineQueueViewModel.isSyncing.collectAsState()
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var showNotificationRationale by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* resultado procesado */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isGranted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!isGranted) {
                showNotificationRationale = true
            }
        }
    }

    // Intercepta la flecha atrás del celular en la pantalla principal para evitar salir abruptamente
    BackHandler(enabled = true) {
        showLogoutConfirmDialog = true
    }

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            title = { Text(strings.logoutDialogTitle) },
            text = { Text(strings.logoutDialogText) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.logoutConfirmBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmDialog = false }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }

    // Diálogo explicativo (Rationale) para el permiso de Notificaciones (Android 13+)
    if (showNotificationRationale) {
        AlertDialog(
            onDismissRequest = { showNotificationRationale = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Activar Alertas y Notificaciones",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Lima en Acción requiere permiso para notificarte sobre emergencias vecinales cercanas, activaciones del Botón SOS y cambios en el estado de tus reportes."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotificationRationale = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                ) {
                    Text("Activar Notificaciones", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationRationale = false }) {
                    Text("Ahora no")
                }
            }
        )
    }

    val bottomNavItems = listOf(
        BottomNavItem("tab_home", strings.navHome, Icons.Filled.Home),
        BottomNavItem("tab_alerts", strings.navAlerts, Icons.Filled.Notifications),
        BottomNavItem("tab_directory", strings.navDirectory, Icons.Filled.Shield),
        BottomNavItem("tab_profile", strings.navProfile, Icons.Filled.Person),
        BottomNavItem("tab_settings", strings.navSettings, Icons.Filled.Settings)
    )

    Scaffold(
        bottomBar = {
            val currentEntry by innerNavController.currentBackStackEntryAsState()
            val currentRoute = currentEntry?.destination?.route
            NavigationBar {
                bottomNavItems.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        onClick = {
                            innerNavController.navigate(item.route) {
                                popUpTo(innerNavController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (pendingReportsCount > 0) {
                Surface(
                    color = LocalSemanticColors.current.warningContainer,
                    border = BorderStroke(1.dp, LocalSemanticColors.current.warningBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                tint = LocalSemanticColors.current.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.offlineQueueBanner(pendingReportsCount),
                                style = MaterialTheme.typography.labelMedium,
                                color = LocalSemanticColors.current.onWarningContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = offlineQueueViewModel::syncNow,
                            enabled = !isSyncingQueue
                        ) {
                            Text(
                                text = strings.offlineQueueRetryBtn,
                                color = LocalSemanticColors.current.onWarningContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            NavHost(
                navController = innerNavController,
                startDestination = "tab_home",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                composable("tab_home") {
                    DashboardScreen(
                        onSosClick = onSosClick,
                        onNavigateToIncidentDetail = onNavigateToIncidentDetail,
                        onReportClick = onReportClick,
                        // La campana abre la pestaña Alertas (mismo comportamiento que la barra inferior)
                        onNotificationsClick = {
                            innerNavController.navigate("tab_alerts") {
                                popUpTo(innerNavController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
                composable("tab_alerts") {
                    AlertsListScreen(onIncidentClick = onNavigateToIncidentDetail)
                }
                composable("tab_directory") {
                    EmergencyScreen(showBottomBar = false, onNavigateToLogin = { }, onAddAuxiliaryContact = onManageContacts)
                }
                composable("tab_profile") {
                    ProfileScreen(
                        onEditPersonalData = onEditPersonalData,
                        onChangePhoto = onChangePhoto,
                        onUpdateAddress = onUpdateAddress,
                        onReportHistory = onReportHistory,
                        onManageContacts = onManageContacts
                    )
                }
                composable("tab_settings") {
                    SettingsScreen(
                        onLogoutConfirmed = onLogout,
                        onManageContacts = onManageContacts
                    )
                }
            }
        }
    }
}
