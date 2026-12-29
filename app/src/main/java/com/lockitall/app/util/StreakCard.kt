package com.lockitall.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.lockitall.app.data.Keys
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.UserData
import com.lockitall.app.data.dataStore
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.FileOutputStream

/** Draws a small streak card (image) and shares it with the Android share sheet. No profile, no feed. */
object StreakCard {

    data class Info(val name: String, val streak: Int, val points: Int, val screenMinutes: Int)

    suspend fun info(context: Context): Info {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val done = prefs?.get(Keys.DONE_DAYS) ?: emptySet()
        val freezes = prefs?.get(Keys.STREAK_FREEZES) ?: 0
        val streak = UserData.streak(done, freezes).first
        return Info(
            name = (prefs?.get(Keys.NAME) ?: "").trim().take(24),
            streak = streak,
            points = MinutesRepo.tokens.value,
            screenMinutes = MinutesRepo.screenMinutes.value
        )
    }

    /** The plain lines shown on the card. */
    fun lines(info: Info): List<String> = buildList {
        add("${info.streak} day${if (info.streak == 1) "" else "s"} streak")
        add("${info.points} scrn points")
        add("${info.screenMinutes} min screen time earned")
        if (info.name.isNotBlank()) add(info.name)
    }

    fun render(info: Info, size: Int = 1080): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val green = Color.parseColor("#58CC02")
        val dark = Color.parseColor("#4B4B4B")
        val muted = Color.parseColor("#777777")
        val band = Paint().apply { color = green }
        canvas.drawRoundRect(RectF(56f, 56f, size - 56f, size - 56f), 72f, 72f, band)
        val inner = Paint().apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(72f, 72f, size - 72f, size - 72f), 60f, 60f, inner)

        val brand = textPaint(Color.parseColor("#58A700"), 58f)
        canvas.drawText("LOCKITALL", 130f, 200f, brand)
        val label = textPaint(muted, 42f)
        canvas.drawText("MY STREAK", 130f, 300f, label)

        val big = textPaint(dark, 150f)
        canvas.drawText("${info.streak}", 130f, 500f, big)
        val unit = textPaint(muted, 56f)
        canvas.drawText(if (info.streak == 1) "day" else "days", 130f + big.measureText("${info.streak}") + 24f, 490f, unit)

        val points = textPaint(Color.parseColor("#1CB0F6"), 68f)
        canvas.drawText("${info.points} scrn points", 130f, 650f, points)
        val earned = textPaint(dark, 50f)
        canvas.drawText("${info.screenMinutes} min screen time earned", 130f, 740f, earned)

        val foot = textPaint(muted, 42f)
        canvas.drawText("10 scrn points = 1 minute", 130f, 870f, foot)
        if (info.name.isNotBlank()) {
            val who = textPaint(Color.parseColor("#58A700"), 46f)
            canvas.drawText(info.name, 130f, 950f, who)
        }
        val site = textPaint(muted, 36f)
        canvas.drawText("lockitall.web.app", 130f, 1010f, site)
        return bitmap
    }

    private fun textPaint(color: Int, size: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    /** Writes the card to the app cache and opens the Android share sheet. Returns an error text or null. */
    fun share(context: Context, info: Info): String? = try {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "streak_card.png")
        FileOutputStream(file).use { out -> render(info).compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "My LockItAll streak: ${info.streak} day${if (info.streak == 1) "" else "s"}.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Share streak card").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        null
    } catch (_: Exception) {
        "Could not share the card. Try again."
    }
}
