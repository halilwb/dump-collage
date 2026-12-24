package com.dumpcollage.app

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Editor-only stamp cell placeholders and 21 x 25 mm punch window guides. Never exported. */
@Composable
internal fun StampOverlay(draft: Draft, selected: Int, modifier: Modifier) {
    if (draft.format != CanvasFormat.StampA4) return
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.testTag("stamp-guides")) {
        val emptyColor = Color(0xFF8A817A).copy(alpha = .55f)
        val guideColor = Color(0xFF5C534B).copy(alpha = .72f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
        for (index in 0 until StampLayout.CAPACITY) {
            if (index >= draft.photos.size) {
                val cell = StampLayout.cell(index)
                drawRect(emptyColor,
                    Offset(cell.left * size.width, cell.top * size.height),
                    Size(cell.width() * size.width, cell.height() * size.height),
                    style = Stroke(.75.dp.toPx()))
            } else {
                val window = StampLayout.punchWindow(index)
                val isSelected = index == selected
                drawRect(if (isSelected) accent else guideColor,
                    Offset(window.left * size.width, window.top * size.height),
                    Size(window.width() * size.width, window.height() * size.height),
                    style = Stroke(if (isSelected) 1.8.dp.toPx() else 1.dp.toPx(), pathEffect = dash))
            }
        }
    }
}
