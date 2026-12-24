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
    draft: () -> Draft, select: (Int) -> Unit, tapped: (Int) -> Unit,
    move: (Int, CanvasPhoto) -> Unit): Modifier = pointerInput(placement, photos) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val state = draft()
        val tiled = placement != Placement.Free
        fun target(index: Int): RectF {
            val frame = state.frame(index)
            return RectF(frame.left * size.width, frame.top * size.height, frame.right * size.width, frame.bottom * size.height)
        }
        // Hit-test the visible print, topmost first; transparent letterboxing is not a hit.
        val index = state.photos.indices.reversed().firstOrNull { i ->
            val photo = state.photos[i]
            val ratio = aspect(photo.uri) ?: return@firstOrNull false
            photo.framing(target(i), ratio, tiled).visible.contains(down.position.x, down.position.y)
        } ?: return@awaitEachGesture
        select(index)
        var photo = state.photos[index]
        val ratio = aspect(photo.uri) ?: return@awaitEachGesture
        val cell = target(index)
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
