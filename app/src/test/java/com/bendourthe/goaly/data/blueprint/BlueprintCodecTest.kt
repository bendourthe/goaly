package com.bendourthe.goaly.data.blueprint

import com.bendourthe.goaly.domain.model.BlueprintProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlueprintCodecTest {

    private fun decode(text: String, maxBytes: Long = BlueprintCodec.MAX_BYTES) =
        BlueprintCodec.decode(text.byteInputStream(), maxBytes)

    @Test
    fun validBlueprintIsParsed() {
        val result = decode("""{"format":"goaly.blueprint","name":"Mine","categories":[{"key":"c","name":"Move","metrics":[]}]}""")
        val dto = (result as ParseResult.Valid).dto
        assertEquals("Mine", dto.name)
        assertEquals(1, dto.categories.size)
    }

    @Test
    fun malformedJsonIsNotAGoalyFile() {
        assertEquals(ParseResult.Invalid(BlueprintProblem.NOT_GOALY), decode("{ this is not json"))
    }

    @Test
    fun otherJsonFormatIsNotAGoalyFile() {
        assertEquals(ParseResult.Invalid(BlueprintProblem.NOT_GOALY), decode("""{"format":"someone.else","categories":[]}"""))
        assertEquals(ParseResult.Invalid(BlueprintProblem.NOT_GOALY), decode("""{"categories":[]}"""))
    }

    @Test
    fun oversizeFileIsRefusedBeforeParsing() {
        val text = """{"format":"goaly.blueprint","name":"${"x".repeat(200)}"}"""
        assertEquals(ParseResult.Invalid(BlueprintProblem.TOO_LARGE), decode(text, maxBytes = 100))
    }

    @Test
    fun newerMinReaderVersionIsRejected() {
        assertEquals(
            ParseResult.Invalid(BlueprintProblem.NEWER_VERSION),
            decode("""{"format":"goaly.backup","schemaVersion":4,"minReaderVersion":2}"""),
        )
    }

    @Test
    fun additiveNewerFileIsAccepted() {
        val text = """
            {"format":"goaly.blueprint","schemaVersion":3,"minReaderVersion":1,"futureField":{"a":1},
             "categories":[{"key":"c","name":"Move","colorTheme":"x","metrics":[{"key":"m","title":"Run","type":"COUNTER_HABIT","targetCount":2,"futureMetricField":true}]}]}
        """.trimIndent()
        val dto = (decode(text) as ParseResult.Valid).dto
        assertEquals(2, dto.categories.single().metrics.single().targetCount)
    }

    @Test
    fun encodeThenDecodeRoundTrips() {
        val dto = BlueprintDto(
            format = BlueprintCodec.FORMAT_BLUEPRINT,
            name = "Round trip",
            categories = listOf(CategoryDto(key = "c1", name = "Move", metrics = listOf(MetricDto(key = "m1", title = "Run", type = "COUNTER_HABIT", targetCount = 3)))),
        )
        val decoded = (decode(BlueprintCodec.encode(dto)) as ParseResult.Valid).dto
        assertEquals(dto, decoded)
        assertTrue(BlueprintCodec.encode(dto).contains("\"schemaVersion\": 1"))
    }
}
