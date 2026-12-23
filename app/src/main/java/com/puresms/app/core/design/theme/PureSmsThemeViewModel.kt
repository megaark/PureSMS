package com.puresms.app.core.design.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Theme state is updated immediately and persisted independently of Android's SMS provider. */
class PureSmsThemeViewModel(
    private val settingsStore: PureSmsThemeSettingsStore = InMemoryPureSmsThemeSettingsStore()
) : ViewModel() {
    private val mutableConfig = MutableStateFlow(PureSmsThemeDefaults.default)
    val config = mutableConfig.asStateFlow()
    private var hasUserChanges = false
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { restored ->
                if (!hasUserChanges) mutableConfig.value = restored
            }
        }
    }

    fun setMode(mode: ThemeMode) {
        update { it.copy(mode = mode) }
    }

    fun setAccent(accentArgb: Long?, onAccentArgb: Long? = null) {
        update { it.copy(accentArgb = accentArgb, onAccentArgb = onAccentArgb) }
    }

    fun setTypographyScale(scale: Float) {
        update { it.copy(typographyScale = scale.coerceIn(0.8f, 1.4f)) }
    }

    fun setFont(fontKey: String) {
        val family = when (fontKey) {
            "sans" -> androidx.compose.ui.text.font.FontFamily.SansSerif
            "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
            "monospace" -> androidx.compose.ui.text.font.FontFamily.Monospace
            "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive
            else -> androidx.compose.ui.text.font.FontFamily.Default
        }
        val validKey = fontKey.takeIf { it in setOf("system", "sans", "serif", "monospace", "cursive") } ?: "system"
        update { it.copy(fontFamily = family, fontFamilyKey = validKey) }
    }

    fun setShapeScale(scale: Float) {
        update { it.copy(shapeScale = scale.coerceIn(0.75f, 1.5f)) }
    }

    fun setCustomPalette(palette: PureSmsColorScheme?) {
        update { it.copy(customPalette = palette?.takeIf(PureSmsColorScheme::hasAdequateTextContrast)) }
    }

    private fun update(transform: (PureSmsThemeConfig) -> PureSmsThemeConfig) {
        hasUserChanges = true
        mutableConfig.update(transform)
        val next = mutableConfig.value
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            try {
                settingsStore.save(next)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                android.util.Log.w("PureSmsTheme", "Unable to persist theme preferences", error)
            }
        }
    }

    class Factory(context: Context) : ViewModelProvider.Factory {
        private val store = DataStorePureSmsThemeSettingsStore(context)

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (!modelClass.isAssignableFrom(PureSmsThemeViewModel::class.java)) {
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
            return PureSmsThemeViewModel(store) as T
        }
    }
}

private class InMemoryPureSmsThemeSettingsStore : PureSmsThemeSettingsStore {
    override val settings = kotlinx.coroutines.flow.flowOf(PureSmsThemeDefaults.default)
    override suspend fun save(config: PureSmsThemeConfig) = Unit
}
