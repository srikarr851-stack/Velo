package com.velo.vault.data

import java.util.Locale
import kotlin.math.sqrt

object HybridRanker {
    const val MIN_MATCH_SCORE = 0.28f

    data class Candidate(
        val document: DocumentEntity,
        val chunk: ChunkEntity,
        val score: Float,
        val semanticScore: Float?,
        val keywordScore: Float,
        val matchedLine: String,
        val keyAnswer: String
    )

    fun tokenize(value: String): Set<String> = value
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .split(Regex("\\s+"))
        .filter { it.length > 1 && it !in STOP_WORDS }
        .toSet()

    fun cosineSimilarity(first: FloatArray, second: FloatArray): Float {
        if (first.isEmpty() || first.size != second.size) return 0f
        var dot = 0.0
        var firstNorm = 0.0
        var secondNorm = 0.0
        for (index in first.indices) {
            val a = first[index].toDouble()
            val b = second[index].toDouble()
            dot += a * b
            firstNorm += a * a
            secondNorm += b * b
        }
        if (firstNorm == 0.0 || secondNorm == 0.0) return 0f
        return (dot / (sqrt(firstNorm) * sqrt(secondNorm))).toFloat()
    }

    fun keywordScore(query: String, document: DocumentEntity, chunk: ChunkEntity): Float {
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return 0f
        val titleTokens = tokenize(document.title + " " + document.merchant.orEmpty())
        val textTokens = tokenize(chunk.text)
        val titleHits = queryTokens.count { it in titleTokens }
        val textHits = queryTokens.count { it in textTokens }
        val phraseBoost = if (query.trim().isNotEmpty() &&
            (chunk.text.contains(query.trim(), ignoreCase = true) ||
                document.title.contains(query.trim(), ignoreCase = true))
        ) 0.18f else 0f
        val coverage = textHits.toFloat() / queryTokens.size
        val titleCoverage = titleHits.toFloat() / queryTokens.size
        return ((coverage * 0.72f) + (titleCoverage * 0.28f) + phraseBoost).coerceIn(0f, 1f)
    }

    fun rank(
        query: String,
        documents: List<DocumentEntity>,
        chunks: List<ChunkEntity>,
        queryEmbedding: FloatArray? = null,
        modelId: String = EmbeddingEngineIds.USE,
        ftsMatches: Set<String> = emptySet()
    ): List<Candidate> {
        if (query.isBlank() || documents.isEmpty() || chunks.isEmpty()) return emptyList()
        val documentsById = documents.associateBy { it.id }
        val candidates = chunks.mapNotNull { chunk ->
            if (chunk.modelId != modelId && chunk.embedding.isNotEmpty()) return@mapNotNull null
            val document = documentsById[chunk.documentId] ?: return@mapNotNull null
            val stored = if (chunk.embedding.isNotEmpty()) EmbeddingCodec.fromBlob(chunk.embedding) else null
            val semantic = if (queryEmbedding != null && stored != null) {
                cosineSimilarity(queryEmbedding, stored)
            } else null
            val keyword = keywordScore(query, document, chunk)
            var score = if (semantic != null) {
                (semantic * 0.62f + keyword * 0.38f).coerceIn(0f, 1f)
            } else keyword
            if (document.id in ftsMatches) score = (score + 0.08f).coerceIn(0f, 1f)
            val line = bestLine(query, chunk.text)
            Candidate(
                document = document,
                chunk = chunk,
                score = score,
                semanticScore = semantic,
                keywordScore = keyword,
                matchedLine = line,
                keyAnswer = keyAnswer(query, line)
            )
        }
        return candidates
            .filter { it.score >= MIN_MATCH_SCORE || (it.keywordScore >= 0.34f && it.score >= 0.2f) }
            .sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.document.title })
            .take(30)
    }

    fun bestLine(query: String, text: String): String {
        val tokens = tokenize(query)
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return text.take(180)
        return lines.maxByOrNull { line ->
            val lineTokens = tokenize(line)
            tokens.count { it in lineTokens } * 2 + if (line.contains(query, true)) 5 else 0
        }?.take(240) ?: text.take(180)
    }

    fun keyAnswer(query: String, line: String): String {
        val lower = query.lowercase(Locale.ROOT)
        val dates = DateAmountParser.findDates(line)
        if (lower.contains("expir") || lower.contains("valid") || lower.contains("warranty") ||
            lower.contains("until") || lower.contains("when")
        ) {
            dates.lastOrNull()?.let { return DateAmountParser.formatDate(it.iso) }
        }
        if (lower.contains("amount") || lower.contains("cost") || lower.contains("price") ||
            lower.contains("how much")
        ) {
            DateAmountParser.findAmount(line)?.let { return "₹" + it.value.toPlainString() }
        }
        return line.ifBlank { "Matching text" }.take(180)
    }

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "your", "you", "are", "was",
        "were", "has", "have", "had", "what", "when", "where", "which", "does", "did", "can",
        "about", "into", "than", "then", "there", "their", "there", "our", "out", "who", "why"
    )
}

/** Kept here rather than in Android code so ranking tests remain plain JVM tests. */
object EmbeddingEngineIds {
    const val USE = "universal-sentence-encoder-v1"
}
