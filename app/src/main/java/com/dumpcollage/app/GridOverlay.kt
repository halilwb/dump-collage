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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Four edge handles for the selected grid photo. Only its own frame changes when dragged. */
@Composable
internal fun GridHandles(draft: Draft, selected: Int, active: GridResize?, modifier: Modifier) {
    if (draft.placement != Placement.Grid || draft.photos.size < 2 || selected !in draft.photos.indices) return
    val accent = MaterialTheme.colorScheme.primary
    val frame = draft.frame(selected)
    Canvas(modifier.testTag("grid-handles")) {
        val left = frame.left * size.width
        val top = frame.top * size.height
        val right = frame.right * size.width
        val bottom = frame.bottom * size.height
        val outline = 2.dp.toPx()
        drawRect(Color.Black.copy(alpha = .45f), Offset(left - outline / 2, top - outline / 2),
            Size(right - left + outline, bottom - top + outline), style = Stroke(outline + 2.dp.toPx()))
        drawRect(Color.White, Offset(left, top), Size(right - left, bottom - top), style = Stroke(outline))
        val shadow = Color.Black.copy(alpha = .45f)
        val grip = Color(0xFF302331)
        val corner = CornerRadius(5.dp.toPx())

        fun verticalHandle(x: Float, y: Float, edge: GridEdge) {
            val on = active == GridResize(selected, edge)
            val w = 10.dp.toPx()
            val h = 32.dp.toPx()
            drawRoundRect(shadow, Offset(x - w / 2 - 1.dp.toPx(), y - h / 2 - 1.dp.toPx()),
                Size(w + 2.dp.toPx(), h + 2.dp.toPx()), corner)
            drawRoundRect(if (on) accent else Color.White, Offset(x - w / 2, y - h / 2), Size(w, h), corner)
            drawLine(if (on) Color.White else grip, Offset(x, y - 5.dp.toPx()), Offset(x, y + 5.dp.toPx()),
                strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
        }
        fun horizontalHandle(x: Float, y: Float, edge: GridEdge) {
            val on = active == GridResize(selected, edge)
            val w = 32.dp.toPx()
            val h = 10.dp.toPx()
            drawRoundRect(shadow, Offset(x - w / 2 - 1.dp.toPx(), y - h / 2 - 1.dp.toPx()),
                Size(w + 2.dp.toPx(), h + 2.dp.toPx()), corner)
            drawRoundRect(if (on) accent else Color.White, Offset(x - w / 2, y - h / 2), Size(w, h), corner)
            drawLine(if (on) Color.White else grip, Offset(x - 5.dp.toPx(), y), Offset(x + 5.dp.toPx(), y),
                strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
        }
        val midX = (left + right) / 2f
        val midY = (top + bottom) / 2f
        val margin = 8.dp.toPx()
        verticalHandle(left.coerceIn(margin, size.width - margin), midY, GridEdge.Left)
        verticalHandle(right.coerceIn(margin, size.width - margin), midY, GridEdge.Right)
        horizontalHandle(midX, top.coerceIn(margin, size.height - margin), GridEdge.Top)
        horizontalHandle(midX, bottom.coerceIn(margin, size.height - margin), GridEdge.Bottom)
    }
}
