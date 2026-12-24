package com.dumpcollage.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import java.io.Serializable

private data class CanvasPhoto(
    val uri: String,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val scale: Float = 1f
) : Serializable

@Composable
internal fun PhotoEditor(label: Int, ratio: Float, modifier: Modifier, onBack: () -> Unit) {
    var photos by rememberSaveable { mutableStateOf(arrayListOf<CanvasPhoto>()) }
    var active by rememberSaveable { mutableIntStateOf(0) }
    var replace by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            val updated = ArrayList(photos)
            if (replace) {
                updated[active] = updated[active].copy(uri = uri.toString())
            } else {
                updated.add(CanvasPhoto(uri.toString(), scale = if (updated.isEmpty()) 1f else 0.6f))
                active = updated.lastIndex
            }
            photos = updated
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(if (photos.isEmpty()) R.string.preview else R.string.gesture_hint))
        Box(
            Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.aspectRatio(ratio).clipToBounds().background(Color.White)
                    .pointerInput(active) {
                        detectTransformGestures { focus, pan, zoom, _ ->
                            val current = photos.getOrNull(active) ?: return@detectTransformGestures
                            val scale = (current.scale * zoom).coerceIn(0.1f, 8f)
                            val factor = scale / current.scale
                            // Keep the point under the fingers stationary while zooming.
                            val x = focus.x / size.width
                            val y = focus.y / size.height
                            val moved = current.copy(
                                centerX = (x + (current.centerX - x) * factor + pan.x / size.width).coerceIn(0f, 1f),
                                centerY = (y + (current.centerY - y) * factor + pan.y / size.height).coerceIn(0f, 1f),
                                scale = scale
                            )
                            photos = ArrayList(photos).apply { set(active, moved) }
                        }
                    }
            ) {
                photos.forEachIndexed { index, photo ->
                    SubcomposeAsyncImage(
                        model = photo.uri,
                        contentDescription = stringResource(R.string.photo_number, index + 1),
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            translationX = (photo.centerX - 0.5f) * size.width
                            translationY = (photo.centerY - 0.5f) * size.height
                            scaleX = photo.scale
                            scaleY = photo.scale
                        },
                        contentScale = ContentScale.Fit,
                        error = {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.photo_error), color = Color.Black)
                            }
                        }
                    )
                }
            }
        }
        if (photos.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                photos.indices.forEach { index ->
                    FilterChip(
                        selected = index == active,
                        onClick = { active = index },
                        label = { Text(stringResource(R.string.photo_number, index + 1)) }
                    )
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                replace = false
                picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            }) { Text(stringResource(R.string.add_photo)) }
            if (photos.isNotEmpty()) {
                OutlinedButton(onClick = {
                    replace = true
                    picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                }) { Text(stringResource(R.string.change_photo)) }
            }
            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
        }
    }
}
