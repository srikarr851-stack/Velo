package com.velo.vault

import com.velo.vault.data.ChunkEntity
import com.velo.vault.data.DocumentEntity
import com.velo.vault.data.EmbeddingCodec
import com.velo.vault.data.EmbeddingEngineIds
import com.velo.vault.data.HybridRanker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RankingTest {
    private fun document(id: String, title: String) = DocumentEntity(id = id, title = title, category = "Warranties")
    private fun chunk(id: String, documentId: String, text: String, embedding: FloatArray) = ChunkEntity(
        id = id,
        documentId = documentId,
        chunkIndex = 0,
        text = text,
        embedding = EmbeddingCodec.toBlob(embedding),
        modelId = EmbeddingEngineIds.USE
    )

    @Test fun combinesSemanticAndKeywordSignals() {
        val docs = listOf(document("a", "Laptop"), document("b", "Other"))
        val chunks = listOf(
            chunk("a0", "a", "Warranty expires 03/02/2027", floatArrayOf(1f, 0f)),
            chunk("b0", "b", "Unrelated grocery list", floatArrayOf(0f, 1f))
        )
        val hits = HybridRanker.rank("laptop warranty", docs, chunks, floatArrayOf(1f, 0f))
        assertTrue(hits.isNotEmpty())
        assertEquals("a", hits.first().document.id)
        assertTrue(hits.first().semanticScore != null)
    }

    @Test fun weakMatchesAreNotPresentedAsAnswers() {
        val docs = listOf(document("a", "Laptop"))
        val chunks = listOf(chunk("a0", "a", "completely unrelated text", floatArrayOf(1f, 0f)))
        assertTrue(HybridRanker.rank("zzzzzz", docs, chunks, null).isEmpty())
    }

    @Test fun cosineHandlesDifferentDimensions() {
        assertEquals(0f, HybridRanker.cosineSimilarity(floatArrayOf(1f), floatArrayOf(1f, 0f)))
    }
}
