package com.velo.vault.data

import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

/** Parsing is deliberately deterministic: an unreadable or ambiguous value stays null. */
object DateAmountParser {
    private val dayFirst = Regex("(?<!\\d)(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})(?!\\d)")
    private val isoDate = Regex("(?<!\\d)(\\d{4})-(\\d{1,2})-(\\d{1,2})(?!\\d)")
    private val amount = Regex(
        "(?i)(?:₹|Rs\\.?|INR)\\s*(-?\\d[\\d,]*)(?:\\.(\\d{1,2}))?"
    )
    private val labelledAmount = Regex(
        "(?im)^\\s*(?:amount|total|grand total)\\s*[:-]\\s*(-?\\d[\\d,]*(?:\\.\\d{1,2})?)\\s*$"
    )

    data class ParsedDate(val iso: String, val raw: String, val start: Int, val end: Int)
    data class ParsedAmount(val value: BigDecimal, val raw: String)
    data class ParsedFields(
        val merchant: String? = null,
        val amount: String? = null,
        val purchaseDate: String? = null,
        val expiryDate: String? = null,
        val expiryEstimated: Boolean = false
    )

    fun parseDate(raw: String): LocalDate? {
        val value = raw.trim()
        val formatter = when {
            isoDate.matches(value) -> DateTimeFormatter.ofPattern("uuuu-M-d", Locale.ROOT)
            dayFirst.matches(value) -> DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ROOT)
            else -> return null
        }
        return try {
            LocalDate.parse(value, formatter.withResolverStyle(ResolverStyle.STRICT))
        } catch (_: Exception) {
            null
        }
    }

    fun findDates(text: String): List<ParsedDate> {
        val result = mutableListOf<ParsedDate>()
        fun add(regex: Regex, isoFirst: Boolean) {
            for (match in regex.findAll(text)) {
                val raw = match.value
                val date = if (isoFirst) {
                    parseDate("${match.groupValues[1]}-${match.groupValues[2]}-${match.groupValues[3]}")
                } else {
                    parseDate("${match.groupValues[1]}/${match.groupValues[2]}/${match.groupValues[3]}")
                } ?: continue
                result += ParsedDate(date.toString(), raw, match.range.first, match.range.last + 1)
            }
        }
        add(dayFirst, false)
        add(isoDate, true)
        return result.sortedBy { it.start }
    }

    fun parseAmount(raw: String): BigDecimal? {
        val match = amount.find(raw.trim()) ?: labelledAmount.find(raw.trim()) ?: return null
        val whole = match.groupValues[1].replace(",", "")
        val fraction = match.groupValues.getOrNull(2).orEmpty()
        return try {
            BigDecimal(if (fraction.isEmpty()) whole else "$whole.$fraction")
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun findAmount(text: String): ParsedAmount? {
        val match = amount.find(text) ?: labelledAmount.find(text) ?: return null
        val value = parseAmount(match.value) ?: return null
        return ParsedAmount(value, match.value)
    }

    private fun labelled(text: String, label: String): String? {
        val regex = Regex("(?im)^\\s*(?:$label)\\s*[:-]\\s*(.+?)\\s*$")
        return regex.find(text)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun parseFields(text: String): ParsedFields {
        val merchant = labelled(text, "merchant|store|vendor")
        val amountText = labelled(text, "amount|total|grand total")
        val amountValue = amountText?.let { parseAmount(it) } ?: findAmount(text)?.value
        val purchaseRaw = labelled(text, "purchase date|date|invoice date")
        val expiryRaw = labelled(text, "expiry date|valid until|expires|expiration date")
        val purchase = purchaseRaw?.let { findDates(it).firstOrNull() } ?: findDates(text).firstOrNull()
        val expiry = expiryRaw?.let { findDates(it).firstOrNull() }
        var calculatedExpiry: String? = null
        var estimated = false
        if (expiry == null) {
            val duration = labelled(text, "warranty|warranty period|valid for")
            if (purchase != null && duration != null) {
                calculatedExpiry = calculateExpiry(purchase.iso, duration)?.toString()
                estimated = calculatedExpiry != null
            }
        }
        return ParsedFields(
            merchant = merchant,
            amount = amountValue?.toPlainString(),
            purchaseDate = purchase?.iso,
            expiryDate = expiry?.iso ?: calculatedExpiry,
            expiryEstimated = estimated
        )
    }

    /** Only an explicitly stated duration is used; the result is always marked estimated. */
    fun calculateExpiry(purchaseDate: String, duration: String): LocalDate? {
        val purchase = parseDate(purchaseDate) ?: return null
        val match = Regex("(?i)(\\d+)\\s*(day|days|month|months|year|years)").find(duration) ?: return null
        val count = match.groupValues[1].toIntOrNull() ?: return null
        return when (match.groupValues[2].lowercase(Locale.ROOT)) {
            "day", "days" -> purchase.plusDays(count.toLong())
            "month", "months" -> purchase.plusMonths(count.toLong())
            "year", "years" -> purchase.plusYears(count.toLong())
            else -> null
        }
    }

    fun formatDate(iso: String?): String {
        if (iso == null) return "Not stated"
        val date = parseDate(iso) ?: return iso
        return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT))
    }

    fun formatAmount(value: String?): String {
        if (value.isNullOrBlank()) return "Not stated"
        return try {
            "₹" + BigDecimal(value).setScale(2).toPlainString()
        } catch (_: Exception) {
            value
        }
    }
}

/** Word chunks with a deterministic overlap; no text is silently discarded. */
object TextChunker {
    fun chunk(text: String, maxWords: Int = 160, overlap: Int = 30): List<TextChunk> {
        require(maxWords > overlap && overlap >= 0) { "maxWords must be greater than overlap" }
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val result = mutableListOf<TextChunk>()
        var start = 0
        var index = 0
        while (start < words.size) {
            val end = minOf(start + maxWords, words.size)
            result += TextChunk(index++, words.subList(start, end).joinToString(" "))
            if (end == words.size) break
            start = end - overlap
        }
        return result
    }
}

object EmbeddingCodec {
    fun toBlob(values: FloatArray): ByteArray {
        val buffer = java.nio.ByteBuffer.allocate(values.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        values.forEach(buffer::putFloat)
        return buffer.array()
    }

    fun fromBlob(blob: ByteArray): FloatArray {
        require(blob.size % 4 == 0) { "Embedding BLOB must contain float32 values" }
        val buffer = java.nio.ByteBuffer.wrap(blob).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        return FloatArray(blob.size / 4) { buffer.float }
    }
}
