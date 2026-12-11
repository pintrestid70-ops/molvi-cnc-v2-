package com.example

import com.example.data.ai.PhotoLabelReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoLabelReaderTest {

  @Test
  fun parseStrictJson_extractsPromptExampleLabelAccurately() {
    // Label example: "F # 11855" and "13x38x16g" -> Design No 11855, Height 13, Length 38, Gauge 16
    val json = """
      {
        "items": [
          {
            "designNo": "11855",
            "height": 13,
            "length": 38,
            "gauge": "16g",
            "qty": null
          }
        ]
      }
    """.trimIndent()

    val parsed = PhotoLabelReader.parseStrictJson(json)
    assertEquals(1, parsed.size)
    val first = parsed[0]
    assertEquals("11855", first.designNo)
    assertEquals(13.0, first.height!!, 0.001)
    assertEquals(38.0, first.length!!, 0.001)
    assertEquals("16", first.gauge)
    assertNull(first.qty)
  }

  @Test
  fun parseStrictJson_handlesNullFieldsWithoutGuessing() {
    val json = """
      {
        "items": [
          {
            "designNo": null,
            "height": 24.5,
            "length": null,
            "gauge": null,
            "qty": 4
          }
        ]
      }
    """.trimIndent()

    val parsed = PhotoLabelReader.parseStrictJson(json)
    assertEquals(1, parsed.size)
    val item = parsed[0]
    assertNull(item.designNo)
    assertEquals(24.5, item.height!!, 0.001)
    assertNull(item.length)
    assertNull(item.gauge)
    assertEquals(4, item.qty)
  }

  @Test
  fun parseStrictJson_emptyItemsReturnsEmptyList() {
    val parsed = PhotoLabelReader.parseStrictJson("""{"items": []}""")
    assertTrue(parsed.isEmpty())
  }
}
