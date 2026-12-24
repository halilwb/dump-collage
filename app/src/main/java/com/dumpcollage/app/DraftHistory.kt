package com.dumpcollage.app

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel

/** Snapshots share immutable photo lists. One continuous edit has one undo point. */
internal class DraftHistory : ViewModel() {
    private val past = mutableStateListOf<Draft>()
    private val future = mutableStateListOf<Draft>()
    private var lastGroup: Any? = null
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    fun record(previous: Draft, group: Any?): Boolean {
        val newStep = group == null || group !== lastGroup
        val discarded = future.isNotEmpty() || (newStep && past.size == 30)
        if (newStep) {
            if (past.size == 30) past.removeAt(0)
            past.add(previous)
        }
        future.clear()
        lastGroup = group
        return discarded
    }

    fun undo(current: Draft): Draft {
        lastGroup = null
        future.add(current)
        return past.removeAt(past.lastIndex)
    }

    fun redo(current: Draft): Draft {
        lastGroup = null
        past.add(current)
        return future.removeAt(future.lastIndex)
    }

    fun clear() {
        past.clear()
        future.clear()
        lastGroup = null
    }

    fun retainedUris(current: Draft?): Set<String> = buildSet {
        current?.let { addAll(it.imageUris()) }
        for (draft in past + future) addAll(draft.imageUris())
    }
}
