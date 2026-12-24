package com.dumpcollage.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

class StudioNavigationTest {
    @get:Rule val studio = createAndroidComposeRule<MainActivity>()

    @Test fun canvasCardOpensEditorAndLayoutSheet() {
        fun text(id: Int) = studio.activity.getString(id)
        studio.onNodeWithText(text(R.string.a4_portrait)).performScrollTo().performClick()
        if (studio.onAllNodesWithText(text(R.string.start_new)).fetchSemanticsNodes().isNotEmpty()) {
            studio.onNodeWithText(text(R.string.start_new)).performClick()
        }
        studio.onNodeWithText(text(R.string.export_file)).assertIsDisplayed()
        studio.onNodeWithText(text(R.string.layouts)).performClick()
        studio.onNodeWithText(text(R.string.grid)).performClick()
        studio.waitForIdle()
        check(DraftStore(studio.activity).read()?.placement == Placement.Grid)
        studio.onNodeWithContentDescription(text(R.string.back)).performClick()
        studio.onNodeWithText(text(R.string.choose_canvas)).assertIsDisplayed()
    }
}
