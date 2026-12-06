package com.videosaver.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class HistoryItem(
    val name: String,
    val uri: String,
    val size: Long,
    val time: Long,
    val mime: String
)

data class UiState(
    val ready: Boolean = false,
    val engineStatus: String = "Preparing engine…",
    val link: String = "",
    val analyzing: Boolean = false,
    val info: VideoMeta? = null,
    val selectedHeight: Int = 0,
    val error: String? = null,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val statusLine: String = "",
    val message: String? = null,
    val history: List<HistoryItem> = emptyList(),
    val queue: List<QueuedDownload> = emptyList()
)

data class QueuedDownload(
    val id: String,
    val url: String,
    val height: Int,
    val audioOnly: Boolean,
    val audioFormat: String,
    val status: String = "Waiting",
    val progress: Float = 0f,
    val error: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx: Application get() = getApplication()
    private val prefs = ctx.getSharedPreferences("history", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var processId: String? = null
    @Volatile private var cancelled = false
    private var pendingAnalyze = false
    private var queueWorker: Job? = null
    private var activeQueueId: String? = null

    init {
        _state.update { it.copy(history = loadHistory()) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Engine.init(ctx)
                _state.update { it.copy(engineStatus = "Updating engine…") }
                try {
                    Engine.update(ctx)
                } catch (_: Exception) {
                    // offline or rate-limited: keep the bundled engine
                }
                _state.update { it.copy(ready = true, engineStatus = "") }
                startQueueWorker()
                if (pendingAnalyze) {
                    pendingAnalyze = false
                    analyze()
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Engine failed to start: ${e.message}", engineStatus = "") }
            }
        }
    }

    fun onLinkChange(text: String) {
        _state.update { it.copy(link = text) }
    }

    fun clear() {
        _state.update { it.copy(link = "", info = null, error = null, message = null) }
    }

    fun onShared(text: String?) {
        val url = extractUrl(text) ?: return
        _state.update { it.copy(link = url, info = null, error = null, message = null) }
        if (_state.value.ready) analyze() else pendingAnalyze = true
    }

    fun selectQuality(height: Int) {
        _state.update { it.copy(selectedHeight = height) }
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null) }
    }

    fun analyze() {
        val url = extractUrl(_state.value.link)
        if (url == null) {
            _state.update { it.copy(error = "Please paste a valid link (starting with http:// or https://).") }
            return
        }
        if (!_state.value.ready) {
            pendingAnalyze = true
            return
        }
        _state.update {
            it.copy(analyzing = true, error = null, info = null, message = null, selectedHeight = 0, link = url)
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val meta = Engine.analyze(url)
                _state.update { it.copy(analyzing = false, info = meta) }
            } catch (e: Exception) {
                _state.update { it.copy(analyzing = false, error = friendlyError(e)) }
            }
        }
    }

    fun download(audioOnly: Boolean, audioFormat: String = "mp3") {
        viewModelScope.launch(Dispatchers.IO) {
            performDownload(audioOnly, audioFormat)
        }
    }

    private suspend fun performDownload(audioOnly: Boolean, audioFormat: String) {
        val st = _state.value
        val info = st.info ?: return
        if (st.downloading || !st.ready) return
        val id = UUID.randomUUID().toString().take(8)
        processId = id
        cancelled = false
        val height = if (audioOnly) 0 else st.selectedHeight
        val expectedBytes = if (audioOnly) 0L else {
            info.qualities.firstOrNull { it.height == height }?.sizeBytes
                ?: info.qualities.firstOrNull { height == 0 || it.height <= height }?.sizeBytes
                ?: 0L
        }
        _state.update {
            it.copy(
                downloading = true,
                progress = 0f,
                downloadedBytes = 0L,
                statusLine = "Starting…",
                message = null,
                error = null
            )
        }
        try {
            val file = Engine.download(ctx, info.url, height, audioOnly, id, audioFormat) { p, eta, _, bytes ->
                val pct = p.coerceIn(0f, 100f)
                val sizeLine = if (bytes > 0L) {
                    "Downloaded ${humanSize(bytes)}" +
                        if (expectedBytes > 0L) " / ~${humanSize(expectedBytes)}" else ""
                } else {
                    ""
                }
                val line = when {
                    pct >= 100f -> listOf(sizeLine, "Processing…").filter(String::isNotBlank).joinToString(" · ")
                    eta > 0 -> listOf(sizeLine, "${pct.toInt()}%  ·  ETA ${fmtDur(eta)}")
                        .filter(String::isNotBlank).joinToString(" · ")
                    else -> listOf(sizeLine, "${pct.toInt()}%").filter(String::isNotBlank).joinToString(" · ")
                }
                _state.update { current ->
                    val queue = activeQueueId?.let { queueId ->
                        current.queue.map { queued ->
                            if (queued.id == queueId) queued.copy(progress = pct) else queued
                        }
                    } ?: current.queue
                    current.copy(progress = pct, downloadedBytes = bytes, statusLine = line, queue = queue)
                }
            }
            _state.update { it.copy(statusLine = "Saving ${humanSize(file.length())} to Downloads…") }
            val uri = Storage.saveToDownloads(ctx, file)
            val item = HistoryItem(
                name = file.name,
                uri = uri.toString(),
                size = file.length(),
                time = System.currentTimeMillis(),
                mime = Storage.mimeOf(file.name)
            )
            val newHistory = (listOf(item) + _state.value.history).take(30)
            saveHistory(newHistory)
            _state.update {
                it.copy(
                    history = newHistory,
                    message = "✅ Saved to Downloads/VideoSaver\n${file.name}"
                )
            }
        } catch (e: Exception) {
            if (cancelled) {
                _state.update { it.copy(message = "🚫 Download cancelled") }
            } else {
                _state.update { it.copy(error = friendlyError(e)) }
            }
        } finally {
            File(ctx.filesDir, "dl/$id").deleteRecursively()
            processId = null
            _state.update {
                it.copy(downloading = false, progress = 0f, downloadedBytes = 0L, statusLine = "")
            }
        }
    }

    fun enqueueDownloads(urls: List<String>, height: Int, audioOnly: Boolean, audioFormat: String) {
        val entries = urls.mapNotNull { extractUrl(it) }.distinct().map { url ->
            QueuedDownload(
                id = UUID.randomUUID().toString(),
                url = url,
                height = height,
                audioOnly = audioOnly,
                audioFormat = audioFormat
            )
        }
        if (entries.isEmpty()) return
        _state.update { current ->
            val existingUrls = current.queue.mapTo(mutableSetOf()) { it.url }
            val unique = entries.filter { existingUrls.add(it.url) }
            current.copy(queue = current.queue + unique)
        }
        startQueueWorker()
    }

    fun removeQueuedDownload(id: String) {
        if (activeQueueId == id) cancel()
        _state.update { current -> current.copy(queue = current.queue.filterNot { it.id == id }) }
    }

    fun retryQueuedDownload(id: String) {
        _state.update { current ->
            current.copy(
                queue = current.queue.map {
                    if (it.id == id && it.status == "Failed") it.copy(status = "Waiting", error = null, progress = 0f)
                    else it
                }
            )
        }
        startQueueWorker()
    }

    fun clearCompletedQueue() {
        _state.update { current -> current.copy(queue = current.queue.filterNot { it.status == "Completed" }) }
    }

    private fun startQueueWorker() {
        if (queueWorker?.isActive == true || !_state.value.ready) return
        queueWorker = viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val next = _state.value.queue.firstOrNull { it.status == "Waiting" } ?: break
                _state.update { current ->
                    current.copy(
                        link = next.url,
                        info = null,
                        error = null,
                        queue = current.queue.map {
                            if (it.id == next.id) it.copy(status = "Analyzing") else it
                        }
                    )
                }
                try {
                    val metadata = Engine.analyze(next.url)
                    _state.update {
                        it.copy(
                            info = metadata,
                            selectedHeight = next.height,
                            queue = it.queue.map { queued ->
                                if (queued.id == next.id) queued.copy(status = "Downloading") else queued
                            }
                        )
                    }
                    activeQueueId = next.id
                    performDownload(next.audioOnly, next.audioFormat)
                    val finished = _state.value.error == null && _state.value.message?.startsWith("✅") == true
                    _state.update { current ->
                        current.copy(
                            queue = current.queue.map {
                                if (it.id == next.id) {
                                    it.copy(status = if (finished) "Completed" else "Failed", error = current.error)
                                } else it
                            }
                        )
                    }
                } catch (e: Exception) {
                    _state.update { current ->
                        current.copy(
                            queue = current.queue.map {
                                if (it.id == next.id) it.copy(status = "Failed", error = friendlyError(e)) else it
                            }
                        )
                    }
                } finally {
                    activeQueueId = null
                }
            }
            queueWorker = null
        }
    }

    fun cancel() {
        cancelled = true
        processId?.let { Engine.cancel(it) }
    }

    fun updateEngine() {
        if (_state.value.downloading) return
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(engineStatus = "Updating engine…") }
            val result = try {
                Engine.update(ctx)
            } catch (e: Exception) {
                "failed (${e.message})"
            }
            _state.update { it.copy(engineStatus = "", message = "Engine update: $result") }
        }
    }

    fun removeFromHistory(item: HistoryItem) {
        val list = _state.value.history.filterNot { it.uri == item.uri && it.time == item.time }
        saveHistory(list)
        _state.update { it.copy(history = list) }
    }

    fun deleteHistoryItem(index: Int) {
        val item = _state.value.history.getOrNull(index) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Storage.deleteDownload(ctx, item)
                val list = _state.value.history.filterNot { it.uri == item.uri && it.time == item.time }
                saveHistory(list)
                _state.update { it.copy(history = list, message = "Removed ${item.name}") }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Could not delete ${item.name}: ${e.message}") }
            }
        }
    }

    fun renameHistoryItem(index: Int, requestedName: String) {
        val item = _state.value.history.getOrNull(index) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (newName, newUri) = Storage.renameDownload(ctx, item, requestedName)
                val list = _state.value.history.map {
                    if (it.uri == item.uri && it.time == item.time) {
                        it.copy(name = newName, uri = newUri.toString())
                    } else it
                }
                saveHistory(list)
                _state.update { it.copy(history = list, message = "Renamed to $newName") }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Could not rename ${item.name}: ${e.message}") }
            }
        }
    }

    private fun loadHistory(): List<HistoryItem> {
        return try {
            val arr = JSONArray(prefs.getString("items", "[]"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                HistoryItem(
                    o.getString("name"), o.getString("uri"), o.optLong("size"),
                    o.optLong("time"), o.optString("mime", "video/*")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveHistory(list: List<HistoryItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("name", it.name).put("uri", it.uri).put("size", it.size)
                    .put("time", it.time).put("mime", it.mime)
            )
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }
}
