package com.bengalilivenews.ticker.ui.screens

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.bengalilivenews.ticker.BuildConfig
import com.bengalilivenews.ticker.R
import com.bengalilivenews.ticker.config.TickerAnimationConfig
import com.bengalilivenews.ticker.config.TickerThemeConfig
import com.bengalilivenews.ticker.model.BreakingClassification
import com.bengalilivenews.ticker.model.FontSizeOption
import com.bengalilivenews.ticker.model.NewsArticle
import com.bengalilivenews.ticker.model.NewsSourceId
import com.bengalilivenews.ticker.model.PresetCities
import com.bengalilivenews.ticker.model.ServiceRuntimeState
import com.bengalilivenews.ticker.model.TickerHeightOption
import com.bengalilivenews.ticker.model.TickerPosition
import com.bengalilivenews.ticker.model.TickerSettings
import com.bengalilivenews.ticker.model.TickerSpeed
import com.bengalilivenews.ticker.model.TickerTheme
import com.bengalilivenews.ticker.model.WeatherState
import com.bengalilivenews.ticker.service.MarqueeTickerCanvasView
import com.bengalilivenews.ticker.ui.theme.BroadcastBorder
import com.bengalilivenews.ticker.ui.theme.BroadcastDarkBg
import com.bengalilivenews.ticker.ui.theme.BroadcastGreen
import com.bengalilivenews.ticker.ui.theme.BroadcastRed
import com.bengalilivenews.ticker.ui.theme.BroadcastSurface
import com.bengalilivenews.ticker.ui.theme.BroadcastSurfaceAlt
import com.bengalilivenews.ticker.ui.theme.BroadcastTextMuted
import com.bengalilivenews.ticker.ui.theme.BroadcastTextPrimary
import com.bengalilivenews.ticker.ui.theme.BroadcastYellow
import com.bengalilivenews.ticker.ui.viewmodel.PermissionUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    settings: TickerSettings,
    weather: WeatherState,
    runtimeState: ServiceRuntimeState,
    permissions: PermissionUiState,
    isRefreshing: Boolean,
    onStartTicker: () -> Unit,
    onStopTicker: () -> Unit,
    onToggleFloatOverOtherApps: (Boolean) -> Unit,
    onTogglePause: () -> Unit,
    onToggleBreakingNews: (Boolean) -> Unit,
    onToggleAutoStart: (Boolean) -> Unit,
    onToggleAutoThemeRotate: (Boolean) -> Unit,
    onToggleSource: (String, Boolean) -> Unit,
    onSelectTheme: (TickerTheme) -> Unit,
    onSelectSpeed: (TickerSpeed) -> Unit,
    onSelectFontSize: (FontSizeOption) -> Unit,
    onSelectHeight: (TickerHeightOption) -> Unit,
    onSelectPosition: (TickerPosition) -> Unit,
    onSelectManualCity: (String) -> Unit,
    onTestBreaking: () -> Unit,
    onManualRefresh: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BroadcastDarkBg)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bengali Live News Ticker",
                        color = BroadcastTextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Your Bengali News Always On Screen",
                        color = BroadcastTextMuted,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    AnimatedAppCreditBadge()
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onManualRefresh, enabled = !isRefreshing) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh RSS feeds",
                            tint = BroadcastTextPrimary
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Open settings",
                            tint = BroadcastTextPrimary
                        )
                    }
                }
            }
        }

        // Slim Internal Main-Screen News Ticker (active inside the app; floating overlay hides while app is open)
        item {
            InAppLiveTickerBanner(
                settings = settings,
                weather = weather,
                articles = runtimeState.articles,
                activeBreakingEvent = runtimeState.activeBreakingEvent
            )
        }

        // Prominent FLOAT OVER OTHER APPS ON/OFF Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(
                    1.dp,
                    if (settings.floatOverOtherApps) BroadcastRed else BroadcastBorder
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "FLOAT OVER OTHER APPS",
                                color = BroadcastTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (settings.floatOverOtherApps) {
                                    "ON — In-app ticker shows here; floating overlay appears automatically over home screen & other apps"
                                } else {
                                    "OFF — Overlay disabled over home screen & other apps. Ticker stays active inside this app"
                                },
                                color = BroadcastTextMuted,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = settings.floatOverOtherApps,
                            onCheckedChange = onToggleFloatOverOtherApps,
                            colors = SwitchDefaults.colors(checkedTrackColor = BroadcastRed)
                        )
                    }

                    if (settings.floatOverOtherApps && !permissions.canDrawOverlays) {
                        Button(
                            onClick = onRequestOverlayPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Grant Display Over Other Apps Permission")
                        }
                    }
                }
            }
        }

        // Notification Permission Banner (Android 13+)
        if (!permissions.hasNotificationPermission) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2B1316)),
                    border = BorderStroke(1.dp, BroadcastRed),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = BroadcastYellow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Notification Permission Required (Android 13+)",
                                color = BroadcastTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                        OutlinedButton(
                            onClick = onRequestNotificationPermission,
                            border = BorderStroke(1.dp, BroadcastYellow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Allow Notifications", color = BroadcastYellow)
                        }
                    }
                }
            }
        }

        // Primary Service & Dashboard Playback Controls
        item {
            val isRunning = runtimeState.isServiceRunning
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isRunning) "SERVICE RUNNING" else "SERVICE STOPPED",
                                color = if (isRunning) BroadcastGreen else BroadcastTextMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isRunning) {
                                    "Auto-refreshes every ${settings.refreshIntervalMinutes / 60} hours"
                                } else {
                                    "Tap Start to run background feed & overlay service"
                                },
                                color = BroadcastTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = "${runtimeState.articles.size} Headlines",
                            color = BroadcastYellow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    val refreshText = if (runtimeState.lastRefreshMillis > 0L) {
                        SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
                            .format(Date(runtimeState.lastRefreshMillis))
                    } else {
                        "Not refreshed yet"
                    }
                    Text(
                        text = "Last news refresh: $refreshText  •  Enabled sources: ${settings.enabledSourceIds.size}/${NewsSourceId.entries.size}",
                        color = BroadcastTextMuted,
                        fontSize = 12.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = if (isRunning) onStopTicker else onStartTicker,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRunning) Color(0xFF334155) else BroadcastRed
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRunning) "STOP TICKER" else "START TICKER",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onTogglePause,
                            border = BorderStroke(1.dp, BroadcastBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (settings.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                tint = BroadcastTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (settings.isPaused) "RESUME" else "PAUSE",
                                color = BroadcastTextPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onTestBreaking,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D)),
                        border = BorderStroke(1.dp, BroadcastYellow.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = BroadcastYellow)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "TEST BREAKING NEWS ANIMATION",
                            color = BroadcastYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Live Weather / Location Source Card (displays ONLY °C on the ticker itself)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = BroadcastYellow)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Temperature Location (Ticker shows °C only)",
                                color = BroadcastTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                        if (weather.hasValidTemperature) {
                            Text(
                                text = weather.badgeDisplay,
                                color = BroadcastYellow,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    if (!permissions.hasLocationPermission && settings.manualCityName.isBlank()) {
                        OutlinedButton(
                            onClick = onRequestLocationPermission,
                            border = BorderStroke(1.dp, BroadcastBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Allow Approximate Location for Auto Detection", color = BroadcastTextPrimary)
                        }
                    }

                    Text(
                        text = "Select City for Temperature Lookup (or choose Auto-Detect):",
                        color = BroadcastTextMuted,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SurfaceOptionChip(
                            label = "Auto Detect",
                            selected = settings.manualCityName.isBlank(),
                            onClick = { onSelectManualCity("") }
                        )
                        PresetCities.list.forEach { city ->
                            SurfaceOptionChip(
                                label = city.name,
                                selected = settings.manualCityName.equals(city.name, ignoreCase = true),
                                onClick = { onSelectManualCity(city.name) }
                            )
                        }
                    }
                }
            }
        }

        // Quick Toggles: Breaking News, Auto-Theme 2h Cycle, Auto-Start After Reboot
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val nextThemeStr = if (settings.nextThemeChangeAtMillis > 0L) {
                        SimpleDateFormat("hh:mm a", Locale.getDefault())
                            .format(Date(settings.nextThemeChangeAtMillis))
                    } else {
                        "Every 2 hours"
                    }
                    ToggleRow(
                        title = "Auto Colour Theme Cycle (Every 2 Hours)",
                        subtitle = if (settings.autoThemeRotateEnabled) {
                            "Cycles Red+Yellow → Blue+White → Orange+Black → Purple+White (Next: $nextThemeStr)"
                        } else {
                            "Paused — keeps currently selected colour theme"
                        },
                        checked = settings.autoThemeRotateEnabled,
                        onCheckedChange = onToggleAutoThemeRotate
                    )
                    HorizontalDivider(color = BroadcastBorder)
                    ToggleRow(
                        title = "Breaking News Highlight",
                        subtitle = "Gently highlight new breaking candidates for ${settings.breakingDurationSeconds}s",
                        checked = settings.breakingNewsEnabled,
                        onCheckedChange = onToggleBreakingNews
                    )
                    HorizontalDivider(color = BroadcastBorder)
                    ToggleRow(
                        title = "Auto Start After Reboot",
                        subtitle = "Restore saved position, theme, speed and overlay mode on boot",
                        checked = settings.autoStartAfterReboot,
                        onCheckedChange = onToggleAutoStart
                    )
                }
            }
        }

        // Appearance & Playback Controls: Theme, Speed (Very Slow first), Text Size, Slim Ticker Height, Position
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Colour Theme (4 Accessible Combinations)", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TickerThemeConfig.cyclicThemes.forEach { theme ->
                            SurfaceOptionChip(
                                label = theme.label,
                                selected = settings.theme == theme,
                                accent = Color(theme.gradientMidColor),
                                onClick = { onSelectTheme(theme) }
                            )
                        }
                    }

                    Text("Scrolling Speed", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TickerSpeed.entries.forEach { speed ->
                            SurfaceOptionChip(
                                label = speed.label,
                                selected = settings.speed == speed,
                                onClick = { onSelectSpeed(speed) }
                            )
                        }
                    }

                    Text("Text Size", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontSizeOption.entries.forEach { size ->
                            SurfaceOptionChip(
                                label = size.label,
                                selected = settings.fontSize == size,
                                onClick = { onSelectFontSize(size) }
                            )
                        }
                    }

                    Text("Ticker Height (Slim Broadcast Ribbon)", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TickerHeightOption.entries.forEach { h ->
                            SurfaceOptionChip(
                                label = "${h.label} (${h.dp}dp)",
                                selected = settings.tickerHeight == h,
                                onClick = { onSelectHeight(h) }
                            )
                        }
                    }

                    Text("Floating Bar Position", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(TickerPosition.TOP, TickerPosition.MIDDLE, TickerPosition.BOTTOM).forEach { pos ->
                            SurfaceOptionChip(
                                label = pos.label,
                                selected = settings.position == pos,
                                onClick = { onSelectPosition(pos) }
                            )
                        }
                    }
                }
            }
        }

        // Select News Sources
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Select Bengali News Sources",
                        color = BroadcastTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    NewsSourceId.entries.forEach { source ->
                        val enabled = settings.enabledSourceIds.contains(source.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSource(source.id, !enabled) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = enabled,
                                onCheckedChange = { onToggleSource(source.id, it) },
                                colors = CheckboxDefaults.colors(checkedColor = BroadcastRed)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${source.displayName} (${source.bengaliName})",
                                    color = BroadcastTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                if (source.isBreakingCandidateFeed) {
                                    Text(
                                        text = "Breaking-news candidate feed",
                                        color = BroadcastYellow,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Battery Optimization & Android Force-Stop Transparency Note
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurfaceAlt),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, tint = BroadcastYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Background Reliability & Battery Settings",
                            color = BroadcastTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                    Text(
                        text = "Feeds and temperature refresh every 2 hours to save battery. Note: Android Force-Stop, strict OEM power managers (Xiaomi/Oppo/Vivo/Samsung), or revoking overlay permission may prevent automatic restart after reboot.",
                        color = BroadcastTextMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    if (!permissions.isBatteryOptimizationIgnored) {
                        OutlinedButton(
                            onClick = onRequestBatteryOptimization,
                            border = BorderStroke(1.dp, BroadcastBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Disable Battery Optimization for This App", color = BroadcastTextPrimary)
                        }
                    } else {
                        Text("Battery optimization exemption granted", color = BroadcastGreen, fontSize = 12.sp)
                    }
                }
            }
        }

        // Release APK & Version Info Card
        if (BuildConfig.APK_RELEASE_URL.startsWith("https://")) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                    border = BorderStroke(1.dp, BroadcastBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "App Release • v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            color = BroadcastTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Package: ${BuildConfig.APPLICATION_ID} • Preserves user settings on upgrade",
                            color = BroadcastTextMuted,
                            fontSize = 12.sp
                        )
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.APK_RELEASE_URL))
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("DOWNLOAD APK", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Latest News List
        item {
            Text(
                text = "Latest Bengali Headlines (${runtimeState.articles.size})",
                color = BroadcastTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (runtimeState.articles.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                    border = BorderStroke(1.dp, BroadcastBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "Loading live headlines from ABP Ananda, BBC Bengali, Oneindia Bengali, and Google News...",
                        color = BroadcastTextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(runtimeState.articles, key = { it.id }) { article ->
                NewsArticleCard(
                    article = article,
                    onClick = {
                        if (article.url.startsWith("http")) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.url)))
                        }
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun AnimatedAppCreditBadge() {
    val transition = rememberInfiniteTransition(label = "app_credit_color_anim")
    val shiftPx by transition.animateFloat(
        initialValue = 0f,
        targetValue = 700f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "credit_gradient_shift"
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "credit_border_glow"
    )

    val rainbowColors = listOf(
        Color(0xFFFDE047),
        Color(0xFFFB7185),
        Color(0xFF38BDF8),
        Color(0xFFC084FC),
        Color(0xFF34D399),
        Color(0xFFFDE047)
    )

    val textBrush = Brush.linearGradient(
        colors = rainbowColors,
        start = Offset(shiftPx - 280f, 0f),
        end = Offset(shiftPx + 280f, 36f),
        tileMode = TileMode.Mirror
    )

    val borderBrush = Brush.linearGradient(
        colors = rainbowColors.map { it.copy(alpha = glowAlpha) },
        start = Offset(shiftPx - 240f, 0f),
        end = Offset(shiftPx + 240f, 0f),
        tileMode = TileMode.Mirror
    )

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BroadcastSurface)
            .border(width = 1.2.dp, brush = borderBrush, shape = RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = "APP CREDIT BY KALYAN SARKAR",
            style = TextStyle(
                brush = textBrush,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InAppLiveTickerBanner(
    settings: TickerSettings,
    weather: WeatherState,
    articles: List<NewsArticle>,
    activeBreakingEvent: com.bengalilivenews.ticker.model.BreakingNewsEvent? = null
) {
    val context = LocalContext.current
    val bengaliTypeface = remember {
        runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_bengali) }.getOrNull()
            ?: Typeface.SANS_SERIF
    }

    val targetPalette = remember(settings.theme, settings.customBgColorHex, settings.customTextColorHex) {
        TickerThemeConfig.resolvePalette(
            settings.theme,
            settings.customBgColorHex,
            settings.customTextColorHex
        )
    }

    val bgOpacity = (settings.backgroundOpacityPercent.coerceIn(15, 100)) / 100f
    val animDuration = TickerAnimationConfig.THEME_TRANSITION_DURATION_MS.toInt()
    val startCol by animateColorAsState(Color(targetPalette.gradientStart), tween(animDuration), label = "start")
    val midCol by animateColorAsState(Color(targetPalette.gradientMid), tween(animDuration), label = "mid")
    val endCol by animateColorAsState(Color(targetPalette.gradientEnd), tween(animDuration), label = "end")
    val textCol by animateColorAsState(Color(targetPalette.textColor), tween(animDuration), label = "text")
    val badgeBgCol by animateColorAsState(Color(targetPalette.badgeBg), tween(animDuration), label = "badgeBg")
    val badgeFgCol by animateColorAsState(Color(targetPalette.badgeText), tween(animDuration), label = "badgeFg")
    val glowCol by animateColorAsState(Color(targetPalette.glowBorderColor), tween(animDuration), label = "glow")

    val infiniteTransition = rememberInfiniteTransition(label = "ticker_fx")
    val shineProgress by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = TickerAnimationConfig.SHINE_SWEEP_CYCLE_DURATION_MS.toInt(),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shine"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = TickerAnimationConfig.BORDER_GLOW_CYCLE_DURATION_MS.toInt() / 2,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    val cardShape = RoundedCornerShape(TickerAnimationConfig.TICKER_CORNER_RADIUS_DP.dp)
    val borderOpacity = 0.45f + 0.55f * bgOpacity

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(settings.tickerHeight.dp.dp)
            .shadow(elevation = (6f * bgOpacity).dp, shape = cardShape, clip = false)
            .clip(cardShape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        startCol.copy(alpha = bgOpacity),
                        midCol.copy(alpha = (bgOpacity + 0.02f).coerceAtMost(1f)),
                        endCol.copy(alpha = bgOpacity)
                    )
                )
            )
            .border(
                width = TickerAnimationConfig.TICKER_BORDER_WIDTH_DP.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        glowCol.copy(alpha = glowAlpha * 0.45f * borderOpacity),
                        glowCol.copy(alpha = glowAlpha * borderOpacity),
                        glowCol.copy(alpha = glowAlpha * 0.45f * borderOpacity)
                    )
                ),
                shape = cardShape
            )
    ) {
        // Glass specular sheen + subtle moving shine behind text
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.16f * bgOpacity),
                        0.5f to Color.White.copy(alpha = 0.04f * bgOpacity),
                        1.0f to Color.Transparent
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.12f * bgOpacity),
                            Color.Transparent
                        ),
                        start = Offset(shineProgress * 900f - 180f, 0f),
                        end = Offset(shineProgress * 900f + 120f, 120f)
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeBreakingEvent != null) {
                Text(
                    text = activeBreakingEvent.article.title,
                    color = textCol,
                    fontSize = settings.fontSize.sp.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .height(settings.tickerHeight.dp.dp),
                    factory = { ctx ->
                        MarqueeTickerCanvasView(context = ctx).apply {
                            setBengaliTypeface(bengaliTypeface)
                        }
                    },
                    update = { view ->
                        view.setTextColor(textCol.toArgb())
                        view.setTextSizeSp(settings.fontSize.sp)
                        view.setSpeedPxPerSec(settings.speed.pxPerSecond)
                        view.setUserPaused(settings.isPaused)
                        view.setArticles(articles)
                    }
                )
            }

            if (weather.hasValidTemperature) {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .background(badgeBgCol, RoundedCornerShape(11.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = weather.badgeDisplay,
                        color = badgeFgCol,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = BroadcastTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = BroadcastTextMuted, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = BroadcastRed)
        )
    }
}

@Composable
private fun SurfaceOptionChip(
    label: String,
    selected: Boolean,
    accent: Color = BroadcastRed,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .background(
                color = if (selected) accent.copy(alpha = 0.22f) else BroadcastSurfaceAlt,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) BroadcastYellow else BroadcastTextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun NewsArticleCard(article: NewsArticle, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
        border = BorderStroke(1.dp, BroadcastBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val tag = when (article.breakingClassification) {
                    BreakingClassification.VERIFIED -> "VERIFIED BREAKING • "
                    BreakingClassification.CANDIDATE -> "BREAKING CANDIDATE • "
                    BreakingClassification.NONE -> ""
                }
                Text(
                    text = "$tag${article.sourceName}  •  ${article.publishedDisplay}",
                    color = if (article.breakingClassification != BreakingClassification.NONE) BroadcastYellow else BroadcastTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = article.title,
                    color = BroadcastTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 20.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Open article",
                tint = BroadcastTextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
