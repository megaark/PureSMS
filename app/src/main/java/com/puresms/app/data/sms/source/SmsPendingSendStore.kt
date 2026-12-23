package com.puresms.app.data.sms.source

import android.content.Context
import com.puresms.app.data.sms.model.SmsSendProgress
import com.puresms.app.data.sms.model.SmsSendState
import com.puresms.app.data.sms.model.SmsSendUpdate

/** Persists only callback aggregation metadata; SMS text remains in Android's SMS provider. */
class SmsPendingSendStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun create(requestId: String, partCount: Int, providerMessageId: Long?) {
        val tracker = Tracker(partCount, providerMessageId, SmsSendProgress(partCount))
        check(preferences.edit().putString(key(requestId), tracker.encode()).commit()) {
            "Could not persist SMS callback state"
        }
    }

    @Synchronized
    fun recordSentPart(
        requestId: String,
        partIndex: Int,
        partCount: Int,
        providerMessageId: Long?,
        succeeded: Boolean
    ): SmsSendUpdate {
        val tracker = readOrCreate(requestId, partCount, providerMessageId)
        val updated = tracker.copy(
            progress = tracker.progress.recordSentPart(partIndex, succeeded),
            updatedAt = System.currentTimeMillis()
        )
        write(requestId, updated)
        return updated.toUpdate(requestId)
    }

    @Synchronized
    fun recordDeliveryReport(
        requestId: String,
        partIndex: Int,
        partCount: Int,
        providerMessageId: Long?,
        status: Int
    ): SmsSendUpdate {
        val tracker = readOrCreate(requestId, partCount, providerMessageId)
        val updated = tracker.copy(
            progress = tracker.progress.recordDeliveryReport(partIndex, status),
            updatedAt = System.currentTimeMillis()
        )
        write(requestId, updated)
        return updated.toUpdate(requestId)
    }

    private fun readOrCreate(requestId: String, partCount: Int, providerMessageId: Long?): Tracker =
        preferences.getString(key(requestId), null)?.let(Tracker::decode)
            ?: Tracker(partCount, providerMessageId, SmsSendProgress(partCount))

    private fun write(requestId: String, tracker: Tracker) {
        check(preferences.edit().putString(key(requestId), tracker.encode()).commit()) {
            "Could not persist SMS callback state"
        }
        pruneOldEntries()
    }

    private fun pruneOldEntries() {
        val cutoff = System.currentTimeMillis() - MAX_AGE_MILLIS
        val editor = preferences.edit()
        preferences.all.forEach { (entryKey, value) ->
            if (entryKey.startsWith(KEY_PREFIX)) {
                val updatedAt = (value as? String)?.substringAfterLast('|')?.toLongOrNull() ?: 0L
                if (updatedAt < cutoff) editor.remove(entryKey)
            }
        }
        editor.apply()
    }

    private fun key(requestId: String) = KEY_PREFIX + requestId

    private data class Tracker(
        val partCount: Int,
        val providerMessageId: Long?,
        val progress: SmsSendProgress,
        val updatedAt: Long = System.currentTimeMillis()
    ) {
        fun encode(): String = listOf(
            partCount.toString(),
            providerMessageId?.toString() ?: "-1",
            progress.sentParts.encodeSet(),
            progress.deliveredParts.encodeSet(),
            progress.failedParts.encodeSet(),
            progress.deliveryFailedParts.encodeSet(),
            updatedAt.toString()
        ).joinToString("|")

        fun toUpdate(requestId: String) = SmsSendUpdate(
            requestId = requestId,
            state = progress.state,
            partCount = partCount,
            providerMessageId = providerMessageId
        )

        companion object {
            fun decode(encoded: String): Tracker? = runCatching {
                val parts = encoded.split('|')
                val count = parts[0].toInt()
                Tracker(
                    partCount = count,
                    providerMessageId = parts[1].toLong().takeIf { it >= 0 },
                    progress = SmsSendProgress(
                        partCount = count,
                        sentParts = parts[2].decodeSet(),
                        deliveredParts = parts[3].decodeSet(),
                        failedParts = parts[4].decodeSet(),
                        deliveryFailedParts = parts[5].decodeSet()
                    ),
                    updatedAt = parts[6].toLong()
                )
            }.getOrNull()
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "pure_sms_callback_state"
        const val KEY_PREFIX = "send_"
        const val MAX_AGE_MILLIS = 7L * 24L * 60L * 60L * 1000L

        fun Set<Int>.encodeSet() = sorted().joinToString(",")
        fun String.decodeSet() = split(',').mapNotNull(String::toIntOrNull).toSet()
    }
}
