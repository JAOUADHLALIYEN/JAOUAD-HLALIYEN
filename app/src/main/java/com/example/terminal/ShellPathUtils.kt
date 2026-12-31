package com.example.terminal

import android.util.Base64
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShellPathUtils {

    fun normalizeAndResolve(homeDir: File, cwdPath: String, rawPath: String): File {
        val homeCanonical = homeDir.canonicalFile
        val expanded = when {
            rawPath == "~" -> homeCanonical.absolutePath
            rawPath.startsWith("~/") -> homeCanonical.absolutePath + "/" + rawPath.removePrefix("~/")
            else -> rawPath
        }
        val candidate = if (expanded.startsWith("/")) {
            File(expanded)
        } else {
            File(cwdPath, expanded)
        }
        val canonical = candidate.canonicalFile
        return if (canonical.path == homeCanonical.path || canonical.path.startsWith(homeCanonical.path + File.separator)) {
            canonical
        } else {
            homeCanonical
        }
    }

    fun displayPath(homeDir: File, currentPath: String): String {
        val home = homeDir.canonicalPath
        val cur = File(currentPath).canonicalPath
        return when {
            cur == home -> "~"
            cur.startsWith(home + File.separator) -> "~/" + cur.removePrefix(home + File.separator)
            else -> "~"
        }
    }

    fun formatSize(bytes: Long): String = when {
        bytes < 1024L -> "${bytes}B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1fK", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1fM", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.1fG", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    fun formatDate(ms: Long): String {
        val fmt = SimpleDateFormat("MMM dd HH:mm", Locale.US)
        return fmt.format(Date(ms))
    }

    fun hashBytes(bytes: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun encodeBase64(text: String): String =
        Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    fun decodeBase64(text: String): String =
        try {
            String(Base64.decode(text.trim(), Base64.DEFAULT), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
}
