package com.velo.vault.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DocumentEntity::class, ChunkEntity::class, PageEntity::class, DocumentSearch::class],
    version = 2,
    exportSchema = false
)
abstract class VeloDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao

    companion object {
        /**
         * Version 1 used a standalone FTS4 virtual table. Keep that old derived index untouched,
         * but build the replacement from the authoritative documents table. This also works when
         * the old FTS module is unavailable: ordinary table reads and writes do not need it.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `document_search` " +
                        "(`document_id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                        "`full_text` TEXT NOT NULL, PRIMARY KEY(`document_id`))"
                )
                database.execSQL(
                    "INSERT OR REPLACE INTO `document_search` " +
                        "(`document_id`, `title`, `full_text`) " +
                        "SELECT `id`, `title`, `fullText` FROM `documents`"
                )
            }
        }
    }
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
    fun insertSearch(entry: DocumentSearch)

    @Query("DELETE FROM document_search WHERE document_id = :documentId")
    fun deleteSearch(documentId: String)

    @Query("DELETE FROM document_search")
    fun clearSearch()

    @Query("SELECT * FROM document_search")
    fun searchEntries(): List<DocumentSearch>
}
