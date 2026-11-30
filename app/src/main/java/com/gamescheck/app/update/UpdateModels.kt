package com.gamescheck.app.update

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val sha256Url: String?
)

object Versions {
    fun normalize(tag: String): String =
        tag.trim().removePrefix("v").removePrefix("V").substringBefore("-").substringBefore("+")

    fun compare(a: String, b: String): Int {
        val pa = normalize(a).split(".").map { it.toIntOrNull() ?: 0 }
        val pb = normalize(b).split(".").map { it.toIntOrNull() ?: 0 }
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun isNewer(remote: String, current: String): Boolean = compare(remote, current) > 0
}

object UpdateRuntime {
    const val IDLE = "idle"
    const val DOWNLOADING = "downloading"
    const val VERIFYING = "verifying"
    const val DONE = "done"
    const val FAILED = "failed"

    data class State(
        val status: String = IDLE,
        val progress: Int = 0,
        val received: Long = 0,
        val total: Long = 0,
        val version: String = "",
        val path: String? = null,
        val error: String? = null
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    fun publish(state: State) {
        _state.value = state
    }

    fun reset() {
        _state.value = State()
    }
}

object UpdateUi {
    val available = MutableStateFlow<ReleaseInfo?>(null)
    val checking = MutableStateFlow(false)
}
