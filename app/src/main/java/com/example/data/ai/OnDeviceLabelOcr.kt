package com.example.data.ai

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.core.model.ParsedLabelItem
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

private const val TAG = "OnDeviceLabelOcr"

object OnDeviceLabelOcr {

    private val KNOWN_GAUGES = setOf("10", "12", "14", "16", "18", "20", "22", "24")

    private val DIMENSION_REGEX = Regex(
        """(\d{1,4}(?:\.\d{1,2})?)\s*[x×*X]\s*(\d{1,4}(?:\.\d{1,2})?)(?:\s*[x×*X]\s*(\d{1,2})\s*([gG])?)?"""
    )

    private val HASH_DESIGN_REGEX = Regex(
        """(?i)(?:F|D|DES(?:IGN)?|NO\.?)?\s*#\s*([A-Za-z0-9\-]{2,14})"""
    )

    private val WORD_DESIGN_REGEX = Regex(
        """(?i)\b(?:design|des)\s*(?:no\.?)?\s*[:=\-#]?\s*([A-Za-z0-9\-]{2,14})\b"""
    )

    private val GAUGE_STANDALONE_REGEX = Regex(
        """(?i)(?:\bgauge\s*[:=\-]?\s*(10|12|14|16|18|20|22|24)\b|\b(10|12|14|16|18|20|22|24)\s*g\b)"""
    )

    private val QTY_REGEX = Regex(
        """(?i)(?:\b(?:qty|q)\s*[:=\-]?\s*(\d{1,4})\b|\b(\d{1,4})\s*(?:pcs|pc|pieces)\b)"""
    )

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun readLabelPhoto(context: Context, imageUri: Uri): Result<List<ParsedLabelItem>> {
        return try {
            val image = InputImage.fromFilePath(context, imageUri)
            val visionText = recognizer.process(image).await()
            val sortedBlocks = visionText.textBlocks.sortedWith(
                compareBy<com.google.mlkit.vision.text.Text.TextBlock>(
                    { it.boundingBox?.top ?: 0 },
                    { it.boundingBox?.left ?: 0 }
                )
            )
            val blockLines = sortedBlocks.map { block ->
                block.lines
                    .sortedBy { it.boundingBox?.top ?: 0 }
                    .map { it.text.trim() }
                    .filter { it.isNotBlank() }
            }
            val parsed = parseBlocks(blockLines)
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "On-device ML Kit OCR failed", e)
            Result.failure(e)
        }
    }

    fun parseBlocks(blocks: List<List<String>>): List<ParsedLabelItem> {
        val cleanedBlocks = blocks
            .map { block -> block.map { it.trim() }.filter { it.isNotBlank() } }
            .filter { it.isNotEmpty() }
        if (cleanedBlocks.isEmpty()) return emptyList()

        val items = mutableListOf<ParsedLabelItem>()
        var pendingDesignNo: String? = null
        var pendingGauge: String? = null
        var pendingQty: Int? = null
        var lastEmittedIndex: Int? = null

        for (blockIdx in cleanedBlocks.indices) {
            val blockLines = cleanedBlocks[blockIdx]
            val blockHasAnyDims = blockLines.any { DIMENSION_REGEX.containsMatchIn(it) }

            for (i in blockLines.indices) {
                val line = blockLines[i]
                val dimMatches = DIMENSION_REGEX.findAll(line).toList()
                val lineDesign = extractDesignNo(line)
                val lineGauge = extractStandaloneGauge(line)
                val lineQty = extractQty(line)

                if (dimMatches.isNotEmpty()) {
                    val activeDesign = lineDesign ?: pendingDesignNo
                    dimMatches.forEachIndexed { idx, match ->
                        val h = match.groupValues[1].toDoubleOrNull()
                        val l = match.groupValues[2].toDoubleOrNull()
                        if (h != null && h > 0.0 && l != null && l > 0.0) {
                            val thirdRaw = match.groupValues[3]
                            val thirdG = match.groupValues[4]
                            val thirdGauge = when {
                                thirdRaw.isBlank() -> null
                                thirdG.isNotBlank() -> thirdRaw
                                thirdRaw in KNOWN_GAUGES -> thirdRaw
                                else -> null
                            }
                            val thirdQty = if (thirdRaw.isNotBlank() && thirdGauge == null && thirdG.isBlank()) {
                                thirdRaw.toIntOrNull()?.takeIf { it > 0 }
                            } else null

                            val resolvedGauge = thirdGauge ?: lineGauge ?: pendingGauge
                            val resolvedQty = lineQty ?: thirdQty ?: pendingQty
                            val resolvedDesign = if (idx == 0) activeDesign else null

                            items.add(
                                ParsedLabelItem(
                                    designNo = resolvedDesign,
                                    height = h,
                                    length = l,
                                    gauge = resolvedGauge,
                                    qty = resolvedQty
                                )
                            )
                            lastEmittedIndex = items.lastIndex
                        }
                    }
                    pendingDesignNo = null
                    pendingGauge = null
                    pendingQty = null
                    continue
                }

                val hasMoreDimsInBlock = (i + 1 until blockLines.size).any {
                    DIMENSION_REGEX.containsMatchIn(blockLines[it])
                }
                val canAttachToEmittedInThisBlock = blockHasAnyDims && !hasMoreDimsInBlock

                if (lineDesign != null) {
                    val lastIdx = lastEmittedIndex
                    if (canAttachToEmittedInThisBlock && lastIdx != null && items[lastIdx].designNo == null) {
                        items[lastIdx] = items[lastIdx].copy(designNo = lineDesign)
                    } else {
                        pendingDesignNo = lineDesign
                    }
                }

                if (lineGauge != null) {
                    val lastIdx = lastEmittedIndex
                    if (canAttachToEmittedInThisBlock && lastIdx != null && items[lastIdx].gauge == null) {
                        items[lastIdx] = items[lastIdx].copy(gauge = lineGauge)
                    } else {
                        pendingGauge = lineGauge
                    }
                }

                if (lineQty != null) {
                    val lastIdx = lastEmittedIndex
                    if (canAttachToEmittedInThisBlock && lastIdx != null && items[lastIdx].qty == null) {
                        items[lastIdx] = items[lastIdx].copy(qty = lineQty)
                    } else {
                        pendingQty = lineQty
                    }
                }
            }
        }

        return items
    }

    private fun extractDesignNo(line: String): String? {
        val hashMatch = HASH_DESIGN_REGEX.find(line)
        if (hashMatch != null) {
            return hashMatch.groupValues[1].trim().ifBlank { null }
        }
        val wordMatch = WORD_DESIGN_REGEX.find(line)
        if (wordMatch != null) {
            return wordMatch.groupValues[1].trim().ifBlank { null }
        }
        return null
    }

    private fun extractStandaloneGauge(line: String): String? {
        val match = GAUGE_STANDALONE_REGEX.find(line) ?: return null
        return (match.groupValues[1].ifBlank { match.groupValues[2] }).trim().ifBlank { null }
    }

    private fun extractQty(line: String): Int? {
        val match = QTY_REGEX.find(line) ?: return null
        val raw = match.groupValues[1].ifBlank { match.groupValues[2] }
        return raw.toIntOrNull()?.takeIf { it > 0 }
    }
}
