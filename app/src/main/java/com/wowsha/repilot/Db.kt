package com.wowsha.repilot

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "personas")
data class PersonaRow(
    @PrimaryKey val id: String,
    val name: String,
    val avatarPath: String?,
    val description: String,
    val personality: String,
    val greeting: String,
    val exampleDialogue: String,
    val systemPrompt: String,
    val isExisting: Boolean,
    val research: String?,
    val createdAt: Long,
    val remoteId: String?,
    @ColumnInfo(defaultValue = "0") val remoteVersion: Int,
    val remoteOwner: String?,
    @ColumnInfo(defaultValue = "0") val isMine: Boolean,
    @ColumnInfo(defaultValue = "0") val allowForking: Boolean,
    @ColumnInfo(defaultValue = "''") val tags: String
)

/** apiKey holds ciphertext, see SecretBox. */
@Entity(tableName = "providers")
data class ProviderRow(
    @PrimaryKey val id: String,
    val presetId: String,
    val name: String,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val effort: String,
    @ColumnInfo(defaultValue = "0") val contextWindow: Int
)

@Entity(tableName = "conversations", indices = [Index("personaId")])
data class ConversationRow(
    @PrimaryKey val id: String,
    val personaId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "''") val summary: String,
    val compactedThroughId: String?
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationRow::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class MessageRow(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "0") val outputTokens: Int,
    @ColumnInfo(defaultValue = "0") val genMillis: Long,
    @ColumnInfo(defaultValue = "0") val ttftMillis: Long
)

@Entity(tableName = "settings")
data class SettingRow(
    @PrimaryKey val key: String,
    val value: String
)

// @Upsert updates in place. Do not use REPLACE here: replacing a conversation row would
// delete it first and cascade-delete all of its messages.
@Dao
interface RepilotDao {
    @Query("SELECT * FROM personas")
    fun personas(): List<PersonaRow>

    @Upsert
    fun upsertPersona(row: PersonaRow)

    @Query("DELETE FROM personas WHERE id = :id")
    fun deletePersona(id: String)

    @Query("SELECT * FROM providers")
    fun providers(): List<ProviderRow>

    @Upsert
    fun upsertProvider(row: ProviderRow)

    @Query("DELETE FROM providers WHERE id = :id")
    fun deleteProvider(id: String)

    @Query("SELECT * FROM conversations")
    fun conversations(): List<ConversationRow>

    @Upsert
    fun upsertConversation(row: ConversationRow)

    @Query("DELETE FROM conversations WHERE id = :id")
    fun deleteConversation(id: String)

    @Query("DELETE FROM conversations WHERE personaId = :personaId")
    fun deleteConversationsFor(personaId: String)

    @Query("DELETE FROM conversations")
    fun deleteAllConversations()

    @Query("SELECT * FROM messages ORDER BY createdAt ASC")
    fun messages(): List<MessageRow>

    @Upsert
    fun upsertMessage(row: MessageRow)

    @Upsert
    fun upsertMessages(rows: List<MessageRow>)

    @Query("DELETE FROM messages WHERE id = :id")
    fun deleteMessage(id: String)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    fun deleteMessagesIn(conversationId: String)

    @Query("SELECT * FROM settings")
    fun settings(): List<SettingRow>

    @Upsert
    fun upsertSetting(row: SettingRow)
}

@Database(
    entities = [
        PersonaRow::class,
        ProviderRow::class,
        ConversationRow::class,
        MessageRow::class,
        SettingRow::class
    ],
    version = 2,
    exportSchema = false
)
abstract class RepilotDb : RoomDatabase() {
    abstract fun dao(): RepilotDao
}

/** Adds context compaction, reply speed stats and the per-provider context window. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE conversations ADD COLUMN summary TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE conversations ADD COLUMN compactedThroughId TEXT")
        db.execSQL("ALTER TABLE messages ADD COLUMN outputTokens INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE messages ADD COLUMN genMillis INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE messages ADD COLUMN ttftMillis INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE providers ADD COLUMN contextWindow INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE personas ADD COLUMN remoteId TEXT")
        db.execSQL("ALTER TABLE personas ADD COLUMN remoteVersion INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE personas ADD COLUMN remoteOwner TEXT")
        db.execSQL("ALTER TABLE personas ADD COLUMN isMine INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE personas ADD COLUMN allowForking INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE personas ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
    }
}
