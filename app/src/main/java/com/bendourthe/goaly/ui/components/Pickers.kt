package com.bendourthe.goaly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.ui.theme.AccentPalette
import com.bendourthe.goaly.ui.theme.CategoryIcons
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import com.bendourthe.goaly.ui.theme.accentColor

/** Eight accent swatches; the selected one gets a 2dp ring and a check mark. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentSwatchPicker(selected: AccentKey, onSelect: (AccentKey) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalGoalyHaptics.current
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AccentKey.entries.forEach { key ->
            val isSelected = key == selected
            val color = accentColor(key)
            val label = stringResource(AccentPalette.accent(key).label)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(GoalyShapes.pill)
                    .border(2.dp, if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent, GoalyShapes.pill)
                    .selectable(selected = isSelected, role = Role.RadioButton) { haptics.tick(); onSelect(key) }
                    .selectedSemantics(true, label),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(32.dp).clip(GoalyShapes.pill).background(color), contentAlignment = Alignment.Center) {
                    if (isSelected) {
                        Icon(painterResource(R.drawable.ic_check), contentDescription = stringResource(R.string.cd_selected), tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/** A grid of the shipped category icons; the selected one sits on a Level 2 tile with an accent outline. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPicker(selected: String, accent: AccentKey, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalGoalyHaptics.current
    val accentTint = accentColor(accent)
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CategoryIcons.keys.forEach { key ->
            val isSelected = key == selected
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(GoalyShapes.md)
                    .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
                    .border(1.dp, if (isSelected) accentTint else LocalGoalyColors.current.hairline, GoalyShapes.md)
                    .selectable(selected = isSelected, role = Role.RadioButton) { haptics.tick(); onSelect(key) }
                    .selectedSemantics(true, key),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(CategoryIcons.drawable(key)),
                    contentDescription = null,
                    tint = if (isSelected) accentTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** A flat top bar on the canvas color with an optional back button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalyTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    CenterAlignedTopAppBar(
        modifier = modifier,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.action_back))
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}
