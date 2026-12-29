package com.lockitall.app.data

import android.graphics.Bitmap
import android.util.Base64
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.lockitall.app.BuildConfig
import com.lockitall.app.util.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.Locale

/**
 * Photo proof check for the habit tasks.
 *
 * Order:
 *  0. Phone quality check: a very dark or very blurry photo asks for a retake first,
 *     so the AI call is not wasted.
 *  1. AI: the photo is sent to the LockItAll proxy, which verifies the signed-in
 *     user and fails over across providers. Its verdict decides when it answers.
 *     If the first model call fails, the second model is tried ("Trying a backup...").
 *  2. On the phone (offline fallback only): ML Kit image labels. This runs only
 *     when the AI check cannot answer (offline, no sign-in or an error).
 */
object PhotoCheck {

    // Tried in order. The second one is the fallback when the first is busy or unavailable.
    private val MODELS = listOf(
        "meta-llama/llama-4-scout-17b-16e-instruct",
        "meta-llama/llama-4-maverick-17b-128e-instruct"
    )
    private const val MAX_SIDE = 1280

    /** Plain messages for the three failure kinds. */
    enum class PhotoFail(val text: String) {
        NONE(""),
        UNCLEAR("Photo unclear"),
        AI_BUSY("AI busy"),
        NO_CONNECTION("No connection")
    }

    data class Verdict(
        val onDevicePass: Boolean?,
        val aiPass: Boolean?,
        val labels: List<String>,
        val aiNote: String,
        val aiSkipped: Boolean,
        val fail: PhotoFail = PhotoFail.NONE,
        val retakeHint: String = ""
    ) {
        /** The AI check runs first and decides; phone labels only decide when the AI could not answer. */
        val passed: Boolean
            get() = if (!aiSkipped && aiPass != null) aiPass == true else onDevicePass == true

        /** One plain sentence for a failed check. */
        val failText: String
            get() = when {
                passed -> ""
                retakeHint.isNotBlank() -> retakeHint
                fail == PhotoFail.UNCLEAR -> "Photo unclear. Get closer, use good light, and show the real thing."
                fail == PhotoFail.AI_BUSY -> "AI busy. Try again in a moment, or use the on-phone check."
                fail == PhotoFail.NO_CONNECTION -> "No connection. Check your internet, or use the on-phone check."
                else -> "The photo did not show it."
            }
    }

    private sealed class AiAnswer {
        data class Ok(val pass: Boolean, val note: String) : AiAnswer()
        object Busy : AiAnswer()
        object Offline : AiAnswer()
    }

    /**
     * [onProgress] gets short status text for the screen ("Checking the photo…",
     * "Trying a backup…"). It is called on the calling coroutine.
     */
    suspend fun check(bitmap: Bitmap, habit: Habit, onProgress: (String) -> Unit = {}): Verdict {
        val scaled = scale(bitmap)
        onProgress("Checking the photo…")

        // 0. Free phone check first: a bad photo gets a retake hint before any AI call.
        val quality = runCatching { PhotoQuality.fromBitmap(scaled) }.getOrDefault(PhotoQuality.Result(false, false))
        if (!quality.ok) {
            return Verdict(
                onDevicePass = false,
                aiPass = false,
                labels = emptyList(),
                aiNote = quality.retakeHint,
                aiSkipped = false,
                fail = PhotoFail.UNCLEAR,
                retakeHint = quality.retakeHint
            )
        }

        // 1. AI runs first. When it answers, its verdict decides. The phone check is not run.
        var lastFail = PhotoFail.AI_BUSY
        val proxyUrl = BuildConfig.PHOTO_CHECK_URL
        if (proxyUrl.isNotBlank()) {
            val token = runCatching {
                AuthRepo.auth().currentUser?.getIdToken(false)?.await()?.token
            }.getOrNull()
            if (!token.isNullOrBlank()) {
                for ((index, model) in MODELS.withIndex()) {
                    if (index > 0) onProgress("Trying a backup…")
                    val answer = runCatching { askAi(scaled, habit, proxyUrl, token, model) }
                        .getOrElse { if (it is IOException && it !is SocketTimeoutException) AiAnswer.Offline else AiAnswer.Busy }
                    when (answer) {
                        is AiAnswer.Ok -> return Verdict(
                            onDevicePass = null,
                            aiPass = answer.pass,
                            labels = emptyList(),
                            aiNote = answer.note,
                            aiSkipped = false,
                            fail = if (answer.pass) PhotoFail.NONE else PhotoFail.UNCLEAR
                        )
                        is AiAnswer.Busy -> lastFail = PhotoFail.AI_BUSY
                        is AiAnswer.Offline -> lastFail = PhotoFail.NO_CONNECTION
                    }
                }
            }
        }

        // 2. The AI check could not answer. The on-phone check is the offline fallback.
        onProgress("Using the on-phone check…")
        val labels = onDeviceLabels(scaled)
        val lower = labels.map { it.lowercase(Locale.US) }
        val devicePass = lower.any { label -> habit.photoWords.any { word -> label == word || label.contains(word) } }
        return Verdict(
            onDevicePass = devicePass,
            aiPass = null,
            labels = labels,
            aiNote = "",
            aiSkipped = true,
            fail = if (devicePass) PhotoFail.NONE else lastFail
        )
    }

    private fun scale(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val max = maxOf(w, h)
        if (max <= MAX_SIDE) return source
        val ratio = MAX_SIDE.toFloat() / max
        return Bitmap.createScaledBitmap(source, (w * ratio).toInt(), (h * ratio).toInt(), true)
    }

    private suspend fun onDeviceLabels(bitmap: Bitmap): List<String> {
        return try {
            val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
            val result = labeler.process(InputImage.fromBitmap(bitmap, 0)).await()
            labeler.close()
            result.filter { it.confidence >= 0.4f }.map { it.text }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Reads the first line of the AI reply. Returns pass to short note. Never throws. */
    fun parseVerdict(reply: String): Pair<Boolean, String> {
        val clean = reply.trim()
        if (clean.isEmpty()) return false to ""
        val lines = clean.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val first = lines.firstOrNull().orEmpty()
        val passWord = Regex("\\bPASS\\b", RegexOption.IGNORE_CASE)
        val failWord = Regex("\\bFAIL\\b", RegexOption.IGNORE_CASE)
        val pass = when {
            failWord.containsMatchIn(first) && !passWord.containsMatchIn(first) -> false
            passWord.containsMatchIn(first) && !failWord.containsMatchIn(first) -> true
            failWord.containsMatchIn(first) && passWord.containsMatchIn(first) ->
                first.indexOf("PASS", ignoreCase = true) < first.indexOf("FAIL", ignoreCase = true)
            else -> {
                // The model wrote prose first. Use the whole reply, and fail on doubt.
                passWord.containsMatchIn(clean) && !failWord.containsMatchIn(clean)
            }
        }
        val note = if (passWord.containsMatchIn(first) || failWord.containsMatchIn(first)) {
            lines.drop(1).joinToString(" ")
        } else {
            clean.replace('\n', ' ')
        }
        return pass to note.take(120)
    }

    /** Asks one model through the proxy. Returns Ok, Busy or Offline. */
    private suspend fun askAi(
        bitmap: Bitmap,
        habit: Habit,
        proxyUrl: String,
        token: String,
        model: String
    ): AiAnswer =
        withContext(Dispatchers.IO) {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            val b64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)

            val prompt = buildString {
                append("You are the strict proof-photo checker for LockItAll, a habit app. ")
                append("The user claims they completed this task: ${habit.photoTask}. ")
                append("Examine the actual photo carefully. ")
                append("Answer PASS only if the photo clearly and genuinely shows the required result of the task, with the main subject large and unobstructed. ")
                append("Answer FAIL if the main subject is missing, mostly hidden, too dark or blurry to judge, ")
                append("shows a different or unrelated thing, looks like a photo of a screen, a stock image, or a printed picture, ")
                append("or if the scene could be faked with a small related object. ")
                append("When in doubt, answer FAIL. ")
                append("Reply on the first line with exactly PASS or FAIL. ")
                append("On the second line, give one short reason of 15 words or less.")
            }

            val content = JSONArray()
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put(
                            "image_url",
                            JSONObject()
                                .put("url", "data:image/jpeg;base64,$b64")
                                .put("detail", "high")
                        )
                )
                .put(JSONObject().put("type", "text").put("text", prompt))

            val body = JSONObject()
                .put("model", model)
                .put(
                    "messages",
                    JSONArray().put(JSONObject().put("role", "user").put("content", content))
                )
                .put("temperature", 0)
                .put("max_tokens", 120)

            val url = URL(proxyUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 35_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = conn.responseCode
                if (code !in 200..299) return@withContext AiAnswer.Busy
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val reply = JSONObject(text)
                    .optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content").orEmpty().trim()
                if (reply.isEmpty()) return@withContext AiAnswer.Busy
                val (pass, note) = parseVerdict(reply)
                AiAnswer.Ok(pass, ((if (pass) "PASS · " else "FAIL · ") + note).take(140))
            } catch (_: SocketTimeoutException) {
                AiAnswer.Busy
            } catch (_: IOException) {
                AiAnswer.Offline
            } catch (_: Exception) {
                AiAnswer.Busy
            } finally {
                conn.disconnect()
            }
        }
}
