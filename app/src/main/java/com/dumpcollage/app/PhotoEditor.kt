package com.dumpcollage.app

import android.content.Intent
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun PhotoEditor(draft: Draft, modifier: Modifier, onChange: (Draft) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val latest by rememberUpdatedState(draft)
    val photos = draft.photos
    val format = draft.format
    var active by rememberSaveable { mutableIntStateOf(0) }
    var replace by rememberSaveable { mutableStateOf(false) }
    var showLayouts by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun write(uri: android.net.Uri?, pdf: Boolean) {
        if (uri == null) return
        exporting = true
        scope.launch {
            try {
                exportCollage(context, draft, pdf, uri)
                Toast.makeText(context, R.string.saved, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                if (e is kotlinx.coroutines.CancellationException) throw e
                Toast.makeText(context, R.string.export_error, Toast.LENGTH_LONG).show()
            } finally {
                exporting = false
            }
        }
    }
    val png = rememberLauncherForActivityResult(CreateDocument("image/png")) { write(it, false) }
    val pdf = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { write(it, true) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: SecurityException) {
                Toast.makeText(context, R.string.photo_error, Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            val updated = ArrayList(photos)
            if (replace) {
                updated[active] = updated[active].copy(uri = uri.toString())
            } else {
                updated.add(CanvasPhoto(uri.toString(), scale = if (updated.isEmpty()) 1f else 0.6f))
                active = updated.lastIndex
            }
            onChange(draft.copy(photos = updated))
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Box {
                TextButton(onClick = { showLayouts = true }) {
                    Text(stringResource(R.string.layout_choice, stringResource(draft.placement.label)))
                }
                DropdownMenu(showLayouts, { showLayouts = false }) {
                    Placement.entries.forEach { mode ->
                        DropdownMenuItem(text = { Text(stringResource(mode.label)) }, onClick = {
                            onChange(draft.copy(placement = mode))
                            showLayouts = false
                        })
                    }
                }
            }
            Box {
                TextButton(enabled = photos.isNotEmpty() && !exporting, onClick = { showExport = true }) {
                    Text(stringResource(if (exporting) R.string.saving else R.string.export_file))
                }
                DropdownMenu(showExport, { showExport = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.save_png)) }, onClick = {
                        showExport = false
                        png.launch("Dump-Collage.png")
                    })
                    if (format.print) DropdownMenuItem(text = { Text(stringResource(R.string.save_pdf)) }, onClick = {
                        showExport = false
                        pdf.launch("Dump-Collage.pdf")
                    })
                }
            }
        }
        Text(stringResource(format.label), style = MaterialTheme.typography.titleMedium)
        if (draft.placement == Placement.Free && photos.isNotEmpty()) {
            Text(stringResource(R.string.gesture_hint), style = MaterialTheme.typography.bodySmall)
        }
        Box(
            Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.aspectRatio(format.ratio).clipToBounds().background(Color.White)
                    .pointerInput(active, draft.placement) {
                        if (latest.placement != Placement.Free) return@pointerInput
                        detectTransformGestures { focus, pan, zoom, _ ->
                            val state = latest
                            val current = state.photos.getOrNull(active) ?: return@detectTransformGestures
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
                            onChange(state.copy(photos = ArrayList(state.photos).apply { set(active, moved) }))
                        }
                    }
            ) {
                photos.forEachIndexed { index, photo ->
                    val frame = draft.placement.frame(photo, index, photos.size)
                    val free = draft.placement == Placement.Free
                    val placement = if (free) Modifier.fillMaxSize().graphicsLayer {
                        translationX = (photo.centerX - 0.5f) * size.width
                        translationY = (photo.centerY - 0.5f) * size.height
                        scaleX = photo.scale
                        scaleY = photo.scale
                    } else Modifier.layout { measurable, constraints ->
                        val w = constraints.maxWidth
                        val h = constraints.maxHeight
                        val x = (frame.left * w).roundToInt()
                        val y = (frame.top * h).roundToInt()
                        val cell = measurable.measure(Constraints.fixed(
                            (frame.right * w).roundToInt() - x, (frame.bottom * h).roundToInt() - y))
                        layout(w, h) { cell.place(x, y) }
                    }
                    SubcomposeAsyncImage(
                        model = photo.uri,
                        contentDescription = stringResource(R.string.photo_number, index + 1),
                        modifier = placement,
                        contentScale = if (free) ContentScale.Fit else ContentScale.Crop,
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
