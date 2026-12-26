package com.dumpcollage.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.longClick
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import android.content.ContentValues
import android.provider.MediaStore
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

class StudioNavigationTest {
    @get:Rule val studio = createAndroidComposeRule<MainActivity>()

    private fun capturePreview(name: String) {
        if (InstrumentationRegistry.getArguments().getString("captureStudio") != "true") return
        studio.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val resolver = studio.activity.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "$name.png")
            put(MediaStore.Downloads.MIME_TYPE, "image/png")
        }))
        checkNotNull(resolver.openOutputStream(uri)).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }

    @Test fun canvasCardOpensEditorAndLayoutSheet() {
        fun text(id: Int) = studio.activity.getString(id)
        capturePreview("studio-home")
        studio.onNodeWithText(text(R.string.a4_portrait)).performScrollTo().performClick()
        if (studio.onAllNodesWithText(text(R.string.start_new)).fetchSemanticsNodes().isNotEmpty()) {
            studio.onNodeWithText(text(R.string.start_new)).performClick()
        }
        studio.onNodeWithText(text(R.string.export_file)).assertIsDisplayed()
        studio.onNodeWithText(text(R.string.layouts)).performClick()
        studio.onNodeWithText(text(R.string.grid)).assertIsDisplayed()
        capturePreview("studio-layouts")
        studio.onNodeWithText(text(R.string.grid)).performClick()
        studio.waitForIdle()
        check(DraftStore(studio.activity).read()?.placement == Placement.Grid)
        studio.onNodeWithContentDescription(text(R.string.back)).performClick()
        studio.onNodeWithText(text(R.string.choose_canvas)).assertIsDisplayed()
    }

    @Test fun removingLastPhotoKeepsTheBackgroundAndDisablesRemove() {
        val store = DraftStore(studio.activity)
        val background = CanvasBackground(color = android.graphics.Color.CYAN)
        val draft = Draft(CanvasFormat.Square, Placement.Grid, listOf(CanvasPhoto("file:///missing-preview.png")),
            background = background)
        store.save(draft)
        studio.activityRule.scenario.recreate()
        studio.onNodeWithText(studio.activity.getString(R.string.resume_draft), substring = true).performClick()
        val remove = studio.activity.getString(R.string.remove)
        studio.onNodeWithText(remove).performScrollTo().performClick()
        studio.onNodeWithText(studio.activity.getString(R.string.remove_confirm, 1)).assertIsDisplayed()
        studio.onNode(hasText(remove) and hasAnyAncestor(isDialog())).performClick()
        studio.onNodeWithText(remove).assertIsNotEnabled()
        check(store.read() == draft.copy(photos = emptyList()))
    }

    @Test fun canvasTapOffersCropAndPinchAndDragEditOnlyTheTouchedTile() {
        fun text(id: Int) = studio.activity.getString(id)
        val file = java.io.File(studio.activity.cacheDir, "touch-test.png")
        val bitmap = Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.RED)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val photo = CanvasPhoto(android.net.Uri.fromFile(file).toString())
        val store = DraftStore(studio.activity)
        store.save(Draft(CanvasFormat.Square, Placement.Free, listOf(photo, photo.copy(scale = .3f))))
        studio.activityRule.scenario.recreate()
        studio.onNodeWithText(text(R.string.resume_draft), substring = true).performClick()
        studio.waitUntil(10000) { studio.onAllNodesWithTag("canvas-photo-1", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val canvas = studio.onNodeWithTag("collage-canvas")
        canvas.performTouchInput { click(center) }
        studio.onNodeWithText(studio.activity.getString(R.string.crop_selected, 2)).performClick()
        studio.onNodeWithText(text(R.string.apply_crop)).performClick()
        studio.onNodeWithText(text(R.string.layouts)).performClick()
        studio.onNodeWithText(text(R.string.side_by_side)).performClick()
        canvas.performTouchInput {
            val point = Offset(width * .75f, height * .5f)
            pinch(point - Offset(10f, 0f), point + Offset(10f, 0f), point - Offset(32f, 0f), point + Offset(32f, 0f))
        }
        canvas.performTouchInput { swipe(Offset(width * .70f, center.y), Offset(width * .87f, center.y)) }
        studio.waitForIdle()
        val restored = checkNotNull(store.read())
        check(restored.photos[0].tile == TileView())
        check(restored.photos[1].tile.zoom > 1f && restored.photos[1].tile.x < .5f)
        val undo = studio.onNodeWithText(text(R.string.undo))
        undo.performScrollTo().performClick()
        undo.performClick()
        studio.waitForIdle()
        check(store.read()?.photos?.get(1)?.tile == TileView())
    }

    @Test fun gridPhotoEdgeDragResizesOnlyThatPhotoAndRaisesIt() {
        val store = DraftStore(studio.activity)
        val photo = CanvasPhoto("file:///grid-missing.png")
        store.save(Draft(CanvasFormat.Square, Placement.Grid, List(4) { photo }))
        studio.activityRule.scenario.recreate()
        studio.onNodeWithText(studio.activity.getString(R.string.resume_draft), substring = true).performClick()
        val canvas = studio.onNodeWithTag("collage-canvas")
        canvas.performTouchInput {
            swipe(Offset(width * .5f, height * .25f), Offset(width * .7f, height * .25f), durationMillis = 300)
        }
        studio.waitForIdle()
        val first = checkNotNull(store.read())
        check(abs(first.frame(0).right - .7f) < .08f) { "Photo 0 frame was ${first.frame(0)}" }
        check(abs(first.frame(1).left - .5f) < .02f && abs(first.frame(1).right - 1f) < .02f) {
            "Neighbour frame changed: ${first.frame(1)}"
        }
        check(first.drawOrder().last() == 0)
        canvas.performTouchInput {
            swipe(Offset(width * .25f, height * .5f), Offset(width * .25f, height * .62f), durationMillis = 300)
        }
        studio.waitForIdle()
        val second = checkNotNull(store.read())
        check(abs(second.frame(0).bottom - .62f) < .08f) { "Photo 0 frame was ${second.frame(0)}" }
        check(abs(second.frame(2).top - .5f) < .02f && abs(second.frame(2).bottom - 1f) < .02f) {
            "Neighbour frame changed: ${second.frame(2)}"
        }
        check(second.drawOrder().last() == 0)
    }

    @Test fun stampCardOpensFixedGuidesWithoutLayoutOrBackgroundTools() {
        fun text(id: Int) = studio.activity.getString(id)
        studio.onNodeWithText(text(R.string.stamp_a4)).performScrollTo().performClick()
        if (studio.onAllNodesWithText(text(R.string.start_new)).fetchSemanticsNodes().isNotEmpty()) {
            studio.onNodeWithText(text(R.string.start_new)).performClick()
        }
        studio.onNodeWithTag("stamp-guides").assertIsDisplayed()
        val draft = checkNotNull(DraftStore(studio.activity).read())
        check(draft.format == CanvasFormat.StampA4 && draft.placement == Placement.Stamp)
        check(studio.onAllNodesWithText(text(R.string.layouts)).fetchSemanticsNodes().isEmpty())
        check(studio.onAllNodesWithText(text(R.string.background)).fetchSemanticsNodes().isEmpty())
        check(studio.onAllNodesWithText(text(R.string.photo_border)).fetchSemanticsNodes().isEmpty())
    }

    @Test fun stampSheetDisablesAddingAfterFortyEightPhotos() {
        val store = DraftStore(studio.activity)
        store.save(Draft(CanvasFormat.StampA4, Placement.Stamp,
            List(StampLayout.CAPACITY) { CanvasPhoto("file:///stamp-$it.png") }))
        studio.activityRule.scenario.recreate()
        studio.onNodeWithText(studio.activity.getString(R.string.resume_draft), substring = true).performClick()
        studio.onNodeWithText(studio.activity.getString(R.string.add_short)).assertIsNotEnabled()
        check(store.read()?.photos?.size == StampLayout.CAPACITY)
    }

    @Test fun longPressThumbnailAsksToRemoveAndUndoRestoresIt() {
        val store = DraftStore(studio.activity)
        val draft = Draft(CanvasFormat.Square, Placement.Grid,
            listOf(CanvasPhoto("file:///long-a.png"), CanvasPhoto("file:///long-b.png")))
        store.save(draft)
        studio.activityRule.scenario.recreate()
        studio.onNodeWithText(studio.activity.getString(R.string.resume_draft), substring = true).performClick()
        studio.onNodeWithTag("photo-thumb-1").performTouchInput { longClick() }
        studio.onNodeWithText(studio.activity.getString(R.string.remove_confirm, 2)).assertIsDisplayed()
        studio.onNode(hasText(studio.activity.getString(R.string.remove)) and hasAnyAncestor(isDialog())).performClick()
        studio.waitForIdle()
        check(store.read()?.photos == listOf(draft.photos[0]))
        studio.onNodeWithText(studio.activity.getString(R.string.undo)).performScrollTo().performClick()
        studio.waitForIdle()
        check(store.read() == draft)
    }

    @Test fun swapDragCanBeUndoneAndRedoneWithoutChangingTheLayout() {
        val store = DraftStore(studio.activity)
        val original = Draft(CanvasFormat.Square, Placement.Row,
            listOf(CanvasPhoto("file:///one.png"), CanvasPhoto("file:///two.png", tile = TileView(2f, .2f, .8f))))
        store.save(original)
        studio.activityRule.scenario.recreate()
        studio.onNodeWithText(studio.activity.getString(R.string.resume_draft), substring = true).performClick()
        fun tool(id: Int) = studio.onNodeWithText(studio.activity.getString(id)).performScrollTo().performClick()
        tool(R.string.swap)
        studio.onNodeWithTag("collage-canvas").performTouchInput {
            swipe(Offset(width * .25f, center.y), Offset(width * .75f, center.y))
        }
        val swapped = original.copy(photos = original.photos.reversed())
        studio.waitForIdle()
        check(store.read() == swapped)
        tool(R.string.undo)
        check(store.read() == original)
        tool(R.string.redo)
        check(store.read() == swapped)
    }
}
