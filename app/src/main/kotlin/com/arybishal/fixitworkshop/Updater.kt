package com.arybishal.fixitworkshop

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * In-app updater against GitHub Releases of arybishal/FixItWorkshop.
 * Background checks fail silently offline and never block launch.
 * (Repo/release publishing is handled separately; until the first release
 * exists the check simply finds nothing.)
 */
object Updater {
    const val CURRENT_VERSION = "0.2.0"
    private const val API =
        "https://api.github.com/repos/arybishal/FixItWorkshop/releases/latest"

    data class Release(val version: String, val notes: String, val apkUrl: String,
                       val sizeBytes: Long = 0, val sha256: String? = null)

    sealed class CheckResult {
        data class Update(val release: Release) : CheckResult()
        object UpToDate : CheckResult()
        data class Failed(val reason: String) : CheckResult()
    }

    /** Release notes -> clean feature bullets for the scrollable card. */
    fun parseFeatures(notes: String): List<String> {
        val out = mutableListOf<String>()
        for (raw in notes.lines()) {
            var line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#")) continue // headings
            line = line.removePrefix("-").removePrefix("*").removePrefix("•").trim()
            line = line.replace("**", "").replace("__", "").replace("`", "")
            if (line.isEmpty()) continue
            if (line.length > 220) line = line.take(217) + "…"
            out.add(line)
            if (out.size >= 40) break
        }
        return if (out.isEmpty()) listOf("Improvements and fixes") else out
    }

    /** Verify a downloaded APK against release size / SHA-256 when provided. */
    fun verifyFile(file: File, release: Release): Boolean {
        if (!file.exists() || file.length() <= 0) return false
        if (release.sizeBytes > 0 && file.length() != release.sizeBytes) return false
        val expected = release.sha256?.lowercase()?.removePrefix("sha256:")
        if (!expected.isNullOrEmpty()) {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    digest.update(buf, 0, n)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != expected) return false
        }
        return true
    }

    fun isNewer(remote: String, current: String = CURRENT_VERSION): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").split(".")
            .map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val r = parts(remote); val c = parts(current)
        for (i in 0 until maxOf(r.size, c.size)) {
            val rv = r.getOrElse(i) { 0 }; val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    /** Blocking network call - background thread. Distinguishes offline
     *  failure from genuinely up-to-date for the Settings manual check. */
    fun fetchLatestResult(): CheckResult {
        return try {
            val conn = URL(API).openConnection() as HttpURLConnection
            conn.connectTimeout = 6000; conn.readTimeout = 6000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "FixItWorkshop-Android")
            when (conn.responseCode) {
                200 -> Unit
                404 -> return CheckResult.UpToDate // no release published yet
                else -> return CheckResult.Failed("Server replied ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().readText()
            val json = JSONObject(body)
            val tag = json.optString("tag_name").removePrefix("v")
            if (tag.isEmpty()) return CheckResult.Failed("Release info was incomplete")
            if (!isNewer(tag)) return CheckResult.UpToDate
            val assets = json.optJSONArray("assets")
                ?: return CheckResult.Failed("Release has no download")
            var release: Release? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                    val url = a.optString("browser_download_url")
                    if (url.isNotEmpty()) {
                        release = Release(tag, json.optString("body"), url,
                            sizeBytes = a.optLong("size", 0),
                            sha256 = a.optString("digest").ifEmpty { null })
                    }
                    break
                }
            }
            if (release == null) CheckResult.Failed("Release has no APK download")
            else CheckResult.Update(release)
        } catch (e: Exception) {
            CheckResult.Failed("No internet connection")
        }
    }

    /** Null = no update / offline (background check path). */
    fun fetchLatest(): Release? =
        (fetchLatestResult() as? CheckResult.Update)?.release

    /** Blocking download - background thread. Returns the APK file or null. */
    fun downloadApk(context: Context, release: Release,
                    onProgress: (Int) -> Unit): File? {
        return try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val out = File(dir, "FixItWorkshop-v${release.version}.apk")
            val conn = URL(release.apkUrl).openConnection() as HttpURLConnection
            conn.connectTimeout = 10000; conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", "FixItWorkshop-Android")
            conn.instanceFollowRedirects = true
            if (conn.responseCode !in 200..299) return null
            val total = conn.contentLength.toLong()
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L; var lastPct = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n); done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != lastPct) { lastPct = pct; onProgress(pct) }
                        }
                    }
                }
            }
            if (verifyFile(out, release)) out else { out.delete(); null }
        } catch (e: Exception) {
            null
        }
    }

    /** Launch the system installer for a downloaded APK. */
    fun installApk(activity: Activity, file: File): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= 26 &&
                !activity.packageManager.canRequestPackageInstalls()) {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.packageName))
                activity.startActivity(intent)
                return false
            }
            val uri = Uri.parse(
                "content://${activity.packageName}.files/updates/${file.name}")
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.grantUriPermission("com.android.packageinstaller", uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION)
            activity.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }
}
