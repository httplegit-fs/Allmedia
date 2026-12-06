package com.videosaver.app

import java.util.Locale

fun humanSize(bytes: Long): String {
    var n = bytes.toDouble()
    val units = arrayOf("B", "KB", "MB", "GB")
    var i = 0
    while (n >= 1024 && i < units.size - 1) {
        n /= 1024
        i++
    }
    return String.format(Locale.US, "%.1f %s", n, units[i])
}

fun fmtDur(seconds: Long): String {
    val s = if (seconds < 0L) 0L else seconds
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%d:%02d", m, sec)
}

private val URL_REGEX = Regex("https?://\\S+")

fun extractUrl(text: String?): String? {
    if (text.isNullOrBlank()) return null
    return URL_REGEX.find(text)?.value?.trimEnd(')', ']', ',', '.', '"', '\'')
}

fun friendlyError(e: Throwable): String {
    val raw = (e.message ?: e.toString()).replace(Regex("\u001B\\[[0-9;]*m"), "").trim()
    val low = raw.lowercase()
    val tip = when {
        "unsupported url" in low -> "This link isn't supported."
        "sign in" in low || "login" in low || "private" in low || "cookies" in low || "members" in low ->
            "This video is private or needs a login."
        "403" in low || "forbidden" in low -> "The server refused the request. The link may have expired."
        "404" in low || "not found" in low || "410" in low -> "The link is invalid or has expired."
        "unable to resolve" in low || "timed out" in low || "network" in low || "connection" in low ->
            "Network problem. Check your internet and try again."
        else -> "Something went wrong. Try another link or quality."
    }
    val last = raw.lines().lastOrNull { it.isNotBlank() }?.take(220) ?: ""
    return if (last.isBlank()) tip else "$tip\n\n$last"
}
