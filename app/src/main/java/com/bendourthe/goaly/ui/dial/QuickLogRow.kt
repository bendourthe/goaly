package com.bendourthe.goaly.ui.dial

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.usecase.DueItem
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import com.bendourthe.goaly.ui.theme.accentColor

/** Today's due inputs as one-tap chips; long-press offers the minimum (floor) version. */
@Composable
fun QuickLogRow(items: List<DueItem>, onLog: (Long, LogKind) -> Unit, modifier: Modifier = Modifier) {
    if (items.isEmpty()) {
        Text(stringResource(R.string.dial_nothing_due), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
        return
    }
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 0.dp)) {
        items(items, key = { it.metricId }) { item -> QuickLogChip(item, onLog) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickLogChip(item: DueItem, onLog: (Long, LogKind) -> Unit) {
    val haptics = LocalGoalyHaptics.current
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(GoalyShapes.pill)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, LocalGoalyColors.current.hairline, GoalyShapes.pill)
                .combinedClickable(
                    role = Role.Button,
                    onClick = { haptics.tick(); onLog(item.metricId, LogKind.COMPLETED) },
                    onLongClick = { haptics.dragStart(); menu = true },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(GoalyShapes.pill).background(accentColor(item.accentKey)))
            Spacer(Modifier.width(8.dp))
            Text(item.title, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(8.dp))
            MonoText(stringResource(R.string.goals_week_progress, item.progress, item.goal), style = GoalyType.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.dial_log_minimum)) },
                onClick = { menu = false; haptics.tick(); onLog(item.metricId, LogKind.FLOOR_VERSION) },
            )
        }
    }
}
