package com.ahamviraj.whatsapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch

private const val DOUBLE_TAP_IMAGE_ZOOM = 2.5f

private fun clampZoomOffset(
    offset: Offset,
    scale: Float,
    containerSize: IntSize,
    image: ImageBitmap,
    contentScale: ContentScale
): Offset {
    if (scale <= 1.001f || containerSize.width <= 0 || containerSize.height <= 0) {
        return Offset.Zero
    }
    val boxWidth = containerSize.width.toFloat()
    val boxHeight = containerSize.height.toFloat()
    val bitmapWidth = image.width.toFloat().coerceAtLeast(1f)
    val bitmapHeight = image.height.toFloat().coerceAtLeast(1f)
    val fit = when (contentScale) {
        ContentScale.Crop -> maxOf(boxWidth / bitmapWidth, boxHeight / bitmapHeight)
        else -> minOf(boxWidth / bitmapWidth, boxHeight / bitmapHeight)
    }
    val drawnWidth = bitmapWidth * fit
    val drawnHeight = bitmapHeight * fit
    val maxX = ((scale - 1f) * drawnWidth / 2f).coerceAtLeast(0f)
    val maxY = ((scale - 1f) * drawnHeight / 2f).coerceAtLeast(0f)
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY)
    )
}

@Composable
internal fun ZoomableImage(
    bitmap: ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    maxZoom: Float = 4f,
    onTap: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val zoom = remember(bitmap) { Animatable(1f) }
    val pan = remember(bitmap) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val currentOnTap by rememberUpdatedState(onTap)
    val safeMaxZoom = maxZoom.coerceAtLeast(1f)
    val doubleTapZoom = DOUBLE_TAP_IMAGE_ZOOM.coerceAtMost(safeMaxZoom)

    val zoomSpring = remember {
        spring<Float>(dampingRatio = 0.8f, stiffness = 420f)
    }
    val panSpring = remember {
        spring<Offset>(dampingRatio = 0.8f, stiffness = 420f)
    }

    Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
            .onSizeChanged { containerSize = it }
            .pointerInput(bitmap, contentScale, safeMaxZoom) {
                var lastTapTime = 0L
                var lastTapPosition = Offset.Zero
                val doubleTapSlop = viewConfiguration.touchSlop * 2f
                val doubleTapWindow = viewConfiguration.doubleTapTimeoutMillis + 80L
                var liveZoom = 1f
                var livePan = Offset.Zero

                fun pushZoom(value: Float) {
                    liveZoom = value
                    scope.launch { zoom.snapTo(value) }
                }

                fun pushPan(value: Offset) {
                    livePan = value
                    scope.launch { pan.snapTo(value) }
                }

                fun resetZoomAnimated() {
                    liveZoom = 1f
                    livePan = Offset.Zero
                    scope.launch {
                        launch { zoom.animateTo(1f, zoomSpring) }
                        pan.animateTo(Offset.Zero, panSpring)
                    }
                }

                fun zoomAnimated(targetScale: Float, targetOffset: Offset) {
                    liveZoom = targetScale
                    livePan = targetOffset
                    scope.launch {
                        launch { zoom.animateTo(targetScale, zoomSpring) }
                        pan.animateTo(targetOffset, panSpring)
                    }
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTime = down.uptimeMillis
                    liveZoom = zoom.value
                    livePan = pan.value
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size > 1) {
                            moved = true
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val oldScale = liveZoom
                            val newScale = (oldScale * zoomChange)
                                .coerceIn(1f, safeMaxZoom)
                            if (newScale <= 1.0001f) {
                                if (liveZoom != 1f) pushZoom(1f)
                                if (livePan != Offset.Zero) pushPan(Offset.Zero)
                            } else {
                                val center = Offset(
                                    size.width / 2f,
                                    size.height / 2f
                                )
                                val hasCentroid =
                                    !centroid.x.isNaN() && !centroid.y.isNaN()
                                val c = if (hasCentroid) centroid - center else Offset.Zero
                                val ratio = newScale / oldScale
                                val candidate = (livePan - c) * ratio + c + panChange
                                pushZoom(newScale)
                                pushPan(
                                    clampZoomOffset(
                                        offset = candidate,
                                        scale = newScale,
                                        containerSize = containerSize,
                                        image = bitmap,
                                        contentScale = contentScale
                                    )
                                )
                            }
                            event.changes.forEach { it.consume() }
                        } else {
                            val change = pressed.first()
                            val delta = change.positionChange()
                            if (!moved) {
                                moved = (change.position - down.position)
                                    .getDistance() > viewConfiguration.touchSlop
                            }
                            if (moved && liveZoom > 1.0001f) {
                                pushPan(
                                    clampZoomOffset(
                                        offset = livePan + delta,
                                        scale = liveZoom,
                                        containerSize = containerSize,
                                        image = bitmap,
                                        contentScale = contentScale
                                    )
                                )
                                change.consume()
                            }
                        }
                    }
                    if (!moved) {
                        val isDoubleTap =
                            downTime - lastTapTime in 0..doubleTapWindow &&
                                (down.position - lastTapPosition)
                                    .getDistance() <= doubleTapSlop
                        if (isDoubleTap) {
                            lastTapTime = 0L
                            if (liveZoom > 1.01f) {
                                resetZoomAnimated()
                            } else {
                                val center = Offset(
                                    size.width / 2f,
                                    size.height / 2f
                                )
                                val c = down.position - center
                                val targetOffset = clampZoomOffset(
                                    offset = c * (1f - doubleTapZoom),
                                    scale = doubleTapZoom,
                                    containerSize = containerSize,
                                    image = bitmap,
                                    contentScale = contentScale
                                )
                                zoomAnimated(doubleTapZoom, targetOffset)
                            }
                        } else {
                            lastTapTime = downTime
                            lastTapPosition = down.position
                            if (liveZoom > 1.01f) {
                                resetZoomAnimated()
                            } else {
                                currentOnTap?.invoke()
                            }
                        }
                    } else {
                        lastTapTime = 0L
                        if (liveZoom <= 1.02f) {
                            resetZoomAnimated()
                        } else {
                            val clamped = clampZoomOffset(
                                offset = livePan,
                                scale = liveZoom,
                                containerSize = containerSize,
                                image = bitmap,
                                contentScale = contentScale
                            )
                            if (clamped != livePan) {
                                livePan = clamped
                                scope.launch { pan.animateTo(clamped, panSpring) }
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                scaleX = zoom.value
                scaleY = zoom.value
                translationX = pan.value.x
                translationY = pan.value.y
            }
    )
}
