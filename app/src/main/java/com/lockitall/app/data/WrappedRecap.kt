package com.lockitall.app.data

import com.lockitall.app.BuildConfig
import com.lockitall.app.util.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Optional AI recap for Wrapped. Uses counts only, never journal text. */
object WrappedRecap {

    suspend fun generate(summary: UserData.WrappedSummary): String? {
        val proxyUrl = BuildConfig.PHOTO_CHECK_URL
        if (proxyUrl.isBlank()) return null
        val token = runCatching { AuthRepo.auth().currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
        if (token.isNullOrBlank()) return null
        return withContext(Dispatchers.IO) {
            try {
                val prompt = buildString {
                    append("Write a friendly 3-sentence recap of a user's habit year. ")
                    append("Use only these facts: scrn points from habits ${summary.habitPoints}, ")
                    append("habits completed ${summary.habitCount}, days active ${summary.activeDays}, ")
                    append("best streak ${summary.bestStreak} days, journal entries ${summary.journalCount}, ")
                    append("gratitude entries ${summary.gratitudeCount}, words written ${summary.words}. ")
                    append("Do not invent details. Keep it short and warm.")
                }
                val body = JSONObject()
                    .put("model", "meta-llama/llama-4-scout-17b-16e-instruct")
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
                    .put("max_tokens", 120)
                val conn = (URL(proxyUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 35_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $token")
                }
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                if (conn.responseCode !in 200..299) return@withContext null
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                JSONObject(text).optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content")?.trim()?.take(400)
            } catch (_: Exception) {
                null
            }
        }
    }
}