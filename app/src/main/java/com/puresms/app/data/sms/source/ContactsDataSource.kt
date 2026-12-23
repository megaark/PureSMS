package com.puresms.app.data.sms.source

import android.content.ContentResolver
import android.provider.ContactsContract
import android.net.Uri
import com.puresms.app.data.sms.model.normalizeConversationAddress

class ContactsDataSource(private val contentResolver: ContentResolver) {
    fun loadDisplayNames(addresses: List<String>): Map<String, String> = buildMap {
        addresses.distinct().forEach { address ->
            val name = try {
                val lookupUri = Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(address)
                )
                contentResolver.query(
                    lookupUri,
                    arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getString(cursor.getColumnIndexOrThrow(
                            ContactsContract.PhoneLookup.DISPLAY_NAME
                        ))
                    } else null
                }
            } catch (_: SecurityException) {
                null
            }
            if (!name.isNullOrBlank()) {
                put(normalizeConversationAddress(address), name)
            }
        }
    }
}
