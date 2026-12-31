package com.velo.vault.data

import java.util.Locale

/** MIME and file-name handling shared by import, preview, and sharing. */
object DocumentFormats {
    private const val UNKNOWN = "application/octet-stream"

    private val mimeByExtension = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "bmp" to "image/bmp",
        "pdf" to "application/pdf",
        "txt" to "text/plain",
        "text" to "text/plain",
        "md" to "text/markdown",
        "markdown" to "text/markdown",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "application/xml"
    )

    private val extensionByMime = mapOf(
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/webp" to "webp",
        "image/gif" to "gif",
        "image/heic" to "heic",
        "image/heif" to "heif",
        "image/bmp" to "bmp",
        "application/pdf" to "pdf",
        "text/plain" to "txt",
        "text/markdown" to "md",
        "text/csv" to "csv",
        "application/json" to "json",
        "application/xml" to "xml"
    )

    fun normalize(mimeType: String?): String = mimeType
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.takeIf { it.isNotEmpty() }
        ?: UNKNOWN

    fun fromExtension(path: String?): String {
        val extension = path
            ?.substringAfterLast('.', "")
            ?.trim()
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        return mimeByExtension[extension] ?: UNKNOWN
    }

    fun isImage(mimeType: String?): Boolean = normalize(mimeType).startsWith("image/")

    fun isPdf(mimeType: String?): Boolean = normalize(mimeType) == "application/pdf"

    fun isText(mimeType: String?): Boolean {
        val mime = normalize(mimeType)
        return mime.startsWith("text/") || mime in setOf(
            "application/json",
            "application/xml",
            "application/javascript",
            "application/x-yaml"
        )
    }

    /** Keep a safe original extension when available, otherwise derive one from the MIME type. */
    fun extensionFor(mimeType: String?, originalPath: String? = null): String {
        val original = originalPath
            ?.substringAfterLast('.', "")
            ?.trim()
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        if (original.matches(Regex("[a-z0-9]{1,10}"))) return original
        return extensionByMime[normalize(mimeType)] ?: "bin"
    }

    fun mimeForFileName(fileName: String): String = fromExtension(fileName)

    fun label(mimeType: String?): String = when {
        isPdf(mimeType) -> "PDF"
        isImage(mimeType) -> "Image"
        isText(mimeType) -> "Text"
        else -> "File"
    }
}
