package com.floatingteleprompter.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floatingteleprompter.R
import com.floatingteleprompter.permissions.openNotificationSettings
import com.floatingteleprompter.permissions.openOverlayPermissionSettings
import com.floatingteleprompter.ui.theme.TeleprompterTheme

@Composable
fun OnboardingScreen(
    onContinue: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        // After a second denial the system stops showing the prompt and the rationale flag turns false.
        val canAskAgain = activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        viewModel.onNotificationPermissionResult(granted = granted, canAskAgain = canAskAgain)
    }

    OnboardingContent(
        uiState = uiState,
        onRequestOverlay = { context.openOverlayPermissionSettings() },
        onRequestNotifications = {
            when (uiState.notificationStatus) {
                NotificationStatus.Requestable ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                NotificationStatus.Blocked -> context.openNotificationSettings()
                NotificationStatus.Enabled -> Unit
            }
        },
        onContinue = onContinue,
    )
}

@Composable
fun OnboardingContent(
    uiState: OnboardingUiState,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        bottomBar = {
            Box(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Button(
                    onClick = onContinue,
                    enabled = uiState.canContinue,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_continue))
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(R.string.onboarding_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PermissionCard(
                title = stringResource(R.string.permission_overlay_title),
                badge = stringResource(R.string.permission_required),
                description = stringResource(R.string.permission_overlay_description),
                hint = stringResource(R.string.permission_overlay_hint),
                granted = uiState.overlayGranted,
                actionLabel = stringResource(R.string.action_allow),
                onAction = onRequestOverlay,
            )
            PermissionCard(
                title = stringResource(R.string.permission_notifications_title),
                badge = stringResource(R.string.permission_recommended),
                description = stringResource(R.string.permission_notifications_description),
                hint = if (uiState.notificationStatus == NotificationStatus.Blocked) {
                    stringResource(R.string.permission_notifications_blocked_hint)
                } else {
                    null
                },
                granted = uiState.notificationStatus == NotificationStatus.Enabled,
                actionLabel = stringResource(
                    if (uiState.notificationStatus == NotificationStatus.Blocked) {
                        R.string.action_open_settings
                    } else {
                        R.string.action_allow
                    },
                ),
                onAction = onRequestNotifications,
            )
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    badge: String,
    description: String,
    hint: String?,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (granted) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.permission_granted),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                if (hint != null) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingPreview() {
    TeleprompterTheme(dynamicColor = false) {
        OnboardingContent(
            uiState = OnboardingUiState(overlayGranted = true, notificationStatus = NotificationStatus.Requestable),
            onRequestOverlay = {},
            onRequestNotifications = {},
            onContinue = {},
        )
    }
}
