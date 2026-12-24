package com.dumpcollage.app

import android.content.Intent
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
internal fun PhotoEditor(draft: Draft, modifier: Modifier, onChange: (Draft) -> Unit,
    onContinuousChange: (Draft, Any) -> Unit, canUndo: Boolean, canRedo: Boolean,
    undo: () -> Unit, redo: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val latest by rememberUpdatedState(draft)
    val photos = draft.photos
    val format = draft.format
    val stamp = format == CanvasFormat.StampA4
    var active by rememberSaveable { mutableIntStateOf(0) }
    var swapping by rememberSaveable { mutableStateOf(false) }
    var swapSource by remember { mutableIntStateOf(-1) }
    var swapHover by remember { mutableIntStateOf(-1) }
    var gesture by remember { mutableStateOf(Any()) }
    var gridActive by remember { mutableStateOf<GridResize?>(null) }
    val aspects = remember { mutableStateMapOf<String, Float>() }
    var showActions by rememberSaveable { mutableStateOf(false) }
    var cropping by rememberSaveable { mutableStateOf(false) }
    fun updatePhoto(index: Int, photo: CanvasPhoto) {
        val state = latest
        onChange(state.copy(photos = state.photos.toMutableList().apply { set(index, photo) }))
    }
    var pickTarget by rememberSaveable { mutableStateOf(PickTarget.Replace) }
    var confirmRemoval by rememberSaveable { mutableStateOf(false) }
    var showBackground by rememberSaveable { mutableStateOf(false) }
    var showLayouts by remember { mutableStateOf(false) }
    var showBorder by rememberSaveable { mutableStateOf(false) }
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
    val addPicker = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { uris ->
        val state = latest
        val updated = state.photos.toMutableList()
        val capacity = if (state.format == CanvasFormat.StampA4) StampLayout.CAPACITY else Int.MAX_VALUE
        var skipped = false
        var full = false
        for (uri in uris) {
            if (updated.size >= capacity) {
                full = true
                break
            }
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                updated.add(CanvasPhoto(uri.toString(), scale = if (updated.isEmpty()) 1f else .6f))
            } catch (_: SecurityException) {
                skipped = true
            }
        }
        if (updated.size > state.photos.size) {
            active = updated.lastIndex
            onChange(state.copy(photos = updated, gridFrames = emptyList(), gridOrder = emptyList()))
        }
        if (full) Toast.makeText(context, R.string.stamp_full, Toast.LENGTH_LONG).show()
        if (skipped) Toast.makeText(context, R.string.import_skipped, Toast.LENGTH_LONG).show()
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: SecurityException) {
                Toast.makeText(context, R.string.photo_error, Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            val updated = ArrayList(photos)
            if (pickTarget == PickTarget.Background) {
                onChange(draft.copy(background = draft.background.copy(uri = uri.toString())))
                return@rememberLauncherForActivityResult
            } else {
                updated[active] = updated[active].copy(uri = uri.toString(), crop = PhotoCrop(), tile = TileView())
            }
            onChange(draft.copy(photos = updated))
        }
    }
    val selected = photos.getOrNull(active)
    if (cropping && selected != null && aspects[selected.uri] != null) {
        CropDialog(selected, aspects.getValue(selected.uri), dismiss = { cropping = false }) { crop ->
            updatePhoto(active, selected.copy(crop = crop))
            cropping = false
        }
    }
    if (confirmRemoval) {
        AlertDialog(onDismissRequest = { confirmRemoval = false },
            title = { Text(stringResource(R.string.remove_confirm, active + 1)) },
            dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text(stringResource(android.R.string.cancel)) } },
            confirmButton = { TextButton(onClick = {
                val updated = photos.toMutableList().apply { removeAt(active) }
                active = active.coerceAtMost(updated.lastIndex).coerceAtLeast(0)
                confirmRemoval = false
                onChange(draft.copy(photos = updated, gridFrames = emptyList(), gridOrder = emptyList()))
            }) { Text(stringResource(R.string.remove)) } })
    }
    if (showBackground) {
        val group = remember { Any() }
        ModalBottomSheet(onDismissRequest = { showBackground = false }) {
            BackgroundControls(draft.background, draft.placement != Placement.Free,
                update = { onContinuousChange(draft.copy(background = it), group) }, choose = {
                    pickTarget = PickTarget.Background
                    showBackground = false
                    picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                })
        }
    }
    if (showBorder) {
        val group = remember { Any() }
        ModalBottomSheet(onDismissRequest = { showBorder = false }) {
            BorderControls(draft.border) { onContinuousChange(draft.copy(border = it), group) }
        }
    }
    if (showLayouts) {
        ModalBottomSheet(onDismissRequest = { showLayouts = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Text(stringResource(R.string.layouts), Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Placement.entries.filter { it != Placement.Stamp }.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { mode ->
                            val selected = draft.placement == mode
                            Surface(selected = selected, onClick = {
                                val seed = if (mode == Placement.RandomTiles) kotlin.random.Random.nextInt() else draft.seed
                                onChange(draft.copy(placement = mode, seed = seed))
                                showLayouts = false
                            }, modifier = Modifier.weight(1f),
                                shape = if (selected) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.medium,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        LayoutDiagram(mode, Modifier.size(32.dp))
                                        if (selected) Icon(Icons.Default.Check, null)
                                    }
                                    Text(stringResource(mode.label), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    fun finishSwap(from: Int, to: Int) {
        val state = latest
        if (from !in state.photos.indices || to !in state.photos.indices || from == to) return
        val updated = state.photos.toMutableList()
        java.util.Collections.swap(updated, from, to)
        onChange(state.copy(photos = updated))
        active = to
        swapping = false
        swapSource = -1
        swapHover = -1
    }
    val swapMode = swapping && draft.placement != Placement.Free && photos.size >= 2
    BackHandler(enabled = swapMode) {
        swapping = false
        swapSource = -1
        swapHover = -1
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(format.label), style = MaterialTheme.typography.titleMedium)
                Text(if (stamp) stringResource(R.string.stamp_count, photos.size, StampLayout.CAPACITY)
                else stringResource(draft.placement.label), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                Button(enabled = (photos.isNotEmpty() || draft.background != CanvasBackground()) && !exporting, onClick = { showExport = true }) {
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
        Box(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.extraLarge).padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.aspectRatio(format.ratio).testTag("collage-canvas").clipToBounds().background(Color(draft.background.color))
                    .then(if (swapMode) Modifier.swapTiles(draft, onHover = { swapHover = it },
                        onTap = { index ->
                            if (swapSource >= 0 && swapSource != index) finishSwap(swapSource, index)
                            else swapSource = index
                        }, onDrop = ::finishSwap)
                    else Modifier.editPhotos(draft.placement, photos.map { it.uri }, { aspects[it] }, { latest },
                        selected = { active },
                        select = { active = it; gesture = Any() }, tapped = { showActions = true }, move = { i, photo ->
                            val state = latest
                            onContinuousChange(state.copy(photos = state.photos.toMutableList().apply { set(i, photo) }), gesture)
                        }, onGridActive = { gridActive = it }, moveGridUpdate = {
                            draft, group -> onContinuousChange(draft, group)
                        }))
            ) {
                draft.background.uri?.let { uri ->
                    SubcomposeAsyncImage(model = uri, contentDescription = stringResource(R.string.background),
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                        error = { Text(stringResource(R.string.photo_error)) })
                }
                if (photos.isEmpty() && draft.background.uri == null) {
                    FilledTonalButton(modifier = Modifier.align(Alignment.Center), onClick = {
                        addPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    }) { Text(stringResource(R.string.add_photo)) }
                }
                draft.drawOrder().forEach { index ->
                    val photo = photos[index]
                    key(index) {
                        val frame = draft.frame(index)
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
                            modifier = if (swapMode && (index == swapSource || index == swapHover))
                                placement.border(3.dp, MaterialTheme.colorScheme.primary) else placement,
                            contentScale = if (free) ContentScale.Fit else ContentScale.Crop,
                            success = {
                                val imagePainter = painter
                                val source = imagePainter.intrinsicSize
                                if (source != Size.Unspecified && source.minDimension > 0f) {
                                    val aspect = source.width / source.height
                                    SideEffect { aspects[photo.uri] = aspect }
                                    Canvas(Modifier.fillMaxSize().testTag("canvas-photo-$index")) {
                                        val target = android.graphics.RectF(0f, 0f, size.width, size.height)
                                        val framing = photo.framing(target, aspect, !free)
                                        val visible = framing.visible
                                        val image = framing.image
                                        clipRect(visible.left, visible.top, visible.right, visible.bottom) {
                                            translate(image.left, image.top) {
                                                with(imagePainter) { draw(Size(image.width(), image.height())) }
                                            }
                                        }
                                        if (draft.border.percent > 0) {
                                            val stroke = draft.border.width(visible.width(), visible.height())
                                            drawRect(Color(draft.border.color),
                                                Offset(visible.left + stroke / 2, visible.top + stroke / 2),
                                                Size(visible.width() - stroke, visible.height() - stroke), style = Stroke(stroke))
                                        }
                                    }
                                }
                            },
                            error = {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(stringResource(R.string.photo_error), color = Color.Black)
                                }
                            }
                        )
                    }
                }
                if (stamp) StampOverlay(draft, active, Modifier.matchParentSize())
                if (!swapMode && !stamp) GridHandles(draft, active, gridActive, Modifier.matchParentSize())
            }
        }
        if (swapMode) {
            Text(stringResource(R.string.swap_hint), Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelMedium)
        }
        if (photos.isNotEmpty()) {
            if (showActions && selected != null) {
                if (draft.placement == Placement.Free) {
                    FilledTonalButton(onClick = { cropping = true }, enabled = aspects[selected.uri] != null,
                        modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(stringResource(R.string.crop_selected, active + 1))
                    }
                } else if (stamp) {
                    Text(stringResource(R.string.stamp_gesture), Modifier.padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.labelMedium)
                } else {
                    val gridHint = draft.placement == Placement.Grid && photos.size > 1
                    Text(stringResource(if (gridHint) R.string.grid_edge_hint else R.string.tile_gesture, active + 1),
                        Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
            val strip = rememberLazyListState()
            LaunchedEffect(active) { strip.animateScrollToItem(active) }
            val removeLabel = stringResource(R.string.remove)
            LazyRow(state = strip, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(photos) { index, photo ->
                    val shape = RoundedCornerShape(8.dp)
                    AsyncImage(model = photo.uri, contentDescription = stringResource(R.string.photo_number, index + 1),
                        contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(shape)
                            .testTag("photo-thumb-$index")
                            .combinedClickable(
                                onClick = {
                                    if (swapMode && swapSource >= 0 && swapSource != index) finishSwap(swapSource, index)
                                    else {
                                        active = index
                                        if (swapMode) swapSource = index else showActions = true
                                    }
                                },
                                onLongClickLabel = removeLabel,
                                onLongClick = {
                                    active = index
                                    confirmRemoval = true
                                }
                            )
                            .semantics { this.selected = active == index }
                            .border(2.dp, if (active == index) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            HorizontalFloatingToolbar(expanded = true, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    EditorTool(stringResource(R.string.add_short),
                        enabled = !stamp || photos.size < StampLayout.CAPACITY, onClick = {
                        addPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    }) { Icon(Icons.Default.Add, null) }
                    if (!stamp) EditorTool(stringResource(R.string.layouts), onClick = { showLayouts = true }) {
                        LayoutDiagram(draft.placement, Modifier.size(24.dp))
                    }
                    EditorTool(stringResource(if (swapMode) android.R.string.cancel else R.string.swap),
                        enabled = draft.placement != Placement.Free && photos.size >= 2, onClick = {
                            swapping = !swapMode
                            swapSource = -1
                            swapHover = -1
                        }) { Text("⇄") }
                    EditorTool(stringResource(R.string.undo), enabled = canUndo && !exporting, onClick = {
                        active = 0; swapping = false; showActions = false; undo()
                    }) { Text("↶") }
                    EditorTool(stringResource(R.string.redo), enabled = canRedo && !exporting, onClick = {
                        active = 0; swapping = false; showActions = false; redo()
                    }) { Text("↷") }
                    if (!stamp) EditorTool(stringResource(R.string.photo_border), onClick = { showBorder = true }) {
                        Spacer(Modifier.size(24.dp).border(3.dp, LocalContentColor.current))
                    }
                    EditorTool(stringResource(R.string.replace_short), enabled = photos.isNotEmpty(), onClick = {
                        pickTarget = PickTarget.Replace
                        picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    }) { Icon(Icons.Default.Edit, null) }
                    if (!stamp) EditorTool(stringResource(R.string.background), onClick = { showBackground = true }) {
                        Icon(Icons.Default.Settings, null)
                    }
                    EditorTool(stringResource(R.string.remove), enabled = photos.isNotEmpty(), onClick = { confirmRemoval = true }) {
                        Icon(Icons.Default.Delete, null)
                    }
                }
            }
        }
    }
}

private enum class PickTarget { Replace, Background }

@Composable
private fun EditorTool(label: String, enabled: Boolean = true, onClick: () -> Unit, icon: @Composable () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            icon()
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
