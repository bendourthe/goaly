package com.bendourthe.goaly.data.blueprint

import com.bendourthe.goaly.domain.model.BlueprintProblem
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed interface ParseResult {
    data class Valid(val dto: BlueprintDto) : ParseResult
    data class Invalid(val problem: BlueprintProblem) : ParseResult
}

/** Reads and writes Goaly JSON files with size, format, and reader-version guards. */
object BlueprintCodec {
    const val FORMAT_BLUEPRINT = "goaly.blueprint"
    const val FORMAT_BACKUP = "goaly.backup"
    const val SCHEMA_VERSION = 1

    /** The newest breaking format this build can read. */
    const val READER_VERSION = 1
    const val MAX_BYTES = 5_000_000L

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        prettyPrint = true
        encodeDefaults = true
    }

    /**
     * Parses [input]. Never throws: a file over [maxBytes] is refused before being read fully,
     * malformed or non-Goaly JSON is [BlueprintProblem.NOT_GOALY], and a file requiring a newer
     * reader is [BlueprintProblem.NEWER_VERSION]. Unknown keys are ignored.
     */
    fun decode(input: InputStream, maxBytes: Long = MAX_BYTES): ParseResult {
        val bytes = readAtMost(input, maxBytes) ?: return ParseResult.Invalid(BlueprintProblem.TOO_LARGE)
        val dto = try {
            json.decodeFromString(BlueprintDto.serializer(), bytes.toString(Charsets.UTF_8))
        } catch (e: SerializationException) {
            return ParseResult.Invalid(BlueprintProblem.NOT_GOALY)
        } catch (e: IllegalArgumentException) {
            return ParseResult.Invalid(BlueprintProblem.NOT_GOALY)
        }
        return when {
            dto.format != FORMAT_BLUEPRINT && dto.format != FORMAT_BACKUP -> ParseResult.Invalid(BlueprintProblem.NOT_GOALY)
            dto.minReaderVersion > READER_VERSION -> ParseResult.Invalid(BlueprintProblem.NEWER_VERSION)
            else -> ParseResult.Valid(dto)
        }
    }

    fun encode(dto: BlueprintDto): String = json.encodeToString(BlueprintDto.serializer(), dto)

    /** Returns the stream's bytes, or null when it holds more than [maxBytes]. */
    private fun readAtMost(input: InputStream, maxBytes: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private const val BUFFER_SIZE = 16 * 1024
}
