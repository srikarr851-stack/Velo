package com.velo.vault.engine

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.velo.vault.data.AiUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Optional on-device Gemini Nano integration. Unsupported devices never see an AI action. */
class GeminiNanoEngine {
    private var model: GenerativeModel? = null

    private fun client(): GenerativeModel = model ?: Generation.getClient().also { model = it }

    suspend fun check(): AiUiState = withContext(Dispatchers.IO) {
        try {
            when (client().checkStatus()) {
                FeatureStatus.AVAILABLE -> AiUiState(
                    status = "Gemini Nano is ready on this device.",
                    available = true
                )
                FeatureStatus.DOWNLOADABLE -> AiUiState(
                    status = "Gemini Nano can be downloaded by Android AICore. Download is optional.",
                    available = false,
                    downloading = false
                )
                FeatureStatus.DOWNLOADING -> AiUiState(
                    status = "Gemini Nano is downloading through Android AICore.",
                    available = false,
                    downloading = true
                )
                FeatureStatus.UNAVAILABLE -> AiUiState(
                    status = "Gemini Nano is not available on this device; semantic search still works.",
                    available = false
                )
                else -> AiUiState(status = "Gemini Nano status is unknown; semantic search still works.")
            }
        } catch (error: Exception) {
            AiUiState(
                status = "Gemini Nano is unavailable (${error.message ?: "AICore error"}); semantic search still works.",
                available = false,
                error = error.message
            )
        }
    }

    suspend fun downloadIfNeeded(): AiUiState = withContext(Dispatchers.IO) {
        try {
            if (client().checkStatus() != FeatureStatus.DOWNLOADABLE) return@withContext check()
            var outcome: AiUiState? = null
            client().download().collect { status ->
                when (status) {
                    is DownloadStatus.DownloadStarted -> Unit
                    is DownloadStatus.DownloadProgress -> Unit
                    DownloadStatus.DownloadCompleted -> outcome = AiUiState(
                        status = "Gemini Nano is ready on this device.",
                        available = true
                    )
                    is DownloadStatus.DownloadFailed -> outcome = AiUiState(
                        status = "Gemini Nano download failed; semantic search still works.",
                        available = false,
                        error = status.e.message
                    )
                }
            }
            return@withContext outcome ?: check()
        } catch (error: Exception) {
            AiUiState(
                status = "Gemini Nano download failed; semantic search still works.",
                available = false,
                error = error.message
            )
        }
    }

    suspend fun answer(prompt: String): String = withContext(Dispatchers.IO) {
        val response = client().generateContent(prompt)
        response.candidates.firstOrNull()?.text?.trim().orEmpty()
    }

    fun close() {
        model?.close()
        model = null
    }
}
