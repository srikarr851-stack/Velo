package com.velo.vault.security

import android.content.Context
import android.net.Uri
import com.velo.vault.data.DocumentFormats
import com.velo.vault.data.PageEntity
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Page bytes are encrypted at rest. Plaintext exists only in a short-lived cache file. */
class PageStore(context: Context, private val secureStore: SecureStore) {
    private val appContext = context.applicationContext
    private val pageDirectory = File(appContext.filesDir, "pages").apply { mkdirs() }
    private val shareDirectory = File(appContext.cacheDir, "share").apply { mkdirs() }
    private val cameraDirectory = File(appContext.cacheDir, "camera").apply { mkdirs() }
    private val trashDirectory = File(appContext.filesDir, "trash").apply { mkdirs() }
    private val temporaryFiles = ConcurrentHashMap.newKeySet<File>()

    private fun encryptedFile(storedName: String): File {
        if (storedName.isBlank() || storedName != File(storedName).name ||
            storedName.contains('/') || storedName.contains('\\')
        ) throw IllegalArgumentException("Unsafe encrypted page path")
        return File(pageDirectory, storedName)
    }

    fun saveFromUri(documentId: String, pageIndex: Int, uri: Uri, mimeType: String = "image/jpeg"): PageEntity {
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("The selected page could not be opened")
        return save(documentId, pageIndex, input, mimeType)
    }

    fun save(documentId: String, pageIndex: Int, input: InputStream, mimeType: String): PageEntity {
        val id = "${documentId}-${pageIndex}-${UUID.randomUUID()}"
        val storedName = "$id.enc"
        val plaintext = File(appContext.cacheDir, "plain-$id.tmp")
        val encrypted = File(pageDirectory, storedName)
        try {
            plaintext.outputStream().use { output -> input.copyTo(output) }
            secureStore.encryptFile(plaintext, encrypted)
            return PageEntity(
                id = id,
                documentId = documentId,
                pageIndex = pageIndex,
                storedName = storedName,
                mimeType = mimeType
            )
        } catch (error: Throwable) {
            // Do not leave a partial encrypted page behind after a failed import.
            encrypted.delete()
            throw error
        } finally {
            plaintext.delete()
            input.close()
        }
    }

    fun read(page: PageEntity): ByteArray {
        val file = encryptedFile(page.storedName)
        if (!file.isFile) throw IllegalStateException("The encrypted page is missing")
        return secureStore.decryptFile(file)
    }

    fun delete(page: PageEntity) {
        encryptedFile(page.storedName).delete()
    }

    fun quarantine(page: PageEntity) {
        val source = encryptedFile(page.storedName)
        if (!source.isFile) return
        val destination = File(trashDirectory, page.storedName)
        if (!source.renameTo(destination)) {
            source.copyTo(destination, overwrite = true)
            source.delete()
        }
    }

    fun restore(page: PageEntity) {
        val source = File(trashDirectory, page.storedName)
        if (!source.isFile) return
        val destination = encryptedFile(page.storedName)
        if (!source.renameTo(destination)) {
            source.copyTo(destination, overwrite = true)
            source.delete()
        }
    }

    fun permanentlyDeleteTrashed(pages: List<PageEntity>) {
        pages.forEach { page ->
            if (page.storedName == File(page.storedName).name) {
                File(trashDirectory, page.storedName).delete()
            }
        }
    }

    fun deleteDocumentPages(documentId: String, pages: List<PageEntity>) {
        pages.filter { it.documentId == documentId }.forEach(::delete)
    }

    /** The caller must revoke/close the share and this file is removed after a short grace period. */
    fun createShareFile(page: PageEntity): File {
        val extension = DocumentFormats.extensionFor(page.mimeType)
        val output = File(shareDirectory, "${page.id}-${page.pageIndex}.$extension")
        val plain = read(page)
        try {
            output.writeBytes(plain)
            temporaryFiles += output
            return output
        } catch (error: Throwable) {
            output.delete()
            temporaryFiles -= output
            throw error
        } finally {
            plain.fill(0)
        }
    }

    fun newCameraFile(): File {
        val output = File(cameraDirectory, "capture-${System.currentTimeMillis()}-${UUID.randomUUID()}.jpg")
        output.parentFile.mkdirs()
        temporaryFiles += output
        return output
    }

    fun deleteShareFile(file: File) = deleteTemporaryFile(file)

    fun deleteCameraFile(file: File) = deleteTemporaryFile(file)

    /** Called when locking or destroying the vault so no plaintext share/camera file survives. */
    fun cleanupTemporaryFiles() {
        temporaryFiles.forEach { file ->
            if (temporaryFiles.remove(file)) file.delete()
        }
    }

    private fun deleteTemporaryFile(file: File) {
        file.delete()
        temporaryFiles.remove(file)
    }
}
