package com.dumpcollage.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun exportCollage(context: Context, draft: Draft, pdf: Boolean, uri: Uri) = withContext(Dispatchers.IO) {
    val file = File.createTempFile("collage-", ".render", context.cacheDir)
    try {
        val format = draft.format
        if (pdf) {
            require(format.print)
            val doc = PdfDocument()
            try {
                val portrait = format.height > format.width
                val width = if (portrait) 595 else 842
                val height = if (portrait) 842 else 595
                val page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
                try {
                    drawCollage(context, draft, page.canvas, width, height)
                } finally {
                    doc.finishPage(page)
                }
                file.outputStream().use(doc::writeTo)
            } finally {
                doc.close()
            }
        } else {
            val bitmap = Bitmap.createBitmap(format.width, format.height, Bitmap.Config.ARGB_8888)
            try {
                drawCollage(context, draft, Canvas(bitmap), format.width, format.height)
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                bitmap.recycle()
            }
        }
        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { output ->
            if (!pdf && format.print) copyPrintPng(file, output)
            else file.inputStream().use { it.copyTo(output) }
        }
        Unit
    } finally {
        file.delete()
    }
}

private suspend fun drawCollage(context: Context, draft: Draft, canvas: Canvas, width: Int, height: Int) {
    canvas.drawColor(draft.background.color)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    suspend fun drawImage(photo: CanvasPhoto, frame: RectF, tiled: Boolean, border: PhotoBorder) {
        val target = RectF(frame.left * width, frame.top * height, frame.right * width, frame.bottom * height)
        val scaleX = if (tiled) photo.tile.zoom else 1f / (photo.crop.right - photo.crop.left)
        val scaleY = if (tiled) photo.tile.zoom else 1f / (photo.crop.bottom - photo.crop.top)
        val request = ImageRequest.Builder(context).data(photo.uri).allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .size((frame.width() * draft.format.width * scaleX).toInt().coerceIn(1, 4096),
                (frame.height() * draft.format.height * scaleY).toInt().coerceIn(1, 4096))
            .scale(if (tiled) Scale.FILL else Scale.FIT).build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: error("Unreadable photo")
        val bitmap = result.drawable.toBitmap()
        val framing = photo.framing(target, bitmap.width.toFloat() / bitmap.height, tiled)
        canvas.save()
        canvas.clipRect(framing.visible)
        canvas.drawBitmap(bitmap, null, framing.image, paint)
        if (border.percent > 0) {
            val bounds = RectF(framing.visible)
            val stroke = border.width(bounds.width(), bounds.height())
            bounds.inset(stroke / 2, stroke / 2)
            canvas.drawRect(bounds, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = border.color
                style = Paint.Style.STROKE
                strokeWidth = stroke
            })
        }
        canvas.restore()
    }
    draft.background.uri?.let { uri ->
        if (draft.background.blur > 0) {
            val request = ImageRequest.Builder(context).data(uri).allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED).size(1024).build()
            val result = context.imageLoader.execute(request) as? SuccessResult ?: error("Unreadable photo")
            val blurred = blurredBackground(result.drawable.toBitmap(), draft.background.blur, width, height)
            val target = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val framing = CanvasPhoto(uri).framing(target, blurred.width.toFloat() / blurred.height, true)
            canvas.drawBitmap(blurred, null, framing.image, paint)
        } else {
            drawImage(CanvasPhoto(uri), RectF(0f, 0f, 1f, 1f), true, PhotoBorder())
        }
    }
    draft.drawOrder().forEach { index ->
        drawImage(draft.photos[index], draft.frame(index), draft.placement != Placement.Free, draft.border)
    }
}

// Replace any encoder-supplied pHYs chunk with 300 pixels/inch (11811 pixels/metre).
private fun copyPrintPng(file: File, output: OutputStream) {
    val out = DataOutputStream(output)
    val density = ByteBuffer.allocate(13).put("pHYs".toByteArray()).putInt(11811).putInt(11811).put(1).array()
    DataInputStream(file.inputStream().buffered()).use { input ->
        out.writeLong(input.readLong())
        val buffer = ByteArray(8192)
        do {
            val length = input.readInt()
            val type = input.readInt()
            val keep = type != 0x70485973 // pHYs
            if (keep) { out.writeInt(length); out.writeInt(type) }
            var remaining = length
            while (remaining > 0) {
                val n = minOf(remaining, buffer.size)
                input.readFully(buffer, 0, n)
                if (keep) out.write(buffer, 0, n)
                remaining -= n
            }
            val crc = input.readInt()
            if (keep) out.writeInt(crc)
            if (type == 0x49484452) { // IHDR
                out.writeInt(9)
                out.write(density)
                out.writeInt(CRC32().apply { update(density) }.value.toInt())
            }
        } while (type != 0x49454e44) // IEND
    }
}
