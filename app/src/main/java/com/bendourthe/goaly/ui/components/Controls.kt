package com.bendourthe.goaly.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.ui.theme.GoalyMotion
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyTheme
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import com.bendourthe.goaly.ui.theme.LocalReduceMotion

/** lumifold KindChips pattern: a Level 2 track with an inverse-surface pill on the selected option. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalGoalyHaptics.current
    Row(
        modifier = modifier
            .clip(GoalyShapes.pill)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, LocalGoalyColors.current.hairline, GoalyShapes.pill)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(GoalyShapes.pill)
                    .background(if (selected) MaterialTheme.colorScheme.inverseSurface else Color.Transparent)
                    .selectable(selected = selected, enabled = enabled, role = Role.Tab) {
                        if (!selected) {
                            haptics.tick()
                            onSelect(index)
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        selected -> MaterialTheme.colorScheme.inverseOnSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

/** Telemetry text in the monospace tabular style. */
@Composable
fun MonoText(text: String, modifier: Modifier = Modifier, style: TextStyle = GoalyType.metric, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(text = text, modifier = modifier, style = style, color = color)
}

/** Status shown as a hairline-outlined pill tinted by [tint]; never a filled block. */
@Composable
fun StatusPill(label: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = GoalyShapes.pill,
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** A segmented step bar for wizards; the filled part animates with the arc spring. */
@Composable
fun StepProgressBar(current: Int, total: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val fraction by animateFloatAsState(
        targetValue = if (total <= 0) 0f else (current.toFloat() / total).coerceIn(0f, 1f),
        animationSpec = GoalyMotion.arcSpring(LocalReduceMotion.current),
        label = "stepProgress",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(GoalyShapes.pill)
            .background(LocalGoalyColors.current.mutedGrid),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(GoalyShapes.pill).background(color))
    }
}

/** An intentional placeholder: what the area will hold and when it arrives. */
@Composable
fun PlaceholderPanel(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    release: String,
    modifier: Modifier = Modifier,
) {
    GoalyCard(modifier = modifier.fillMaxWidth()) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        StatusPill(stringResource(R.string.placeholder_arrives_in, release), LocalGoalyColors.current.shieldRing)
    }
}

/** Minus and plus buttons around a monospace value. */
@Composable
fun Counter(value: Int, onValueChange: (Int) -> Unit, range: IntRange, modifier: Modifier = Modifier) {
    val haptics = LocalGoalyHaptics.current
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { haptics.tick(); onValueChange(value - 1) }, enabled = value > range.first) {
            Icon(painterResource(R.drawable.ic_remove), contentDescription = stringResource(R.string.counter_decrease))
        }
        MonoText(value.toString(), modifier = Modifier.widthIn(min = 32.dp), style = GoalyType.metric.copy(textAlign = TextAlign.Center))
        IconButton(onClick = { haptics.tick(); onValueChange(value + 1) }, enabled = value < range.last) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.counter_increase))
        }
    }
}

@Preview(name = "Controls dark", backgroundColor = 0xFF0A0C0F, showBackground = true)
@Composable
private fun ControlsDarkPreview() = GoalyTheme(ThemeMode.DARK) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SegmentedControl(listOf("System", "Light", "Dark"), selectedIndex = 2, onSelect = {})
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill("Target", Color(0xFF5FA682))
            StatusPill("Floor shield", Color(0xFFB4BECC))
            StatusPill("In progress", Color(0xFF8A93A2))
        }
        StepProgressBar(current = 2, total = 4)
        Counter(value = 3, onValueChange = {}, range = 1..14)
    }
}

@Preview(name = "Controls light", backgroundColor = 0xFFF6F5F2, showBackground = true)
@Composable
private fun ControlsLightPreview() = GoalyTheme(ThemeMode.LIGHT) {
    Column(Modifier.padding(16.dp).width(320.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SegmentedControl(listOf("System", "Light", "Dark"), selectedIndex = 1, onSelect = {})
        StatusPill("Target", Color(0xFF3D805E))
    }
}

/** Clickable row helper used by pickers; exposes the selected state to accessibility. */
internal fun Modifier.selectedSemantics(selected: Boolean, label: String): Modifier =
    semantics { if (selected) contentDescription = label }

/** A tap target that reports [role] to accessibility services. */
internal fun Modifier.tapTarget(role: Role, onClick: () -> Unit): Modifier = clickable(role = role, onClick = onClick)
