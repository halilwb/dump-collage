package com.dumpcollage.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
internal fun CropDialog(photo: CanvasPhoto, aspect: Float, dismiss: () -> Unit, apply: (PhotoCrop) -> Unit) {
    var left by rememberSaveable { mutableFloatStateOf(photo.crop.left) }
    var top by rememberSaveable { mutableFloatStateOf(photo.crop.top) }
    var right by rememberSaveable { mutableFloatStateOf(photo.crop.right) }
    var bottom by rememberSaveable { mutableFloatStateOf(photo.crop.bottom) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.crop)) },
        confirmButton = { Button(onClick = { apply(PhotoCrop(left, top, right, bottom)) }) { Text(stringResource(R.string.apply_crop)) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.aspectRatio(aspect)) {
                        AsyncImage(photo.uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                        Canvas(Modifier.fillMaxSize()) {
                            val x = size.width * left
                            val y = size.height * top
                            val r = size.width * right
                            val b = size.height * bottom
                            val shade = Color.Black.copy(alpha = .62f)
                            drawRect(shade, size = Size(size.width, y))
                            drawRect(shade, Offset(0f, b), Size(size.width, size.height - b))
                            drawRect(shade, Offset(0f, y), Size(x, b - y))
                            drawRect(shade, Offset(r, y), Size(size.width - r, b - y))
                            drawRect(Color.White, Offset(x, y), Size(r - x, b - y), style = Stroke(2.dp.toPx()))
                        }
                    }
                }
                Text(stringResource(R.string.crop_horizontal))
                RangeSlider(value = left..right, onValueChange = { if (it.endInclusive - it.start >= .05f) {
                    left = it.start; right = it.endInclusive
                } })
                Text(stringResource(R.string.crop_vertical))
                RangeSlider(value = top..bottom, onValueChange = { if (it.endInclusive - it.start >= .05f) {
                    top = it.start; bottom = it.endInclusive
                } })
                TextButton(onClick = { left = 0f; top = 0f; right = 1f; bottom = 1f }) { Text(stringResource(R.string.crop_reset)) }
            }
        })
}
