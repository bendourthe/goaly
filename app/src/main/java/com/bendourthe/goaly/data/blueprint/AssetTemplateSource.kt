package com.bendourthe.goaly.data.blueprint

import android.content.Context
import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.TemplateSummary
import com.bendourthe.goaly.domain.repository.TemplateSource
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Starter templates shipped as blueprint files in `assets/blueprints/`, read by the same codec as imports. */
class AssetTemplateSource(private val context: Context) : TemplateSource {

    override suspend fun list(): List<TemplateSummary> = withContext(Dispatchers.IO) {
        context.assets.list(FOLDER).orEmpty()
            .filter { it.endsWith(EXTENSION) }
            .sorted()
            .mapNotNull { file ->
                val id = file.removeSuffix(EXTENSION)
                val parsed = open(id).use { BlueprintCodec.decode(it) }
                (parsed as? ParseResult.Valid)?.dto?.let { dto ->
                    TemplateSummary(
                        id = id,
                        name = dto.name,
                        description = dto.description,
                        categories = dto.categories.map { it.name to AccentKey.fromId(it.accentKey) },
                    )
                }
            }
    }

    override fun open(id: String): InputStream = context.assets.open("$FOLDER/$id$EXTENSION")

    private companion object {
        const val FOLDER = "blueprints"
        const val EXTENSION = ".json"
    }
}
