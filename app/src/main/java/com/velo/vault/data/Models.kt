package com.velo.vault.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** The category is stored as a stable string so old vaults remain readable. */
enum class DocumentCategory(val label: String) {
    RECEIPTS("Receipts"),
    BILLS("Bills"),
    WARRANTIES("Warranties"),
    IDS("IDs"),
    OTHER("Other");

    companion object {
        fun fromLabel(value: String?): DocumentCategory =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) } ?: OTHER
    }
}

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val merchant: String? = null,
    val amount: String? = null,
    /** ISO-8601 dates, or null when the document does not state one. */
    val purchaseDate: String? = null,
    val expiryDate: String? = null,
    val expiryEstimated: Boolean = false,
    val reminderDate: String? = null,
    val fullText: String = "",
    val notes: String? = null,
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chunks",
    indices = [androidx.room.Index(value = ["document_id"])]
)
data class ChunkEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "document_id") val documentId: String,
    @ColumnInfo(name = "chunk_index") val chunkIndex: Int,
    val text: String,
    /** Float32 values in little-endian order; modelId prevents mixing models. */
    val embedding: ByteArray,
    @ColumnInfo(name = "model_id") val modelId: String
)

@Entity(
    tableName = "pages",
    indices = [androidx.room.Index(value = ["document_id", "page_index"], unique = true)]
)
data class PageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "document_id") val documentId: String,
    @ColumnInfo(name = "page_index") val pageIndex: Int,
    @ColumnInfo(name = "stored_name") val storedName: String,
    @ColumnInfo(name = "mime_type") val mimeType: String = "image/jpeg"
)

/**
 * A derived keyword index stored as an ordinary encrypted table. Unlike FTS4, this does not
 * require a device-specific virtual-table module; HybridRanker performs the actual token match.
 */
@Entity(tableName = "document_search")
data class DocumentSearch(
    @PrimaryKey @ColumnInfo(name = "document_id") val documentId: String,
    val title: String,
    @ColumnInfo(name = "full_text") val fullText: String
)

data class TextChunk(val index: Int, val text: String)

data class SearchHit(
    val document: DocumentEntity,
    val chunk: ChunkEntity?,
    val score: Float,
    val semanticScore: Float?,
    val keywordScore: Float,
    val matchedLine: String,
    val keyAnswer: String
)

data class BackupPage(
    val documentId: String,
    val pageIndex: Int,
    val bytes: ByteArray,
    val mimeType: String
)

data class BackupPayload(
    val documents: List<DocumentEntity>,
    val chunks: List<ChunkEntity>,
    val pages: List<BackupPage>
)

data class VaultSettings(
    val onboardingDone: Boolean = false,
    val lockEnabled: Boolean = true,
    val biometricEnabled: Boolean = false,
    val pinHash: String? = null,
    val remindersEnabled: Boolean = true,
    val effectsIntensity: Float = 1f,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val lastReminderPermissionRequest: Long = 0L
)

data class ScannerUiState(
    val playServicesPresent: Boolean = false,
    val enoughMemory: Boolean = false,
    val statusText: String = "Checking scanner…",
    val canRetry: Boolean = false,
    val scanning: Boolean = false
)

data class AiUiState(
    val status: String = "Checking Gemini Nano…",
    val available: Boolean = false,
    val downloading: Boolean = false,
    val answer: String? = null,
    val citations: List<String> = emptyList(),
    val error: String? = null
)
