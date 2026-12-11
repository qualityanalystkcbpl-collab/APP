package com.bengalilivenews.ticker

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bengalilivenews.ticker.service.ServiceStateHolder
import com.bengalilivenews.ticker.ui.screens.DashboardScreen
import com.bengalilivenews.ticker.ui.screens.SettingsScreen
import com.bengalilivenews.ticker.ui.theme.BengaliLiveNewsTheme
import com.bengalilivenews.ticker.ui.viewmodel.DashboardViewModel
import com.bengalilivenews.ticker.util.PermissionHelper

class MainActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            BengaliLiveNewsTheme {
                val settings by viewModel.settings.collectAsState()
                val weather by viewModel.weatherState.collectAsState()
                val runtimeState by viewModel.runtimeState.collectAsState()
                val permissions by viewModel.permissions.collectAsState()
                val isRefreshing by viewModel.isRefreshing.collectAsState()

                var showSettingsScreen by remember { mutableStateOf(false) }
                var showOverlayRationale by remember { mutableStateOf(false) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshPermissionStatus()
                }

                val locationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshPermissionStatus()
                    viewModel.refreshWeatherNow()
                }

                val overlaySettingsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    viewModel.refreshPermissionStatus()
                    if (PermissionHelper.canDrawOverlays(this)) {
                        viewModel.setFloatOverOtherApps(true)
                        viewModel.startTickerService()
                    }
                }

                if (showOverlayRationale) {
                    AlertDialog(
                        onDismissRequest = { showOverlayRationale = false },
                        title = { Text("Display Over Other Apps Permission") },
                        text = {
                            Text(
                                "To float the Bengali news ticker over WhatsApp, Facebook, YouTube, and Chrome, please grant 'Display over other apps' (SYSTEM_ALERT_WINDOW). If you leave it off, the ticker still works inside this app."
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showOverlayRationale = false
                                    overlaySettingsLauncher.launch(
                                        PermissionHelper.createOverlayPermissionIntent(this)
                                    )
                                }
                            ) {
                                Text("Open Android Settings")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showOverlayRationale = false }) {
                                Text("Keep In-App Only")
                            }
                        }
                    )
                }

                if (showSettingsScreen) {
                    SettingsScreen(
                        settings = settings,
                        onBack = { showSettingsScreen = false },
                        onSelectSpeed = viewModel::selectSpeed,
                        onSelectFontSize = viewModel::selectFontSize,
                        onSelectHeight = viewModel::selectTickerHeight,
                        onUpdateCustomColors = viewModel::updateCustomColors,
                        onUpdateBackgroundOpacity = viewModel::setBackgroundOpacityPercent,
                        onUpdateBreakingDuration = viewModel::updateBreakingDuration,
                        onUpdateRefreshIntervalMinutes = viewModel::updateRefreshIntervalMinutes,
                        onToggleSource = viewModel::toggleSource,
                        onSetSoundEnabled = viewModel::setSoundNotificationEnabled,
                        onSetAutoStartReboot = viewModel::setAutoStartAfterReboot,
                        onToggleAutoThemeRotate = viewModel::setAutoThemeRotateEnabled,
                        onSelectManualCity = viewModel::selectManualCity
                    )
                } else {
                    DashboardScreen(
                        settings = settings,
                        weather = weather,
                        runtimeState = runtimeState,
                        permissions = permissions,
                        isRefreshing = isRefreshing,
                        onStartTicker = {
                            if (settings.floatOverOtherApps && !PermissionHelper.canDrawOverlays(this)) {
                                showOverlayRationale = true
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !PermissionHelper.hasNotificationPermission(this)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.startTickerService()
                            }
                        },
                        onStopTicker = viewModel::stopTickerService,
                        onToggleFloatOverOtherApps = { enabled ->
                            if (enabled && !PermissionHelper.canDrawOverlays(this)) {
                                showOverlayRationale = true
                            } else {
                                viewModel.setFloatOverOtherApps(enabled)
                            }
                        },
                        onTogglePause = viewModel::togglePause,
                        onToggleBreakingNews = viewModel::setBreakingNewsEnabled,
                        onToggleAutoStart = viewModel::setAutoStartAfterReboot,
                        onToggleAutoThemeRotate = viewModel::setAutoThemeRotateEnabled,
                        onToggleSource = viewModel::toggleSource,
                        onSelectTheme = viewModel::selectTheme,
                        onSelectSpeed = viewModel::selectSpeed,
                        onSelectFontSize = viewModel::selectFontSize,
                        onSelectHeight = viewModel::selectTickerHeight,
                        onSelectPosition = viewModel::selectPosition,
                        onSelectManualCity = viewModel::selectManualCity,
                        onTestBreaking = {
                            viewModel.triggerTestBreakingAnimation()
                        },
                        onManualRefresh = viewModel::manualRefresh,
                        onRequestOverlayPermission = {
                            showOverlayRationale = true
                        },
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onRequestLocationPermission = {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        },
                        onRequestBatteryOptimization = {
                            startActivity(PermissionHelper.createBatteryOptimizationIntent(this))
                        },
                        onOpenSettings = { showSettingsScreen = true }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ServiceStateHolder.setAppInForeground(true)
    }

    override fun onResume() {
        super.onResume()
        ServiceStateHolder.setAppInForeground(true)
        viewModel.refreshPermissionStatus()
    }

    override fun onStop() {
        ServiceStateHolder.setAppInForeground(false)
        super.onStop()
    }

    override fun onDestroy() {
        ServiceStateHolder.setAppInForeground(false)
        super.onDestroy()
    }
}
