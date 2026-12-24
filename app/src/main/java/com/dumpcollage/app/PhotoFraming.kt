package com.dumpcollage.app

import android.graphics.RectF

internal data class PhotoCrop(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f)

internal data class TileView(val zoom: Float = 1f, val x: Float = .5f, val y: Float = .5f)

// Both renderers clip the full source image to visible, including non-centred crops.
internal data class Framing(val image: RectF, val visible: RectF)

internal fun CanvasPhoto.framing(target: RectF, aspect: Float, tiled: Boolean): Framing {
    if (tiled) {
        val h = maxOf(target.height(), target.width() / aspect) * tile.zoom
        val w = h * aspect
        val x = target.left - (w - target.width()) * tile.x
        val y = target.top - (h - target.height()) * tile.y
        return Framing(RectF(x, y, x + w, y + h), target)
    }
    val cw = aspect * (crop.right - crop.left)
    val ch = crop.bottom - crop.top
    val scale = minOf(target.width() / cw, target.height() / ch)
    val w = cw * scale
    val h = ch * scale
    val l = target.centerX() - w / 2
    val t = target.centerY() - h / 2
    val x = l - crop.left * aspect * scale
    val y = t - crop.top * scale
    return Framing(RectF(x, y, x + aspect * scale, y + scale), RectF(l, t, l + w, t + h))
}

internal fun CanvasPhoto.moveInTile(target: RectF, aspect: Float, focusX: Float, focusY: Float,
    panX: Float, panY: Float, zoomChange: Float): CanvasPhoto {
    val old = framing(target, aspect, true).image
    val zoom = (tile.zoom * zoomChange).coerceIn(1f, 8f)
    val factor = zoom / tile.zoom
    fun alignment(start: Float, length: Float, limit: Float, cellLength: Float, focus: Float, delta: Float): Float {
        val overflow = length * factor - cellLength
        if (overflow < .01f) return .5f
        val moved = focus + (start - focus) * factor + delta
        return ((limit - moved) / overflow).coerceIn(0f, 1f)
    }
    return copy(tile = TileView(zoom,
        alignment(old.left, old.width(), target.left, target.width(), focusX, panX),
        alignment(old.top, old.height(), target.top, target.height(), focusY, panY)))
}
