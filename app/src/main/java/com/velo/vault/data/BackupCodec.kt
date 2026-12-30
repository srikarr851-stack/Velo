package com.velo.vault.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * A single ZIP container with an authenticated, passphrase-encrypted payload.
 * The small manifest contains format information only; no document text is stored in cleartext.
 * This codec is plain JVM code so round-trip and failure tests run without a device.
 */
object BackupCodec {
    private const val DATA_MAGIC = "VELODATA1"
    private const val ENC_MAGIC = "VELOENC1"
    private const val FORMAT_VERSION = 1
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val TAG_SIZE = 128
    private const val ITERATIONS = 100_000
    private const val MAX_STRING_BYTES = 16 * 1024 * 1024
    private const val MAX_BLOB_BYTES = 64 * 1024 * 1024
    private const val MAX_PAYLOAD_BYTES = 256 * 1024 * 1024
    private val random = SecureRandom()

    class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

    fun export(payload: BackupPayload, passphrase: String, output: OutputStream) {
        require(passphrase.length >= 8) { "Backup passphrase must contain at least 8 characters" }
        validatePayload(payload)
        val plain = ByteArrayOutputStream()
        DataOutputStream(plain).use { data -> writePayload(data, payload) }
        val encrypted = encrypt(plain.toByteArray(), passphrase)
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.txt"))
            zip.write("Velo encrypted backup\nformat=1\nencryption=AES-GCM/PBKDF2\n".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("payload.velo"))
            zip.write(encrypted)
            zip.closeEntry()
        }
    }

    fun importBackup(input: InputStream, passphrase: String): BackupPayload {
        require(passphrase.length >= 8) { "Backup passphrase must contain at least 8 characters" }
        try {
            var manifestSeen = false
            var payloadSeen = false
            var encrypted: ByteArray? = null
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    validateEntryName(entry.name)
                    if (entry.isDirectory || entry.name !in setOf("manifest.txt", "payload.velo")) {
                        throw BackupException("Unexpected path in backup: ${entry.name}")
                    }
                    if (entry.name == "manifest.txt") {
                        if (manifestSeen) throw BackupException("Duplicate manifest")
                        manifestSeen = true
                        val text = readCapped(zip, 4096).toString(Charsets.UTF_8)
                        if (!text.contains("format=1")) throw BackupException("Unsupported backup format")
                    } else {
                        if (payloadSeen) throw BackupException("Duplicate encrypted payload")
                        payloadSeen = true
                        encrypted = readCapped(zip, MAX_PAYLOAD_BYTES)
                    }
                    zip.closeEntry()
                }
            }
            if (!manifestSeen || !payloadSeen) throw BackupException("Backup is incomplete")
            val plain = decrypt(encrypted ?: throw BackupException("Missing payload"), passphrase)
            val payload = DataInputStream(ByteArrayInputStream(plain)).use { data -> readPayload(data) }
            validatePayload(payload)
            return payload
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            throw BackupException("The backup could not be decrypted or read. Existing data was not changed.", error)
        }
    }

    private fun validateEntryName(name: String) {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.contains(":") ||
            normalized.split('/').any { it == ".." || it.isEmpty() }
        ) {
            throw BackupException("Unsafe backup path")
        }
    }

    private fun readCapped(input: InputStream, maximum: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > maximum) throw BackupException("Backup entry is too large")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun encrypt(plain: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(SALT_SIZE).also(random::nextBytes)
        val iv = ByteArray(IV_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, passwordKey(passphrase, salt), GCMParameterSpec(TAG_SIZE, iv))
        val encrypted = cipher.doFinal(plain)
        return ENC_MAGIC.toByteArray() + salt + iv + encrypted
    }

    private fun decrypt(stored: ByteArray, passphrase: String): ByteArray {
        val headerSize = ENC_MAGIC.toByteArray().size + SALT_SIZE + IV_SIZE
        if (stored.size <= headerSize + TAG_SIZE / 8 ||
            !stored.copyOf(ENC_MAGIC.toByteArray().size).contentEquals(ENC_MAGIC.toByteArray())
        ) throw BackupException("Invalid encrypted payload")
        val magicSize = ENC_MAGIC.toByteArray().size
        val salt = stored.copyOfRange(magicSize, magicSize + SALT_SIZE)
        val iv = stored.copyOfRange(magicSize + SALT_SIZE, headerSize)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, passwordKey(passphrase, salt), GCMParameterSpec(TAG_SIZE, iv))
        return try {
            cipher.doFinal(stored, headerSize, stored.size - headerSize)
        } catch (error: Exception) {
            throw BackupException("Wrong passphrase or damaged backup", error)
        }
    }

    private fun passwordKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, 256)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun writePayload(output: DataOutputStream, payload: BackupPayload) {
        output.writeBytes(DATA_MAGIC)
        output.writeInt(FORMAT_VERSION)
        output.writeLong(System.currentTimeMillis())
        output.writeInt(payload.documents.size)
        payload.documents.forEach { document ->
            output.writeString(document.id)
            output.writeString(document.title)
            output.writeString(document.category)
            output.writeNullableString(document.merchant)
            output.writeNullableString(document.amount)
            output.writeNullableString(document.purchaseDate)
            output.writeNullableString(document.expiryDate)
            output.writeBoolean(document.expiryEstimated)
            output.writeNullableString(document.reminderDate)
            output.writeString(document.fullText)
            output.writeNullableString(document.notes)
            output.writeBoolean(document.pinned)
            output.writeLong(document.createdAt)
            output.writeLong(document.updatedAt)
        }
        output.writeInt(payload.chunks.size)
        payload.chunks.forEach { chunk ->
            output.writeString(chunk.id)
            output.writeString(chunk.documentId)
            output.writeInt(chunk.chunkIndex)
            output.writeString(chunk.text)
            output.writeBlob(chunk.embedding)
            output.writeString(chunk.modelId)
        }
        output.writeInt(payload.pages.size)
        payload.pages.forEach { page ->
            output.writeString(page.documentId)
            output.writeInt(page.pageIndex)
            output.writeString(page.mimeType)
            output.writeBlob(page.bytes)
        }
    }

    private fun readPayload(input: DataInputStream): BackupPayload {
        val magic = ByteArray(DATA_MAGIC.length)
        input.readFully(magic)
        if (!magic.contentEquals(DATA_MAGIC.toByteArray())) throw BackupException("Invalid payload header")
        if (input.readInt() != FORMAT_VERSION) throw BackupException("Unsupported payload version")
        input.readLong() // creation time is informational
        val documents = mutableListOf<DocumentEntity>()
        repeat(readCount(input, 100_000, "documents")) {
            documents += DocumentEntity(
                id = input.readString(),
                title = input.readString(),
                category = input.readString(),
                merchant = input.readNullableString(),
                amount = input.readNullableString(),
                purchaseDate = input.readNullableString(),
                expiryDate = input.readNullableString(),
                expiryEstimated = input.readBoolean(),
                reminderDate = input.readNullableString(),
                fullText = input.readString(),
                notes = input.readNullableString(),
                pinned = input.readBoolean(),
                createdAt = input.readLong(),
                updatedAt = input.readLong()
            )
        }
        val chunks = mutableListOf<ChunkEntity>()
        repeat(readCount(input, 200_000, "chunks")) {
            chunks += ChunkEntity(
                id = input.readString(),
                documentId = input.readString(),
                chunkIndex = input.readInt(),
                text = input.readString(),
                embedding = input.readBlob(),
                modelId = input.readString()
            )
        }
        val pages = mutableListOf<BackupPage>()
        repeat(readCount(input, 20_000, "pages")) {
            pages += BackupPage(
                documentId = input.readString(),
                pageIndex = input.readInt(),
                mimeType = input.readString(),
                bytes = input.readBlob()
            )
        }
        if (input.read() != -1) throw BackupException("Trailing data in backup payload")
        return BackupPayload(documents, chunks, pages)
    }

    private fun readCount(input: DataInputStream, maximum: Int, label: String): Int {
        val count = input.readInt()
        if (count < 0 || count > maximum) throw BackupException("Invalid $label count")
        return count
    }

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_STRING_BYTES) throw BackupException("Text field is too large")
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataOutputStream.writeNullableString(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeString(value)
    }

    private fun DataOutputStream.writeBlob(value: ByteArray) {
        if (value.size > MAX_BLOB_BYTES) throw BackupException("Binary field is too large")
        writeInt(value.size)
        write(value)
    }

    private fun DataInputStream.readString(): String {
        val size = readInt()
        if (size < 0 || size > MAX_STRING_BYTES) throw BackupException("Invalid text field size")
        val bytes = ByteArray(size)
        readFully(bytes)
        return bytes.toString(Charsets.UTF_8)
    }

    private fun DataInputStream.readNullableString(): String? =
        if (readBoolean()) readString() else null

    private fun DataInputStream.readBlob(): ByteArray {
        val size = readInt()
        if (size < 0 || size > MAX_BLOB_BYTES) throw BackupException("Invalid binary field size")
        val bytes = ByteArray(size)
        readFully(bytes)
        return bytes
    }

    private fun validatePayload(payload: BackupPayload) {
        val documentIds = payload.documents.map { it.id }
        if (documentIds.any { it.isBlank() } || documentIds.toSet().size != documentIds.size) {
            throw BackupException("Duplicate or empty document ID")
        }
        val knownIds = documentIds.toSet()
        if (payload.chunks.any { it.documentId !in knownIds || it.id.isBlank() || it.embedding.size % 4 != 0 }) {
            throw BackupException("Invalid chunk reference or embedding")
        }
        if (payload.chunks.map { it.id }.toSet().size != payload.chunks.size) {
            throw BackupException("Duplicate chunk ID")
        }
        if (payload.pages.any { it.documentId !in knownIds || it.pageIndex < 0 }) {
            throw BackupException("Invalid page reference")
        }
        if (payload.pages.map { it.documentId to it.pageIndex }.toSet().size != payload.pages.size) {
            throw BackupException("Duplicate page index")
        }
    }
}
