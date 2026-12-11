package com.bengalilivenews.ticker.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bengalilivenews.ticker.BuildConfig
import com.bengalilivenews.ticker.model.FontSizeOption
import com.bengalilivenews.ticker.model.NewsSourceId
import com.bengalilivenews.ticker.model.PresetCities
import com.bengalilivenews.ticker.model.TickerHeightOption
import com.bengalilivenews.ticker.model.TickerSettings
import com.bengalilivenews.ticker.model.TickerSpeed
import com.bengalilivenews.ticker.ui.theme.BroadcastBorder
import com.bengalilivenews.ticker.ui.theme.BroadcastDarkBg
import com.bengalilivenews.ticker.ui.theme.BroadcastRed
import com.bengalilivenews.ticker.ui.theme.BroadcastSurface
import com.bengalilivenews.ticker.ui.theme.BroadcastSurfaceAlt
import com.bengalilivenews.ticker.ui.theme.BroadcastTextMuted
import com.bengalilivenews.ticker.ui.theme.BroadcastTextPrimary
import com.bengalilivenews.ticker.ui.theme.BroadcastYellow
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: TickerSettings,
    onBack: () -> Unit,
    onSelectSpeed: (TickerSpeed) -> Unit,
    onSelectFontSize: (FontSizeOption) -> Unit,
    onSelectHeight: (TickerHeightOption) -> Unit,
    onUpdateCustomColors: (String, String) -> Unit,
    onUpdateBackgroundOpacity: (Int) -> Unit,
    onUpdateBreakingDuration: (Int) -> Unit,
    onUpdateRefreshIntervalMinutes: (Int) -> Unit,
    onToggleSource: (String, Boolean) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetAutoStartReboot: (Boolean) -> Unit,
    onToggleAutoThemeRotate: (Boolean) -> Unit,
    onSelectManualCity: (String) -> Unit
) {
    var bgHexInput by remember(settings.customBgColorHex) { mutableStateOf(settings.customBgColorHex) }
    var textHexInput by remember(settings.customTextColorHex) { mutableStateOf(settings.customTextColorHex) }
    var customCityInput by remember(settings.manualCityName) { mutableStateOf(settings.manualCityName) }

    val presetBgColors = listOf("#111827", "#B91C1C", "#1D4ED8", "#EA580C", "#581C87", "#064E3B")
    val presetTextColors = listOf("#FFFFFF", "#FEF08A", "#09090B", "#E2E8F0")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BroadcastDarkBg)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = BroadcastTextPrimary)
                }
                Text(
                    text = "Ticker Settings",
                    color = BroadcastTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 1, 2, 3: Speed (Very Slow first), Font Size, Slim Ticker Height
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("1. Scrolling Speed (Very Slow Default)", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TickerSpeed.entries.forEach { speed ->
                            SettingChoiceButton(speed.label, settings.speed == speed) { onSelectSpeed(speed) }
                        }
                    }

                    Text("2. Font Size", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontSizeOption.entries.forEach { size ->
                            SettingChoiceButton(size.label, settings.fontSize == size) { onSelectFontSize(size) }
                        }
                    }

                    Text("3. Ticker Height (Slim Ribbon)", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TickerHeightOption.entries.forEach { h ->
                            SettingChoiceButton("${h.label} (${h.dp}dp)", settings.tickerHeight == h) { onSelectHeight(h) }
                        }
                    }

                    Text(
                        text = "Scrolling Box Transparency / Background Opacity: ${settings.backgroundOpacityPercent}%",
                        color = BroadcastTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Slide left to make the box more transparent (glassy) or right for solid colour",
                        color = BroadcastTextMuted,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = settings.backgroundOpacityPercent.toFloat(),
                        onValueChange = { onUpdateBackgroundOpacity(it.roundToInt()) },
                        valueRange = 15f..100f,
                        colors = SliderDefaults.colors(thumbColor = BroadcastYellow, activeTrackColor = BroadcastRed)
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(25, 50, 75, 94, 100).forEach { pct ->
                            SettingChoiceButton(
                                label = if (pct == 100) "100% Solid" else "$pct%",
                                selected = settings.backgroundOpacityPercent == pct
                            ) {
                                onUpdateBackgroundOpacity(pct)
                            }
                        }
                    }
                }
            }
        }

        // 4, 5: Custom Background & Text Colour
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("4. Custom Background Colour", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        presetBgColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(Color(android.graphics.Color.parseColor(hex)), CircleShape)
                                    .clickable {
                                        bgHexInput = hex
                                        onUpdateCustomColors(hex, textHexInput)
                                    }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = bgHexInput,
                        onValueChange = { bgHexInput = it },
                        label = { Text("Background Hex (e.g. #111827)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("5. Custom Text Colour", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        presetTextColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(Color(android.graphics.Color.parseColor(hex)), CircleShape)
                                    .clickable {
                                        textHexInput = hex
                                        onUpdateCustomColors(bgHexInput, hex)
                                    }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = textHexInput,
                        onValueChange = { textHexInput = it },
                        label = { Text("Text Hex (e.g. #FFFFFF)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onUpdateCustomColors(bgHexInput, textHexInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastRed)
                    ) {
                        Text("Apply Custom Colours")
                    }
                }
            }
        }

        // 6, 7: Breaking News Animation Duration & Refresh Interval
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "6. Breaking News Animation Duration: ${settings.breakingDurationSeconds}s",
                        color = BroadcastTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = settings.breakingDurationSeconds.toFloat(),
                        onValueChange = { onUpdateBreakingDuration(it.roundToInt()) },
                        valueRange = 6f..15f,
                        steps = 8,
                        colors = SliderDefaults.colors(thumbColor = BroadcastYellow, activeTrackColor = BroadcastRed)
                    )

                    val intervalLabel = if (settings.refreshIntervalMinutes < 60) {
                        "${settings.refreshIntervalMinutes} Minutes"
                    } else {
                        val hours = settings.refreshIntervalMinutes / 60
                        if (hours == 1) "1 Hour" else "$hours Hours"
                    }
                    Text(
                        text = "7. Automatic News & Temperature Refresh Interval: $intervalLabel",
                        color = BroadcastTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            5 to "5 Min",
                            10 to "10 Min (Default)",
                            15 to "15 Min",
                            30 to "30 Min",
                            60 to "1 Hour",
                            120 to "2 Hours"
                        ).forEach { (mins, label) ->
                            SettingChoiceButton(label, settings.refreshIntervalMinutes == mins) {
                                onUpdateRefreshIntervalMinutes(mins)
                            }
                        }
                    }
                }
            }
        }

        // Weather City Selection (ticker shows ONLY °C)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Temperature Location (Displays °C Only)", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingChoiceButton("Auto Detect", settings.manualCityName.isBlank()) {
                            customCityInput = ""
                            onSelectManualCity("")
                        }
                        PresetCities.list.forEach { city ->
                            SettingChoiceButton(city.name, settings.manualCityName.equals(city.name, ignoreCase = true)) {
                                customCityInput = city.name
                                onSelectManualCity(city.name)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customCityInput,
                        onValueChange = { customCityInput = it },
                        label = { Text("Or enter custom city (e.g. Kolkata)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSelectManualCity(customCityInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastRed)
                    ) {
                        Text("Save Location & Update °C")
                    }
                }
            }
        }

        // 8: Individual RSS Sources
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurface),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("8. RSS News Sources", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                    NewsSourceId.entries.forEach { src ->
                        val checked = settings.enabledSourceIds.contains(src.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSource(src.id, !checked) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleSource(src.id, it) },
                                colors = CheckboxDefaults.colors(checkedColor = BroadcastRed)
                            )
                            Text("${src.displayName} (${src.bengaliName})", color = BroadcastTextPrimary, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        // 9, 10, 11: Sound Notification, Auto Start After Reboot, Auto Theme Cycle
        item {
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("9. Sound Notification", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Play alert tone on breaking news", color = BroadcastTextMuted, fontSize = 12.sp)
                        }
                        Switch(
                            checked = settings.soundNotificationEnabled,
                            onCheckedChange = onSetSoundEnabled,
                            colors = SwitchDefaults.colors(checkedTrackColor = BroadcastRed)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("10. Automatic Startup After Reboot", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Restore last saved position, overlay mode & theme on boot", color = BroadcastTextMuted, fontSize = 12.sp)
                        }
                        Switch(
                            checked = settings.autoStartAfterReboot,
                            onCheckedChange = onSetAutoStartReboot,
                            colors = SwitchDefaults.colors(checkedTrackColor = BroadcastRed)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("11. Auto-Cycle 4 Themes Every 2 Hours", color = BroadcastTextPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Red+Yellow, Blue+White, Orange+Black, Purple+White", color = BroadcastTextMuted, fontSize = 12.sp)
                        }
                        Switch(
                            checked = settings.autoThemeRotateEnabled,
                            onCheckedChange = onToggleAutoThemeRotate,
                            colors = SwitchDefaults.colors(checkedTrackColor = BroadcastRed)
                        )
                    }
                }
            }
        }

        // App Version & Upgrade Compatibility Card
        item {
            val creditTransition = rememberInfiniteTransition(label = "settings_credit_anim")
            val creditShift by creditTransition.animateFloat(
                initialValue = 0f,
                targetValue = 700f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "settings_credit_shift"
            )
            val creditColors = listOf(
                Color(0xFFFDE047),
                Color(0xFFFB7185),
                Color(0xFF38BDF8),
                Color(0xFFC084FC),
                Color(0xFF34D399),
                Color(0xFFFDE047)
            )
            val creditBrush = Brush.linearGradient(
                colors = creditColors,
                start = Offset(creditShift - 260f, 0f),
                end = Offset(creditShift + 260f, 32f),
                tileMode = TileMode.Mirror
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = BroadcastSurfaceAlt),
                border = BorderStroke(1.dp, BroadcastBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(BroadcastDarkBg)
                            .border(1.2.dp, creditBrush, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "APP CREDIT BY KALYAN SARKAR",
                            style = TextStyle(
                                brush = creditBrush,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            )
                        )
                    }
                    Text(
                        text = "App Version: ${BuildConfig.VERSION_NAME}",
                        color = BroadcastTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Build ${BuildConfig.VERSION_CODE} • Package: ${BuildConfig.APPLICATION_ID}",
                        color = BroadcastTextMuted,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "User preferences, cached news, and seen headline history are preserved automatically across app updates.",
                        color = BroadcastTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun SettingChoiceButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(
                color = if (selected) BroadcastRed.copy(alpha = 0.25f) else BroadcastSurfaceAlt,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            color = if (selected) BroadcastYellow else BroadcastTextPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
