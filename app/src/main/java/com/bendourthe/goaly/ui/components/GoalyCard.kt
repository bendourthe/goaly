package com.bendourthe.goaly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyTheme
import com.bendourthe.goaly.ui.theme.LocalGoalyColors

/**
 * The base card: Surface Level 1 with a 1dp hairline and no elevation (depth is tonal only).
 * Clickable when [onClick] is given.
 */
@Composable
fun GoalyCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = GoalyShapes.lg,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(1.dp, LocalGoalyColors.current.hairline)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, border = border, tonalElevation = 0.dp, shadowElevation = 0.dp) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(modifier = modifier, shape = shape, color = color, border = border, tonalElevation = 0.dp, shadowElevation = 0.dp) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

@Preview(name = "Card dark", backgroundColor = 0xFF0A0C0F, showBackground = true)
@Composable
private fun GoalyCardDarkPreview() = GoalyTheme(ThemeMode.DARK) {
    GoalyCard(Modifier.padding(16.dp)) {
        Text("Movement", style = MaterialTheme.typography.titleMedium)
        Text("2 of 3 sessions", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(name = "Card light", backgroundColor = 0xFFF6F5F2, showBackground = true)
@Composable
private fun GoalyCardLightPreview() = GoalyTheme(ThemeMode.LIGHT) {
    GoalyCard(Modifier.padding(16.dp)) {
        Text("Movement", style = MaterialTheme.typography.titleMedium)
        Text("2 of 3 sessions", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
