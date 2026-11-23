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
    val left: Int,
    val right: Int = left + 100,
    val slope: Double = 0.0
) {
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = max(1, bottom - top)
}

internal fun mergeHorizontalOcrLines(lines: List<OcrTextLine>): String {
    val cleaned = lines.filter { it.text.isNotBlank() }
    if (cleaned.isEmpty()) return ""

    // Estimate global receipt tilt slope from wider text lines (clamped to +/- 15 degrees)
    val slopes = cleaned
        .filter { (it.right - it.left) >= 60 && it.slope != 0.0 }
        .map { it.slope.coerceIn(-0.27, 0.27) }
        .sorted()
    val medianSlope = if (slopes.isNotEmpty()) slopes[slopes.size / 2] else 0.0

    fun deskewedY(line: OcrTextLine): Double =
        line.centerY - medianSlope * line.left

    val sortedByY = cleaned.sortedWith(
        compareBy<OcrTextLine> { deskewedY(it) }.thenBy { it.left }
    )
    val rows = mutableListOf<MutableList<OcrTextLine>>()

    for (line in sortedByY) {
        val currentRow = rows.lastOrNull()
        if (currentRow == null) {
            rows.add(mutableListOf(line))
        } else {
            val rowY = currentRow.map { deskewedY(it) }.average()
            val rowHeight = currentRow.map { it.height }.average()
            val threshold = max(rowHeight, line.height.toDouble()) * 0.85
            if (abs(deskewedY(line) - rowY) <= threshold) {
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
                    val corners = line.cornerPoints
                    val lineSlope = if (corners != null && corners.size >= 2) {
                        val dx = (corners[1].x - corners[0].x).toDouble()
                        val dy = (corners[1].y - corners[0].y).toDouble()
                        if (abs(dx) > 20.0) dy / dx else 0.0
                    } else {
                        0.0
                    }
                    allLines.add(
                        OcrTextLine(
                            text = line.text,
                            top = box.top,
                            bottom = box.bottom,
                            left = box.left,
                            right = box.right,
                            slope = lineSlope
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
