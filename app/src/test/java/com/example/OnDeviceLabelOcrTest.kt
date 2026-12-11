package com.example

import com.example.data.ai.OnDeviceLabelOcr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnDeviceLabelOcrTest {

    @Test
    fun parseSingleStickerLabelAcrossBlocks() {
        val blocks = listOf(
            listOf("F # 11855"),
            listOf("13x38x16g")
        )
        val result = OnDeviceLabelOcr.parseBlocks(blocks)
        assertEquals(1, result.size)
        assertEquals("11855", result[0].designNo)
        assertEquals(13.0, result[0].height ?: 0.0, 0.01)
        assertEquals(38.0, result[0].length ?: 0.0, 0.01)
        assertEquals("16", result[0].gauge)
        assertNull(result[0].qty)
    }

    @Test
    fun parseMultipleStickersInSinglePhoto() {
        val blocks = listOf(
            listOf("F # 11855", "13x38x16g"),
            listOf("D # 402", "24.5 x 48 x 18G", "Qty: 4"),
            listOf("10*20", "2 pcs")
        )
        val result = OnDeviceLabelOcr.parseBlocks(blocks)
        assertEquals(3, result.size)

        assertEquals("11855", result[0].designNo)
        assertEquals(13.0, result[0].height ?: 0.0, 0.01)
        assertEquals(38.0, result[0].length ?: 0.0, 0.01)
        assertEquals("16", result[0].gauge)

        assertEquals("402", result[1].designNo)
        assertEquals(24.5, result[1].height ?: 0.0, 0.01)
        assertEquals(48.0, result[1].length ?: 0.0, 0.01)
        assertEquals("18", result[1].gauge)
        assertEquals(4, result[1].qty)

        assertNull(result[2].designNo)
        assertEquals(10.0, result[2].height ?: 0.0, 0.01)
        assertEquals(20.0, result[2].length ?: 0.0, 0.01)
        assertEquals(2, result[2].qty)
    }

    @Test
    fun parseTrailingDesignAndGaugeOnSingleItem() {
        val blocks = listOf(
            listOf("15 x 30", "14g", "F#9901")
        )
        val result = OnDeviceLabelOcr.parseBlocks(blocks)
        assertEquals(1, result.size)
        assertEquals("9901", result[0].designNo)
        assertEquals(15.0, result[0].height ?: 0.0, 0.01)
        assertEquals(30.0, result[0].length ?: 0.0, 0.01)
        assertEquals("14", result[0].gauge)
    }
}
