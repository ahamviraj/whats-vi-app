package com.ahamviraj.whatsapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Lightweight, dependency-free motion and gesture helpers shared across the UI.
 * Everything here is pure Compose/AndroidX and only affects draw-phase transforms
 * (graphicsLayer) so that layout, clicks and accessibility stay untouched.
 */

@Stable
class MotionHaptics internal constructor(
    private val feedback: HapticFeedback
) {
    /** Very light tick for thresholds, selections and gesture confirmations. */
    fun tick() {
        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /** Slightly stronger confirmation for long-press style actions. */
    fun press() {
        feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@Composable
fun rememberMotionHaptics(): MotionHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { MotionHaptics(feedback) }
}

/**
 * Subtle press-down scale feedback. Observes pointer events without consuming them,
 * so it can be layered on top of clickable / combinedClickable / Surface(onClick).
 */
@Composable
fun Modifier.pressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed = remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed.value && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )
    return this
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                pressed.value = true
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if ((change.position - down.position).getDistance() >
                            viewConfiguration.touchSlop * 1.5f
                        ) {
                            break
                        }
                    }
                } finally {
                    pressed.value = false
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Gentle appear animation (fade + optional scale/slide) played once when the
 * composable first enters composition. Ideal for dialogs, cards and list items.
 */
@Composable
fun Modifier.enterAppear(
    scaleFrom: Float = 0.94f,
    slideYFrom: Dp = 14.dp,
    durationMillis: Int = 260,
    delayMillis: Int = 0
): Modifier {
    val slidePx = with(LocalDensity.current) { slideYFrom.toPx() }
    var appeared by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(
            durationMillis = durationMillis,
            delayMillis = delayMillis,
            easing = FastOutSlowInEasing
        ),
        label = "enterAppear"
    )
    LaunchedEffect(Unit) {
        appeared = true
    }
    return this.graphicsLayer {
        alpha = progress
        val scale = scaleFrom + (1f - scaleFrom) * progress
        scaleX = scale
        scaleY = scale
        translationY = (1f - progress) * slidePx
    }
}

// ---------------------------------------------------------------------------
// Swipe-to-reply (horizontal, rightwards)
// ---------------------------------------------------------------------------

@Stable
class SwipeToReplyState internal constructor() {
    internal val offset = Animatable(0f)
    internal var thresholdPx = 0f
    internal var maxPx = 0f

    /** 0f..1f progress toward the reply threshold, safe to read in graphicsLayer. */
    val progress: Float
        get() = if (thresholdPx <= 0f) 0f else (offset.value / thresholdPx).coerceIn(0f, 1f)
}

@Composable
fun rememberSwipeToReplyState(): SwipeToReplyState = remember { SwipeToReplyState() }

/**
 * Horizontal swipe-to-reply. Only engages after the horizontal touch slop is crossed,
 * so vertical scrolling in a LazyColumn keeps working normally. Applies the horizontal
 * translation itself; read [SwipeToReplyState.progress] for hint visuals.
 */
@Composable
fun Modifier.swipeToReply(
    state: SwipeToReplyState,
    enabled: Boolean = true,
    threshold: Dp = 56.dp,
    direction: Float = 1f,
    onReply: () -> Unit
): Modifier {
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    val haptics = rememberMotionHaptics()
    val currentOnReply by rememberUpdatedState(onReply)
    val scope = rememberCoroutineScope()
    val sign = if (direction < 0f) -1f else 1f
    state.thresholdPx = thresholdPx
    state.maxPx = thresholdPx * 1.5f
    return this
        .graphicsLayer { translationX = state.offset.value * sign }
        .pointerInput(enabled, thresholdPx, sign) {
            if (!enabled) return@pointerInput
            detectHorizontalDragGestures(
                onDragStart = {
                    scope.launch { state.offset.stop() }
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    scope.launch {
                        state.offset.snapTo(
                            (state.offset.value + dragAmount * sign).coerceIn(0f, state.maxPx)
                        )
                    }
                },
                onDragEnd = {
                    if (state.offset.value >= state.thresholdPx) {
                        haptics.tick()
                        currentOnReply()
                    }
                    scope.launch {
                        state.offset.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f)
                        )
                    }
                },
                onDragCancel = {
                    scope.launch {
                        state.offset.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f)
                        )
                    }
                }
            )
        }
}

// ---------------------------------------------------------------------------
// Horizontal tab swipe (left/right)
// ---------------------------------------------------------------------------

/**
 * Swipe left to advance to the next tab and right to return to the previous one.
 * Engages only after the horizontal touch slop, so vertical list scrolling stays
 * intact; horizontally scrollable children (chips, status rows) keep priority.
 */
@Composable
fun Modifier.tabSwipe(
    enabled: Boolean = true,
    threshold: Dp = 56.dp,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
): Modifier {
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    val haptics = rememberMotionHaptics()
    val currentOnSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val currentOnSwipeRight by rememberUpdatedState(onSwipeRight)
    val scope = rememberCoroutineScope()
    val state = remember { Animatable(0f) }
    val maxPx = thresholdPx * 1.3f
    return this
        .graphicsLayer { translationX = state.value }
        .pointerInput(enabled, thresholdPx) {
            if (!enabled) return@pointerInput
            detectHorizontalDragGestures(
                onDragStart = {
                    scope.launch { state.stop() }
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    scope.launch {
                        state.snapTo((state.value + dragAmount * 0.55f).coerceIn(-maxPx, maxPx))
                    }
                },
                onDragEnd = {
                    val total = state.value
                    when {
                        total <= -thresholdPx -> {
                            haptics.tick()
                            currentOnSwipeLeft()
                        }
                        total >= thresholdPx -> {
                            haptics.tick()
                            currentOnSwipeRight()
                        }
                    }
                    scope.launch {
                        state.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.76f, stiffness = 480f)
                        )
                    }
                },
                onDragCancel = {
                    scope.launch {
                        state.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.76f, stiffness = 480f)
                        )
                    }
                }
            )
        }
}

// ---------------------------------------------------------------------------
// Swipe-down-to-dismiss (vertical, downwards)
// ---------------------------------------------------------------------------

@Stable
class SwipeDismissState internal constructor() {
    internal val offset = Animatable(0f)
    internal var thresholdPx = 0f

    /** 0f..1f progress over twice the dismiss threshold. */
    val progress: Float
        get() = if (thresholdPx <= 0f) 0f else (offset.value / (thresholdPx * 2f)).coerceIn(0f, 1f)
}

@Composable
fun rememberSwipeDismissState(): SwipeDismissState = remember { SwipeDismissState() }

/**
 * Drag downward to dismiss a dialog card / overlay. Translates, scales down and fades
 * the element while dragging, springs back if released early, and calls [onDismiss]
 * once the exit animation has finished.
 */
@Composable
fun Modifier.swipeDownToDismiss(
    state: SwipeDismissState,
    enabled: Boolean = true,
    threshold: Dp = 96.dp,
    dismissAlpha: Float = 0.2f,
    dismissScale: Float = 0.92f,
    onDismiss: () -> Unit
): Modifier {
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    val haptics = rememberMotionHaptics()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val scope = rememberCoroutineScope()
    state.thresholdPx = thresholdPx
    return this
        .graphicsLayer {
            val p = state.progress
            translationY = state.offset.value
            alpha = 1f - p * (1f - dismissAlpha)
            val s = 1f - p * (1f - dismissScale)
            scaleX = s
            scaleY = s
        }
        .pointerInput(enabled, thresholdPx) {
            if (!enabled) return@pointerInput
            detectVerticalDragGestures(
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    scope.launch {
                        state.offset.snapTo((state.offset.value + dragAmount).coerceAtLeast(0f))
                    }
                },
                onDragEnd = {
                    if (state.offset.value >= state.thresholdPx) {
                        haptics.tick()
                        scope.launch {
                            state.offset.animateTo(
                                targetValue = state.thresholdPx * 3f,
                                animationSpec = tween(
                                    durationMillis = 170,
                                    easing = FastOutLinearInEasing
                                )
                            )
                            currentOnDismiss()
                        }
                    } else {
                        scope.launch {
                            state.offset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f)
                            )
                        }
                    }
                },
                onDragCancel = {
                    scope.launch {
                        state.offset.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f)
                        )
                    }
                }
            )
        }
}
