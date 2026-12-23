package com.puresms.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.puresms.app.core.design.theme.PureSmsTheme
import com.puresms.app.core.design.theme.PureSmsThemeViewModel
import com.puresms.app.core.navigation.PureSmsApp

class MainActivity : ComponentActivity() {
    private val themeViewModel: PureSmsThemeViewModel by viewModels {
        PureSmsThemeViewModel.Factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val themeConfig by themeViewModel.config.collectAsState()
            PureSmsTheme(config = themeConfig) {
                PureSmsApp(themeViewModel)
            }
        }
    }
}
