package com.fintrack.app.ui.form

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.suspendCancellableCoroutine

data class OcrTextLine(
    val text: String,
    val top: Int,
    val bottom: Int,
    val left: Int
) {
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = max(1, bottom - top)
}

internal fun mergeHorizontalOcrLines(lines: List<OcrTextLine>): String {
    val cleaned = lines.filter { it.text.isNotBlank() }
    if (cleaned.isEmpty()) return ""

    val sortedByY = cleaned.sortedWith(compareBy<OcrTextLine> { it.centerY }.thenBy { it.left })
    val rows = mutableListOf<MutableList<OcrTextLine>>()

    for (line in sortedByY) {
        val currentRow = rows.lastOrNull()
        if (currentRow == null) {
            rows.add(mutableListOf(line))
        } else {
            val rowCenterY = currentRow.map { it.centerY }.average()
            val rowHeight = currentRow.map { it.height }.average()
            val threshold = max(rowHeight, line.height.toDouble()) * 0.6
            if (abs(line.centerY - rowCenterY) <= threshold) {
                currentRow.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }
    }

    return rows.joinToString("\n") { row ->
        row.sortedBy { it.left }.joinToString("   ") { it.text.trim() }
    }
}

object ReceiptOcrExtractor {

    fun createTempCaptureUri(context: Context): Uri {
        val file = File(context.cacheDir, "ocr_receipt_capture.jpg")
        if (file.exists()) file.delete()
        file.createNewFile()
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun recognizeFromBitmap(bitmap: Bitmap): String {
        val image = InputImage.fromBitmap(bitmap, 0)
        return recognizeImage(image)
    }

    suspend fun recognizeFromUri(context: Context, uri: Uri): String {
        val image = InputImage.fromFilePath(context, uri)
        return recognizeImage(image)
    }

    private suspend fun recognizeImage(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    recognizer.close()
                    if (cont.isActive) {
                        cont.resume(extractSpatiallyOrderedText(visionText))
                    }
                }
                .addOnFailureListener { err ->
                    recognizer.close()
                    if (cont.isActive) {
                        cont.resumeWithException(err)
                    }
                }
        }

    private fun extractSpatiallyOrderedText(visionText: Text): String {
        val allLines = mutableListOf<OcrTextLine>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox
                if (box != null) {
                    allLines.add(
                        OcrTextLine(
                            text = line.text,
                            top = box.top,
                            bottom = box.bottom,
                            left = box.left
                        )
                    )
                }
            }
        }
        return if (allLines.isNotEmpty()) {
            mergeHorizontalOcrLines(allLines)
        } else {
            visionText.text
        }
    }
}
