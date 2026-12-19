package com.example.ui.security

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.security.AppLockManager
import com.example.ui.theme.LocalBlackExtendedColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen 4-digit passcode keypad overlay used for both unlocking the app and
 * configuring/verifying a passcode in Privacy & Security.
 */
@Composable
fun AppLockScreen(
    title: String = "Enter Passcode",
    subtitle: String = "BLACK MESSENGER is locked",
    errorMessage: String? = null,
    showDismissButton: Boolean = false,
    onDismiss: () -> Unit = {},
    onPinComplete: suspend (String) -> Boolean
) {
    val ext = LocalBlackExtendedColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var enteredPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    val activeError = localError ?: errorMessage

    LaunchedEffect(enteredPin) {
        if (enteredPin.length == AppLockManager.PASSCODE_LENGTH && !isVerifying) {
            isVerifying = true
            val ok = onPinComplete(enteredPin)
            if (!ok) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                localError = errorMessage ?: "Incorrect passcode. Try again."
                delay(280L)
                enteredPin = ""
            } else {
                localError = null
                enteredPin = ""
            }
            isVerifying = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.voidBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("app_lock_screen"),
        contentAlignment = Alignment.Center
    ) {
        if (showDismissButton) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("app_lock_close_btn")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = ext.subtleText)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            BlackMonolithMark(size = 56.dp, accent = ext.cyanAccent)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = activeError ?: subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (activeError != null) ext.danger else ext.subtleText,
                    textAlign = TextAlign.Center
                )
            }

            // 4-dot passcode indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("app_lock_dots")
            ) {
                repeat(AppLockManager.PASSCODE_LENGTH) { index ->
                    val filled = index < enteredPin.length
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            activeError != null -> ext.danger
                            filled -> ext.cyanAccent
                            else -> ext.cardBorder
                        },
                        label = "pin_dot_$index"
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled || activeError != null) dotColor else ext.cardSurface)
                            .then(
                                if (!filled && activeError == null) {
                                    Modifier.background(ext.cardSurface, CircleShape)
                                } else Modifier
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "DEL")
            )

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(modifier = Modifier.size(68.dp))
                                "DEL" -> {
                                    Surface(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .minimumInteractiveComponentSize()
                                            .clickable(enabled = enteredPin.isNotEmpty() && !isVerifying) {
                                                enteredPin = enteredPin.dropLast(1)
                                                localError = null
                                            }
                                            .testTag("app_lock_key_del"),
                                        shape = CircleShape,
                                        color = ext.cardSurface,
                                        border = BorderStroke(1.dp, ext.cardBorder)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Delete digit",
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Surface(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .minimumInteractiveComponentSize()
                                            .clickable(enabled = !isVerifying && enteredPin.length < AppLockManager.PASSCODE_LENGTH) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                localError = null
                                                scope.launch {
                                                    enteredPin += key
                                                }
                                            }
                                            .testTag("app_lock_key_$key"),
                                        shape = CircleShape,
                                        color = ext.cardSurface,
                                        border = BorderStroke(1.dp, ext.cardBorder)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = key,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
