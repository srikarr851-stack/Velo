package com.velo.vault

import com.velo.vault.data.TextChunker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChunkingTest {
    @Test fun chunksAreDeterministicAndRetainOverlap() {
        val text = (1..500).joinToString(" ") { "word$it" }
        val first = TextChunker.chunk(text, maxWords = 100, overlap = 20)
        val second = TextChunker.chunk(text, maxWords = 100, overlap = 20)
        assertEquals(first.map { it.text }, second.map { it.text })
        assertTrue(first.size > 2)
        assertEquals("word100", first[0].text.split(" ").last())
        assertEquals("word81", first[1].text.split(" ").first())
    }

    @Test fun emptyTextProducesNoChunks() {
        assertTrue(TextChunker.chunk("  \n ").isEmpty())
    }
}
