package com.dumpcollage.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CollageOutputTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun photo(color: Int): CanvasPhoto {
        val file = File.createTempFile("source", ".png", context.cacheDir)
        val bitmap = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return CanvasPhoto(Uri.fromFile(file).toString())
    }

    @Test fun templatesAndFreePlacementUseTheOriginalPhotos() = runBlocking {
        val red = photo(Color.RED)
        val blue = photo(Color.BLUE).copy(centerX = 0.75f, scale = 0.5f)
        val output = File(context.cacheDir, "test.png")
        for (placement in Placement.entries.filter { it != Placement.Stamp }) {
            val draft = Draft(CanvasFormat.Square, placement, listOf(red, blue))
            exportCollage(context, draft, false, Uri.fromFile(output))
            val bitmap = BitmapFactory.decodeFile(output.path)
            assertEquals(1080, bitmap.width)
            assertEquals(1080, bitmap.height)
            if (placement !in listOf(Placement.Free, Placement.Row, Placement.Column, Placement.Grid)) {
                for ((index, color) in listOf(Color.RED, Color.BLUE).withIndex()) {
                    val frame = draft.frame(index)
                    assertEquals(color, bitmap.getPixel((1080 * frame.centerX()).toInt(), (1080 * frame.centerY()).toInt()))
                }
            } else if (placement == Placement.Column) {
                assertEquals(Color.RED, bitmap.getPixel(540, 270))
                assertEquals(Color.BLUE, bitmap.getPixel(540, 810))
            } else {
                assertEquals(Color.RED, bitmap.getPixel(270, 540))
                assertEquals(Color.BLUE, bitmap.getPixel(810, 540))
            }
            bitmap.recycle()
        }
    }

    @Test fun gridReflowsWhenPhotoCountChangesAndDraftRestoresFreeTransforms() {
        val first = photo(Color.RED).copy(centerX = 0.3f, centerY = 0.7f, scale = 1.5f)
        val draft = Draft(CanvasFormat.Story, Placement.Grid, listOf(first, first, first), PhotoBorder(4, Color.CYAN))
        assertEquals(android.graphics.RectF(0f, 0.5f, 0.5f, 1f), Placement.Grid.frame(first, 2, 3))
        assertEquals(android.graphics.RectF(0.5f, 0f, 1f, 1f), Placement.Grid.frame(first, 1, 2))
        DraftStore(context).save(draft)
        assertEquals(draft, DraftStore(context).read())
    }

    @Test fun singleGridPhotoEdgeDragsLeaveNeighboursUntouchedAndStackOnTop() = runBlocking {
        val colors = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)
        var draft = Draft(CanvasFormat.Square, Placement.Grid, colors.map(::photo))
        assertEquals(android.graphics.RectF(0f, 0f, .5f, .5f), draft.frame(0))
        draft = draft.resizeGridFrame(0, GridEdge.Right, .7f)
        assertEquals(android.graphics.RectF(0f, 0f, .7f, .5f), draft.frame(0))
        assertEquals(android.graphics.RectF(.5f, 0f, 1f, .5f), draft.frame(1))
        assertEquals(android.graphics.RectF(0f, .5f, .5f, 1f), draft.frame(2))
        assertEquals(android.graphics.RectF(.5f, .5f, 1f, 1f), draft.frame(3))
        draft = draft.resizeGridFrame(1, GridEdge.Left, .65f)
        assertEquals(android.graphics.RectF(.65f, 0f, 1f, .5f), draft.frame(1))
        assertEquals(android.graphics.RectF(0f, 0f, .7f, .5f), draft.frame(0))
        draft = draft.resizeGridFrame(0, GridEdge.Bottom, .6f)
        assertEquals(android.graphics.RectF(0f, 0f, .7f, .6f), draft.frame(0))
        assertEquals(android.graphics.RectF(0f, .5f, .5f, 1f), draft.frame(2))
        assertEquals(0, draft.drawOrder().last())
        val clamped = draft.resizeGridFrame(1, GridEdge.Left, 5f)
        assertEquals(.94f, clamped.gridRawFrame(1).left, .0001f)
        assertEquals(1f, clamped.gridRawFrame(1).right, .0001f)
        DraftStore(context).save(draft)
        val restored = checkNotNull(DraftStore(context).read())
        assertEquals(draft, restored)
        val output = File(context.cacheDir, "single-grid.png")
        exportCollage(context, restored, false, Uri.fromFile(output))
        val bitmap = BitmapFactory.decodeFile(output.path)
        // Photo 0 is on top where it overlaps photo 1 and photo 2.
        assertEquals(Color.RED, bitmap.getPixel(729, 270))
        assertEquals(Color.GREEN, bitmap.getPixel(972, 270))
        assertEquals(Color.RED, bitmap.getPixel(270, 594))
        assertEquals(Color.BLUE, bitmap.getPixel(270, 864))
        assertEquals(Color.YELLOW, bitmap.getPixel(972, 864))
        bitmap.recycle()
    }

    @Test fun stampPageFitsFortyEightCellsWithPunchGuidesAndWhiteGaps() = runBlocking {
        assertEquals(48, StampLayout.CAPACITY)
        assertEquals(android.graphics.RectF(14.5f / 210f, 11f / 297f, 40.5f / 210f, 41f / 297f), StampLayout.cell(0))
        assertEquals(android.graphics.RectF(17f / 210f, 13.5f / 297f, 38f / 210f, 38.5f / 297f), StampLayout.punchWindow(0))
        val last = StampLayout.cell(47)
        assertEquals(195.5f / 210f, last.right, .0001f)
        assertEquals(286f / 297f, last.bottom, .0001f)
        val draft = Draft(CanvasFormat.StampA4, Placement.Stamp, listOf(photo(Color.RED), photo(Color.GREEN)))
        DraftStore(context).save(draft)
        val restored = checkNotNull(DraftStore(context).read())
        assertEquals(draft, restored)
        val output = File(context.cacheDir, "stamps.png")
        exportCollage(context, restored, false, Uri.fromFile(output))
        val bitmap = BitmapFactory.decodeFile(output.path)
        assertEquals(2480, bitmap.width)
        assertEquals(3508, bitmap.height)
        fun x(mm: Float) = (mm / 210f * 2480).toInt()
        fun y(mm: Float) = (mm / 297f * 3508).toInt()
        assertEquals(Color.RED, bitmap.getPixel(x(27.5f), y(26f)))
        assertEquals(Color.GREEN, bitmap.getPixel(x(58.5f), y(26f)))
        assertEquals(Color.WHITE, bitmap.getPixel(x(43f), y(26f)))
        assertEquals(Color.WHITE, bitmap.getPixel(x(7f), y(26f)))
        assertEquals(Color.WHITE, bitmap.getPixel(x(27.5f), y(43.5f)))
        assertEquals(Color.WHITE, bitmap.getPixel(x(27.5f), y(61f)))
        bitmap.recycle()
        val pdf = File(context.cacheDir, "stamps.pdf")
        exportCollage(context, restored, true, Uri.fromFile(pdf))
        PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
            assertEquals(1, renderer.pageCount)
            renderer.openPage(0).use { page ->
                assertEquals(595, page.width)
                assertEquals(842, page.height)
                val rendered = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                assertPdfColor(Color.RED, rendered.getPixel((27.5f / 210f * page.width).toInt(), (26f / 297f * page.height).toInt()))
                assertPdfColor(Color.GREEN, rendered.getPixel((58.5f / 210f * page.width).toInt(), (26f / 297f * page.height).toInt()))
                rendered.recycle()
            }
        }
    }

    @Test fun randomLayoutAndBackgroundSurviveRestoreAndExport() = runBlocking {
        val red = photo(Color.RED)
        val green = photo(Color.GREEN)
        val draft = Draft(CanvasFormat.Square, Placement.RandomTiles, List(5) { red }, seed = 123,
            background = CanvasBackground(uri = green.uri, spacing = 5, blur = 35))
        DraftStore(context).save(draft)
        val restored = checkNotNull(DraftStore(context).read())
        assertEquals(draft, restored)
        val output = File(context.cacheDir, "random.png")
        exportCollage(context, restored, false, Uri.fromFile(output))
        val bitmap = BitmapFactory.decodeFile(output.path)
        assertEquals(Color.GREEN, bitmap.getPixel(0, 0))
        draft.photos.indices.forEach { index ->
            val frame = draft.frame(index)
            assertEquals(frame, restored.frame(index))
            assertEquals(Color.RED, bitmap.getPixel((1080 * frame.centerX()).toInt(), (1080 * frame.centerY()).toInt()))
        }
        bitmap.recycle()
    }

    @Test fun blurredBackgroundSoftensEdgesAndSurvivesRestore() = runBlocking {
        val file = File.createTempFile("split", ".png", context.cacheDir)
        val source = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.RED)
        android.graphics.Canvas(source).drawRect(50f, 0f, 100f, 100f, android.graphics.Paint().apply { color = Color.BLUE })
        file.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }
        source.recycle()
        val draft = Draft(CanvasFormat.Square, Placement.Grid, emptyList(),
            background = CanvasBackground(color = Color.WHITE, uri = Uri.fromFile(file).toString(), blur = 100))
        DraftStore(context).save(draft)
        val restored = checkNotNull(DraftStore(context).read())
        assertEquals(draft, restored)
        val output = File(context.cacheDir, "blurred-background.png")
        exportCollage(context, restored, false, Uri.fromFile(output))
        val bitmap = BitmapFactory.decodeFile(output.path)
        val center = bitmap.getPixel(540, 540)
        val red = Color.red(center)
        val blue = Color.blue(center)
        assertTrue("Expected blended colors at the split, got red=$red blue=$blue", red in 40..215 && blue in 40..215)
        bitmap.recycle()
    }

    @Test fun a4FilesKeepPrintSizeOrientationAndOrder() = runBlocking {
        val photos = listOf(photo(Color.RED), photo(Color.BLUE))
        for (format in listOf(CanvasFormat.A4Portrait, CanvasFormat.A4Landscape)) {
            val draft = Draft(format, Placement.Row, photos, PhotoBorder(5, Color.GREEN))
            val png = File(context.cacheDir, "print.png")
            exportCollage(context, draft, false, Uri.fromFile(png))
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(png.path, bounds)
            assertEquals(format.width, bounds.outWidth)
            assertEquals(format.height, bounds.outHeight)
            val header = png.readBytes().asList()
            assertTrue(java.util.Collections.indexOfSubList(header,
                ("pHYs".toByteArray() + byteArrayOf(0, 0, 46, 35, 0, 0, 46, 35, 1)).asList()) >= 0)
            val pdf = File(context.cacheDir, "print.pdf")
            exportCollage(context, draft, true, Uri.fromFile(pdf))
            PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                assertEquals(1, renderer.pageCount)
                renderer.openPage(0).use { page ->
                    assertEquals(if (format == CanvasFormat.A4Portrait) 595 else 842, page.width)
                    assertEquals(if (format == CanvasFormat.A4Portrait) 842 else 595, page.height)
                    val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    // Android's PDF encoder can JPEG-compress embedded images.
                    assertPdfColor(Color.RED, bitmap.getPixel(page.width / 4, page.height / 2))
                    assertPdfColor(Color.BLUE, bitmap.getPixel(3 * page.width / 4, page.height / 2))
                    assertPdfColor(Color.GREEN, bitmap.getPixel(3, page.height / 2))
                    bitmap.recycle()
                }
            }
        }
    }

    private fun assertPdfColor(expected: Int, actual: Int) {
        for (shift in listOf(0, 8, 16)) {
            val reference = (expected ushr shift) and 255
            val observed = (actual ushr shift) and 255
            assertEquals(reference.toDouble(), observed.toDouble(), 4.0)
        }
    }

    @Test fun cropAndTilePanExportDifferentPartsOfTheSameSource() = runBlocking {
        val source = File(context.cacheDir, "two-halves.png")
        val image = Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888)
        image.eraseColor(Color.RED)
        android.graphics.Canvas(image).drawRect(50f, 0f, 100f, 50f, android.graphics.Paint().apply { color = Color.BLUE })
        source.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
        val first = CanvasPhoto(Uri.fromFile(source).toString(), centerX = .25f, scale = .5f,
            crop = PhotoCrop(0f, 0f, .5f, 1f), tile = TileView(2f, 0f, .5f))
        val second = first.copy(centerX = .75f, crop = PhotoCrop(.5f, 0f, 1f, 1f), tile = TileView(2f, 1f, .5f))
        for (mode in listOf(Placement.Free, Placement.Row)) {
            val draft = Draft(CanvasFormat.Square, mode, listOf(first, second))
            DraftStore(context).save(draft)
            val restored = checkNotNull(DraftStore(context).read())
            assertEquals(draft, restored)
            val output = File(context.cacheDir, "framing.png")
            exportCollage(context, restored, false, Uri.fromFile(output))
            val result = BitmapFactory.decodeFile(output.path)
            assertEquals(Color.RED, result.getPixel(470, 540))
            assertEquals(Color.BLUE, result.getPixel(600, 540))
            result.recycle()
        }
    }
}
