package com.puresms.app.core.design.theme

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PureSmsThemeViewModelTest {
    @Test
    fun restoredSettingsAreEmittedAndChangesPersistReactively() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val restored = PureSmsThemeDefaults.default.copy(mode = ThemeMode.DARK, typographyScale = 1.2f)
                val store = FakeThemeSettingsStore(restored)
                val viewModel = PureSmsThemeViewModel(store)

                assertEquals(restored, viewModel.config.value)
                viewModel.setMode(ThemeMode.AMOLED)

                assertEquals(ThemeMode.AMOLED, viewModel.config.value.mode)
                assertEquals(ThemeMode.AMOLED, store.settings.value.mode)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class FakeThemeSettingsStore(initial: PureSmsThemeConfig) : PureSmsThemeSettingsStore {
        override val settings = MutableStateFlow(initial)
        override suspend fun save(config: PureSmsThemeConfig) {
            settings.value = config
        }
    }
}
