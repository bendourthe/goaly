package com.bendourthe.goaly.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.SegmentedControl
import com.bendourthe.goaly.ui.data.DataDialogs
import com.bendourthe.goaly.ui.data.readUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** File types accepted from the picker; many providers label .json files loosely. */
val GOALY_FILE_TYPES = arrayOf("application/json", "application/octet-stream", "text/plain")

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onBuild: () -> Unit,
    onTemplates: () -> Unit,
    onFinished: () -> Unit,
) {
    val weekStart by viewModel.weekStart.collectAsStateWithLifecycle()
    val data by viewModel.data.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) { viewModel.finished.collect { onFinished() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) { readUri(context, uri) }
                if (bytes != null) viewModel.openFile(bytes) else viewModel.unreadable()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground),
            modifier = Modifier.size(72.dp),
        )
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)
        Text(stringResource(R.string.onboarding_tagline), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))

        Text(stringResource(R.string.onboarding_week_start), style = MaterialTheme.typography.bodyLarge)
        val starts = WeekStart.entries
        SegmentedControl(
            options = listOf(stringResource(R.string.week_start_monday), stringResource(R.string.week_start_sunday)),
            selectedIndex = starts.indexOf(weekStart),
            onSelect = { viewModel.setWeekStart(starts[it]) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))

        ChoiceCard(R.drawable.ic_edit, R.string.onboarding_build_title, R.string.onboarding_build_body, onBuild)
        ChoiceCard(R.drawable.ic_nav_goals_outlined, R.string.onboarding_template_title, R.string.onboarding_template_body, onTemplates)
        ChoiceCard(R.drawable.ic_archive, R.string.onboarding_import_title, R.string.onboarding_import_body) { picker.launch(GOALY_FILE_TYPES) }
    }

    DataDialogs(state = data, onConfirmRestore = viewModel::confirmRestore, onDismiss = viewModel::dismiss)
}

@Composable
private fun ChoiceCard(icon: Int, title: Int, body: Int, onClick: () -> Unit) {
    GoalyCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
