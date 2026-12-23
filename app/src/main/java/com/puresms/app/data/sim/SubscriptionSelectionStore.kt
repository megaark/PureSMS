package com.puresms.app.data.sim

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.puresms.app.data.sms.model.normalizeConversationAddress

data class SimSubscription(
    val id: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String?
) {
    fun label(): String = buildString {
        append("SIM ").append(slotIndex + 1)
        carrierName?.takeIf(String::isNotBlank)?.let { append(" · ").append(it) }
        displayName.takeIf(String::isNotBlank)?.let { name ->
            if (name != carrierName) append(" — ").append(name)
        }
    }
}

class SubscriptionSelectionStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun hasPhoneStatePermission(): Boolean = ContextCompat.checkSelfPermission(
        appContext, Manifest.permission.READ_PHONE_STATE
    ) == PackageManager.PERMISSION_GRANTED

    @Suppress("MissingPermission")
    fun activeSubscriptions(): List<SimSubscription> {
        if (!hasPhoneStatePermission()) return emptyList()
        return try {
            val manager = appContext.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE)
                as? SubscriptionManager ?: return emptyList()
            manager.activeSubscriptionInfoList.orEmpty()
                .map { info ->
                    SimSubscription(
                        id = info.subscriptionId,
                        slotIndex = info.simSlotIndex.coerceAtLeast(0),
                        displayName = info.displayName?.toString().orEmpty(),
                        carrierName = info.carrierName?.toString()?.takeIf(String::isNotBlank)
                    )
                }
                .distinctBy(SimSubscription::id)
                .sortedBy(SimSubscription::slotIndex)
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: UnsupportedOperationException) {
            emptyList()
        }
    }

    fun savedSubscriptionId(conversationKey: String): Int? =
        preferences.getInt(key(conversationKey), INVALID_SUBSCRIPTION).takeIf { it >= 0 }

    fun hasSavedChoice(conversationKey: String): Boolean = preferences.contains(key(conversationKey))

    fun saveSubscriptionId(conversationKey: String, subscriptionId: Int?) {
        preferences.edit().putInt(
            key(conversationKey),
            subscriptionId?.takeIf { it >= 0 } ?: SYSTEM_DEFAULT_SUBSCRIPTION
        ).apply()
    }

    private fun key(conversationKey: String) = "conversation_${normalizeConversationAddress(conversationKey)}"

    private companion object {
        const val PREFERENCES_NAME = "pure_sms_subscription_choices"
        const val INVALID_SUBSCRIPTION = -1
        const val SYSTEM_DEFAULT_SUBSCRIPTION = -2
    }
}

/** Use the saved per-conversation choice, then its latest SMS SIM, then a sole active SIM. */
fun resolveSubscriptionSelection(
    activeSubscriptions: List<SimSubscription>,
    conversationSubscriptionId: Int?,
    savedSubscriptionId: Int?
): Int? {
    val activeIds = activeSubscriptions.mapTo(mutableSetOf(), SimSubscription::id)
    return savedSubscriptionId?.takeIf { it in activeIds }
        ?: conversationSubscriptionId?.takeIf { it in activeIds }
        ?: activeSubscriptions.singleOrNull()?.id
}
