package com.velo.vault.engine

import android.content.Context
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder
import com.velo.vault.data.EmbeddingEngineIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Runs the checksum-verified Universal Sentence Encoder entirely on the device. */
class EmbeddingEngine(context: Context) {
    private val appContext = context.applicationContext
    private var embedder: TextEmbedder? = null

    private fun client(): TextEmbedder {
        embedder?.let { return it }
        val modelFile = File(appContext.filesDir, "models/universal_sentence_encoder.tflite")
        if (!modelFile.isFile) {
            modelFile.parentFile.mkdirs()
            val bytes = appContext.assets.open("universal_sentence_encoder.tflite").use { it.readBytes() }
            val temporary = File(modelFile.parentFile, modelFile.name + ".tmp")
            temporary.writeBytes(bytes)
            if (!temporary.renameTo(modelFile)) {
                temporary.copyTo(modelFile, overwrite = true)
                temporary.delete()
            }
        }
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath(modelFile.absolutePath)
            .build()
        val options = TextEmbedder.TextEmbedderOptions.builder()
            .setBaseOptions(baseOptions)
            .setQuantize(false)
            .build()
        return TextEmbedder.createFromOptions(appContext, options).also { embedder = it }
    }

    suspend fun embed(text: String): FloatArray = withContext(Dispatchers.Default) {
        if (text.isBlank()) return@withContext FloatArray(0)
        client().embed(text).embeddingResult().embeddings().first().floatEmbedding()
    }

    val modelId: String = EmbeddingEngineIds.USE

    fun close() {
        embedder?.close()
        embedder = null
    }
}
