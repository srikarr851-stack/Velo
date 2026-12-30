package com.velo.vault.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update

@Database(
    entities = [DocumentEntity::class, ChunkEntity::class, PageEntity::class, DocumentFts::class],
    version = 1,
    exportSchema = false
)
abstract class VeloDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM documents ORDER BY pinned DESC, updatedAt DESC")
    fun observeDocuments(): kotlinx.coroutines.flow.Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents")
    fun allDocuments(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    fun document(id: String): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertDocument(document: DocumentEntity)

    @Update
    fun updateDocument(document: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :id")
    fun deleteDocument(id: String)

    @Query("DELETE FROM documents")
    fun clearDocuments()

    @Query("SELECT * FROM chunks ORDER BY document_id, chunk_index")
    fun observeChunks(): kotlinx.coroutines.flow.Flow<List<ChunkEntity>>

    @Query("SELECT * FROM chunks")
    fun allChunks(): List<ChunkEntity>

    @Query("SELECT * FROM chunks WHERE document_id = :documentId ORDER BY chunk_index")
    fun chunksForDocument(documentId: String): List<ChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertChunks(chunks: List<ChunkEntity>)

    @Query("DELETE FROM chunks WHERE document_id = :documentId")
    fun deleteChunks(documentId: String)

    @Query("DELETE FROM chunks")
    fun clearChunks()

    @Query("SELECT * FROM pages ORDER BY document_id, page_index")
    fun observePages(): kotlinx.coroutines.flow.Flow<List<PageEntity>>

    @Query("SELECT * FROM pages")
    fun allPages(): List<PageEntity>

    @Query("SELECT * FROM pages WHERE document_id = :documentId ORDER BY page_index")
    fun pagesForDocument(documentId: String): List<PageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertPages(pages: List<PageEntity>)

    @Query("DELETE FROM pages WHERE document_id = :documentId")
    fun deletePages(documentId: String)

    @Query("DELETE FROM pages")
    fun clearPages()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertFts(entry: DocumentFts)

    @Query("DELETE FROM document_fts WHERE document_id = :documentId")
    fun deleteFts(documentId: String)

    @Query("DELETE FROM document_fts")
    fun clearFts()

    @Query("SELECT document_id FROM document_fts WHERE document_fts MATCH :query")
    fun ftsDocumentIds(query: String): List<String>
}
