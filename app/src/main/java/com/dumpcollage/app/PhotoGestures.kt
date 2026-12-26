package com.dumpcollage.app

import android.graphics.RectF
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal fun Modifier.swapTiles(draft: Draft, onHover: (Int) -> Unit, onTap: (Int) -> Unit,
    onDrop: (Int, Int) -> Unit): Modifier = pointerInput(draft) {
    fun tileAt(point: Offset): Int = draft.photos.indices.firstOrNull {
        draft.frame(it).contains(point.x / size.width, point.y / size.height)
    } ?: -1
    awaitEachGesture {
        val down = awaitFirstDown()
        val source = tileAt(down.position)
        if (source < 0) return@awaitEachGesture
        down.consume()
        var dragged = false
        try {
            do {
                val event = awaitPointerEvent()
                if (event.changes.size != 1) return@awaitEachGesture
                val pointer = event.changes.first()
                dragged = dragged || (pointer.position - down.position).getDistance() > viewConfiguration.touchSlop
                val target = tileAt(pointer.position)
                onHover(target)
                pointer.consume()
                if (!pointer.pressed && target >= 0) {
                    if (dragged) onDrop(source, target) else onTap(target)
                }
            } while (pointer.pressed)
        } finally {
            onHover(-1)
        }
    }
}

internal fun Modifier.editPhotos(placement: Placement, photos: List<String>, aspect: (String) -> Float?,
    draft: () -> Draft, selected: () -> Int, select: (Int) -> Unit, tapped: (Int) -> Unit,
    move: (Int, CanvasPhoto) -> Unit, onGridActive: (GridResize?) -> Unit,
    moveGridUpdate: (Draft, Any) -> Unit): Modifier = pointerInput(placement, photos) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val state = draft()
        fun target(current: Draft, index: Int): RectF {
            val frame = current.frame(index)
            return RectF(frame.left * size.width, frame.top * size.height, frame.right * size.width, frame.bottom * size.height)
        }
        if (state.placement == Placement.Grid) {
            val index = selected()
            if (index in state.photos.indices) {
                val rect = target(state, index)
                val reach = minOf(24.dp.toPx(), minOf(rect.width(), rect.height()) * .22f)
                val inY = down.position.y in (rect.top - reach)..(rect.bottom + reach)
                val inX = down.position.x in (rect.left - reach)..(rect.right + reach)
                val candidates = buildList {
                    if (inY && abs(down.position.x - rect.left) <= reach) add(GridEdge.Left to abs(down.position.x - rect.left))
                    if (inY && abs(down.position.x - rect.right) <= reach) add(GridEdge.Right to abs(down.position.x - rect.right))
                    if (inX && abs(down.position.y - rect.top) <= reach) add(GridEdge.Top to abs(down.position.y - rect.top))
                    if (inX && abs(down.position.y - rect.bottom) <= reach) add(GridEdge.Bottom to abs(down.position.y - rect.bottom))
                }
                val edge = candidates.minByOrNull { it.second }?.takeIf { it.second <= reach }?.first
                if (edge != null) {
                    val raw = state.gridRawFrame(index)
                    val start = when (edge) {
                        GridEdge.Left -> raw.left
                        GridEdge.Right -> raw.right
                        GridEdge.Top -> raw.top
                        GridEdge.Bottom -> raw.bottom
                    }
                    val horizontal = edge == GridEdge.Left || edge == GridEdge.Right
                    val pointer = if (horizontal) down.position.x / size.width else down.position.y / size.height
                    val grabOffset = start - pointer
                    val group = Any()
                    onGridActive(GridResize(index, edge))
                    down.consume()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val active = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!active.pressed) {
                                active.consume()
                                break
                            }
                            val current = if (horizontal) active.position.x / size.width else active.position.y / size.height
                            val before = draft()
                            val updated = before.resizeGridFrame(index, edge, current + grabOffset)
                            if (updated != before) moveGridUpdate(updated, group)
                            active.consume()
                        }
                    } finally {
                        onGridActive(null)
                    }
                    return@awaitEachGesture
                }
            }
        }
        val tiled = placement != Placement.Free
        // Hit-test the visible print topmost first; transparent letterboxing is not a hit.
        val index = state.drawOrder().asReversed().firstOrNull { i ->
            val photo = state.photos[i]
            val ratio = aspect(photo.uri) ?: return@firstOrNull false
            photo.framing(target(state, i), ratio, tiled).visible.contains(down.position.x, down.position.y)
        } ?: return@awaitEachGesture
        select(index)
        var photo = state.photos[index]
        val ratio = aspect(photo.uri) ?: return@awaitEachGesture
        val cell = target(state, index)
        var dragging = false
        do {
            val event = awaitPointerEvent()
            if (event.changes.any { it.isConsumed }) return@awaitEachGesture
            val pan = event.calculatePan()
            val zoom = event.calculateZoom()
            val focus = event.calculateCentroid(useCurrent = false)
            val first = event.changes.first()
            if ((first.position - down.position).getDistance() > viewConfiguration.touchSlop || event.changes.size > 1) dragging = true
            if (dragging && (pan.x != 0f || pan.y != 0f || zoom != 1f)) {
                photo = if (tiled) photo.moveInTile(cell, ratio, focus.x, focus.y, pan.x, pan.y, zoom)
                else {
                    val scale = (photo.scale * zoom).coerceIn(.1f, 8f)
                    val factor = scale / photo.scale
                    val x = focus.x / size.width
                    val y = focus.y / size.height
                    photo.copy(scale = scale,
                        centerX = (x + (photo.centerX - x) * factor + pan.x / size.width).coerceIn(0f, 1f),
                        centerY = (y + (photo.centerY - y) * factor + pan.y / size.height).coerceIn(0f, 1f))
                }
                move(index, photo)
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
        if (!dragging) tapped(index)
    }
}
