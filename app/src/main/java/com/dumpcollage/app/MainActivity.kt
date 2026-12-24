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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { CollageApp() } }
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
        val content = Modifier.fillMaxSize().padding(insets).padding(20.dp)
        if (!editing || current == null) {
            Column(content.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
                if (current != null) {
                    Button(onClick = { editing = true }) { Text(stringResource(R.string.resume_draft)) }
                }
                Text(stringResource(R.string.choose_canvas), style = MaterialTheme.typography.titleMedium)
                CanvasFormat.entries.forEach { option ->
                    OutlinedButton(onClick = {
                        if (current?.photos.isNullOrEmpty()) start(option) else pending = option
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(option.label))
                    }
                }
            }
        } else {
            PhotoEditor(current, content, onChange = ::save, onBack = { editing = false })
        }
    }
}
