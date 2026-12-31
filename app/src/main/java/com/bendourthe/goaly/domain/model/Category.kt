package com.bendourthe.goaly.domain.model

/** A user-named area of life that groups metrics. Archiving hides it without deleting history. */
data class Category(
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val iconKey: String = DEFAULT_ICON_KEY,
    val accentKey: AccentKey = AccentKey.SLATE_BLUE,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: Long,
    val archivedAt: Long? = null,
) {
    companion object {
        const val DEFAULT_ICON_KEY = "flag"
    }
}
