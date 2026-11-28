package com.floatingteleprompter.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.floatingteleprompter.R

/** A rough duration: "~30 s" (rounded up to 5 s) below a minute, "~2 min" from there on. */
@Composable
fun estimatedDuration(seconds: Int): String =
    if (seconds < 60) {
        stringResource(R.string.duration_seconds, ((seconds + 4) / 5 * 5).coerceAtLeast(5))
    } else {
        stringResource(R.string.duration_minutes, (seconds + 30) / 60)
    }
