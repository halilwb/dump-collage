package com.dumpcollage.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.graphics.drawable.toBitmap
import coil.compose.SubcomposeAsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun BackgroundImage(uri: String, blur: Int, format: CanvasFormat, modifier: Modifier) {
    val context = LocalContext.current
    val description = stringResource(R.string.background)
    if (blur <= 0) {
        SubcomposeAsyncImage(model = uri, contentDescription = description, modifier = modifier,
            contentScale = ContentScale.Crop, error = { Text(stringResource(R.string.photo_error), color = Color.Black) })
        return
    }
    var source by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(uri) { mutableStateOf(false) }
    LaunchedEffect(uri) {
        source = null
        failed = false
        val request = ImageRequest.Builder(context).data(uri).allowHardware(false).size(1024).build()
        val result = context.imageLoader.execute(request)
        val bitmap = (result as? SuccessResult)?.drawable?.toBitmap()
        if (bitmap == null) failed = true else source = bitmap
    }
    val preview by produceState<ImageBitmap?>(null, source, blur, format) {
        val bitmap = source
        value = if (bitmap == null) null else withContext(Dispatchers.Default) {
            blurredBackground(bitmap, blur, format.width, format.height).asImageBitmap()
        }
    }
    when {
        preview != null -> Image(preview!!, description, modifier, contentScale = ContentScale.Crop)
        failed -> Box(modifier, contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.photo_error), color = Color.Black)
        }
    }
}
