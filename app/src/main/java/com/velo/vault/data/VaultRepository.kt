package com.velo.vault.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import com.velo.vault.security.PageStore
import com.velo.vault.security.SecureStore
import java.io.ByteArrayInputStream

data class DeletedVaultItem(
    val document: DocumentEntity,
    val chunks: List<ChunkEntity>,
    val pages: List<PageEntity>
)

/** All database work is serialized off the main thread and all multi-table writes are transactions. */
class VaultRepository(context: Context, private val secureStore: SecureStore, private val pageStore: PageStore) {
    private val appContext = context.applicationContext
    private var databaseRef: VeloDatabase? = null
    private val databaseLock = Any()
    private val database: VeloDatabase
        get() = synchronized(databaseLock) {
            // Building Room is lazy; actual database work remains on the repository's IO executors.
            databaseRef?.let { return@synchronized it }
            System.loadLibrary("sqlcipher")
            val passphrase = secureStore.databasePassphrase()
            val created = Room.databaseBuilder(appContext, VeloDatabase::class.java, "velo-vault.db")
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .addMigrations(VeloDatabase.MIGRATION_1_2)
                .build()
            databaseRef = created
            created
        }

    private val dao: VaultDao get() = database.vaultDao()

    val documents: Flow<List<DocumentEntity>> get() = dao.observeDocuments()
    val chunks: Flow<List<ChunkEntity>> get() = dao.observeChunks()
    val pages: Flow<List<PageEntity>> get() = dao.observePages()

    suspend fun saveNew(document: DocumentEntity, chunks: List<ChunkEntity>, pages: List<PageEntity>) =
        withContext(Dispatchers.IO) {
            database.runInTransaction {
                dao.insertDocument(document)
                dao.insertChunks(chunks)
                dao.insertPages(pages)
                dao.insertSearch(DocumentSearch(document.id, document.title, document.fullText))
            }
        }

    suspend fun update(document: DocumentEntity) = withContext(Dispatchers.IO) {
        database.runInTransaction {
            dao.updateDocument(document)
            dao.deleteSearch(document.id)
            dao.insertSearch(DocumentSearch(document.id, document.title, document.fullText))
        }
    }

    suspend fun document(id: String): DocumentEntity? = withContext(Dispatchers.IO) { dao.document(id) }
    suspend fun chunksFor(id: String): List<ChunkEntity> = withContext(Dispatchers.IO) { dao.chunksForDocument(id) }
    suspend fun pagesFor(id: String): List<PageEntity> = withContext(Dispatchers.IO) { dao.pagesForDocument(id) }

    suspend fun snapshot(): Triple<List<DocumentEntity>, List<ChunkEntity>, List<PageEntity>> =
        withContext(Dispatchers.IO) { Triple(dao.allDocuments(), dao.allChunks(), dao.allPages()) }

    suspend fun delete(id: String): DeletedVaultItem? = withContext(Dispatchers.IO) {
        val document = dao.document(id) ?: return@withContext null
        val chunks = dao.chunksForDocument(id)
        val pages = dao.pagesForDocument(id)
        database.runInTransaction {
            dao.deleteSearch(id)
            dao.deleteChunks(id)
            dao.deletePages(id)
            dao.deleteDocument(id)
        }
        pages.forEach(pageStore::quarantine)
        DeletedVaultItem(document, chunks, pages)
    }

    suspend fun restoreDeleted(item: DeletedVaultItem) = withContext(Dispatchers.IO) {
        database.runInTransaction {
            dao.insertDocument(item.document)
            dao.insertChunks(item.chunks)
            dao.insertPages(item.pages)
            dao.insertSearch(DocumentSearch(item.document.id, item.document.title, item.document.fullText))
        }
        item.pages.forEach(pageStore::restore)
    }

    suspend fun purgeDeleted(item: DeletedVaultItem) = withContext(Dispatchers.IO) {
        pageStore.permanentlyDeleteTrashed(item.pages)
    }

    suspend fun keywordDocumentIds(query: String): List<String> = withContext(Dispatchers.IO) {
        val tokens = HybridRanker.tokenize(query)
        if (tokens.isEmpty()) return@withContext emptyList()
        dao.searchEntries().filter { entry ->
            val indexedTokens = HybridRanker.tokenize(entry.title + " " + entry.fullText)
            tokens.all { it in indexedTokens }
        }.map { it.documentId }
    }

    suspend fun exportPayload(): BackupPayload = withContext(Dispatchers.IO) {
        val documents = dao.allDocuments()
        val chunks = dao.allChunks()
        val pages = dao.allPages().map { page ->
            BackupPage(page.documentId, page.pageIndex, pageStore.read(page), page.mimeType)
        }
        BackupPayload(documents, chunks, pages)
    }

    /**
     * Stage every imported page before touching the current vault. A bad ZIP, password, page,
     * or database transaction therefore leaves the existing vault intact.
     */
    suspend fun replaceAll(payload: BackupPayload): Unit = withContext(Dispatchers.IO) {
        val oldPages = dao.allPages()
        val staged = mutableListOf<PageEntity>()
        try {
            payload.pages.forEach { page ->
                staged += pageStore.save(
                    page.documentId,
                    page.pageIndex,
                    ByteArrayInputStream(page.bytes),
                    page.mimeType
                )
            }
            database.runInTransaction {
                dao.clearSearch()
                dao.clearPages()
                dao.clearChunks()
                dao.clearDocuments()
                payload.documents.forEach(dao::insertDocument)
                if (payload.chunks.isNotEmpty()) dao.insertChunks(payload.chunks)
                if (staged.isNotEmpty()) dao.insertPages(staged)
                payload.documents.forEach { document ->
                    dao.insertSearch(DocumentSearch(document.id, document.title, document.fullText))
                }
            }
            oldPages.forEach(pageStore::delete)
        } catch (error: Throwable) {
            staged.forEach(pageStore::delete)
            throw error
        }
    }

    fun close() {
        synchronized(databaseLock) {
            try {
                databaseRef?.close()
            } finally {
                // A later unlock must build a fresh helper instead of reusing a closed Room instance.
                databaseRef = null
            }
        }
    }
}
