package com.videosaver.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage

@Composable
fun AppScreen(vm: MainViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var showWelcome by rememberSaveable {
        mutableStateOf(
            !ctx.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
                .getBoolean("welcome_completed", false)
        )
    }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showAbout) { showAbout = false }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(showWelcome) {
        if (!showWelcome &&
            Build.VERSION.SDK_INT <= 28 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    if (showWelcome) {
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text(
                    "Welcome to All Media",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Purple, Cyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.developer_avatar),
                            contentDescription = "Ayush",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    Text("This app is made by", color = TextDim)
                    Text("~ Ayush", fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ctx.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
                            .edit()
                            .putBoolean("welcome_completed", true)
                            .apply()
                        showWelcome = false
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Start App")
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = Surface1
        )
    }

    if (showAbout) {
        AboutScreen(onBack = { showAbout = false })
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Header(s, onAboutClick = { showAbout = true }) }
            item { LinkCard(s, vm) }
            s.error?.let { e -> item { ErrorCard(e) } }
            if (s.analyzing) item { LoadingCard() }
            s.info?.let { info -> item { InfoCard(info, s, vm) } }
            if (s.downloading) item { ProgressCard(s, vm) }
            s.message?.let { m -> item { MessageCard(m, vm) } }
            if (s.history.isNotEmpty()) {
                item {
                    Text(
                        "Recent downloads",
                        color = TextDim,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(s.history, key = { it.uri + it.time }) { h -> HistoryRow(h, vm) }
            }
            item { Footer(vm, s) }
        }
    }
}

@Composable
private fun Header(s: UiState, onAboutClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                "All Media",
                style = TextStyle(
                    brush = Brush.linearGradient(listOf(Purple, Cyan)),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            )
            Text("1000+ sites  ·  one link  ·  up to 4K", color = TextDim, fontSize = 14.sp)
            if (!s.ready && s.engineStatus.isNotBlank()) {
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Cyan)
                    Spacer(Modifier.width(8.dp))
                    Text(s.engineStatus, color = Cyan, fontSize = 12.sp)
                }
            }
        }
        TextButton(onClick = onAboutClick) { Text("About", color = Cyan) }
    }
}

@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Text("←", color = androidx.compose.ui.graphics.Color.White, fontSize = 24.sp)
            }
            Text("About", color = androidx.compose.ui.graphics.Color.White, fontSize = 20.sp)
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.developer_avatar),
                contentDescription = "Ayush, app developer",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
            )
            Text(
                "All Media",
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Light
            )
            Text(
                "Version ${com.videosaver.app.BuildConfig.VERSION_NAME}",
                color = TextDim,
                fontSize = 12.sp,
                modifier = Modifier
                    .background(Surface2, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("DEVELOPER", color = TextDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Surface2),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    "Developed by ~ Ayush",
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(18.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("TELEGRAM", color = TextDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            OutlinedButton(
                onClick = {
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/Zerotracechatbot"))
                        )
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "Could not open Telegram link", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text("@Zerotracechatbot", modifier = Modifier.weight(1f))
                Text("↗")
            }
        }
    }
}

@Composable
private fun LinkCard(s: UiState, vm: MainViewModel) {
    val clipboard = LocalClipboardManager.current
    Card(colors = CardDefaults.cardColors(containerColor = Surface1), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = s.link,
                onValueChange = { vm.onLinkChange(it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Paste video link") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    TextButton(onClick = {
                        clipboard.getText()?.text?.let { vm.onLinkChange(it) }
                    }) { Text("Paste") }
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { vm.analyze() },
                    enabled = s.ready && !s.analyzing && !s.downloading && s.link.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("🔍  Analyze") }
                if (s.link.isNotEmpty()) {
                    OutlinedButton(onClick = { vm.clear() }, shape = RoundedCornerShape(14.dp)) {
                        Text("Clear")
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = ErrorBg), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("❌  Couldn't continue", fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(6.dp))
            Text(text, color = TextDim, fontSize = 13.sp)
        }
    }
}

@Composable
private fun LoadingCard() {
    Card(colors = CardDefaults.cardColors(containerColor = Surface1), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Cyan)
            Spacer(Modifier.width(12.dp))
            Text("Reading your link…", color = TextDim)
        }
    }
}

private fun qualityLabel(q: Quality): String =
    "${q.height}p" + if (q.sizeBytes > 0) "  ·  ~${humanSize(q.sizeBytes)}" else ""

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoCard(info: VideoMeta, s: UiState, vm: MainViewModel) {
    Card(colors = CardDefaults.cardColors(containerColor = Surface1), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (info.thumbnail.startsWith("http")) {
                AsyncImage(
                    model = info.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Surface2)
                )
            }
            Text(info.title, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = buildList {
                if (info.uploader.isNotBlank()) add("👤 ${info.uploader}")
                if (info.durationSec > 0) add("⏱ ${fmtDur(info.durationSec)}")
                add("🌐 ${info.site}")
            }.joinToString("   ")
            Text(meta, color = TextDim, fontSize = 13.sp)

            if (info.qualities.isNotEmpty()) {
                Text("Quality", color = TextDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = s.selectedHeight == 0,
                        onClick = { vm.selectQuality(0) },
                        label = { Text("⭐ Best") }
                    )
                    info.qualities.forEach { q ->
                        FilterChip(
                            selected = s.selectedHeight == q.height,
                            onClick = { vm.selectQuality(q.height) },
                            label = { Text(qualityLabel(q)) }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { vm.download(false) },
                    enabled = !s.downloading,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("⬇  Download") }
                OutlinedButton(
                    onClick = { vm.download(true) },
                    enabled = !s.downloading,
                    shape = RoundedCornerShape(14.dp)
                ) { Text("🎧  MP3") }
            }
        }
    }
}

@Composable
private fun ProgressCard(s: UiState, vm: MainViewModel) {
    Card(colors = CardDefaults.cardColors(containerColor = Surface2), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("⬇️  Downloading", fontWeight = FontWeight.Bold)
            if (s.progress > 0f) {
                LinearProgressIndicator(
                    progress = { s.progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp)),
                    color = Cyan,
                    trackColor = Surface1
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp)),
                    color = Cyan,
                    trackColor = Surface1
                )
            }
            Text(s.statusLine, color = TextDim, fontSize = 13.sp)
            OutlinedButton(onClick = { vm.cancel() }, shape = RoundedCornerShape(14.dp)) {
                Text("✖  Cancel")
            }
        }
    }
}

@Composable
private fun MessageCard(text: String, vm: MainViewModel) {
    Card(colors = CardDefaults.cardColors(containerColor = Surface1), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, modifier = Modifier.weight(1f), fontSize = 14.sp)
            TextButton(onClick = { vm.dismissMessage() }) { Text("OK") }
        }
    }
}

@Composable
private fun HistoryRow(h: HistoryItem, vm: MainViewModel) {
    val ctx = LocalContext.current
    Card(colors = CardDefaults.cardColors(containerColor = Surface1), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(h.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(humanSize(h.size), color = TextDim, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { openFile(ctx, h) }) { Text("▶ Open") }
                TextButton(onClick = { shareFile(ctx, h) }) { Text("↗ Share") }
                TextButton(onClick = { vm.removeFromHistory(h) }) { Text("🗑 Remove") }
            }
        }
    }
}

@Composable
private fun Footer(vm: MainViewModel, s: UiState) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = { vm.updateEngine() }, enabled = !s.downloading) {
            Text("🔄  Update download engine", color = Cyan)
        }
        Text(
            "Only download content you have the right to save.",
            color = TextDim,
            fontSize = 11.sp
        )
    }
}

private fun openFile(ctx: Context, h: HistoryItem) {
    val i = Intent(Intent.ACTION_VIEW)
        .setDataAndType(Uri.parse(h.uri), h.mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(i)
    } catch (_: Exception) {
        Toast.makeText(ctx, "No app found to open this file", Toast.LENGTH_SHORT).show()
    }
}

private fun shareFile(ctx: Context, h: HistoryItem) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(h.mime)
        .putExtra(Intent.EXTRA_STREAM, Uri.parse(h.uri))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        ctx.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(ctx, "Could not share this file", Toast.LENGTH_SHORT).show()
    }
}
