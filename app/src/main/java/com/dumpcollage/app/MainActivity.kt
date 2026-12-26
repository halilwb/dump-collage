package com.dumpcollage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

class MainActivity : ComponentActivity() {
    private val history by viewModels<DraftHistory>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { StudioTheme { CollageApp(history) } }
    }
}

@Composable
private fun CollageApp(history: DraftHistory) {
    val context = LocalContext.current
    val store = remember { DraftStore(context) }
    var draft by remember { mutableStateOf(store.read()) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<CanvasFormat?>(null) }
    fun persist(value: Draft) {
        draft = value
        store.save(value)
    }
    fun pruneGrants() {
        val retained = history.retainedUris(draft)
        for (grant in context.contentResolver.persistedUriPermissions) {
            if (grant.uri.toString() !in retained) {
                try {
                    context.contentResolver.releasePersistableUriPermission(
                        grant.uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: SecurityException) {
                    // The provider may already have revoked this grant.
                }
            }
        }
    }
    LaunchedEffect(Unit) { pruneGrants() }
    fun edit(value: Draft, group: Any?) {
        val previous = draft ?: return
        if (previous == value) return
        val discarded = history.record(previous, group)
        persist(value)
        if (discarded) pruneGrants()
    }
    fun start(format: CanvasFormat) {
        history.clear()
        val placement = if (format == CanvasFormat.StampA4) Placement.Stamp else Placement.Free
        persist(Draft(format, placement, emptyList()))
        pruneGrants()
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
                if (current == null || (current.photos.isEmpty() && current.background == CanvasBackground())) start(option) else pending = option
            }
        } else {
            PhotoEditor(current, content, onChange = { edit(it, null) }, onContinuousChange = ::edit,
                canUndo = history.canUndo, canRedo = history.canRedo,
                undo = { draft?.let { if (history.canUndo) persist(history.undo(it)) } },
                redo = { draft?.let { if (history.canRedo) persist(history.redo(it)) } },
                onBack = { editing = false })
        }
    }
}
