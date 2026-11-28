package com.floatingteleprompter.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.permissions.openNotificationSettings
import com.floatingteleprompter.permissions.openOverlayPermissionSettings
import com.floatingteleprompter.scroll.ScrollEngine
import com.floatingteleprompter.teleprompter.mirroredIf
import com.floatingteleprompter.teleprompter.teleprompterBackground
import com.floatingteleprompter.teleprompter.teleprompterTextStyle
import com.floatingteleprompter.ui.format.speedMultiplier
import com.floatingteleprompter.ui.theme.TeleprompterTheme
import kotlin.math.roundToInt

/** Text colors offered for the script; high-contrast tones that read well over a dark background. */
private val TEXT_COLORS = listOf(
    TextColorOption(0xFFFFFFFF.toInt(), R.string.color_white),
    TextColorOption(0xFFFFEB3B.toInt(), R.string.color_yellow),
    TextColorOption(0xFFA5D6A7.toInt(), R.string.color_green),
    TextColorOption(0xFF81D4FA.toInt(), R.string.color_blue),
    TextColorOption(0xFFFFCC80.toInt(), R.string.color_orange),
)

private data class TextColorOption(val argb: Int, @StringRes val name: Int)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    SettingsContent(
        uiState = uiState,
        onBack = onBack,
        onFontSizeChange = viewModel::onFontSizeChange,
        onScrollSpeedChange = viewModel::onScrollSpeedChange,
        onBackgroundOpacityChange = viewModel::onBackgroundOpacityChange,
        onCountdownChange = viewModel::onCountdownChange,
        onEditFinished = viewModel::onEditFinished,
        onTextColorSelected = viewModel::onTextColorSelected,
        onMirroredChange = viewModel::onMirroredChange,
        onOpenOverlaySettings = { context.openOverlayPermissionSettings() },
        onOpenNotificationSettings = { context.openNotificationSettings() },
        onResetWindowPosition = viewModel::onResetWindowPosition,
        onWindowPositionResetShown = viewModel::onWindowPositionResetShown,
    )
}

@Composable
fun SettingsContent(
    uiState: SettingsUiState?,
    onBack: () -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onScrollSpeedChange: (Float) -> Unit,
    onBackgroundOpacityChange: (Float) -> Unit,
    onCountdownChange: (Int) -> Unit,
    onEditFinished: () -> Unit,
    onTextColorSelected: (Int) -> Unit,
    onMirroredChange: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onResetWindowPosition: () -> Unit,
    onWindowPositionResetShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val resetMessage = stringResource(R.string.settings_window_reset_done)
    LaunchedEffect(uiState?.windowPositionReset) {
        if (uiState?.windowPositionReset == true) {
            snackbarHostState.showSnackbar(resetMessage)
            onWindowPositionResetShown()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { SettingsHeader(onBack = onBack) },
    ) { innerPadding ->
        // DataStore answers in a few ms; nothing to show until then.
        val state = uiState ?: return@Scaffold
        val preferences = state.preferences
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_section_reading))
            ReadingPreview(preferences)

            val fontRange = ReadingPreferences.FONT_SIZE_SP_RANGE
            SliderSetting(
                title = stringResource(R.string.settings_font_size),
                valueLabel = stringResource(R.string.settings_font_size_value, preferences.fontSizeSp),
                value = preferences.fontSizeSp.toFloat(),
                valueRange = fontRange.first.toFloat()..fontRange.last.toFloat(),
                steps = stepsFor(fontRange.first.toFloat(), fontRange.last.toFloat(), FONT_SIZE_STEP),
                onValueChange = { onFontSizeChange(it.roundToInt()) },
                onValueChangeFinished = onEditFinished,
            )

            val speedRange = ReadingPreferences.SCROLL_SPEED_DP_PER_SECOND_RANGE
            SliderSetting(
                title = stringResource(R.string.settings_speed),
                valueLabel = stringResource(
                    R.string.speed_multiplier,
                    speedMultiplier(preferences.scrollSpeedDpPerSecond),
                ),
                supportingText = stringResource(R.string.settings_speed_hint),
                value = preferences.scrollSpeedDpPerSecond,
                valueRange = speedRange,
                steps = stepsFor(speedRange.start, speedRange.endInclusive, SPEED_STEP),
                onValueChange = onScrollSpeedChange,
                onValueChangeFinished = onEditFinished,
            )

            TextColorSetting(
                selectedArgb = preferences.textColorArgb,
                onSelected = onTextColorSelected,
            )

            SliderSetting(
                title = stringResource(R.string.settings_background_opacity),
                valueLabel = stringResource(
                    R.string.settings_percent_value,
                    (preferences.backgroundOpacity * 100).roundToInt(),
                ),
                value = preferences.backgroundOpacity,
                valueRange = ReadingPreferences.BACKGROUND_OPACITY_RANGE,
                steps = stepsFor(0f, 1f, OPACITY_STEP),
                onValueChange = onBackgroundOpacityChange,
                onValueChangeFinished = onEditFinished,
            )

            val countdownRange = ReadingPreferences.COUNTDOWN_SECONDS_RANGE
            SliderSetting(
                title = stringResource(R.string.settings_countdown),
                valueLabel = if (preferences.countdownSeconds == 0) {
                    stringResource(R.string.settings_countdown_off)
                } else {
                    stringResource(R.string.settings_countdown_value, preferences.countdownSeconds)
                },
                value = preferences.countdownSeconds.toFloat(),
                valueRange = countdownRange.first.toFloat()..countdownRange.last.toFloat(),
                steps = stepsFor(countdownRange.first.toFloat(), countdownRange.last.toFloat(), 1f),
                onValueChange = { onCountdownChange(it.roundToInt()) },
                onValueChangeFinished = onEditFinished,
            )

            SwitchSetting(
                title = stringResource(R.string.settings_mirrored),
                supportingText = stringResource(R.string.settings_mirrored_hint),
                checked = preferences.mirrored,
                onCheckedChange = onMirroredChange,
            )

            SectionDivider()
            SectionTitle(stringResource(R.string.settings_section_permissions))
            Text(
                text = stringResource(R.string.settings_permissions_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PermissionSetting(
                title = stringResource(R.string.permission_overlay_title),
                granted = state.overlayGranted,
                onOpenSettings = onOpenOverlaySettings,
            )
            PermissionSetting(
                title = stringResource(R.string.permission_notifications_title),
                granted = state.notificationsEnabled,
                onOpenSettings = onOpenNotificationSettings,
            )

            SectionDivider()
            SectionTitle(stringResource(R.string.settings_section_window))
            Text(
                text = stringResource(R.string.settings_window_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onResetWindowPosition) {
                Text(stringResource(R.string.settings_reset_window))
            }
        }
    }
}

/** Apps can't grant or revoke these themselves, so the row shows the status and opens the system screen. */
@Composable
private fun PermissionSetting(
    title: String,
    granted: Boolean,
    onOpenSettings: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(if (granted) R.string.permission_granted else R.string.permission_disabled),
                style = MaterialTheme.typography.bodyMedium,
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        TextButton(onClick = onOpenSettings) {
            Text(stringResource(R.string.action_open_settings))
        }
    }
}

/** Same header language as the script list: back arrow, then a large title. */
@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 4.dp, bottom = 8.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.action_back),
            )
        }
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

@Composable
private fun SwitchSetting(
    title: String,
    supportingText: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The whole row toggles; the switch only shows the state.
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** Looks like the floating window, over a colorful backdrop standing in for the camera image. */
@Composable
private fun ReadingPreview(preferences: ReadingPreferences) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PREVIEW_HEIGHT)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3A6EA5), Color(0xFFE08A5B), Color(0xFF6BA368)))),
    ) {
        Text(
            text = stringResource(R.string.settings_preview_text),
            style = preferences.teleprompterTextStyle(),
            modifier = Modifier
                .fillMaxSize()
                .mirroredIf(preferences.mirrored)
                .padding(12.dp)
                .background(preferences.teleprompterBackground(), RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliderSetting(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    supportingText: String? = null,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val sliderState = rememberSliderState(value, steps, valueRange)
        // The shown value comes from the ViewModel (stored preferences or the draft being dragged).
        LaunchedEffect(value) { sliderState.value = value }
        Slider(
            state = sliderState,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
        )
    }
}

@Composable
private fun TextColorSetting(selectedArgb: Int, onSelected: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.settings_text_color),
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TEXT_COLORS.forEach { option ->
                val isSelected = option.argb == selectedArgb
                val name = stringResource(option.name)
                Box(
                    modifier = Modifier
                        .size(SWATCH_SIZE)
                        .clip(CircleShape)
                        .background(Color(option.argb))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape,
                        )
                        .clickable(role = Role.RadioButton) { onSelected(option.argb) }
                        .semantics {
                            contentDescription = name
                            selected = isSelected
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = Color.Black,
                        )
                    }
                }
            }
        }
    }
}

/** Slider `steps` = number of stops between the two ends. */
private fun stepsFor(start: Float, end: Float, step: Float): Int = ((end - start) / step).roundToInt() - 1

private const val FONT_SIZE_STEP = 2f
private const val SPEED_STEP = ScrollEngine.SPEED_STEP_DP_PER_SECOND
private const val OPACITY_STEP = 0.05f
private val PREVIEW_HEIGHT = 160.dp
private val SWATCH_SIZE = 40.dp

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun SettingsPreview() {
    TeleprompterTheme(dynamicColor = false) {
        SettingsContent(
            uiState = SettingsUiState(
                preferences = ReadingPreferences(),
                overlayGranted = true,
                notificationsEnabled = false,
            ),
            onBack = {},
            onFontSizeChange = {},
            onScrollSpeedChange = {},
            onBackgroundOpacityChange = {},
            onCountdownChange = {},
            onEditFinished = {},
            onTextColorSelected = {},
            onMirroredChange = {},
            onOpenOverlaySettings = {},
            onOpenNotificationSettings = {},
            onResetWindowPosition = {},
            onWindowPositionResetShown = {},
        )
    }
}
