package com.gamescheck.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

object Store {
    private const val KEEP_DAYS = 90

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state

    private var file: File? = null
    private val io = Executors.newSingleThreadExecutor()

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "gamescheck.json")
        file = f
        if (f.exists()) {
            runCatching { _state.value = AppState.fromJsonText(f.readText()) }
        }
        val s = _state.value
        trim(s)
        _state.value = s.copy(revision = s.revision + 1)
        persist()
    }

    private fun trim(s: AppState) {
        s.dayOf(LocalDate.now().toString())
        val keepFrom = LocalDate.now().minusDays(KEEP_DAYS.toLong()).toString()
        s.records.keys.filter { it < keepFrom }.forEach { s.records.remove(it) }
        if (s.groups.isEmpty()) s.groups.add(DEFAULT_GROUP)
        s.groups.toList().forEach { g ->
            if (s.apps.any { it.group == g }) return@forEach
            if (g != DEFAULT_GROUP) s.groups.remove(g)
        }
        s.collapsed.removeAll { g -> !s.groups.contains(g) }
        if (!s.groups.contains(s.settings.lastAddGroup)) s.settings.lastAddGroup = s.groups.firstOrNull() ?: DEFAULT_GROUP
    }

    fun snapshot(): AppState = _state.value

    fun update(block: (AppState) -> Unit) {
        val s = _state.value
        block(s)
        _state.value = s.copy(revision = s.revision + 1)
        persist()
    }

    fun replaceAll(state: AppState) {
        _state.value = state.copy(revision = _state.value.revision + 1)
        persist()
    }

    fun persist() {
        val snapshot = _state.value
        val target = file ?: return
        val text = runCatching { snapshot.toJsonText() }.getOrNull() ?: return
        io.execute { runCatching { target.writeText(text) } }
    }

    fun exportText(): String = _state.value.toJsonText()
}
