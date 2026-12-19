package com.ahamviraj.whatsapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.ui.theme.Night
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_VIEWER_ZOOM = 4f
private const val DOUBLE_TAP_VIEWER_ZOOM = 2.5f

private fun clampViewerOffset(
    offset: Offset,
    scale: Float,
    containerSize: IntSize,
    image: ImageBitmap
): Offset {
    if (scale <= 1.001f || containerSize.width <= 0 || containerSize.height <= 0) {
        return Offset.Zero
    }
    val boxWidth = containerSize.width.toFloat()
    val boxHeight = containerSize.height.toFloat()
    val bitmapWidth = image.width.toFloat().coerceAtLeast(1f)
    val bitmapHeight = image.height.toFloat().coerceAtLeast(1f)
    val fit = minOf(boxWidth / bitmapWidth, boxHeight / bitmapHeight)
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
internal fun MediaViewerDialog(
    path: String,
    chatName: String,
    message: MessageEntity?,
    onDismiss: () -> Unit
) {
    var loaded by remember(path) { mutableStateOf(false) }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.Default) { decodeFileBitmap(path) }
        loaded = true
    }
    val image = bitmap
    val fileSize = remember(path) { File(path).length() }
    val timeLabel = if (message != null) messageTime(message.timestamp) else ""
    val caption = message?.caption?.trim()?.takeIf { it.isNotBlank() }
        ?: message?.body?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("/9j/") }
        ?: "Shared photo"

    val scope = rememberCoroutineScope()
    val appear = remember(path) { Animatable(0f) }
    val zoom = remember(path) { Animatable(1f) }
    val pan = remember(path) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val dismiss = remember(path) { Animatable(0f) }
    val dismissThresholdPx = with(LocalDensity.current) { 110.dp.toPx() }

    LaunchedEffect(path) {
        appear.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )
    }

    ConfigureStatusBars(useDarkIcons = false)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = appear.value },
            color = Night
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconTile(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        modifier = Modifier.pressScale(pressedScale = 0.9f),
                        container = Color.White.copy(alpha = 0.08f),
                        tint = Color.White,
                        size = 36.dp,
                        corner = 13.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chatName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOfNotNull(
                                message?.let { mediaLabel(it.type) },
                                timeLabel.takeIf { it.isNotBlank() }
                            ).joinToString(" · ").ifBlank { "Media" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.5f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .then(
                            if (image != null) {
                                val currentImage = image
                                Modifier.pointerInput(path, currentImage) {
                                    var lastTapTime = 0L
                                    var lastTapPosition = Offset.Zero
                                    val doubleTapSlop = viewConfiguration.touchSlop * 2f
                                    val doubleTapWindow =
                                        viewConfiguration.doubleTapTimeoutMillis + 80L
                                    val zoomSpring = spring<Float>(
                                        dampingRatio = 0.8f,
                                        stiffness = 420f
                                    )
                                    val panSpring = spring<Offset>(
                                        dampingRatio = 0.8f,
                                        stiffness = 420f
                                    )
                                    val dismissSpring = spring<Float>(
                                        dampingRatio = 0.72f,
                                        stiffness = 420f
                                    )
                                    // Live gesture values are tracked synchronously so the
                                    // transform math never depends on coroutine dispatch.
                                    var liveZoom = 1f
                                    var livePan = Offset.Zero
                                    var liveDismiss = 0f
                                    fun pushZoom(value: Float) {
                                        liveZoom = value
                                        scope.launch { zoom.snapTo(value) }
                                    }
                                    fun pushPan(value: Offset) {
                                        livePan = value
                                        scope.launch { pan.snapTo(value) }
                                    }
                                    fun pushDismiss(value: Float) {
                                        liveDismiss = value
                                        scope.launch { dismiss.snapTo(value) }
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
                                    fun settleDismissAnimated() {
                                        liveDismiss = 0f
                                        scope.launch { dismiss.animateTo(0f, dismissSpring) }
                                    }
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val downTime = down.uptimeMillis
                                        liveZoom = zoom.value
                                        livePan = pan.value
                                        liveDismiss = dismiss.value
                                        var moved = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pressed = event.changes.filter { it.pressed }
                                            if (pressed.isEmpty()) break
                                            if (pressed.size > 1) {
                                                moved = true
                                                if (liveDismiss > 0f) pushDismiss(0f)
                                                val zoomChange = event.calculateZoom()
                                                val panChange = event.calculatePan()
                                                val centroid = event.calculateCentroid(
                                                    useCurrent = false
                                                )
                                                val oldScale = liveZoom
                                                val newScale = (oldScale * zoomChange)
                                                    .coerceIn(1f, MAX_VIEWER_ZOOM)
                                                if (newScale <= 1.0001f) {
                                                    if (liveZoom != 1f) pushZoom(1f)
                                                    if (livePan != Offset.Zero) {
                                                        pushPan(Offset.Zero)
                                                    }
                                                } else {
                                                    val center = Offset(
                                                        size.width / 2f,
                                                        size.height / 2f
                                                    )
                                                    val hasCentroid =
                                                        !centroid.x.isNaN() && !centroid.y.isNaN()
                                                    val c = if (hasCentroid) {
                                                        centroid - center
                                                    } else {
                                                        Offset.Zero
                                                    }
                                                    val ratio = newScale / oldScale
                                                    val candidate =
                                                        (livePan - c) * ratio + c + panChange
                                                    pushZoom(newScale)
                                                    pushPan(
                                                        clampViewerOffset(
                                                            offset = candidate,
                                                            scale = newScale,
                                                            containerSize = size,
                                                            image = currentImage
                                                        )
                                                    )
                                                }
                                                event.changes.forEach { it.consume() }
                                            } else {
                                                val change = pressed.first()
                                                val delta = change.positionChange()
                                                if (!moved) {
                                                    moved = (change.position - down.position)
                                                        .getDistance() >
                                                        viewConfiguration.touchSlop
                                                }
                                                if (moved) {
                                                    if (liveZoom > 1.0001f) {
                                                        pushPan(
                                                            clampViewerOffset(
                                                                offset = livePan + delta,
                                                                scale = liveZoom,
                                                                containerSize = size,
                                                                image = currentImage
                                                            )
                                                        )
                                                    } else {
                                                        pushDismiss(
                                                            (liveDismiss + delta.y)
                                                                .coerceAtLeast(0f)
                                                        )
                                                    }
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
                                                    val targetOffset = clampViewerOffset(
                                                        offset = c * (1f - DOUBLE_TAP_VIEWER_ZOOM),
                                                        scale = DOUBLE_TAP_VIEWER_ZOOM,
                                                        containerSize = size,
                                                        image = currentImage
                                                    )
                                                    zoomAnimated(
                                                        DOUBLE_TAP_VIEWER_ZOOM,
                                                        targetOffset
                                                    )
                                                }
                                            } else {
                                                lastTapTime = downTime
                                                lastTapPosition = down.position
                                                if (liveDismiss > 0f) settleDismissAnimated()
                                            }
                                        } else {
                                            lastTapTime = 0L
                                            if (liveDismiss > dismissThresholdPx) {
                                                val startDismiss = liveDismiss
                                                liveDismiss = 0f
                                                scope.launch {
                                                    dismiss.animateTo(
                                                        targetValue = (size.height.toFloat() +
                                                            startDismiss)
                                                            .coerceAtLeast(
                                                                dismissThresholdPx * 3f
                                                            ),
                                                        animationSpec = tween(
                                                            durationMillis = 200,
                                                            easing = FastOutLinearInEasing
                                                        )
                                                    )
                                                    onDismiss()
                                                }
                                            } else {
                                                if (liveDismiss > 0f) settleDismissAnimated()
                                                if (liveZoom <= 1.02f) {
                                                    resetZoomAnimated()
                                                } else {
                                                    val clamped = clampViewerOffset(
                                                        offset = livePan,
                                                        scale = liveZoom,
                                                        containerSize = size,
                                                        image = currentImage
                                                    )
                                                    if (clamped != livePan) {
                                                        livePan = clamped
                                                        scope.launch {
                                                            pan.animateTo(clamped, panSpring)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        image != null -> Image(
                            bitmap = image,
                            contentDescription = "Media",
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val dismissProgress =
                                        (dismiss.value / (dismissThresholdPx * 2.5f))
                                            .coerceIn(0f, 1f)
                                    val appearScale = 0.92f + 0.08f * appear.value
                                    val shrink = 1f - 0.12f * dismissProgress
                                    scaleX = zoom.value * appearScale * shrink
                                    scaleY = zoom.value * appearScale * shrink
                                    translationX = pan.value.x
                                    translationY = pan.value.y + dismiss.value
                                    alpha = appear.value * (1f - 0.7f * dismissProgress)
                                }
                                .clip(RoundedCornerShape(26.dp)),
                            contentScale = ContentScale.Fit
                        )
                        loaded -> Text(
                            text = "Could not load media",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        else -> CircularProgressIndicator(
                            color = Color(0xFF2FCB8A),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("Saved to media")
                            if (fileSize > 0) {
                                append(" · ")
                                append(formatFileSize(fileSize))
                            }
                            if (message != null && message.mediaWidth > 0 && message.mediaHeight > 0) {
                                append(" · ")
                                append(message.mediaWidth)
                                append(" × ")
                                append(message.mediaHeight)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.54f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        ViewerChip(Icons.Rounded.Download, "Downloaded")
                        ViewerChip(Icons.Rounded.Shield, "Encrypted")
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerChip(icon: ImageVector, label: String) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}
