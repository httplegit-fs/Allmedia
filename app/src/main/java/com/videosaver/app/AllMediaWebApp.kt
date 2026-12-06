package com.videosaver.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.WebViewAssetLoader
import com.google.firebase.FirebaseApp
import org.json.JSONArray
import org.json.JSONObject

private const val APP_ASSETS_HOST = "appassets.androidplatform.net"
private const val START_PAGE = "https://$APP_ASSETS_HOST/assets/screens/welcome/Welcome.html"
private const val HOME_PAGE = "https://$APP_ASSETS_HOST/assets/screens/home/BlackHoleHome.html"
private const val FIRST_LAUNCH_KEY = "all_media_first_launch_done_v1"

@Composable
fun AllMediaWebApp(vm: MainViewModel) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<PendingDownload?>(null) }
    var pendingQueue by remember { mutableStateOf<PendingQueue?>(null) }
    LaunchedEffect(Unit) {
        if (FirebaseApp.getApps(context).isNotEmpty() &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val request = pendingDownload
        val queued = pendingQueue
        pendingDownload = null
        pendingQueue = null
        if (granted && request != null) {
            vm.selectQuality(request.height)
            vm.download(request.audioOnly, request.audioFormat)
        } else if (granted && queued != null) {
            vm.enqueueDownloads(queued.urls, queued.height, queued.audioOnly, queued.audioFormat)
        } else if (!granted) {
            Toast.makeText(context, "Storage permission is required to save downloads.", Toast.LENGTH_LONG).show()
        }
    }

    fun requestDownload(height: Int, audioOnly: Boolean, audioFormat: String) {
        if (android.os.Build.VERSION.SDK_INT <= 28 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingQueue = null
            pendingDownload = PendingDownload(height, audioOnly, audioFormat)
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            vm.selectQuality(height)
            vm.download(audioOnly, audioFormat)
        }
    }

    fun requestQueue(urls: List<String>, height: Int, audioOnly: Boolean, audioFormat: String) {
        if (android.os.Build.VERSION.SDK_INT <= 28 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(context, "Allow storage access before adding downloads to the queue.", Toast.LENGTH_LONG).show()
            pendingDownload = null
            pendingQueue = PendingQueue(urls, height, audioOnly, audioFormat)
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            vm.enqueueDownloads(urls, height, audioOnly, audioFormat)
        }
    }

    BackHandler(enabled = canGoBack) {
        webView?.goBack()
        canGoBack = webView?.canGoBack() == true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
            val assetLoader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(viewContext))
                .build()
            WebView(viewContext).apply {
                webView = this
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                settings.textZoom = 100
                addJavascriptInterface(
                    NativeWebBridge(
                        viewContext,
                        vm,
                        this,
                        requestDownload = ::requestDownload,
                        requestQueue = ::requestQueue
                    ),
                    "AndroidApp"
                )
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest
                    ) = assetLoader.shouldInterceptRequest(request.url)

                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest
                    ): Boolean {
                        val uri = request.url
                        if (uri.host == APP_ASSETS_HOST && uri.path.orEmpty().startsWith("/assets/screens/")) {
                            return false
                        }
                        if (uri.scheme == "https" || uri.scheme == "http" || uri.scheme == "mailto") {
                            return try {
                                viewContext.startActivity(
                                    Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                                true
                            } catch (_: ActivityNotFoundException) {
                                true
                            }
                        }
                        return true
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        super.onPageFinished(view, url)
                        canGoBack = view.canGoBack()
                        if (!url.startsWith("https://$APP_ASSETS_HOST/assets/screens/")) return
                        val bridgeScript = viewContext.assets.open("native-bridge.js")
                            .bufferedReader()
                            .use { it.readText() }
                        view.evaluateJavascript(bridgeScript) {
                            view.evaluateJavascript(
                                "window.allMediaNativeStateUpdated(${stateJson(vm.state.value)});",
                                null
                            )
                        }
                    }
                }
                loadUrl(START_PAGE)
            }
            },
            update = { webView = it }
        )

        if (state.maintenanceMode) {
            BackHandler(enabled = true) {}
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {},
                color = Bg
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "All Media",
                        color = Purple,
                        style = androidx.compose.material3.MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Under maintenance",
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                        style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(top = 20.dp)
                    )
                    Text(
                        text = state.maintenanceMessage,
                        color = TextDim,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        }
    }

    LaunchedEffect(state) {
        webView?.evaluateJavascript(
            "window.allMediaNativeStateUpdated?.(${stateJson(state)});",
            null
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                removeJavascriptInterface("AndroidApp")
                stopLoading()
                destroy()
            }
            webView = null
        }
    }
}

private data class PendingDownload(
    val height: Int,
    val audioOnly: Boolean,
    val audioFormat: String
)

private data class PendingQueue(
    val urls: List<String>,
    val height: Int,
    val audioOnly: Boolean,
    val audioFormat: String
)

private fun stateJson(state: UiState): String {
    val history = JSONArray()
    state.history.forEachIndexed { index, item ->
        history.put(
            JSONObject()
                .put("id", index + 1)
                .put("name", item.name)
                .put("uri", item.uri)
                .put("size", item.size)
                .put("time", item.time)
                .put("mime", item.mime)
        )
    }
    val queue = JSONArray()
    state.queue.forEach { item ->
        queue.put(
            JSONObject()
                .put("id", item.id)
                .put("url", item.url)
                .put("status", item.status)
                .put("progress", item.progress)
                .put("error", item.error)
        )
    }
    val info = state.info?.let { metadata ->
        val qualities = JSONArray()
        metadata.qualities.forEach { quality ->
            qualities.put(JSONObject().put("height", quality.height).put("size", quality.sizeBytes))
        }
        JSONObject()
            .put("url", metadata.url)
            .put("title", metadata.title)
            .put("uploader", metadata.uploader)
            .put("duration", metadata.durationSec)
            .put("thumbnail", metadata.thumbnail)
            .put("site", metadata.site)
            .put("qualities", qualities)
    }
    val storage = state.storageSummary?.let { summary ->
        JSONObject()
            .put("videoBytes", summary.videoBytes)
            .put("audioBytes", summary.audioBytes)
            .put("cacheBytes", summary.cacheBytes)
            .put("managedBytes", summary.managedBytes)
            .put("deviceTotalBytes", summary.deviceTotalBytes)
            .put("deviceAvailableBytes", summary.deviceAvailableBytes)
    }
    return JSONObject()
        .put("link", state.link)
        .put("ready", state.ready)
        .put("engineStatus", state.engineStatus)
        .put("analyzing", state.analyzing)
        .put("downloading", state.downloading)
        .put("progress", state.progress)
        .put("statusLine", state.statusLine)
        .put("storage", storage)
        .put("storageLoading", state.storageLoading)
        .put("clearingStorage", state.clearingStorage)
        .put("storageStatus", state.storageStatus)
        .put("error", state.error)
        .put("message", state.message)
        .put("info", info)
        .put("history", history)
        .put("queue", queue)
        .toString()
}

private class NativeWebBridge(
    private val context: Context,
    private val vm: MainViewModel,
    private val webView: WebView,
    private val requestDownload: (Int, Boolean, String) -> Unit,
    private val requestQueue: (List<String>, Int, Boolean, String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val preferences = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)

    @JavascriptInterface
    fun analyzeLink(url: String, audioOnly: Boolean) {
        mainHandler.post {
            vm.onLinkChange(url)
            vm.selectQuality(0)
            vm.analyze()
        }
    }

    @JavascriptInterface
    fun startDownload(height: Int, audioOnly: Boolean, audioFormat: String) {
        mainHandler.post {
            requestDownload(height, audioOnly, if (audioFormat.equals("m4a", true)) "m4a" else "mp3")
        }
    }

    @JavascriptInterface
    fun cancelDownload() {
        mainHandler.post { vm.cancel() }
    }

    @JavascriptInterface
    fun updateEngine() {
        mainHandler.post { vm.updateEngine() }
    }

    @JavascriptInterface
    fun refreshStorageInfo() {
        mainHandler.post { vm.refreshStorageInfo() }
    }

    @JavascriptInterface
    fun clearTemporaryCache() {
        mainHandler.post { vm.clearTemporaryCache() }
    }

    @JavascriptInterface
    fun clearLink() {
        mainHandler.post { vm.clear() }
    }

    @JavascriptInterface
    fun enqueueLinks(urlsJson: String, height: Int, audioOnly: Boolean, audioFormat: String) {
        val urls = try {
            val array = JSONArray(urlsJson)
            (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
        } catch (_: Exception) {
            emptyList()
        }
        mainHandler.post {
            if (urls.isEmpty()) {
                Toast.makeText(context, "Enter valid media links first", Toast.LENGTH_SHORT).show()
            } else {
                requestQueue(
                    urls,
                    height,
                    audioOnly,
                    if (audioFormat.equals("m4a", true)) "m4a" else "mp3"
                )
            }
        }
    }

    @JavascriptInterface
    fun removeQueuedDownload(id: String) {
        mainHandler.post { vm.removeQueuedDownload(id) }
    }

    @JavascriptInterface
    fun retryQueuedDownload(id: String) {
        mainHandler.post { vm.retryQueuedDownload(id) }
    }

    @JavascriptInterface
    fun clearCompletedQueue() {
        mainHandler.post { vm.clearCompletedQueue() }
    }

    @JavascriptInterface
    fun pasteClipboard(): String {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        return clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            .orEmpty()
    }

    @JavascriptInterface
    fun openHistory(index: Int) {
        val item = vm.state.value.history.getOrNull(index) ?: return
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse(item.uri), item.mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        launchIntent(intent, "No app found to open this file")
    }

    @JavascriptInterface
    fun shareHistory(index: Int) {
        val item = vm.state.value.history.getOrNull(index) ?: return
        val send = Intent(Intent.ACTION_SEND)
            .setType(item.mime)
            .putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uri))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        launchIntent(
            Intent.createChooser(send, "Share ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            "No app found to share this file"
        )
    }

    @JavascriptInterface
    fun removeHistory(index: Int) {
        mainHandler.post { vm.deleteHistoryItem(index) }
    }

    @JavascriptInterface
    fun renameHistory(index: Int, name: String) {
        mainHandler.post { vm.renameHistoryItem(index, name) }
    }

    @JavascriptInterface
    fun isFirstLaunchDone(): Boolean = preferences.getBoolean(FIRST_LAUNCH_KEY, false)

    @JavascriptInterface
    fun completeFirstLaunch() {
        preferences.edit().putBoolean(FIRST_LAUNCH_KEY, true).apply()
        mainHandler.post { webView.loadUrl(HOME_PAGE) }
    }

    private fun launchIntent(intent: Intent, error: String) {
        mainHandler.post {
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
