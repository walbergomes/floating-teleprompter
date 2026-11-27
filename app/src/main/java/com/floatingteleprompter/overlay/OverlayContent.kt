package com.floatingteleprompter.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.ReadingPreferences

data class OverlayUiState(
    val scriptTitle: String,
    val scriptContent: String,
    val preferences: ReadingPreferences,
)

private const val LINE_HEIGHT_MULTIPLIER = 1.3f

@Composable
fun OverlayContent(
    state: OverlayUiState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preferences = state.preferences
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                color = Color.Black.copy(alpha = preferences.backgroundOpacity),
                shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
            ),
    ) {
        Text(
            text = state.scriptContent,
            color = Color(preferences.textColorArgb),
            fontSize = preferences.fontSizeSp.sp,
            lineHeight = (preferences.fontSizeSp * LINE_HEIGHT_MULTIPLIER).sp,
            modifier = Modifier
                .fillMaxSize()
                // Right padding keeps the text clear of the close button.
                .padding(start = 16.dp, top = 8.dp, end = 48.dp, bottom = 8.dp),
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.overlay_close),
                tint = Color.White,
            )
        }
    }
}

@Preview(widthDp = 400, heightDp = 180)
@Composable
private fun OverlayContentPreview() {
    OverlayContent(
        state = OverlayUiState(
            scriptTitle = "Abertura",
            scriptContent = "Fala, pessoal! Hoje eu vou mostrar como gravar lendo o roteiro sem tirar os olhos da câmera.",
            preferences = ReadingPreferences(),
        ),
        onClose = {},
    )
}
