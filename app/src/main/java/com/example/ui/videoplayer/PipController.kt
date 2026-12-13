package com.example.ui.videoplayer

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

@Immutable
data class PipHostActions(
    val isInPipMode: Boolean = false,
    val enterPip: (aspectWidth: Int, aspectHeight: Int) -> Boolean = { _, _ -> false }
)

val LocalPipHostActions = staticCompositionLocalOf { PipHostActions() }
