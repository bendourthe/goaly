package com.bendourthe.goaly.ui.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.GoalyTopBar
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.components.StatusPill
import com.bendourthe.goaly.ui.theme.CategoryIcons
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import com.bendourthe.goaly.ui.theme.accentColor
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Navigation out of the Goals tab. */
data class GoalsActions(
    val onAddCategory: () -> Unit,
    val onEditCategory: (Long) -> Unit,
    val onAddMetric: (Long) -> Unit,
    val onEditMetric: (categoryId: Long, metricId: Long) -> Unit,
    val onOpenArchived: () -> Unit,
    val onOpenSettings: () -> Unit,
)

@Composable
fun GoalsScreen(viewModel: GoalsViewModel, actions: GoalsActions) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val haptics = LocalGoalyHaptics.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            when (message) {
                is GoalsMessage.CategoryArchived -> {
                    val result = snackbar.showSnackbar(resources.getString(R.string.goals_category_archived, message.name), resources.getString(R.string.action_undo))
                    if (result == SnackbarResult.ActionPerformed) {
                        haptics.reject()
                        viewModel.restoreCategory(message.id)
                    }
                }
                is GoalsMessage.MetricArchived -> {
                    val result = snackbar.showSnackbar(resources.getString(R.string.goals_metric_archived, message.title), resources.getString(R.string.action_undo))
                    if (result == SnackbarResult.ActionPerformed) {
                        haptics.reject()
                        viewModel.restoreMetric(message.id)
                    }
                }
                GoalsMessage.SaveFailed -> snackbar.showSnackbar(resources.getString(R.string.goals_save_failed))
            }
        }
    }

    Scaffold(
        topBar = {
            GoalyTopBar(stringResource(R.string.tab_goals)) {
                IconButton(onClick = actions.onOpenArchived) { Icon(painterResource(R.drawable.ic_archive), stringResource(R.string.goals_archived)) }
                IconButton(onClick = actions.onOpenSettings) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.action_settings)) }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val listState = rememberLazyListState()
        val reorderState = rememberReorderableLazyListState(listState) { from, to ->
            val rows = state.categories
            val fromIndex = rows.indexOfFirst { it.category.id == from.key }
            val toIndex = rows.indexOfFirst { it.category.id == to.key }
            if (fromIndex >= 0 && toIndex >= 0) {
                haptics.tick()
                viewModel.moveCategory(fromIndex, toIndex)
            }
        }
        var expanded by rememberSaveable { mutableStateOf(setOf<Long>()) }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.loading && state.categories.isEmpty()) {
                item(key = "empty") {
                    GoalyCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.goals_empty_title), style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.goals_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(state.categories, key = { it.category.id }) { row ->
                ReorderableItem(reorderState, key = row.category.id) { _ ->
                    CategoryCard(
                        row = row,
                        isExpanded = row.category.id in expanded,
                        onToggle = { expanded = if (row.category.id in expanded) expanded - row.category.id else expanded + row.category.id },
                        dragHandle = Modifier.draggableHandle(
                            onDragStarted = { haptics.dragStart() },
                            onDragStopped = { viewModel.commitCategoryOrder() },
                        ),
                        onEdit = { actions.onEditCategory(row.category.id) },
                        onArchive = { viewModel.archiveCategory(row.category) },
                        onAddMetric = { actions.onAddMetric(row.category.id) },
                        onEditMetric = { actions.onEditMetric(row.category.id, it.id) },
                        onArchiveMetric = viewModel::archiveMetric,
                        onMetricsSettled = { from, to ->
                            viewModel.moveMetric(row.category.id, from, to)
                            viewModel.commitMetricOrder(row.category.id)
                        },
                    )
                }
            }
            item(key = "add-category") {
                GoalyCard(Modifier.fillMaxWidth(), onClick = actions.onAddCategory, color = MaterialTheme.colorScheme.background) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.goals_add_category), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

// dragHandle is a second, deliberate modifier applied only to the drag icon.
@Suppress("ModifierParameter")
@Composable
private fun CategoryCard(
    row: CategoryRow,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    dragHandle: Modifier,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onAddMetric: () -> Unit,
    onEditMetric: (Metric) -> Unit,
    onArchiveMetric: (Metric) -> Unit,
    onMetricsSettled: (Int, Int) -> Unit,
) {
    val accent = accentColor(row.category.accentKey)
    val haptics = LocalGoalyHaptics.current
    GoalyCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = 0.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.padding(start = 12.dp).width(3.dp).height(36.dp).clip(GoalyShapes.pill).background(accent))
            Spacer(Modifier.width(12.dp))
            Icon(painterResource(CategoryIcons.drawable(row.category.iconKey)), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(row.category.name, style = MaterialTheme.typography.titleMedium)
                Text(pluralStringResource(R.plurals.goals_metric_count, row.metrics.size, row.metrics.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (row.goal > 0) MonoText(stringResource(R.string.goals_week_progress, row.progress, row.goal), style = GoalyType.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(painterResource(R.drawable.ic_drag), stringResource(R.string.action_reorder), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = dragHandle.padding(12.dp))
            OverflowMenu(
                items = listOf(
                    stringResource(R.string.action_edit) to onEdit,
                    stringResource(R.string.goals_add_metric) to onAddMetric,
                    stringResource(R.string.action_archive) to onArchive,
                ),
            )
        }
        if (isExpanded) {
            HorizontalDivider(color = LocalGoalyColors.current.hairline)
            if (row.metrics.isEmpty()) {
                Text(stringResource(R.string.goals_no_metrics), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            }
            ReorderableColumn(
                list = row.metrics,
                onSettle = onMetricsSettled,
                onMove = { haptics.tick() },
            ) { _, item, _ ->
                androidx.compose.runtime.key(item.metric.id) {
                    ReorderableItem {
                        MetricRowView(
                            row = item,
                            dragHandle = Modifier.draggableHandle(onDragStarted = { haptics.dragStart() }),
                            onEdit = { onEditMetric(item.metric) },
                            onArchive = { onArchiveMetric(item.metric) },
                        )
                    }
                }
            }
            TextButton(onClick = onAddMetric, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.goals_add_metric))
            }
        }
    }
}

@Suppress("ModifierParameter")
@Composable
private fun MetricRowView(row: MetricRow, dragHandle: Modifier, onEdit: () -> Unit, onArchive: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.metric.title, style = MaterialTheme.typography.bodyLarge)
            Text(metricSummary(row.metric), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (row.needsAttention) StatusPill(stringResource(R.string.goals_needs_attention), LocalGoalyColors.current.warning)
        Icon(painterResource(R.drawable.ic_drag), stringResource(R.string.action_reorder), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = dragHandle.padding(12.dp))
        OverflowMenu(items = listOf(stringResource(R.string.action_edit) to onEdit, stringResource(R.string.action_archive) to onArchive))
    }
}

/** "Leading input, Habit count" style one-line summary. */
@Composable
internal fun metricSummary(metric: Metric): String =
    "${stringResource(roleLabel(metric.role))}, ${stringResource(typeLabel(metric.type))}"

@Composable
internal fun OverflowMenu(items: List<Pair<String, () -> Unit>>) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.action_more), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { (label, action) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; action() })
            }
        }
    }
}
