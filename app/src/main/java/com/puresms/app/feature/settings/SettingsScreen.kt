package com.puresms.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Slider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.puresms.app.core.design.components.PureSmsButton
import com.puresms.app.core.design.components.PureSmsButtonStyle
import com.puresms.app.core.design.components.PureSmsCard
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.core.design.theme.PureSmsThemeViewModel
import com.puresms.app.core.design.theme.ThemeMode
import com.puresms.app.core.design.theme.PureSmsThemeDefaults
import androidx.compose.runtime.collectAsState
import com.puresms.app.core.permissions.DefaultSmsRoleCard
import com.puresms.app.feature.inbox.InboxViewModel

@Composable
fun SettingsScreen(themeViewModel: PureSmsThemeViewModel, inboxViewModel: InboxViewModel) {
    val themeConfig by themeViewModel.config.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(MaterialTheme.pureSmsSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.regular)
    ) {
        PureSmsCard {
            Text("Appearance", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            Text("Choose a theme and personalize how PureSMS looks.",
                modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            ThemeMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { themeViewModel.setMode(mode) },
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = themeConfig.mode == mode,
                        onClick = { themeViewModel.setMode(mode) }
                    )
                    Text(mode.label(), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Text("Accent color", modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.xSmall)) {
                PureSmsButton(
                    label = "Default",
                    onClick = { themeViewModel.setAccent(null) },
                    style = if (themeConfig.accentArgb == null) {
                        PureSmsButtonStyle.PRIMARY
                    } else PureSmsButtonStyle.SECONDARY
                )
                PureSmsButton(
                    label = PureSmsThemeDefaults.accentPresets[0].label,
                    onClick = { PureSmsThemeDefaults.accentPresets[0].let { themeViewModel.setAccent(it.accentArgb, it.onAccentArgb) } },
                    style = accentStyle(themeConfig.accentArgb, PureSmsThemeDefaults.accentPresets[0].accentArgb)
                )
                PureSmsButton(
                    label = PureSmsThemeDefaults.accentPresets[1].label,
                    onClick = { PureSmsThemeDefaults.accentPresets[1].let { themeViewModel.setAccent(it.accentArgb, it.onAccentArgb) } },
                    style = accentStyle(themeConfig.accentArgb, PureSmsThemeDefaults.accentPresets[1].accentArgb)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.xSmall)) {
                PureSmsButton(
                    label = PureSmsThemeDefaults.accentPresets[2].label,
                    onClick = { PureSmsThemeDefaults.accentPresets[2].let { themeViewModel.setAccent(it.accentArgb, it.onAccentArgb) } },
                    style = accentStyle(themeConfig.accentArgb, PureSmsThemeDefaults.accentPresets[2].accentArgb)
                )
                PureSmsButton(
                    label = PureSmsThemeDefaults.accentPresets[3].label,
                    onClick = { PureSmsThemeDefaults.accentPresets[3].let { themeViewModel.setAccent(it.accentArgb, it.onAccentArgb) } },
                    style = accentStyle(themeConfig.accentArgb, PureSmsThemeDefaults.accentPresets[3].accentArgb)
                )
                PureSmsButton(
                    label = PureSmsThemeDefaults.accentPresets[4].label,
                    onClick = { PureSmsThemeDefaults.accentPresets[4].let { themeViewModel.setAccent(it.accentArgb, it.onAccentArgb) } },
                    style = accentStyle(themeConfig.accentArgb, PureSmsThemeDefaults.accentPresets[4].accentArgb)
                )
            }
            Text("Font", modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            listOf("system" to "System", "sans" to "Sans", "serif" to "Serif",
                "monospace" to "Mono", "cursive" to "Cursive").forEach { (key, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { themeViewModel.setFont(key) },
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    RadioButton(selected = themeConfig.fontFamilyKey == key,
                        onClick = { themeViewModel.setFont(key) })
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Text("Text size", style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            Slider(value = themeConfig.typographyScale, valueRange = 0.8f..1.4f,
                onValueChange = themeViewModel::setTypographyScale)
            Text("Shape roundness", style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            Slider(value = themeConfig.shapeScale, valueRange = 0.75f..1.5f,
                onValueChange = themeViewModel::setShapeScale)
        }

        SmartInboxSettingsCard(inboxViewModel)
        DefaultSmsRoleCard()

        PureSmsCard {
                Text("Privacy", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                Text(
                    "Review PRIVACY_POLICY.md for a draft of current data access and processing. The draft identifies items that still require product and release verification.",
                    modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
        }
    }
}

private fun accentStyle(current: Long?, preset: Long) =
    if (current == preset) PureSmsButtonStyle.PRIMARY else PureSmsButtonStyle.SECONDARY

private fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> "Use device setting"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
    ThemeMode.AMOLED -> "AMOLED black"
}
