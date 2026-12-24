package com.dumpcollage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { MaterialTheme(colorScheme = studioColors) { CollageApp() } }
    }
}

@Composable
private fun CollageApp() {
    val context = LocalContext.current
    val store = remember { DraftStore(context) }
    var draft by remember { mutableStateOf(store.read()) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<CanvasFormat?>(null) }
    fun save(value: Draft) {
        val previous = draft
        draft = value
        store.save(value)
        if (previous != null && previous.photos !== value.photos) {
            val removed = previous.photos.map { it.uri }.toSet() - value.photos.map { it.uri }.toSet()
            for (uri in removed) {
                try {
                    context.contentResolver.releasePersistableUriPermission(
                        android.net.Uri.parse(uri), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: SecurityException) {
                    // The provider may already have revoked this grant.
                }
            }
        }
    }
    fun start(format: CanvasFormat) {
        save(Draft(format, Placement.Free, emptyList()))
        editing = true
        pending = null
    }
    pending?.let { format ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text(stringResource(R.string.replace_draft)) },
            confirmButton = { TextButton(onClick = { start(format) }) { Text(stringResource(R.string.start_new)) } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(android.R.string.cancel)) } })
    }
    BackHandler(enabled = editing) { editing = false }
    Scaffold { insets ->
        val current = draft
        val content = Modifier.fillMaxSize().padding(insets)
        if (!editing || current == null) {
            StudioHome(content, current, resume = { editing = true }) { option ->
                if (current?.photos.isNullOrEmpty()) start(option) else pending = option
            }
        } else {
            PhotoEditor(current, content, onChange = ::save, onBack = { editing = false })
        }
    }
}
