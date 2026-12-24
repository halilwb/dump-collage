package com.dumpcollage.app

import android.content.Context
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject

internal enum class CanvasFormat(val label: Int, val width: Int, val height: Int, val print: Boolean = false) {
    A4Portrait(R.string.a4_portrait, 2480, 3508, true),
    A4Landscape(R.string.a4_landscape, 3508, 2480, true),
    Story(R.string.story, 1080, 1920),
    Square(R.string.square, 1080, 1080),
    Wide(R.string.wide, 1920, 1080);

    val ratio get() = width.toFloat() / height
}

internal data class CanvasPhoto(
    val uri: String,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val scale: Float = 1f
)

internal enum class Placement(val label: Int) {
    Free(R.string.free), Row(R.string.side_by_side), Column(R.string.stacked), Grid(R.string.grid);

    fun frame(photo: CanvasPhoto, index: Int, count: Int): RectF {
        if (this == Free) {
            val half = photo.scale / 2
            return RectF(photo.centerX - half, photo.centerY - half, photo.centerX + half, photo.centerY + half)
        }
        val columns = when (this) {
            Row -> count
            Grid -> ceil(sqrt(count.toDouble())).toInt()
            else -> 1
        }
        val rows = (count + columns - 1) / columns
        val col = index % columns
        val row = index / columns
        return RectF(col.toFloat() / columns, row.toFloat() / rows, (col + 1f) / columns, (row + 1f) / rows)
    }
}

internal data class PhotoBorder(val percent: Int = 0, val color: Int = android.graphics.Color.WHITE) {
    fun width(w: Float, h: Float) = minOf(w, h) * percent / 100f
}

internal data class Draft(val format: CanvasFormat, val placement: Placement, val photos: List<CanvasPhoto>,
    val border: PhotoBorder = PhotoBorder())

internal class DraftStore(context: Context) {
    private val prefs = context.getSharedPreferences("collage", Context.MODE_PRIVATE)

    fun read(): Draft? {
        val value = prefs.getString("draft", null) ?: return null
        return runCatching {
            val json = JSONObject(value)
            val items = json.getJSONArray("photos")
            Draft(CanvasFormat.valueOf(json.getString("format")), Placement.valueOf(json.getString("placement")),
                List(items.length()) { index ->
                    val item = items.getJSONArray(index)
                    CanvasPhoto(item.getString(0), item.getDouble(1).toFloat(), item.getDouble(2).toFloat(), item.getDouble(3).toFloat())
                }, PhotoBorder(json.optInt("borderPercent").coerceIn(0, 10),
                    json.optInt("borderColor", android.graphics.Color.WHITE)))
        }.getOrNull()
    }

    fun save(draft: Draft) {
        val items = JSONArray()
        draft.photos.forEach {
            items.put(JSONArray().put(it.uri).put(it.centerX.toDouble()).put(it.centerY.toDouble()).put(it.scale.toDouble()))
        }
        val json = JSONObject().put("format", draft.format.name).put("placement", draft.placement.name).put("photos", items)
            .put("borderPercent", draft.border.percent).put("borderColor", draft.border.color)
        prefs.edit().putString("draft", json.toString()).apply()
    }
}
