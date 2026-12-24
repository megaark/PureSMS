package com.puresms.app.core.navigation

import android.util.Base64
import android.content.Intent
import android.net.Uri
import java.nio.charset.StandardCharsets
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.puresms.app.data.sms.repository.SmsRepository
import com.puresms.app.data.sms.source.AndroidSmsProviderDataSource
import com.puresms.app.data.sms.source.SmsManagerDataSource
import com.puresms.app.data.sms.source.ContactsDataSource
import com.puresms.app.data.sms.source.SmsPendingSendStore
import com.puresms.app.data.sms.source.AndroidBlockedSenderDataSource
import com.puresms.app.data.smartinbox.source.SqliteSmartInboxMetadataStore
import com.puresms.app.core.design.theme.PureSmsThemeViewModel
import com.puresms.app.core.design.components.PureSmsBottomNavigation
import com.puresms.app.core.design.components.PureSmsNavigationItem
import com.puresms.app.core.design.components.PureSmsTopBar
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.feature.composer.SmsComposerDialog
import com.puresms.app.feature.inbox.InboxScreen
import com.puresms.app.feature.inbox.InboxViewModel
import com.puresms.app.feature.inbox.InboxViewModel.Factory
import com.puresms.app.feature.conversation.ConversationScreen
import com.puresms.app.feature.conversation.ConversationViewModel
import com.puresms.app.feature.insights.InsightsScreen
import com.puresms.app.feature.scheduled.ScheduledScreen
import com.puresms.app.feature.settings.SettingsScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AppDestination(
    val route: String,
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Inbox("inbox", "Inbox", Icons.Default.Inbox),
    Insights("insights", "Insights", Icons.Default.Insights),
    Scheduled("scheduled", "Scheduled", Icons.Default.Schedule),
    Settings("settings", "Settings", Icons.Default.Settings)
}

private const val CONVERSATION_ROUTE = "conversation/{addresses}/{title}"

private fun encodeRouteValue(value: String): String = Base64.encodeToString(
    value.toByteArray(StandardCharsets.UTF_8),
    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
)

private fun decodeRouteValue(value: String): String = String(
    Base64.decode(value, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING),
    StandardCharsets.UTF_8
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PureSmsApp(
    themeViewModel: PureSmsThemeViewModel,
    sendToIntent: Intent? = null,
    onSendToConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val repository = remember(appContext) {
        SmsRepository(
            provider = AndroidSmsProviderDataSource(appContext.contentResolver),
            sender = SmsManagerDataSource(appContext, SmsPendingSendStore(appContext)),
            contacts = ContactsDataSource(appContext.contentResolver),
            context = appContext
        )
    }
    val smartInboxMetadata = remember(appContext) { SqliteSmartInboxMetadataStore(appContext) }
    val senderBlocker = remember(appContext) { AndroidBlockedSenderDataSource(appContext) }
    val inboxViewModel: InboxViewModel = viewModel(
        factory = remember(repository, smartInboxMetadata, senderBlocker) {
            Factory(repository, smartInboxMetadata, senderBlocker)
        }
    )
    val conversationViewModel: ConversationViewModel = viewModel(
        key = "pure-sms-conversation-view-model",
        factory = remember(repository) { ConversationViewModel.Factory(repository) }
    )
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.Inbox.route
    val currentDestination = AppDestination.entries.firstOrNull { it.route == currentRoute }
        ?: AppDestination.Inbox
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showComposer by rememberSaveable { mutableStateOf(false) }
    var composerAddress by rememberSaveable { mutableStateOf("") }
    var composerBody by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(sendToIntent) {
        val intent = sendToIntent ?: return@LaunchedEffect
        val uri = intent.data
        when (uri?.scheme?.lowercase()) {
            "sms", "smsto" -> {
                composerAddress = Uri.decode(uri.encodedSchemeSpecificPart.orEmpty().substringBefore('?'))
                composerBody = intent.getStringExtra("sms_body")
                    ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    ?: uri.getQueryParameter("body").orEmpty()
                showComposer = true
            }
            "mms", "mmsto" -> snackbarHostState.showSnackbar(
                "MMS composition is not supported. Nothing was sent."
            )
            else -> snackbarHostState.showSnackbar("This messaging address is not supported.")
        }
        onSendToConsumed()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (currentRoute == CONVERSATION_ROUTE) {
                val encodedTitle = backStackEntry?.arguments?.getString("title").orEmpty()
                val title = runCatching { decodeRouteValue(encodedTitle) }.getOrDefault("Conversation")
                PureSmsTopBar(
                    title = title,
                    subtitle = "Conversation",
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back",
                                modifier = Modifier.size(MaterialTheme.pureSmsSpacing.iconMedium))
                        }
                    }
                )
            } else PureSmsTopBar(title = "PureSMS", subtitle = currentDestination.title)
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentRoute != CONVERSATION_ROUTE) {
                PureSmsBottomNavigation(
                    items = AppDestination.entries.map {
                        PureSmsNavigationItem(it.route, it.title, it.icon)
                    },
                    selectedRoute = currentRoute,
                    onSelect = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (currentRoute == AppDestination.Inbox.route) {
                FloatingActionButton(onClick = { showComposer = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Compose SMS",
                        modifier = Modifier.size(MaterialTheme.pureSmsSpacing.iconMedium))
                }
            }
        }
    ) { contentPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Inbox.route,
            modifier = Modifier.padding(contentPadding)
        ) {
            composable(AppDestination.Inbox.route) {
                InboxScreen(inboxViewModel) { conversation ->
                    val addresses = encodeRouteValue(conversation.addressAliases.joinToString("\u001F"))
                    val title = encodeRouteValue(conversation.displayName)
                    navController.navigate("conversation/$addresses/$title")
                }
            }
            composable(AppDestination.Insights.route) {
                InsightsScreen()
            }
            composable(AppDestination.Scheduled.route) {
                ScheduledScreen()
            }
            composable(AppDestination.Settings.route) {
                SettingsScreen(themeViewModel, inboxViewModel)
            }
            composable(
                route = CONVERSATION_ROUTE,
                arguments = listOf(
                    navArgument("addresses") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType }
                )
            ) { entry ->
                val encodedAddresses = entry.arguments?.getString("addresses").orEmpty()
                val addresses = runCatching {
                    decodeRouteValue(encodedAddresses).split('\u001F').filter(String::isNotBlank)
                }.getOrDefault(emptyList())
                val title = runCatching {
                    decodeRouteValue(entry.arguments?.getString("title").orEmpty())
                }.getOrDefault("Conversation")
                ConversationScreen(title, addresses, conversationViewModel)
            }
        }
    }

    if (showComposer && currentRoute == AppDestination.Inbox.route) {
        SmsComposerDialog(
            initialAddress = composerAddress,
            initialBody = composerBody,
            onDismiss = {
                showComposer = false
                composerAddress = ""
                composerBody = ""
            },
            onSubmit = { address, body, subscriptionId ->
                coroutineScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            repository.submitTextMessage(address, body, subscriptionId)
                        }
                        snackbarHostState.showSnackbar(
                            "SMS request submitted. Android send and delivery status will update when available."
                        )
                    } catch (_: Exception) {
                        snackbarHostState.showSnackbar(
                            "SMS could not be submitted. Check the selected SIM, permission and network, then try again."
                        )
                    }
                }
            }
        )
    }
}
