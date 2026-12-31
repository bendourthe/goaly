package com.bendourthe.goaly.ui.theme

import androidx.annotation.DrawableRes
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.CategoryIconKeys

/** Maps each shipped category icon key to its drawable; unknown keys use the flag icon. */
object CategoryIcons {
    private val drawables: Map<String, Int> = mapOf(
        "run" to R.drawable.ic_cat_run,
        "strength" to R.drawable.ic_cat_strength,
        "walk" to R.drawable.ic_cat_walk,
        "bike" to R.drawable.ic_cat_bike,
        "swim" to R.drawable.ic_cat_swim,
        "yoga" to R.drawable.ic_cat_yoga,
        "meditate" to R.drawable.ic_cat_meditate,
        "sleep" to R.drawable.ic_cat_sleep,
        "book" to R.drawable.ic_cat_book,
        "write" to R.drawable.ic_cat_write,
        "code" to R.drawable.ic_cat_code,
        "music" to R.drawable.ic_cat_music,
        "palette" to R.drawable.ic_cat_palette,
        "camera" to R.drawable.ic_cat_camera,
        "work" to R.drawable.ic_cat_work,
        "school" to R.drawable.ic_cat_school,
        "home" to R.drawable.ic_cat_home,
        "family" to R.drawable.ic_cat_family,
        "heart" to R.drawable.ic_cat_heart,
        "food" to R.drawable.ic_cat_food,
        "water" to R.drawable.ic_cat_water,
        "money" to R.drawable.ic_cat_money,
        "leaf" to R.drawable.ic_cat_leaf,
        "flag" to R.drawable.ic_cat_flag,
    )

    val keys: List<String> get() = CategoryIconKeys.ALL

    @DrawableRes
    fun drawable(key: String): Int = drawables[key] ?: R.drawable.ic_cat_flag
}
