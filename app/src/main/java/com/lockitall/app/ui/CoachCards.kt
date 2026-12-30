package com.lockitall.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.emptyPreferences
import com.lockitall.app.data.CoachEngine
import com.lockitall.app.data.CoachRepo
import com.lockitall.app.data.GroupRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.PhotoStats
import com.lockitall.app.data.PointsLedger
import com.lockitall.app.data.PointsLedgerRepo
import com.lockitall.app.data.dataStore
import com.lockitall.app.util.StreakCard
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Coach cards in the Habits tab: daily missions, Loki's weekly check-in from real data,
 * the app time report, streak freeze with scrn points, share card, and study group.
 */
@Composable
fun CoachSection(onChanged: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokens by MinutesRepo.tokens.collectAsState()
    val prefs by context.dataStore.data.collectAsState(initial = emptyPreferences())
    val blocked = prefs[Keys.BLOCKED] ?: emptySet()
    val doneDays = prefs[Keys.DONE_DAYS] ?: emptySet()
    val freezes = prefs[Keys.STREAK_FREEZES] ?: 0

    var missions by remember { mutableStateOf<List<CoachEngine.Mission>>(emptyList()) }
    var hourNow by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    var checkin by remember { mutableStateOf<CoachEngine.WeeklyCheckin?>(null) }
    var report by remember { mutableStateOf<CoachEngine.AppReport?>(null) }
    var freezeMsg by remember { mutableStateOf<String?>(null) }
    var shareMsg by remember { mutableStateOf<String?>(null) }
    var groupCode by remember { mutableStateOf("") }
    var groupSummary by remember { mutableStateOf<GroupRepo.Summary?>(null) }
    var groupMsg by remember { mutableStateOf<String?>(null) }
    var groupInput by remember { mutableStateOf("") }
    var ledger by remember { mutableStateOf<List<PointsLedger.Entry>>(emptyList()) }
    var photoCounts by remember { mutableStateOf(PhotoStats.Counts()) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(tick, tokens, blocked, doneDays, freezes) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        hourNow = hour
        missions = runCatching { CoachRepo.openMissions(context, hour).first }.getOrDefault(emptyList())
        checkin = runCatching { CoachRepo.weeklyCheckin(context) }.getOrNull()
        report = runCatching { CoachRepo.appReport(context, blocked) }.getOrNull()
        ledger = runCatching { PointsLedgerRepo.recent(context, 10) }.getOrDefault(emptyList())
        photoCounts = runCatching { PhotoStats.read(context) }.getOrDefault(PhotoStats.Counts())
        val code = runCatching { GroupRepo.currentCode(context) }.getOrDefault("")
        groupCode = code
        groupSummary = if (code.isNotBlank()) runCatching { GroupRepo.summary(context, code) }.getOrNull() else null
    }

    // ---------- Daily missions (08:00 and 20:00) ----------
    if (missions.isNotEmpty() || hourNow >= 8) {
        DuoCard(modifier = Modifier.padding(bottom = 10.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = "DAILY MISSIONS",
                    color = Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                if (missions.isEmpty()) {
                    Text(
                        text = if (hourNow < 20) {
                            "Morning mission is done. The evening mission opens at 20:00."
                        } else {
                            "Both missions are done today. New ones come at 08:00 and 20:00."
                        },
                        color = Paper,
                        fontSize = 13.sp
                    )
                }
                missions.forEach { mission ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = mission.title,
                                color = Paper,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(mission.detail, color = Muted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        ChunkyButton(
                            text = "+${mission.points}",
                            onClick = {
                                scope.launch {
                                    if (CoachRepo.claimMission(context, mission.id)) {
                                        tick++
                                        onChanged()
                                    }
                                }
                            },
                            modifier = Modifier.width(78.dp),
                            height = 42.dp,
                            fontSize = 16.sp
                        )
                    }
                }
                if (missions.isNotEmpty()) {
                    Text(
                        text = "Tap +5 when the mission is done. One claim per mission each day.",
                        color = Faint,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    // ---------- Loki's weekly check-in (real data only) ----------
    val c = checkin
    if (c != null) {
        DuoCard(modifier = Modifier.padding(bottom = 10.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = "LOKI'S WEEKLY CHECK-IN",
                    color = Amber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                if (!c.hasData) {
                    Text(
                        text = "No habits logged this week yet. One small habit is a good start.",
                        color = Paper,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                } else {
                    Text(
                        text = "You earned ${c.points} scrn points this week.",
                        color = Paper,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Active days: ${c.activeDays}. Best day: ${c.bestDay} (${c.bestDayPoints} scrn points).",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }

    // ---------- App time report ----------
    val r = report
    if (r != null) {
        DuoCard(modifier = Modifier.padding(bottom = 10.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = "APP TIME REPORT",
                    color = Blue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        blocked.isEmpty() -> "Add apps to your block list to see which one takes the most time."
                        r.hasData -> "Most-used locked app: ${r.topApp} (${r.topMinutes} min in the last 7 days)."
                        else -> "No usage data for your locked apps yet. It stays on this phone."
                    },
                    color = Paper,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Minutes earned back from habits: ${r.earnedMinutes}.",
                    color = WinGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    // ---------- Streak freeze with scrn points + share streak card ----------
    DuoCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "STREAK FREEZE",
                color = Blue,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Freezes: $freezes of ${CoachEngine.MAX_FREEZES}. One freeze covers one missed day.",
                color = Paper,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ChunkyButton(
                    text = "Buy freeze · ${CoachEngine.FREEZE_COST} pts",
                    onClick = {
                        scope.launch {
                            freezeMsg = CoachRepo.buyStreakFreeze(context)
                            tick++
                            onChanged()
                        }
                    },
                    enabled = CoachEngine.canBuyFreeze(tokens, freezes),
                    modifier = Modifier.weight(1f),
                    height = 44.dp,
                    fontSize = 15.sp
                )
            }
            freezeMsg?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = {
                    scope.launch {
                        val info = StreakCard.info(context)
                        shareMsg = StreakCard.share(context, info)
                    }
                },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 2.dp)
            ) {
                Text("Share my streak card", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            shareMsg?.let {
                Text(it, color = Vermilion, fontSize = 12.sp)
            }
        }
    }

    // ---------- Points ledger (phone only) ----------
    DuoCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "POINTS LEDGER",
                color = Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            if (ledger.isEmpty()) {
                Text(
                    text = "No points moved yet. Earn some in Habits or Arcade, then convert them in Convert.",
                    color = Paper,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            } else {
                ledger.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = PointsLedger.label(entry),
                            color = if (entry.delta > 0) WinGreen else Vermilion,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = PointsLedger.whenText(entry.at),
                            color = Faint,
                            fontSize = 11.sp
                        )
                    }
                }
                Text(
                    text = "Kept on this phone only. Last 10 moves shown.",
                    color = Faint,
                    fontSize = 11.sp
                )
            }
        }
    }

    // ---------- Photo check stats (phone only) ----------
    DuoCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "PHOTO CHECK ON THIS PHONE",
                color = Blue,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            val p = photoCounts
            Text(
                text = if (p.total == 0) "No photo checks yet. These counts stay on this phone and are never uploaded."
                else "Pass ${p.pass} · Fail ${p.fail} · Retake ${p.retake} · AI busy ${p.aiBusy} · No connection ${p.noConnection}. Kept on this phone only.",
                color = Paper,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }

    // ---------- Study group (shared goal, no rankings) ----------
    DuoCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "STUDY GROUP",
                color = Flame,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            if (groupCode.isBlank()) {
                Text(
                    text = "Share a goal with friends. One group code, one shared goal, no rankings.",
                    color = Paper,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = groupInput,
                    onValueChange = { groupInput = GroupRepo.normalizeCode(it) },
                    label = { Text("6-letter group code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChunkyButton(
                        text = "Join group",
                        onClick = {
                            scope.launch {
                                groupMsg = GroupRepo.joinGroup(context, groupInput)
                                tick++
                            }
                        },
                        enabled = GroupRepo.validCode(groupInput),
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        fontSize = 15.sp
                    )
                    ChunkyButton(
                        text = "Create group",
                        onClick = {
                            scope.launch {
                                val code = GroupRepo.newCode()
                                val error = GroupRepo.createGroup(context, code)
                                groupMsg = if (error == null) "Group created. Share code $code with your class." else error
                                tick++
                            }
                        },
                        face = Blue,
                        lip = BlueLip,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        fontSize = 15.sp
                    )
                }
            } else {
                Text(
                    text = "Group code: $groupCode",
                    color = Paper,
                    fontFamily = Display,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                val s = groupSummary
                Spacer(Modifier.height(4.dp))
                if (s == null) {
                    Text("Connecting to the group…", color = Muted, fontSize = 13.sp)
                } else {
                    Text(
                        text = if (s.done) "Goal reached! Together you were active on ${s.totalActiveDays} days this week."
                        else "Together: ${s.totalActiveDays} of ${s.goalDays} active days this week.",
                        color = Paper,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Members: ${s.members}. The app shows only the group total, never one member's number.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { scope.launch { checkin = CoachRepo.weeklyCheckin(context); tick++ } },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                    ) {
                        Text("Refresh", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(16.dp))
                    TextButton(
                        onClick = {
                            scope.launch {
                                GroupRepo.leaveGroup(context)
                                groupMsg = "You left the group."
                                tick++
                            }
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                    ) {
                        Text("Leave group", color = Vermilion, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            groupMsg?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, color = Muted, fontSize = 12.sp)
            }
        }
    }
}
