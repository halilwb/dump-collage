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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StudioTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFFFFB49C), onPrimary = Color(0xFF531E0E),
        primaryContainer = Color(0xFF713923), onPrimaryContainer = Color(0xFFFFDBCD),
        tertiaryContainer = Color(0xFF334C43), onTertiaryContainer = Color(0xFFBEEBDD)
    ) else expressiveLightColorScheme().copy(
        primary = Color(0xFF923C20), onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDBCD), onPrimaryContainer = Color(0xFF481A09),
        tertiaryContainer = Color(0xFFC8EBDD), onTertiaryContainer = Color(0xFF13382E)
    )
    MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive(), content = content)
}

@Composable
internal fun LayoutDiagram(mode: Placement, modifier: Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier) {
        val line = 2.dp.toPx()
        drawRect(ink, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), style = Stroke(line))
        if (mode in listOf(Placement.LeadLeft, Placement.LeadTop, Placement.Filmstrip, Placement.RandomTiles)) {
            for (index in 0..3) {
                val cell = mode.frame(CanvasPhoto(""), index, 4)
                drawRect(ink, Offset(cell.left * size.width, cell.top * size.height),
                    Size(cell.width() * size.width, cell.height() * size.height), style = Stroke(line))
            }
        }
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
    val colors = MaterialTheme.colorScheme
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 680.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(painterResource(R.drawable.dump_collage_logo), null, Modifier.size(36.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
            }
            Surface(shape = RoundedCornerShape(32.dp, 32.dp, 8.dp, 32.dp),
                color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.new_collage), style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(R.string.choose_canvas), style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black)
                    }
                    // Two overlapping sheets echo the paper emerging from the app's printer mark.
                    Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                        Spacer(Modifier.size(46.dp, 62.dp).rotate(-17f).background(colors.primary, RoundedCornerShape(5.dp)))
                        Box(Modifier.offset(8.dp, 3.dp).rotate(9f).size(46.dp, 62.dp)
                            .background(colors.surfaceBright, RoundedCornerShape(5.dp)).padding(6.dp)) {
                            androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides colors.primary) {
                                LayoutDiagram(Placement.Column, Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
            if (draft != null) {
                FilledTonalButton(onClick = resume, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.resume_draft) + " · " + stringResource(draft.format.label))
                }
            }
            Text(stringResource(R.string.print_formats), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CanvasFormat.entries.filter { it.print && it != CanvasFormat.StampA4 }.forEach { format ->
                    Surface(onClick = { choose(format) }, modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.extraLarge, color = colors.tertiaryContainer,
                        contentColor = colors.onTertiaryContainer) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Image(painterResource(R.drawable.dump_collage_logo), null, Modifier.size(38.dp))
                                Icon(painterResource(R.drawable.ic_page_orientation), contentDescription = null,
                                    modifier = Modifier.size(24.dp).rotate(if (format == CanvasFormat.A4Landscape) 90f else 0f))
                            }
                            Text(stringResource(format.label), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Surface(onClick = { choose(CanvasFormat.StampA4) }, modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge, color = colors.tertiaryContainer,
                contentColor = colors.onTertiaryContainer) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Image(painterResource(R.drawable.ic_stamp), null, Modifier.size(42.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(CanvasFormat.StampA4.label), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.stamp_details), style = MaterialTheme.typography.bodySmall,
                            color = colors.onTertiaryContainer.copy(alpha = .78f))
                    }
                }
            }
            Text(stringResource(R.string.screen_formats), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val formats = CanvasFormat.entries.filterNot { it.print }
                formats.forEachIndexed { index, format ->
                    val top = if (index == 0) 24.dp else 6.dp
                    val bottom = if (index == formats.lastIndex) 24.dp else 6.dp
                    Surface(onClick = { choose(format) }, shape = RoundedCornerShape(top, top, bottom, bottom),
                        color = colors.surfaceContainerHigh) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(Modifier.widthIn(min = 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                when (format) {
                                    CanvasFormat.Story -> Icon(painterResource(R.drawable.ic_instagram), stringResource(R.string.instagram))
                                    CanvasFormat.Square -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(painterResource(R.drawable.ic_instagram), stringResource(R.string.instagram))
                                            Icon(painterResource(R.drawable.ic_twitter), stringResource(R.string.twitter))
                                        }
                                        Text(stringResource(R.string.feed), style = MaterialTheme.typography.labelSmall)
                                    }
                                    else -> Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                        LayoutDiagram(Placement.Grid, Modifier.aspectRatio(format.ratio))
                                    }
                                }
                            }
                            Column {
                                Text(stringResource(format.label), style = MaterialTheme.typography.titleMedium)
                                Text("${format.width} × ${format.height} px", style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
