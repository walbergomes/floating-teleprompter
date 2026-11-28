package com.floatingteleprompter.ui.scripts

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.floatingteleprompter.R
import kotlinx.coroutines.launch

/** How the teleprompter is shown. */
enum class StartMode {
    /** Over the camera app, to record with this phone. */
    FloatingWindow,

    /** On the whole screen of this phone, while another camera records. */
    FullScreen,
}

/** Asked every time the teleprompter starts, from the script list or the editor. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartModeSheet(onSelect: (StartMode) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // The sheet slides away before the teleprompter takes over the screen.
    val select = { mode: StartMode ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            onSelect(mode)
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            text = stringResource(R.string.start_mode_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        StartModeOption(
            iconRes = R.drawable.ic_floating_window,
            title = stringResource(R.string.start_mode_floating),
            description = stringResource(R.string.start_mode_floating_description),
            onClick = { select(StartMode.FloatingWindow) },
        )
        StartModeOption(
            iconRes = R.drawable.ic_fullscreen,
            title = stringResource(R.string.start_mode_fullscreen),
            description = stringResource(R.string.start_mode_fullscreen_description),
            onClick = { select(StartMode.FullScreen) },
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StartModeOption(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        leadingContent = {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
    )
}
