package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.example.core.model.ParsedLabelItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "PhotoLabelReader"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_DIMENSION_PX = 1600

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

object PhotoLabelReader {

    private val labelSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "designNo" to Schema.string(
                            description = "Design number visible on label, e.g. 11855 from 'F # 11855'. Null if not visible.",
                            nullable = true
                        ),
                        "height" to Schema.double(
                            description = "Height in inches (first dimension before x). Null if not visible.",
                            nullable = true
                        ),
                        "length" to Schema.double(
                            description = "Length in inches (second dimension after x). Null if not visible.",
                            nullable = true
                        ),
                        "gauge" to Schema.string(
                            description = "Sheet gauge number without 'g' suffix, e.g. '16' from '16g'. Null if not visible.",
                            nullable = true
                        ),
                        "qty" to Schema.integer(
                            description = "Explicitly written piece quantity/count if shown on label. Null if not shown (do NOT count stacked sheets unless written).",
                            nullable = true
                        )
                    ),
                    optionalProperties = listOf("designNo", "height", "length", "gauge", "qty")
                ),
                description = "List of sheet-metal cutting items visible on labels in the photo."
            )
        )
    )

    private fun thinkingLevelForModel(modelName: String): ThinkingLevel {
        return when (modelName.trim()) {
            "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
            // gemini-4-hydrogen, gemini-3.8-flash, gemini-4-argon reject MINIMAL with HTTP 400
            else -> ThinkingLevel.LOW
        }
    }

    private fun buildModel(modelName: String): GenerativeModel {
        val safeModel = modelName.trim().ifBlank { "gemini-4-hydrogen" }
        val level = thinkingLevelForModel(safeModel)
        return Firebase.ai.generativeModel(
            modelName = safeModel,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = labelSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    private val fallbackModel by lazy {
        buildModel("gemini-3.5-flash-lite")
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primaryModelName: String,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = buildModel(primaryModelName)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun persistReadablePhotoCopy(context: Context, sourceUri: Uri): String =
        withContext(Dispatchers.IO) {
            val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
            val destFile = File(photosDir, "lbl_${System.currentTimeMillis()}.jpg")
            val rotationDegrees = try {
                context.contentResolver.openInputStream(sourceUri)?.use { exifIn ->
                    when (ExifInterface(exifIn).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) {
                0f
            }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                val decoded = BitmapFactory.decodeStream(input)
                if (decoded != null) {
                    val oriented = if (rotationDegrees != 0f) {
                        val matrix = Matrix().apply { postRotate(rotationDegrees) }
                        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                            .also { if (it !== decoded) decoded.recycle() }
                    } else {
                        decoded
                    }
                    val scaled = scaleBitmap(oriented, MAX_DIMENSION_PX)
                    FileOutputStream(destFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    if (scaled !== oriented) oriented.recycle()
                    scaled.recycle()
                } else {
                    context.contentResolver.openInputStream(sourceUri)?.use { rawIn ->
                        FileOutputStream(destFile).use { rawOut -> rawIn.copyTo(rawOut) }
                    }
                }
            }
            Uri.fromFile(destFile).toString()
        }

    suspend fun readLabelPhoto(
        context: Context,
        imageUri: Uri,
        configuredModelName: String
    ): Result<List<ParsedLabelItem>> {
        return try {
            val bitmap = withContext(Dispatchers.IO) {
                loadScaledBitmap(context, imageUri)
            } ?: return Result.failure(IllegalStateException("Tasveer load nahi ho saki."))

            val promptText = """
                You are an OCR & label extraction assistant for a sheet-metal CNC cutting shop (MOLVI CNC).
                Read every label/sticker/handwritten sheet dimension visible in this photo.
                Rules:
                1. Return strict JSON matching the schema: {"items": [{"designNo": ..., "height": ..., "length": ..., "gauge": ..., "qty": ...}]}.
                2. Use null for any field that is NOT clearly visible. NEVER guess or invent numbers.
                3. Example: a label showing "F # 11855" and "13x38x16g" means:
                   {"designNo": "11855", "height": 13, "length": 38, "gauge": "16", "qty": null}.
                4. Stacked metal panels under a single label are ONE item, not multiple items.
                5. Strip "g" or "G" from gauge (e.g. "16g" -> "16"). Strip prefixes like "F #", "F#", "D#" from designNo if clearly a prefix, keeping the code (e.g. "11855").
                6. If dimensions are written as HxL (e.g. "13 x 38"), first is height, second is length.
            """.trimIndent()

            val jsonText = runWithFallback(configuredModelName) { model ->
                val prompt = content {
                    image(bitmap)
                    text(promptText)
                }
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI ne koi jawab nahi diya. Dobara koshish karein."))
            }

            Result.success(parseStrictJson(jsonText))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI photo reading timed out", e)
            Result.failure(Exception("AI se jawab waqt par nahi mila. Tasveer mehfooz hai, aap khud size likh sakte hain."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI photo reading failed", e)
            Result.failure(
                Exception(
                    e.localizedMessage ?: "Photo read nahi ho saki. Tasveer mehfooz hai, aap size khud darj kar sakte hain."
                )
            )
        }
    }

    fun parseStrictJson(rawJson: String): List<ParsedLabelItem> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: return emptyList()
        val results = mutableListOf<ParsedLabelItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val designNo = if (obj.isNull("designNo")) null else obj.optString("designNo").trim().ifBlank { null }
            val height = if (obj.isNull("height")) null else obj.optDouble("height").takeIf { !it.isNaN() && it > 0.0 }
            val length = if (obj.isNull("length")) null else obj.optDouble("length").takeIf { !it.isNaN() && it > 0.0 }
            val rawGauge = if (obj.isNull("gauge")) null else obj.optString("gauge").trim().lowercase().removeSuffix("g").trim().ifBlank { null }
            val qty = if (obj.isNull("qty")) null else obj.optInt("qty", -1).takeIf { it > 0 }
            results.add(
                ParsedLabelItem(
                    designNo = designNo,
                    height = height,
                    length = length,
                    gauge = rawGauge,
                    qty = qty
                )
            )
        }
        return results
    }

    private fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val decoded = if (uri.scheme == "file") {
            BitmapFactory.decodeFile(uri.path)
        } else {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } ?: return null
        val scaled = scaleBitmap(decoded, MAX_DIMENSION_PX)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
