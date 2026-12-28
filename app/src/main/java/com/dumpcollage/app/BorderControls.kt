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
        ColorControls(border.color) { update(border.copy(color = it)) }
    }
}

@Composable
internal fun BackgroundControls(background: CanvasBackground, tiled: Boolean, update: (CanvasBackground) -> Unit, choose: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.background), style = MaterialTheme.typography.titleLarge)
        Button(onClick = choose) { Text(stringResource(R.string.background_image)) }
        if (background.uri != null) {
            Text(stringResource(R.string.background_blur, background.blur))
            Slider(value = background.blur.toFloat(), onValueChange = { update(background.copy(blur = it.roundToInt())) },
                valueRange = 0f..100f, steps = 99)
        }
        if (tiled) {
            Text(stringResource(R.string.spacing, background.spacing))
            Slider(value = background.spacing.toFloat(), onValueChange = { update(background.copy(spacing = it.roundToInt())) },
                valueRange = 0f..10f, steps = 9)
        }
        ColorControls(background.color) { update(background.copy(color = it, uri = null)) }
        TextButton(onClick = { update(CanvasBackground()) }) { Text(stringResource(R.string.clear_background)) }
    }
}

@Composable
private fun ColorControls(color: Int, update: (Int) -> Unit) {
    var hex by rememberSaveable(color) { mutableStateOf("%06X".format(color and 0xFFFFFF)) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            swatches.forEach { value ->
                val argb = android.graphics.Color.parseColor("#$value")
                Box(Modifier.size(48.dp).selectable(selected = color == argb, onClick = {
                    hex = value
                    update(argb)
                }).semantics { contentDescription = "#$value" }, contentAlignment = Alignment.Center) {
                    Spacer(Modifier.size(36.dp).background(Color(argb), CircleShape)
                        .border(if (color == argb) 3.dp else 1.dp,
                            if (color == argb) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape))
                    if (color == argb) Icon(Icons.Default.Check, null,
                        tint = if (Color(argb).luminance() > 0.179f) Color.Black else Color.White)
                }
            }
        }
        OutlinedTextField(value = hex, onValueChange = { input ->
            val value = input.removePrefix("#").uppercase()
            if (value.length <= 6 && value.all { it in "0123456789ABCDEF" }) {
                hex = value
                if (value.length == 6) update(android.graphics.Color.parseColor("#$value"))
            }
        }, label = { Text(stringResource(R.string.border_hex)) }, prefix = { Text("#") }, singleLine = true)
    }
}
