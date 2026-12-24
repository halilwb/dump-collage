package com.dumpcollage.app

import android.graphics.RectF

/** Fixed print layout: 6 x 8 = 48 stamps on A4, dimensions in millimetres. */
internal object StampLayout {
    const val COLUMNS = 6
    const val ROWS = 8
    const val CAPACITY = COLUMNS * ROWS
    const val PAGE_WIDTH_MM = 210f
    const val PAGE_HEIGHT_MM = 297f
    const val CELL_WIDTH_MM = 26f
    const val CELL_HEIGHT_MM = 30f
    const val GAP_MM = 5f
    const val ORIGIN_X_MM = 14.5f
    const val ORIGIN_Y_MM = 11f
    const val WINDOW_WIDTH_MM = 21f
    const val WINDOW_HEIGHT_MM = 25f
    private const val WINDOW_INSET_MM = (CELL_WIDTH_MM - WINDOW_WIDTH_MM) / 2f

    fun cell(index: Int): RectF {
        if (index !in 0 until CAPACITY) return RectF()
        val column = index % COLUMNS
        val row = index / COLUMNS
        val left = ORIGIN_X_MM + column * (CELL_WIDTH_MM + GAP_MM)
        val top = ORIGIN_Y_MM + row * (CELL_HEIGHT_MM + GAP_MM)
        return RectF(left / PAGE_WIDTH_MM, top / PAGE_HEIGHT_MM,
            (left + CELL_WIDTH_MM) / PAGE_WIDTH_MM, (top + CELL_HEIGHT_MM) / PAGE_HEIGHT_MM)
    }

    fun punchWindow(index: Int): RectF {
        if (index !in 0 until CAPACITY) return RectF()
        val column = index % COLUMNS
        val row = index / COLUMNS
        val left = ORIGIN_X_MM + column * (CELL_WIDTH_MM + GAP_MM) + WINDOW_INSET_MM
        val top = ORIGIN_Y_MM + row * (CELL_HEIGHT_MM + GAP_MM) + WINDOW_INSET_MM
        return RectF(left / PAGE_WIDTH_MM, top / PAGE_HEIGHT_MM,
            (left + WINDOW_WIDTH_MM) / PAGE_WIDTH_MM, (top + WINDOW_HEIGHT_MM) / PAGE_HEIGHT_MM)
    }
}
