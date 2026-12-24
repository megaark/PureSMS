package com.puresms.app.data.sms.source

import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract

/** Uses Android's blocked-number provider; spam classification never calls this automatically. */
class AndroidBlockedSenderDataSource(context: Context) {
    private val appContext = context.applicationContext

    fun canCurrentUserBlockNumbers(): Boolean = try {
        BlockedNumberContract.canCurrentUserBlockNumbers(appContext)
    } catch (_: RuntimeException) {
        false
    }

    fun block(senderAddress: String): Boolean {
        val address = senderAddress.trim()
        if (address.isEmpty() || !canCurrentUserBlockNumbers()) return false
        return try {
            appContext.contentResolver.insert(
                BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                ContentValues().apply {
                    put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, address)
                }
            ) != null
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }
}
