package com.dumpcollage.app

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Handles on every shared grid edge. Touch handling lives in the canvas gesture modifier. */
@Composable
internal fun GridHandles(draft: Draft, active: GridDivider?, modifier: Modifier) {
    if (draft.placement != Placement.Grid || draft.photos.size < 2) return
    val accent = MaterialTheme.colorScheme.primary
    val columns = gridColumnCount(draft.photos.size)
    val rows = gridRowCount(draft.photos.size)
    val columnCuts = draft.grid.columnCuts(columns)
    val rowCuts = draft.grid.rowCuts(rows)
    val xs = listOf(0f) + columnCuts + listOf(1f)
    val ys = listOf(0f) + rowCuts + listOf(1f)
    Canvas(modifier.testTag("grid-handles")) {
        val thin = 1.5.dp.toPx()
        val activeStroke = 3.dp.toPx()
        val edge = Color.White.copy(alpha = .7f)
        columnCuts.forEachIndexed { boundary, cut ->
            val x = cut * size.width
            val selected = active == GridDivider(GridLine.Vertical, boundary)
            drawLine(if (selected) accent else edge, Offset(x, 0f), Offset(x, size.height),
                strokeWidth = if (selected) activeStroke else thin)
        }
        rowCuts.forEachIndexed { boundary, cut ->
            val y = cut * size.height
            val selected = active == GridDivider(GridLine.Horizontal, boundary)
            drawLine(if (selected) accent else edge, Offset(0f, y), Offset(size.width, y),
                strokeWidth = if (selected) activeStroke else thin)
        }
        val shadow = Color.Black.copy(alpha = .45f)
        val grip = Color(0xFF302331)
        columnCuts.forEachIndexed { boundary, cut ->
            val x = cut * size.width
            val selected = active == GridDivider(GridLine.Vertical, boundary)
            for (row in 0 until rows) {
                val cy = (ys[row] + ys[row + 1]) / 2f * size.height
                val w = 10.dp.toPx()
                val h = 32.dp.toPx()
                drawRoundRect(shadow, Offset(x - w / 2 - 1.dp.toPx(), cy - h / 2 - 1.dp.toPx()),
                    Size(w + 2.dp.toPx(), h + 2.dp.toPx()), CornerRadius(w))
                drawRoundRect(if (selected) accent else Color.White, Offset(x - w / 2, cy - h / 2),
                    Size(w, h), CornerRadius(w))
                drawLine(if (selected) Color.White else grip, Offset(x, cy - 5.dp.toPx()), Offset(x, cy + 5.dp.toPx()),
                    strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        rowCuts.forEachIndexed { boundary, cut ->
            val y = cut * size.height
            val selected = active == GridDivider(GridLine.Horizontal, boundary)
            for (column in 0 until columns) {
                val cx = (xs[column] + xs[column + 1]) / 2f * size.width
                val w = 32.dp.toPx()
                val h = 10.dp.toPx()
                drawRoundRect(shadow, Offset(cx - w / 2 - 1.dp.toPx(), y - h / 2 - 1.dp.toPx()),
                    Size(w + 2.dp.toPx(), h + 2.dp.toPx()), CornerRadius(h))
                drawRoundRect(if (selected) accent else Color.White, Offset(cx - w / 2, y - h / 2),
                    Size(w, h), CornerRadius(h))
                drawLine(if (selected) Color.White else grip, Offset(cx - 5.dp.toPx(), y), Offset(cx + 5.dp.toPx(), y),
                    strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}
