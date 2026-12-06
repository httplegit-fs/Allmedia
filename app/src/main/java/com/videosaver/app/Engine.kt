package com.videosaver.app

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONObject
import java.io.File
import java.util.TreeMap

data class Quality(val height: Int, val sizeBytes: Long)

data class VideoMeta(
    val url: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnail: String,
    val site: String,
    val qualities: List<Quality>
)

data class StorageSummary(
    val videoBytes: Long,
    val audioBytes: Long,
    val cacheBytes: Long,
    val deviceTotalBytes: Long,
    val deviceAvailableBytes: Long
) {
    val managedBytes: Long get() = videoBytes + audioBytes + cacheBytes
}

/** Thin wrapper around youtubedl-android (yt-dlp + ffmpeg bundled in the app). */
object Engine {

    fun init(ctx: Context) {
        YoutubeDL.getInstance().init(ctx)
        FFmpeg.getInstance().init(ctx)
    }

    fun update(ctx: Context): String {
        val status = YoutubeDL.getInstance().updateYoutubeDL(ctx)
        return status?.toString() ?: "done"
    }

    fun cancel(processId: String) {
        try {
            YoutubeDL.getInstance().destroyProcessById(processId)
        } catch (_: Exception) {
        }
    }

    private fun clean(s: String): String = if (s == "null") "" else s

    fun analyze(url: String): VideoMeta {
        val req = YoutubeDLRequest(url)
        req.addOption("--dump-single-json")
        req.addOption("--no-playlist")
        req.addOption("--no-warnings")
        val out = YoutubeDL.getInstance().execute(req).out
        val start = out.indexOf('{')
        val end = out.lastIndexOf('}')
        if (start < 0 || end <= start) throw IllegalStateException("Could not read this link.")
        val json = JSONObject(out.substring(start, end + 1))

        var audioSize = 0L
        val byHeight = TreeMap<Int, Long>(compareByDescending<Int> { it })
        val videoOnlyByHeight = mutableMapOf<Int, Long>()
        val formats = json.optJSONArray("formats")
        if (formats != null) {
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                val v = f.optString("vcodec", "none")
                val a = f.optString("acodec", "none")
                val hasVideo = v != "none" && v != "null"
                val hasAudio = a != "none" && a != "null"
                val size = f.optLong("filesize").takeIf { it > 0L }
                    ?: f.optLong("filesize_approx").coerceAtLeast(0L)
                val h = f.optInt("height", 0)
                if (h > 0 && hasVideo) {
                    if (hasAudio) {
                        byHeight[h] = maxOf(byHeight[h] ?: 0L, size)
                    } else {
                        videoOnlyByHeight[h] = maxOf(videoOnlyByHeight[h] ?: 0L, size)
                    }
                } else if (!hasVideo && hasAudio) {
                    audioSize = maxOf(audioSize, size)
                }
            }
        }
        videoOnlyByHeight.forEach { (height, size) ->
            if (size > 0L && audioSize > 0L) {
                byHeight[height] = maxOf(byHeight[height] ?: 0L, size + audioSize)
            }
        }
        val qualities = byHeight.entries.take(8).map {
            Quality(it.key, it.value)
        }
        val dur = json.optDouble("duration", 0.0)
        val site = clean(json.optString("extractor_key", "Web"))
        return VideoMeta(
            url = url,
            title = clean(json.optString("title", "Video")).ifBlank { "Video" },
            uploader = clean(json.optString("uploader", clean(json.optString("channel", "")))),
            durationSec = if (dur.isNaN()) 0L else dur.toLong(),
            thumbnail = clean(json.optString("thumbnail", "")),
            site = if (site.equals("Generic", true)) "Direct link" else site.ifBlank { "Web" },
            qualities = qualities
        )
    }

    /** Downloads into a private temp folder and returns the finished file. */
    fun download(
        ctx: Context,
        url: String,
        height: Int,
        audioOnly: Boolean,
        processId: String,
        audioFormat: String = "mp3",
        onProgress: (Float, Long, String, Long) -> Unit
    ): File {
        val dir = File(ctx.filesDir, "dl/$processId").apply { mkdirs() }
        val req = YoutubeDLRequest(url)
        req.addOption("--no-playlist")
        req.addOption("--no-mtime")
        req.addOption("--concurrent-fragments", "4")
        req.addOption("-o", dir.absolutePath + "/%(title).80s.%(ext)s")
        if (audioOnly) {
            req.addOption("-f", "bestaudio/best")
            req.addOption("-x")
            req.addOption("--audio-format", audioFormat)
        } else {
            val fmt = if (height > 0) {
                "bv*[ext=mp4][height<=$height]+ba[ext=m4a]/bv*[height<=$height]+ba/b[height<=$height]/b"
            } else {
                "bv*[ext=mp4]+ba[ext=m4a]/bv*+ba/b"
            }
            req.addOption("-f", fmt)
            req.addOption("--merge-output-format", "mp4")
        }
        YoutubeDL.getInstance().execute(req, processId) { progress, eta, line ->
            val downloadedBytes = dir.walkTopDown()
                .filter { it.isFile && !it.name.endsWith(".ytdl") }
                .sumOf { it.length() }
            onProgress(progress, eta, line, downloadedBytes)
        }
        return dir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
            ?.maxByOrNull { it.lastModified() }
            ?: throw IllegalStateException("Download finished but no file was produced.")
    }
}

object Storage {

    fun summary(ctx: Context): StorageSummary {
        val (videoBytes, audioBytes) = downloadedMediaBytes(ctx)
        val cacheBytes = directorySize(ctx.cacheDir) +
            directorySize(ctx.codeCacheDir) +
            directorySize(File(ctx.filesDir, "dl"))
        val stat = StatFs(Environment.getDataDirectory().path)
        return StorageSummary(
            videoBytes = videoBytes,
            audioBytes = audioBytes,
            cacheBytes = cacheBytes,
            deviceTotalBytes = stat.blockCountLong * stat.blockSizeLong,
            deviceAvailableBytes = stat.availableBlocksLong * stat.blockSizeLong
        )
    }

    fun clearTemporaryCache(ctx: Context): Long {
        val bytesBeforeClear = directorySize(ctx.cacheDir) +
            directorySize(ctx.codeCacheDir) +
            directorySize(File(ctx.filesDir, "dl"))
        listOf(ctx.cacheDir, ctx.codeCacheDir, File(ctx.filesDir, "dl")).forEach { directory ->
            clearDirectoryContents(directory)
        }
        return bytesBeforeClear
    }

    private fun downloadedMediaBytes(ctx: Context): Pair<Long, Long> {
        var videoBytes = 0L
        var audioBytes = 0L
        if (Build.VERSION.SDK_INT >= 29) {
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.MIME_TYPE
            )
            val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
            val selectionArgs = arrayOf("${Environment.DIRECTORY_DOWNLOADS}/VideoSaver/")
            ctx.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                while (cursor.moveToNext()) {
                    val size = cursor.getLong(sizeColumn).coerceAtLeast(0L)
                    if (cursor.getString(mimeColumn).orEmpty().startsWith("audio/")) {
                        audioBytes += size
                    } else {
                        videoBytes += size
                    }
                }
            } ?: throw IllegalStateException("Could not read downloaded files from storage.")
        } else {
            if (ctx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                throw IllegalStateException("Allow storage access to view downloaded file sizes.")
            }
            val downloadDirectory = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "VideoSaver"
            )
            listFilesRecursively(downloadDirectory).forEach { file ->
                if (mimeOf(file.name).startsWith("audio/")) {
                    audioBytes += file.length()
                } else {
                    videoBytes += file.length()
                }
            }
        }
        return videoBytes to audioBytes
    }

    private fun directorySize(directory: File): Long {
        if (!directory.exists()) return 0L
        if (!directory.isDirectory || !directory.canRead()) {
            throw IllegalStateException("Could not read temporary storage.")
        }
        val children = directory.listFiles()
            ?: throw IllegalStateException("Could not read temporary storage.")
        return children.sumOf { child ->
            if (child.isDirectory) directorySize(child) else child.length().coerceAtLeast(0L)
        }
    }

    private fun clearDirectoryContents(directory: File) {
        if (!directory.exists()) return
        val children = directory.listFiles()
            ?: throw IllegalStateException("Could not access temporary storage for cleanup.")
        children.forEach { child ->
            if (!child.deleteRecursively()) {
                throw IllegalStateException("Could not remove temporary file ${child.name}.")
            }
        }
    }

    private fun listFilesRecursively(directory: File): List<File> {
        if (!directory.exists()) return emptyList()
        if (!directory.isDirectory || !directory.canRead()) {
            throw IllegalStateException("Could not read downloaded files from storage.")
        }
        val children = directory.listFiles()
            ?: throw IllegalStateException("Could not read downloaded files from storage.")
        return children.flatMap { child ->
            if (child.isDirectory) listFilesRecursively(child) else listOf(child)
        }
    }

    fun mimeOf(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when (ext) {
                "mkv" -> "video/x-matroska"
                "mp3" -> "audio/mpeg"
                else -> "application/octet-stream"
            }
    }

    /** Copies the file into the public Downloads/VideoSaver folder. Returns its Uri. */
    fun saveToDownloads(ctx: Context, file: File): Uri {
        val mime = mimeOf(file.name)
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = ctx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/VideoSaver")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create file in Downloads.")
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { it.copyTo(out) }
            } ?: throw IllegalStateException("Could not write to Downloads.")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "VideoSaver"
            ).apply { mkdirs() }
            val dest = File(dir, file.name)
            file.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(ctx, arrayOf(dest.absolutePath), arrayOf(mime), null)
            return FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", dest)
        }
    }

    fun deleteDownload(ctx: Context, item: HistoryItem) {
        if (Build.VERSION.SDK_INT >= 29) {
            if (ctx.contentResolver.delete(Uri.parse(item.uri), null, null) == 0) {
                throw IllegalStateException("File was not found in Downloads.")
            }
        } else {
            val file = legacyDownloadFile(item.name)
            if (!file.exists() || !file.delete()) {
                throw IllegalStateException("File was not found or could not be deleted.")
            }
        }
    }

    fun renameDownload(ctx: Context, item: HistoryItem, requestedName: String): Pair<String, Uri> {
        val extension = item.name.substringAfterLast('.', "")
        val base = requestedName.trim()
            .substringBeforeLast('.', requestedName.trim())
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .take(120)
        if (base.isBlank()) throw IllegalArgumentException("Enter a file name.")
        val newName = if (extension.isBlank()) base else "$base.$extension"

        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, newName) }
            if (ctx.contentResolver.update(Uri.parse(item.uri), values, null, null) == 0) {
                throw IllegalStateException("File could not be renamed.")
            }
            return newName to Uri.parse(item.uri)
        } else {
            val oldFile = legacyDownloadFile(item.name)
            val newFile = File(oldFile.parentFile, newName)
            if (!oldFile.exists() || !oldFile.renameTo(newFile)) {
                throw IllegalStateException("File could not be renamed.")
            }
            return newName to FileProvider.getUriForFile(
                ctx,
                ctx.packageName + ".fileprovider",
                newFile
            )
        }
    }

    private fun legacyDownloadFile(name: String): File =
        File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "VideoSaver/$name"
        )
}
