package com.puresms.app

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.puresms.app.core.design.theme.PureSmsTheme
import com.puresms.app.core.design.theme.PureSmsThemeViewModel
import com.puresms.app.core.navigation.PureSmsApp

class MainActivity : ComponentActivity() {
    private var sendToIntent by mutableStateOf<Intent?>(null)
    private val themeViewModel: PureSmsThemeViewModel by viewModels {
        PureSmsThemeViewModel.Factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sendToIntent = intent.takeIf { it.action == Intent.ACTION_SENDTO }
        setContent {
            val themeConfig by themeViewModel.config.collectAsState()
            PureSmsTheme(config = themeConfig) {
                PureSmsApp(
                    themeViewModel = themeViewModel,
                    sendToIntent = sendToIntent,
                    onSendToConsumed = { sendToIntent = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sendToIntent = intent.takeIf { it.action == Intent.ACTION_SENDTO }
    }
}
