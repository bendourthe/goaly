package com.bendourthe.goaly.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** The radius scale (lumifold-derived): xl for the dial card and sheets, lg for cards, md for controls. */
object GoalyShapes {
    val xs = RoundedCornerShape(6.dp)
    val sm = RoundedCornerShape(10.dp)
    val md = RoundedCornerShape(14.dp)
    val lg = RoundedCornerShape(20.dp)
    val xl = RoundedCornerShape(28.dp)
    val pill = CircleShape
}

val GoalyMaterialShapes = Shapes(
    extraSmall = GoalyShapes.xs,
    small = GoalyShapes.sm,
    medium = GoalyShapes.md,
    large = GoalyShapes.lg,
    extraLarge = GoalyShapes.xl,
)
