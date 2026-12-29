package com.lockitall.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import com.lockitall.app.R

/** Loki the Lock has six faces. Each face shows one feeling. */
enum class LokiMood(val res: Int) {
    HAPPY(R.drawable.ic_mascot_happy),
    PROUD(R.drawable.ic_mascot_proud),
    WORRIED(R.drawable.ic_mascot_worried),
    SAD(R.drawable.ic_mascot_sad),
    MELTING(R.drawable.ic_mascot_melting)
}

object Mascot {

    /** Picks Loki's face from today's progress and how many reminders were ignored. */
    fun mood(
        doneToday: Boolean,
        streak: Int,
        freezes: Int,
        ignored: Int,
        hour: Int,
        signedIn: Boolean = true
    ): LokiMood {
        if (!signedIn) return LokiMood.HAPPY
        if (doneToday) return LokiMood.PROUD
        return when {
            ignored >= 4 -> LokiMood.MELTING
            ignored >= 2 && freezes == 0 -> LokiMood.SAD
            ignored >= 2 -> LokiMood.WORRIED
            ignored >= 1 -> LokiMood.WORRIED
            streak > 0 && hour >= 17 -> LokiMood.WORRIED
            else -> LokiMood.HAPPY
        }
    }

    /** Short line under the home screen widget. */
    fun widgetLine(mood: LokiMood, signedIn: Boolean): String = when {
        !signedIn -> "Sign in to start"
        mood == LokiMood.PROUD -> "Loki is proud of you today."
        mood == LokiMood.MELTING -> "Loki is melting a little. One tiny habit would help."
        mood == LokiMood.SAD -> "Loki could use a small win today."
        mood == LokiMood.WORRIED -> "Loki is hoping for one habit today."
        else -> "Loki is keeping watch."
    }

    /** Draws Loki as a bitmap for notification large icons. */
    fun bitmap(context: Context, mood: LokiMood, sizePx: Int = 192): Bitmap? {
        val drawable = ContextCompat.getDrawable(context, mood.res) ?: return null
        return runCatching {
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }
}
