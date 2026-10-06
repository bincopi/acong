package com.simplebook.screenshot

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * 截图 -> 文字行。
 *
 * 用的是 ML Kit 的中文文字识别（模型直接打包在 APK 里），
 * 所以完全离线、不需要 Google Play 服务，也不需要联网权限。
 */
object ScreenshotOcr {

    private val chineseRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    /** 数字/拉丁字符识别更准，用作金额识别不出来时的兜底 */
    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognize(context: Context, uri: Uri): List<OcrLine> =
        recognize(context, uri, chineseRecognizer)

    suspend fun recognizeLatin(context: Context, uri: Uri): List<OcrLine> =
        recognize(context, uri, latinRecognizer)

    private suspend fun recognize(
        context: Context,
        uri: Uri,
        recognizer: TextRecognizer
    ): List<OcrLine> =
        suspendCancellableCoroutine { cont ->
            val image = try {
                InputImage.fromFilePath(context, uri)
            } catch (e: Exception) {
                cont.resumeWithException(e)
                return@suspendCancellableCoroutine
            }

            recognizer.process(image)
                .addOnSuccessListener { text ->
                    val lines = ArrayList<OcrLine>()
                    text.textBlocks.forEach { block ->
                        block.lines.forEach { line ->
                            val box = line.boundingBox
                            if (box != null && line.text.isNotBlank()) {
                                lines += OcrLine(
                                    text = line.text,
                                    left = box.left,
                                    top = box.top,
                                    right = box.right,
                                    bottom = box.bottom
                                )
                            }
                        }
                    }
                    cont.resume(lines)
                }
                .addOnFailureListener { e -> cont.resumeWithException(e) }
        }
}
