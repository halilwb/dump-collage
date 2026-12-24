package com.dumpcollage.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val studioColors = darkColorScheme(
    background = Color(0xFF151419), surface = Color(0xFF201F26),
    surfaceVariant = Color(0xFF302F37), primary = Color(0xFFFFA795),
    onPrimary = Color(0xFF39110A), secondaryContainer = Color(0xFF62413E)
)

@Composable
internal fun LayoutDiagram(mode: Placement, modifier: Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier) {
        val line = 2.dp.toPx()
        drawRect(ink, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), style = Stroke(line))
        if (mode == Placement.Grid || mode == Placement.Row)
            drawLine(ink, Offset(center.x, 0f), Offset(center.x, size.height), line)
        if (mode == Placement.Grid || mode == Placement.Column)
            drawLine(ink, Offset(0f, center.y), Offset(size.width, center.y), line)
        if (mode == Placement.Free)
            drawRect(ink, Offset(size.width * .2f, size.height * .25f), Size(size.width * .45f, size.height * .5f), style = Stroke(line))
    }
}

@Composable
internal fun StudioHome(modifier: Modifier, draft: Draft?, resume: () -> Unit, choose: (CanvasFormat) -> Unit) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFFFFB891), Color(0xFFE8A8CD))),
            RoundedCornerShape(24.dp)).padding(24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.dump_collage_logo), contentDescription = null, modifier = Modifier.size(52.dp))
                Text(stringResource(R.string.app_name), color = Color(0xFF281B25),
                    style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            }
        }
        if (draft != null) {
            FilledTonalButton(onClick = resume, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.resume_draft) + " · " + stringResource(draft.format.label))
            }
        }
        Text(stringResource(R.string.choose_canvas), style = MaterialTheme.typography.titleLarge)
        CanvasFormat.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { format ->
                    Card(onClick = { choose(format) }, modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                LayoutDiagram(Placement.Free, Modifier.aspectRatio(format.ratio))
                            }
                            Text(stringResource(format.label), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
