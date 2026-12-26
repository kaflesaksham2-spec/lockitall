package com.lockitall.app.data

import com.lockitall.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks for a newer release. It first reads the small manifest on our own site,
 * then falls back to the GitHub latest-release API.
 */
object UpdateChecker {

    private const val MANIFEST_URL = "https://lockitall.web.app/latest.json"
    private const val GITHUB_API_URL =
        "https://api.github.com/repos/kaflesaksham2-spec/lockitall/releases/latest"

    data class Update(val version: String, val name: String, val downloadUrl: String)

    suspend fun check(): Update? = withContext(Dispatchers.IO) {
        try {
            val manifest = fetchJson(MANIFEST_URL)
            val version = versionOf(manifest.optString("version"))
            if (version.isNotEmpty()) {
                if (compare(version, BuildConfig.VERSION_NAME) <= 0) return@withContext null
                val url = manifest.optString("apkUrl")
                if (url.isNotBlank()) {
                    return@withContext Update(version, "v$version", url)
                }
            }
        } catch (_: Exception) {
            // Fall through to GitHub.
        }

        try {
            val json = fetchJson(GITHUB_API_URL)
            val tagVersion = versionOf(json.optString("tag_name"))
            val name = json.optString("name")
            val remoteVersion = versionOf(name).ifEmpty { tagVersion }
            if (remoteVersion.isEmpty()) return@withContext null
            if (compare(remoteVersion, BuildConfig.VERSION_NAME) <= 0) return@withContext null

            var url = json.optString("html_url")
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        url = asset.optString("browser_download_url")
                        break
                    }
                }
            }
            Update(remoteVersion, name.ifBlank { "v$remoteVersion" }, url)
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchJson(url: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "LockItAll")
        }
        try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun versionOf(text: String): String {
        val match = Regex("""v?(\d+\.\d+(?:\.\d+)?)""").find(text) ?: return ""
        return match.groupValues[1]
    }

    private fun compare(a: String, b: String): Int {
        val pa = a.split(".").mapNotNull { it.toIntOrNull() }
        val pb = b.split(".").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }
}
