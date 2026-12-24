package com.dumpcollage.app

import android.content.Context
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlin.random.Random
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
    val scale: Float = 1f,
    val crop: PhotoCrop = PhotoCrop(),
    val tile: TileView = TileView()
)

internal enum class Placement(val label: Int) {
    Free(R.string.free), Row(R.string.side_by_side), Column(R.string.stacked), Grid(R.string.grid),
    LeadLeft(R.string.lead_left), LeadTop(R.string.lead_top), Filmstrip(R.string.filmstrip), RandomTiles(R.string.random_layout);

    fun frame(photo: CanvasPhoto, index: Int, count: Int, seed: Int = 0): RectF {
        if (this == Free) {
            val half = photo.scale / 2
            return RectF(photo.centerX - half, photo.centerY - half, photo.centerX + half, photo.centerY + half)
        }
        if (count == 1) return RectF(0f, 0f, 1f, 1f)
        if (this == RandomTiles) return randomTile(index, count, seed)
        if (this == LeadLeft || this == LeadTop || this == Filmstrip) {
            val split = if (this == Filmstrip) 0.72f else 0.6f
            val first = index == 0
            val start = (index - 1f) / (count - 1)
            val end = index.toFloat() / (count - 1)
            return when (this) {
                LeadLeft -> if (first) RectF(0f, 0f, split, 1f) else RectF(split, start, 1f, end)
                LeadTop -> if (first) RectF(0f, 0f, 1f, split) else RectF(start, split, end, 1f)
                else -> if (index == count - 1) RectF(0f, 1f - split, 1f, 1f)
                    else RectF(end, 0f, (index + 1f) / (count - 1), 1f - split)
            }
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

// Walk only the branch containing this photo. Siblings share the same split.
private fun randomTile(index: Int, count: Int, seed: Int): RectF {
    val rect = RectF(0f, 0f, 1f, 1f)
    var slot = index
    var remaining = count
    var branch = seed
    while (remaining > 1) {
        val rng = Random(branch)
        val first = remaining / 2
        val fraction = first.toFloat() / remaining + rng.nextFloat() * 0.18f - 0.09f
        val vertical = rect.width() * (0.75f + rng.nextFloat() * 0.5f) > rect.height()
        val second = slot >= first
        if (vertical) {
            val cut = rect.left + rect.width() * fraction
            if (second) rect.left = cut else rect.right = cut
        } else {
            val cut = rect.top + rect.height() * fraction
            if (second) rect.top = cut else rect.bottom = cut
        }
        branch = rng.nextInt() xor if (second) 1 else 0
        if (second) slot -= first
        remaining = if (second) remaining - first else first
    }
    return rect
}

internal data class PhotoBorder(val percent: Int = 0, val color: Int = android.graphics.Color.WHITE) {
    fun width(w: Float, h: Float) = minOf(w, h) * percent / 100f
}

internal data class Draft(val format: CanvasFormat, val placement: Placement, val photos: List<CanvasPhoto>,
    val border: PhotoBorder = PhotoBorder(), val seed: Int = 0,
    val background: CanvasBackground = CanvasBackground()) {
    fun frame(index: Int): RectF {
        val rect = placement.frame(photos[index], index, photos.size, seed)
        if (placement != Placement.Free) {
            val inset = background.spacing / 200f
            rect.inset(minOf(inset, rect.width() / 4), minOf(inset, rect.height() / 4))
        }
        return rect
    }

    fun imageUris() = photos.mapTo(mutableSetOf()) { it.uri }.apply { background.uri?.let { add(it) } }
}

internal data class CanvasBackground(val color: Int = android.graphics.Color.WHITE, val uri: String? = null,
    val spacing: Int = 0)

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
                    fun value(i: Int, default: Double) = item.optDouble(i, default).toFloat()
                    CanvasPhoto(item.getString(0), item.getDouble(1).toFloat(), item.getDouble(2).toFloat(), item.getDouble(3).toFloat(),
                        PhotoCrop(value(4, 0.0), value(5, 0.0), value(6, 1.0), value(7, 1.0)),
                        TileView(value(8, 1.0), value(9, .5), value(10, .5)))
                }, PhotoBorder(json.optInt("borderPercent").coerceIn(0, 10),
                    json.optInt("borderColor", android.graphics.Color.WHITE)), json.optInt("seed"),
                CanvasBackground(json.optInt("backgroundColor", android.graphics.Color.WHITE),
                    json.optString("backgroundUri").takeIf { it.isNotEmpty() }, json.optInt("spacing").coerceIn(0, 10)))
        }.getOrNull()
    }

    fun save(draft: Draft) {
        val items = JSONArray()
        draft.photos.forEach {
            val item = JSONArray().put(it.uri)
            for (number in listOf(it.centerX, it.centerY, it.scale, it.crop.left, it.crop.top, it.crop.right,
                it.crop.bottom, it.tile.zoom, it.tile.x, it.tile.y)) item.put(number.toDouble())
            items.put(item)
        }
        val json = JSONObject().put("format", draft.format.name).put("placement", draft.placement.name).put("photos", items)
            .put("borderPercent", draft.border.percent).put("borderColor", draft.border.color)
            .put("seed", draft.seed).put("backgroundColor", draft.background.color)
            .put("backgroundUri", draft.background.uri).put("spacing", draft.background.spacing)
        prefs.edit().putString("draft", json.toString()).apply()
    }
}
