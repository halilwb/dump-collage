package com.dumpcollage.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val swatches = listOf("FFFFFF", "17151B", "FFA795", "F3CD68", "65CBB3", "72B6EF", "B594EB")

@Composable
internal fun BorderControls(border: PhotoBorder, update: (PhotoBorder) -> Unit) {
    var hex by rememberSaveable { mutableStateOf("%06X".format(border.color and 0xFFFFFF)) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.photo_border), style = MaterialTheme.typography.titleLarge)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.border_width, border.percent), style = MaterialTheme.typography.titleMedium)
                Slider(value = border.percent.toFloat(), onValueChange = { update(border.copy(percent = it.roundToInt())) },
                    valueRange = 0f..10f, steps = 9)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            swatches.forEach { value ->
                val argb = android.graphics.Color.parseColor("#$value")
                Box(Modifier.size(48.dp).selectable(selected = border.color == argb, onClick = {
                    hex = value
                    update(border.copy(color = argb))
                }).semantics { contentDescription = "#$value" }, contentAlignment = Alignment.Center) {
                    Spacer(Modifier.size(36.dp).background(Color(argb), CircleShape)
                        .border(if (border.color == argb) 3.dp else 1.dp,
                            if (border.color == argb) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape))
                    if (border.color == argb) Icon(Icons.Default.Check, null,
                        tint = if (Color(argb).luminance() > 0.179f) Color.Black else Color.White)
                }
            }
        }
        OutlinedTextField(value = hex, onValueChange = { input ->
            val value = input.removePrefix("#").uppercase()
            if (value.length <= 6 && value.all { it in "0123456789ABCDEF" }) {
                hex = value
                if (value.length == 6) update(border.copy(color = android.graphics.Color.parseColor("#$value")))
            }
        }, label = { Text(stringResource(R.string.border_hex)) }, prefix = { Text("#") }, singleLine = true)
    }
}
