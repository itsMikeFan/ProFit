package io.github.itsmikefan.profit.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Release(val versionCode: Int, val versionName: String, val apkUrl: String, val notes: String)

/** Self-update from GitHub Releases (the app is sideloaded, not from Play). */
object Updates {
    private const val LATEST_URL = "https://api.github.com/repos/itsMikeFan/ProFit/releases/latest"

    /** The release workflow tags `v0.1.<versionCode>`, so the code is the last number. */
    fun versionCodeFromTag(tag: String): Int? = tag.substringAfterLast('.').toIntOrNull()

    /** Latest published release, or null when there is none. Throws on network errors. */
    suspend fun fetchLatest(): Release? = withContext(Dispatchers.IO) {
        val conn = open(LATEST_URL).apply { setRequestProperty("Accept", "application/vnd.github+json") }
        try {
            if (conn.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return@withContext null
            check(conn.responseCode == HttpURLConnection.HTTP_OK) { "GitHub answered ${conn.responseCode}" }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name")
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") } ?: return@withContext null
            val url = apk.getString("browser_download_url")
            // Only ever download from this repository's releases.
            if (!url.startsWith("https://github.com/itsMikeFan/ProFit/releases/download/", ignoreCase = true)) {
                return@withContext null
            }
            Release(
                versionCode = versionCodeFromTag(tag) ?: return@withContext null,
                versionName = tag.removePrefix("v"),
                apkUrl = url,
                notes = json.optString("body"),
            )
        } finally {
            conn.disconnect()
        }
    }

    /** Downloads the APK into the app cache and returns the file. */
    suspend fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
            val target = File(dir, "ProFit-${release.versionName}.apk")
            val conn = open(release.apkUrl)
            try {
                check(conn.responseCode == HttpURLConnection.HTTP_OK) { "Download failed (${conn.responseCode})" }
                val total = conn.contentLengthLong
                var done = 0L
                conn.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            if (total > 0) onProgress(done.toFloat() / total)
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            target
        }

    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Hands the APK to the system installer; Android checks it is signed with the same key. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = true
    }
}
