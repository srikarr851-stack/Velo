package com.velo.vault

import com.velo.vault.data.BackupCodec
import com.velo.vault.data.BackupPage
import com.velo.vault.data.BackupPayload
import com.velo.vault.data.ChunkEntity
import com.velo.vault.data.DocumentEntity
import com.velo.vault.data.EmbeddingCodec
import com.velo.vault.data.EmbeddingEngineIds
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupCodecTest {
    private fun payload() = BackupPayload(
        documents = listOf(
            DocumentEntity(
                id = "doc-1",
                title = "Laptop warranty",
                category = "Warranties",
                merchant = "Example ₹ store",
                amount = "1234.50",
                purchaseDate = "2026-01-01",
                expiryDate = "2028-01-01",
                expiryEstimated = true,
                fullText = "वारंटी · warranty expires 01/01/2028"
            )
        ),
        chunks = listOf(
            ChunkEntity(
                id = "doc-1-0",
                documentId = "doc-1",
                chunkIndex = 0,
                text = "warranty expires 01/01/2028",
                embedding = EmbeddingCodec.toBlob(floatArrayOf(1f, 2f, 3f)),
                modelId = EmbeddingEngineIds.USE
            )
        ),
        pages = listOf(BackupPage("doc-1", 0, byteArrayOf(1, 2, 3, 4), "image/jpeg"))
    )

    @Test fun encryptedZipRoundTripsAllVaultData() {
        val output = ByteArrayOutputStream()
        BackupCodec.export(payload(), "correct horse", output)
        val restored = BackupCodec.importBackup(ByteArrayInputStream(output.toByteArray()), "correct horse")
        assertEquals("Laptop warranty", restored.documents.single().title)
        assertEquals("2028-01-01", restored.documents.single().expiryDate)
        assertArrayEquals(floatArrayOf(1f, 2f, 3f).let(EmbeddingCodec::toBlob), restored.chunks.single().embedding)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), restored.pages.single().bytes)
    }

    @Test fun wrongPassphraseDoesNotReturnPayload() {
        val output = ByteArrayOutputStream()
        BackupCodec.export(payload(), "correct horse", output)
        try {
            BackupCodec.importBackup(ByteArrayInputStream(output.toByteArray()), "wrong passphrase")
            fail("Wrong passphrase must fail")
        } catch (_: BackupCodec.BackupException) {
            // Expected: authentication fails before any repository write.
        }
    }

    @Test fun unsafeZipPathsAreRejected() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("../escape"))
            zip.write(byteArrayOf(1))
            zip.closeEntry()
        }
        try {
            BackupCodec.importBackup(ByteArrayInputStream(output.toByteArray()), "correct horse")
            fail("Path traversal must fail")
        } catch (_: BackupCodec.BackupException) {
            // Expected.
        }
    }
}
