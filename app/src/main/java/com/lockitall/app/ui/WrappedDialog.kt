package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lockitall.app.data.HabitRepo
import com.lockitall.app.data.UserData
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Wrapped: short summaries built from saved habit data.
 * It opens only at set times:
 * - Weekly: Saturday and Sunday.
 * - Monthly: the last 5 days of each month.
 * - Yearly: the last 5 days of December.
 */
@Composable
fun WrappedDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val kinds = remember { UserData.wrappedKindsToday(today) }
    var summaries by remember { mutableStateOf<Map<UserData.WrappedKind, UserData.WrappedSummary>?>(null) }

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
        // Only the yearly summary is copied to the account.
        map[UserData.WrappedKind.YEAR]?.let { UserData.saveWrapped(context, it) }
        if (kinds.isNotEmpty()) {
            UserData.recordEvent(context, "wrapped_viewed", kinds.joinToString(",") { it.label })
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, LineColor),
            modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 660.dp)
        ) {
            Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "WRAPPED",
                        color = Amber,
                        fontFamily = Display,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Muted)
                    }
                }
                Spacer(Modifier.height(4.dp))

                if (kinds.isEmpty()) {
                    Text(
                        text = "Wrapped is closed right now.",
                        color = Paper,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Wrapped opens at these times:\n" +
                            "• Weekly: Saturday and Sunday.\n" +
                            "• Monthly: the last 5 days of each month.\n" +
                            "• Yearly: the last 5 days of December.",
                        color = Muted,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                } else {
                    val loaded = summaries
                    if (loaded == null) {
                        Text("Counting your habits…", color = Muted, fontSize = 14.sp)
                    } else {
                        kinds.forEachIndexed { index, kind ->
                            if (index > 0) {
                                Spacer(Modifier.height(14.dp))
                                HorizontalDivider(color = LineStrong)
                            }
                            val (title, whenText) = when (kind) {
                                UserData.WrappedKind.WEEK -> "THIS WEEK" to "Saturday & Sunday · last 7 days"
                                UserData.WrappedKind.MONTH -> "THIS MONTH" to "Last 5 days of ${today.format(DateTimeFormatter.ofPattern("MMMM", Locale.US))}"
                                UserData.WrappedKind.YEAR -> "YOUR ${today.year} WRAPPED" to "Last 5 days of December"
                            }
                            Text(
                                text = title,
                                color = Amber,
                                fontFamily = Display,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(whenText, color = Faint, fontSize = 11.sp)
                            Spacer(Modifier.height(6.dp))
                            val s = loaded[kind]
                            if (s == null || s.habitCount == 0) {
                                Text(
                                    text = "Nothing saved in this period yet. Do a habit and check back.",
                                    color = Muted,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                            } else {
                                val topTitle = HabitRepo.all().firstOrNull { it.id == s.topHabitId }?.title ?: "—"
                                WrappedRow("Scrn points from habits", s.habitPoints.toString())
                                WrappedRow("Habits completed", s.habitCount.toString())
                                WrappedRow("Days you showed up", s.activeDays.toString())
                                WrappedRow("Best streak", "${s.bestStreak} day${if (s.bestStreak == 1) "" else "s"}")
                                WrappedRow("Top habit", "$topTitle (${s.topHabitCount}×)")
                                WrappedRow("Journal entries", s.journalCount.toString())
                                WrappedRow("Gratitude entries", s.gratitudeCount.toString())
                                WrappedRow("Words written", s.words.toString())
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Built from your saved habit log, journal and gratitude entries.",
                            color = Faint,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Done", fontFamily = Display, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun WrappedRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = Paper, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
    HorizontalDivider(color = LineColor)
}
