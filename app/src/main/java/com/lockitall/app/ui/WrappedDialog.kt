package com.lockitall.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.lockitall.app.data.HabitRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.data.UsageInsights
import com.lockitall.app.data.UserData
import com.lockitall.app.data.dataStore
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Wrapped as a full-screen, tap-through story (like Spotify Wrapped).
 * Shows habits, streaks, writing, app opens, top apps, late-night use and
 * reminder taps. App names and late-night use stay on this phone and are never uploaded.
 */
@Composable
fun WrappedDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val kinds = remember { UserData.wrappedKindsToday(today) }
    var summaries by remember { mutableStateOf<Map<UserData.WrappedKind, UserData.WrappedSummary>?>(null) }
    var extra by remember { mutableStateOf(ExtraStats()) }
    var index by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val map = LinkedHashMap<UserData.WrappedKind, UserData.WrappedSummary>()
        for (k in kinds) {
            val from = when (k) {
                UserData.WrappedKind.WEEK -> today.minusDays(6)
                UserData.WrappedKind.MONTH -> today.withDayOfMonth(1)
                UserData.WrappedKind.YEAR -> LocalDate.of(today.year, 1, 1)
            }
            map[k] = UserData.wrappedRange(context, from.toString(), today.toString(), today.year)
        }
        summaries = map
        map[UserData.WrappedKind.YEAR]?.let { UserData.saveWrapped(context, it) }
        if (kinds.isNotEmpty()) {
            UserData.recordEvent(context, "wrapped_viewed", kinds.joinToString(",") { it.label })
        }
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val hours = runCatching { JSONObject(prefs?.get(Keys.APP_OPEN_HOURS) ?: "{}") }.getOrDefault(JSONObject())
        val topHour = hours.keys().asSequence().maxByOrNull { hours.optInt(it) }?.toIntOrNull()
        val usage = UsageInsights.lastDays(context, 7)
        extra = ExtraStats(
            appOpens = prefs?.get(Keys.APP_OPENS) ?: 0,
            topOpenHour = topHour,
            reminderTaps = prefs?.get(Keys.REMINDER_TAPS) ?: 0,
            topApps = usage.topApps,
            nightOpens = usage.nightOpens,
            totalAppMinutes = usage.totalMinutes
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(color = Ink, modifier = Modifier.fillMaxSize()) {
            if (kinds.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(22.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("WRAPPED", color = Amber, fontFamily = Display, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text("Wrapped is closed right now.", color = Paper, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Wrapped opens at these times:\n" +
                            "• Weekly: Saturday and Sunday.\n" +
                            "• Monthly: the last 5 days of each month.\n" +
                            "• Yearly: the last 5 days of December.",
                        color = Muted,
                        fontSize = 15.sp,
                        lineHeight = 23.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text("Close", fontFamily = Display, fontSize = 18.sp)
                    }
                }
                return@Surface
            }

            val loaded = summaries
            if (loaded == null) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Counting your habits…", color = Muted, fontSize = 16.sp)
                }
                return@Surface
            }

            val summary = loaded[kinds.last()]
            if (summary == null) return@Surface
            val pages = buildPages(summary, extra, kinds.last(), today)
            val page = pages[index.coerceIn(0, pages.lastIndex)]
            val topHabit = HabitRepo.all().firstOrNull { it.id == summary.topHabitId }?.title ?: "—"

            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                // Story progress bars
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pages.forEachIndexed { i, _ ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height(4.dp)
                                .background(if (i <= index) Amber else LineStrong, RoundedCornerShape(2.dp))
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "LOCKITALL WRAPPED · ${index + 1}/${pages.size}",
                        color = Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) { Text("Close", color = Muted) }
                }

                // Tap zones: left = back, right = next.
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Row(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.weight(1f).fillMaxSize().clickable {
                                if (index > 0) index--
                            }
                        )
                        Box(
                            Modifier.weight(1f).fillMaxSize().clickable {
                                if (index < pages.lastIndex) index++ else onDismiss()
                            }
                        )
                    }
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = page.kicker,
                            color = Amber,
                            fontFamily = Display,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        if (page.big.isNotBlank()) {
                            Text(
                                text = page.big,
                                color = if (page.accent == Color.Unspecified) Amber else page.accent,
                                fontFamily = Display,
                                fontSize = if (page.big.length > 14) 42.sp else 76.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = if (page.big.length > 14) 46.sp else 80.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            text = page.label,
                            color = Paper,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 26.sp,
                            textAlign = TextAlign.Center
                        )
                        if (page.body.isNotBlank()) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = page.body,
                                color = Muted,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { if (index > 0) index-- },
                        enabled = index > 0,
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Back", fontFamily = Display, fontSize = 15.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            shareStoryCard(
                                context = context,
                                kicker = page.kicker,
                                big = page.big,
                                label = page.label,
                                body = page.body,
                                topHabit = topHabit,
                                summary = summary
                            )
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Share", fontFamily = Display, fontSize = 15.sp)
                    }
                    Button(
                        onClick = { if (index < pages.lastIndex) index++ else onDismiss() },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            if (index < pages.lastIndex) "Next" else "Done",
                            fontFamily = Display,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "App names and late-night use stay on this phone. Wrapped is built from your saved habits.",
                    color = Faint,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private data class ExtraStats(
    val appOpens: Int = 0,
    val topOpenHour: Int? = null,
    val reminderTaps: Int = 0,
    val topApps: List<UsageInsights.AppUse> = emptyList(),
    val nightOpens: Int = 0,
    val totalAppMinutes: Int = 0
)

private data class StoryPage(
    val kicker: String,
    val big: String,
    val label: String,
    val body: String = "",
    val accent: Color = Color.Unspecified
)

private fun buildPages(
    s: UserData.WrappedSummary,
    extra: ExtraStats,
    kind: UserData.WrappedKind,
    today: LocalDate
): List<StoryPage> {
    val period = when (kind) {
        UserData.WrappedKind.WEEK -> "THIS WEEK"
        UserData.WrappedKind.MONTH -> "THIS MONTH"
        UserData.WrappedKind.YEAR -> "YOUR ${today.year}"
    }
    val topTitle = HabitRepo.all().firstOrNull { it.id == s.topHabitId }?.title ?: "—"
    val bestDayText = runCatching {
        LocalDate.parse(s.bestDay).format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
    }.getOrDefault("—")
    val hourText = extra.topOpenHour?.let { h ->
        val display = when {
            h == 0 -> "12 AM"
            h < 12 -> "$h AM"
            h == 12 -> "12 PM"
            else -> "${h - 12} PM"
        }
        "You open LockItAll most at $display."
    } ?: "Open counts stay on this phone."

    val pages = mutableListOf<StoryPage>()
    pages.add(
        StoryPage(
            kicker = "$period WRAPPED",
            big = if (kind == UserData.WrappedKind.YEAR) today.year.toString() else today.month.name.take(3),
            label = "Your habits. Your story.",
            body = "Tap the right side to move forward. Tap the left side to go back."
        )
    )
    if (s.habitCount == 0) {
        pages.add(
            StoryPage(
                kicker = "START HERE",
                big = "0",
                label = "habits completed in this period",
                body = "Do one habit and check back. Your next Wrapped will have your story."
            )
        )
    } else {
        pages.add(StoryPage("POINTS", s.habitPoints.toString(), "scrn points earned from habits", "10 scrn points = 1 minute of screen time."))
        pages.add(StoryPage("HABITS", s.habitCount.toString(), "habits completed", "Top habit: $topTitle (${s.topHabitCount}×)"))
        pages.add(StoryPage("SHOWED UP", s.activeDays.toString(), "days you showed up", "Missed days: ${s.missedDays}"))
        pages.add(StoryPage("STREAK", s.bestStreak.toString(), "day best streak", "Consistency beats one big day."))
        pages.add(StoryPage("BEST DAY", s.bestDayPoints.toString(), "scrn points on your best day", if (s.bestDay.isBlank()) "No best day yet." else "Date: $bestDayText"))
        pages.add(StoryPage("WORDS", s.words.toString(), "words written", "${s.journalCount} journal entries · ${s.gratitudeCount} gratitude entries"))
        pages.add(StoryPage("APP OPENS", extra.appOpens.toString(), "times you opened LockItAll", hourText))
        if (extra.topApps.isNotEmpty()) {
            val top = extra.topApps.first()
            pages.add(
                StoryPage(
                    kicker = "TOP APP ON THIS PHONE",
                    big = top.label,
                    label = "${top.minutes} minutes this week",
                    body = extra.topApps.drop(1).joinToString(" · ") { "${it.label} ${it.minutes}m" }
                )
            )
        } else {
            pages.add(
                StoryPage(
                    kicker = "APP USE",
                    big = "—",
                    label = "No app-use data yet",
                    body = "Allow usage access to see which apps you open. This stays on your phone."
                )
            )
        }
        pages.add(
            StoryPage(
                kicker = "LATE NIGHT",
                big = extra.nightOpens.toString(),
                label = "late-night app opens (10 PM–6 AM)",
                body = "${extra.totalAppMinutes} minutes of app time this week. This stays on this phone and is never uploaded."
            )
        )
        pages.add(StoryPage("REMINDERS", extra.reminderTaps.toString(), "times you tapped a reminder", "Tap a reminder to jump straight to today's focus card."))
    }
    pages.add(
        StoryPage(
            kicker = "KEEP GOING",
            big = "See you",
            label = "at your next Wrapped",
            body = "Small habits every day. Convert scrn points to screen time on the Convert tab."
        )
    )
    return pages
}

/** Draws a shareable Wrapped card image and opens the Android share sheet. */
private fun shareStoryCard(
    context: android.content.Context,
    kicker: String,
    big: String,
    label: String,
    body: String,
    topHabit: String,
    summary: UserData.WrappedSummary
) {
    val shareText = buildString {
        append("My LockItAll Wrapped\n")
        append("$kicker: $big\n")
        append("$label\n")
        if (body.isNotBlank()) append("$body\n")
        append("Top habit: ${summary.topHabitId.ifBlank { topHabit }}\n")
        append("Built with LockItAll")
    }
    runCatching {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(android.graphics.Color.parseColor("#0E0F0B"))
        val amber = android.graphics.Color.parseColor("#FFB31A")
        val paper = android.graphics.Color.parseColor("#F3EFE1")
        val muted = android.graphics.Color.parseColor("#A9A796")

        val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = amber; textSize = 52f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = amber
            textSize = if (big.length > 12) 120f else 220f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paper; textSize = 52f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted; textSize = 38f; textAlign = Paint.Align.CENTER
        }
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted; textSize = 34f; textAlign = Paint.Align.CENTER
        }

        c.drawText("LOCKITALL WRAPPED", w / 2f, 150f, kickerPaint)
        c.drawText(kicker.take(24), w / 2f, 290f, labelPaint)
        c.drawText(big.take(18), w / 2f, 560f, bigPaint)
        c.drawText(label.take(42), w / 2f, 680f, labelPaint)
        c.drawText(body.take(90), w / 2f, 790f, bodyPaint)
        c.drawText("Scrn points: ${summary.habitPoints} · Habits: ${summary.habitCount}", w / 2f, 980f, bodyPaint)
        c.drawText("Streak: ${summary.bestStreak} days · Days active: ${summary.activeDays}", w / 2f, 1060f, bodyPaint)
        c.drawText("Built with LockItAll", w / 2f, 1240f, footPaint)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "wrapped_card.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share Wrapped"))
    }.onFailure {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(send, "Share Wrapped"))
    }
}
