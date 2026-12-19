package com.example.core.designsystem

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset

/**
 * Shared motion specs for Telegram chat lists so enter, exit, and reorder transitions
 * feel cohesive across the unified Home feed and secondary ChatList screen.
 */
object ChatListMotion {
    val itemFadeInSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = 220,
        easing = FastOutSlowInEasing
    )

    val itemPlacementSpec: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    val itemFadeOutSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = 160,
        easing = FastOutSlowInEasing
    )

    val chipRowEnter: EnterTransition =
        expandVertically(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
            fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))

    val chipRowExit: ExitTransition =
        shrinkVertically(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
            fadeOut(animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing))

    val actionIconEnter: EnterTransition =
        fadeIn(animationSpec = tween(durationMillis = 150)) +
            scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))

    val actionIconExit: ExitTransition =
        fadeOut(animationSpec = tween(durationMillis = 120)) +
            scaleOut(targetScale = 0.8f, animationSpec = tween(durationMillis = 120))
}

fun LazyItemScope.animateChatListItem(
    modifier: Modifier = Modifier,
    animatePlacement: Boolean = true
): Modifier =
    modifier.animateItem(
        fadeInSpec = ChatListMotion.itemFadeInSpec,
        placementSpec = if (animatePlacement) ChatListMotion.itemPlacementSpec else null,
        fadeOutSpec = ChatListMotion.itemFadeOutSpec
    )
