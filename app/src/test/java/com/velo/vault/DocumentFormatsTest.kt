package com.velo.vault

import com.velo.vault.data.DocumentFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentFormatsTest {
    @Test
    fun normalizesMimeParametersAndCase() {
        assertEquals("application/pdf", DocumentFormats.normalize(" Application/PDF; charset=binary "))
        assertEquals("application/octet-stream", DocumentFormats.normalize(null))
    }

    @Test
    fun recognizesImportTypes() {
        assertTrue(DocumentFormats.isImage("image/jpeg"))
        assertTrue(DocumentFormats.isPdf("application/pdf"))
        assertTrue(DocumentFormats.isText("text/markdown"))
        assertTrue(DocumentFormats.isText("application/json"))
        assertFalse(DocumentFormats.isText("application/pdf"))
    }

    @Test
    fun derivesSafeShareExtensionsAndMimeTypes() {
        assertEquals("pdf", DocumentFormats.extensionFor("application/pdf"))
        assertEquals("md", DocumentFormats.extensionFor("text/markdown"))
        assertEquals("bin", DocumentFormats.extensionFor("application/octet-stream"))
        assertEquals("pdf", DocumentFormats.extensionFor("application/octet-stream", "/tmp/statement.PDF"))
        assertEquals("application/pdf", DocumentFormats.mimeForFileName("statement.pdf"))
        assertEquals("text/markdown", DocumentFormats.mimeForFileName("notes.md"))
    }
}
