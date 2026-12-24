package com.dumpcollage.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import android.content.ContentValues
import android.provider.MediaStore
import org.junit.Rule
import org.junit.Test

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
}
