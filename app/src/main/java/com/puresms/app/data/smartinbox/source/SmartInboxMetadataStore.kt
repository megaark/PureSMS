package com.puresms.app.data.smartinbox.source

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.puresms.app.data.smartinbox.classification.applyCategoryCorrection
import com.puresms.app.data.smartinbox.classification.undoCategoryCorrection
import com.puresms.app.data.smartinbox.classification.updateSenderRule
import com.puresms.app.data.smartinbox.model.CategoryOverride
import com.puresms.app.data.smartinbox.model.ClassificationMetadata
import com.puresms.app.data.smartinbox.model.ClassificationUndo
import com.puresms.app.data.smartinbox.model.CorrectionScope
import com.puresms.app.data.smartinbox.model.SenderCategoryRule
import com.puresms.app.data.smartinbox.model.SmartCategory
import com.puresms.app.data.smartinbox.model.SmartInboxPreferences
import com.puresms.app.data.sms.model.normalizeSenderRuleAddress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface SmartInboxMetadataStore {
    val metadata: StateFlow<ClassificationMetadata>
    val isReady: StateFlow<Boolean>
    fun refresh()
    fun correctMessage(
        messageId: Long,
        senderAddress: String,
        category: SmartCategory,
        scope: CorrectionScope,
        nowMillis: Long
    ): ClassificationUndo
    fun undoCorrection(undo: ClassificationUndo)
    fun updateRule(
        senderAddress: String,
        category: SmartCategory,
        nowMillis: Long,
        includeExisting: Boolean? = null
    )
    fun removeRule(senderAddress: String)
    fun updatePreferences(preferences: SmartInboxPreferences)
    fun pruneMessageOverrides(validMessageIds: Set<Long>)
}

/** Persists classification metadata only; SMS text remains exclusively in Android's SMS provider. */
class SqliteSmartInboxMetadataStore(context: Context) : SmartInboxMetadataStore {
    private val helper = MetadataDatabase(context.applicationContext)
    private val mutableMetadata = MutableStateFlow(ClassificationMetadata())
    private val mutableIsReady = MutableStateFlow(false)
    override val metadata: StateFlow<ClassificationMetadata> = mutableMetadata.asStateFlow()
    override val isReady: StateFlow<Boolean> = mutableIsReady.asStateFlow()

    @Synchronized
    override fun refresh() {
        mutableMetadata.value = readMetadata(helper.readableDatabase)
        mutableIsReady.value = true
    }

    @Synchronized
    override fun correctMessage(
        messageId: Long,
        senderAddress: String,
        category: SmartCategory,
        scope: CorrectionScope,
        nowMillis: Long
    ): ClassificationUndo {
        val database = helper.writableDatabase
        val current = readMetadata(database)
        val change = applyCategoryCorrection(
            current, messageId, senderAddress, category, scope, nowMillis
        )
        database.beginTransaction()
        try {
            writeOverride(database, change.metadata.messageOverrides[messageId])
            writeRule(database, change.metadata.senderRules[change.undo.senderKey])
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        mutableMetadata.value = readMetadata(database)
        mutableIsReady.value = true
        return change.undo
    }

    @Synchronized
    override fun undoCorrection(undo: ClassificationUndo) {
        val database = helper.writableDatabase
        val restored = undoCategoryCorrection(readMetadata(database), undo)
        database.beginTransaction()
        try {
            writeOverride(database, restored.messageOverrides[undo.messageId], undo.messageId)
            writeRule(database, restored.senderRules[undo.senderKey], undo.senderKey)
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        mutableMetadata.value = readMetadata(database)
        mutableIsReady.value = true
    }

    @Synchronized
    override fun updateRule(
        senderAddress: String,
        category: SmartCategory,
        nowMillis: Long,
        includeExisting: Boolean?
    ) {
        val database = helper.writableDatabase
        val updated = updateSenderRule(
            readMetadata(database), senderAddress, category, nowMillis, includeExisting
        )
        val senderKey = normalizeSenderRuleAddress(senderAddress)
        writeRule(database, updated.senderRules[senderKey], senderKey)
        mutableMetadata.value = readMetadata(database)
        mutableIsReady.value = true
    }

    @Synchronized
    override fun removeRule(senderAddress: String) {
        val senderKey = normalizeSenderRuleAddress(senderAddress)
        helper.writableDatabase.delete(TABLE_RULES, "$COLUMN_SENDER = ?", arrayOf(senderKey))
        mutableMetadata.value = readMetadata(helper.readableDatabase)
        mutableIsReady.value = true
    }

    @Synchronized
    override fun updatePreferences(preferences: SmartInboxPreferences) {
        val normalized = preferences.normalized()
        val database = helper.writableDatabase
        database.beginTransaction()
        try {
            normalized.categoryOrder.forEachIndexed { index, category ->
                database.insertWithOnConflict(
                    TABLE_CATEGORIES,
                    null,
                    ContentValues().apply {
                        put(COLUMN_CATEGORY, category.name)
                        put(COLUMN_VISIBLE, category in normalized.visibleCategories)
                        put(COLUMN_POSITION, index)
                    },
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            database.insertWithOnConflict(
                TABLE_OPTIONS,
                null,
                ContentValues().apply {
                    put(COLUMN_OPTION_KEY, OPTION_BANKING_ENABLED)
                    put(COLUMN_OPTION_VALUE, normalized.bankingAutoClassificationEnabled.toString())
                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        mutableMetadata.value = readMetadata(database)
        mutableIsReady.value = true
    }

    @Synchronized
    override fun pruneMessageOverrides(validMessageIds: Set<Long>) {
        val database = helper.writableDatabase
        val staleIds = mutableListOf<Long>()
        database.query(TABLE_OVERRIDES, arrayOf(COLUMN_MESSAGE_ID), null, null, null, null, null)
            .use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(COLUMN_MESSAGE_ID)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    if (id !in validMessageIds) staleIds += id
                }
            }
        database.beginTransaction()
        try {
            staleIds.forEach { id ->
                database.delete(TABLE_OVERRIDES, "$COLUMN_MESSAGE_ID = ?", arrayOf(id.toString()))
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        if (staleIds.isNotEmpty()) mutableMetadata.value = readMetadata(database)
        mutableIsReady.value = true
    }

    private fun readMetadata(database: SQLiteDatabase): ClassificationMetadata {
        val overrides = buildMap {
            database.query(TABLE_OVERRIDES, null, null, null, null, null, null).use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(COLUMN_MESSAGE_ID)
                val senderColumn = cursor.getColumnIndexOrThrow(COLUMN_SENDER)
                val categoryColumn = cursor.getColumnIndexOrThrow(COLUMN_CATEGORY)
                while (cursor.moveToNext()) {
                    val category = cursor.getString(categoryColumn).toCategoryOrNull() ?: continue
                    val override = CategoryOverride(
                        cursor.getLong(idColumn), cursor.getString(senderColumn), category
                    )
                    put(override.messageId, override)
                }
            }
        }
        val rules = buildMap {
            database.query(TABLE_RULES, null, null, null, null, null, null).use { cursor ->
                val senderColumn = cursor.getColumnIndexOrThrow(COLUMN_SENDER)
                val categoryColumn = cursor.getColumnIndexOrThrow(COLUMN_CATEGORY)
                val afterColumn = cursor.getColumnIndexOrThrow(COLUMN_APPLIES_AFTER)
                val updatedColumn = cursor.getColumnIndexOrThrow(COLUMN_UPDATED_AT)
                while (cursor.moveToNext()) {
                    val category = cursor.getString(categoryColumn).toCategoryOrNull() ?: continue
                    val sender = cursor.getString(senderColumn)
                    put(sender, SenderCategoryRule(
                        sender,
                        category,
                        cursor.getLong(afterColumn),
                        cursor.getLong(updatedColumn)
                    ))
                }
            }
        }
        val categoryRows = mutableListOf<Triple<SmartCategory, Boolean, Int>>()
        database.query(TABLE_CATEGORIES, null, null, null, null, null, "$COLUMN_POSITION ASC")
            .use { cursor ->
                val categoryColumn = cursor.getColumnIndexOrThrow(COLUMN_CATEGORY)
                val visibleColumn = cursor.getColumnIndexOrThrow(COLUMN_VISIBLE)
                val positionColumn = cursor.getColumnIndexOrThrow(COLUMN_POSITION)
                while (cursor.moveToNext()) {
                    val category = cursor.getString(categoryColumn).toCategoryOrNull() ?: continue
                    categoryRows += Triple(
                        category,
                        cursor.getInt(visibleColumn) != 0,
                        cursor.getInt(positionColumn)
                    )
                }
            }
        var bankingEnabled = false
        database.query(TABLE_OPTIONS, null, null, null, null, null, null).use { cursor ->
            val keyColumn = cursor.getColumnIndexOrThrow(COLUMN_OPTION_KEY)
            val valueColumn = cursor.getColumnIndexOrThrow(COLUMN_OPTION_VALUE)
            while (cursor.moveToNext()) {
                if (cursor.getString(keyColumn) == OPTION_BANKING_ENABLED) {
                    bankingEnabled = cursor.getString(valueColumn).toBooleanStrictOrNull() == true
                }
            }
        }
        val categoryPrefs = SmartInboxPreferences(
            bankingAutoClassificationEnabled = bankingEnabled,
            visibleCategories = categoryRows.filter { it.second }.mapTo(linkedSetOf()) { it.first },
            categoryOrder = categoryRows.sortedBy { it.third }.map { it.first }
        ).normalized()
        return ClassificationMetadata(overrides, rules, categoryPrefs)
    }

    private fun writeOverride(database: SQLiteDatabase, override: CategoryOverride?, id: Long? = null) {
        val messageId = override?.messageId ?: id ?: return
        if (override == null) {
            database.delete(TABLE_OVERRIDES, "$COLUMN_MESSAGE_ID = ?", arrayOf(messageId.toString()))
        } else {
            database.insertWithOnConflict(
                TABLE_OVERRIDES,
                null,
                ContentValues().apply {
                    put(COLUMN_MESSAGE_ID, override.messageId)
                    put(COLUMN_SENDER, override.senderKey)
                    put(COLUMN_CATEGORY, override.category.name)
                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
        }
    }

    private fun writeRule(database: SQLiteDatabase, rule: SenderCategoryRule?, senderKey: String? = null) {
        val key = rule?.senderKey ?: senderKey ?: return
        if (rule == null) {
            database.delete(TABLE_RULES, "$COLUMN_SENDER = ?", arrayOf(key))
        } else {
            database.insertWithOnConflict(
                TABLE_RULES,
                null,
                ContentValues().apply {
                    put(COLUMN_SENDER, rule.senderKey)
                    put(COLUMN_CATEGORY, rule.category.name)
                    put(COLUMN_APPLIES_AFTER, rule.appliesAfterMillis)
                    put(COLUMN_UPDATED_AT, rule.updatedAtMillis)
                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
        }
    }

    private class MetadataDatabase(context: Context) : SQLiteOpenHelper(
        context, DATABASE_NAME, null, DATABASE_VERSION
    ) {
        override fun onCreate(database: SQLiteDatabase) {
            database.execSQL("CREATE TABLE $TABLE_OVERRIDES ($COLUMN_MESSAGE_ID INTEGER PRIMARY KEY, $COLUMN_SENDER TEXT NOT NULL, $COLUMN_CATEGORY TEXT NOT NULL)")
            database.execSQL("CREATE TABLE $TABLE_RULES ($COLUMN_SENDER TEXT PRIMARY KEY, $COLUMN_CATEGORY TEXT NOT NULL, $COLUMN_APPLIES_AFTER INTEGER NOT NULL, $COLUMN_UPDATED_AT INTEGER NOT NULL)")
            database.execSQL("CREATE TABLE $TABLE_CATEGORIES ($COLUMN_CATEGORY TEXT PRIMARY KEY, $COLUMN_VISIBLE INTEGER NOT NULL, $COLUMN_POSITION INTEGER NOT NULL)")
            database.execSQL("CREATE TABLE $TABLE_OPTIONS ($COLUMN_OPTION_KEY TEXT PRIMARY KEY, $COLUMN_OPTION_VALUE TEXT NOT NULL)")
            SmartCategory.entries.forEachIndexed { index, category ->
                database.insert(TABLE_CATEGORIES, null, ContentValues().apply {
                    put(COLUMN_CATEGORY, category.name)
                    put(COLUMN_VISIBLE, 1)
                    put(COLUMN_POSITION, index)
                })
            }
            database.insert(TABLE_OPTIONS, null, ContentValues().apply {
                put(COLUMN_OPTION_KEY, OPTION_BANKING_ENABLED)
                put(COLUMN_OPTION_VALUE, false.toString())
            })
        }

        override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    private fun String.toCategoryOrNull(): SmartCategory? =
        runCatching { SmartCategory.valueOf(this) }.getOrNull()

    private companion object {
        const val DATABASE_NAME = "pure_sms_smart_inbox.db"
        const val DATABASE_VERSION = 1
        const val TABLE_OVERRIDES = "message_categories"
        const val TABLE_RULES = "sender_category_rules"
        const val TABLE_CATEGORIES = "category_preferences"
        const val TABLE_OPTIONS = "smart_inbox_options"
        const val COLUMN_MESSAGE_ID = "message_id"
        const val COLUMN_SENDER = "sender_key"
        const val COLUMN_CATEGORY = "category"
        const val COLUMN_APPLIES_AFTER = "applies_after"
        const val COLUMN_UPDATED_AT = "updated_at"
        const val COLUMN_VISIBLE = "is_visible"
        const val COLUMN_POSITION = "sort_position"
        const val COLUMN_OPTION_KEY = "option_key"
        const val COLUMN_OPTION_VALUE = "option_value"
        const val OPTION_BANKING_ENABLED = "banking_auto_classification"
    }
}
