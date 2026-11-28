package com.wowsha.repilot

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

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
    val createdAt: Long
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
    val effort: String
)

@Entity(tableName = "conversations", indices = [Index("personaId")])
data class ConversationRow(
    @PrimaryKey val id: String,
    val personaId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long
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
    val createdAt: Long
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
    version = 1,
    exportSchema = false
)
abstract class RepilotDb : RoomDatabase() {
    abstract fun dao(): RepilotDao
}
