package com.velo.vault.engine

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.LinkedHashSet

data class OcrPageResult(val text: String, val lines: List<String>)

/** Bundled Latin and Devanagari recognizers; no OCR model is downloaded by Velo. */
class OcrEngine(context: Context) {
    private val appContext = context.applicationContext
    private val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val devanagari = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())

    suspend fun recognize(uri: Uri): OcrPageResult = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(appContext, uri)
        val latinResult = Tasks.await(latin.process(image))
        val devanagariResult = try {
            Tasks.await(devanagari.process(image))
        } catch (_: Exception) {
            // Latin remains useful on devices where the optional script model cannot initialize.
            null
        }
        val lines = LinkedHashSet<String>()
        fun collect(result: com.google.mlkit.vision.text.Text?) {
            result?.getTextBlocks()?.forEach { block: com.google.mlkit.vision.text.Text.TextBlock ->
                block.getLines().forEach { line: com.google.mlkit.vision.text.Text.Line ->
                    if (line.getText().isNotBlank()) lines += line.getText().trim()
                }
            }
        }
        collect(latinResult)
        collect(devanagariResult)
        val text = lines.joinToString("\n")
        if (text.isBlank() && latinResult.getText().isBlank()) {
            throw IllegalStateException("No text was recognized on this page")
        }
        OcrPageResult(text, lines.toList())
    }

    fun close() {
        latin.close()
        devanagari.close()
    }
}
