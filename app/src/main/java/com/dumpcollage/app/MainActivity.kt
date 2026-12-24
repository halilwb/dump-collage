package com.dumpcollage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

private enum class CanvasFormat(val label: Int, val ratio: Float) {
    A4Portrait(R.string.a4_portrait, 210f / 297),
    A4Landscape(R.string.a4_landscape, 297f / 210),
    Story(R.string.story, 9f / 16),
    Square(R.string.square, 1f),
    Wide(R.string.wide, 16f / 9)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { CollageApp() } }
    }
}

@Composable
private fun CollageApp() {
    var selected by rememberSaveable { mutableStateOf<CanvasFormat?>(null) }
    BackHandler(enabled = selected != null) { selected = null }
    Scaffold { insets ->
        val format = selected
        val content = Modifier.fillMaxSize().padding(insets).padding(20.dp)
        if (format == null) {
            Column(content.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
                Text(stringResource(R.string.choose_canvas), style = MaterialTheme.typography.titleMedium)
                CanvasFormat.entries.forEach { option ->
                    OutlinedButton(onClick = { selected = option }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(option.label))
                    }
                }
            }
        } else {
            PhotoEditor(format.label, format.ratio, content, onBack = { selected = null })
        }
    }
}
