package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.data.Habit
import com.lockitall.app.data.UserData
import java.util.Locale

/**
 * Duolingo-style picker shown at the start and again at the start of each month:
 * "What habits do you want for <month>?" Several habits can be picked.
 */
@Composable
fun HabitPickerScreen(
    habits: List<Habit>,
    month: String,
    initialSelected: Set<String>,
    isChange: Boolean,
    onDone: (List<String>) -> Unit,
    onCancel: (() -> Unit)?,
    onSignOut: (() -> Unit)?,
    onStarterPack: (String) -> Unit = {}
) {
    val label = UserData.monthLabel(month)
    val monthName = label.substringBefore(" ")
    var selected by remember(initialSelected) { mutableStateOf(initialSelected) }
    var step by remember { mutableIntStateOf(0) }
    var askOpen by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(74.dp)) {
                if (!isChange && onSignOut != null) {
                    TextButton(onClick = onSignOut) {
                        Text("Sign out", color = Faint, fontSize = 12.sp)
                    }
                }
            }
            Text(
                text = if (step == 0) "STEP 1 OF 2" else "STEP 2 OF 2",
                color = Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Box(Modifier.width(74.dp), contentAlignment = Alignment.CenterEnd) {
                if (onCancel != null) {
                    TextButton(onClick = onCancel) {
                        Text("Close", color = Muted, fontSize = 13.sp)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Amber))
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (step >= 1) Amber else LineColor))
        }

        if (step == 0) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "What habits do you want for $label?",
                    color = Paper,
                    fontFamily = Display,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 34.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Pick as many as you want. They sit at the top of your Habits tab for the month. You can change them any time.",
                    color = Muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(14.dp))
                Text("STARTER PACKS · EACH GIVES 1 STREAK FREEZE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                val packs = listOf(
                    "Starter" to listOf("pushups", "bed", "gratitude"),
                    "Fitness" to listOf("pushups", "steps"),
                    "Mind" to listOf("reading", "breathing", "journal"),
                    "Home" to listOf("grass", "bed", "room")
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    packs.forEach { (name, ids) ->
                        val available = ids.filter { id -> habits.any { it.id == id } }
                        OutlinedButton(
                            onClick = {
                                selected = available.toSet()
                                onStarterPack(name)
                            },
                            modifier = Modifier.weight(1f).height(40.dp),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(name, color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                habits.forEach { habit ->
                    val on = habit.id in selected
                    Surface(
                        color = if (on) PanelRaised else Panel,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(if (on) 2.dp else 1.dp, if (on) Amber else LineColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clickable {
                                selected = if (on) selected - habit.id else selected + habit.id
                            }
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (on) Amber else Color.Transparent)
                                    .border(1.dp, if (on) Amber else LineStrong, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (on) Text("✓", color = OnAmber, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = habit.title.uppercase(Locale.US),
                                        color = Paper,
                                        fontFamily = Display,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp
                                    )
                                    if (habit.custom) {
                                        Spacer(Modifier.width(6.dp))
                                        Tag("NEW", WinGreen)
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(habit.blurb, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                                Spacer(Modifier.height(3.dp))
                                Text(habit.rewardText, color = Amber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { askOpen = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Can't find your habit? Ask for it", color = Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "${selected.size} picked · tap a habit to add or remove it",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { step = 1 },
                    enabled = selected.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (selected.isEmpty()) "Pick at least one habit" else "Continue",
                        fontFamily = Display,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        } else {
            val chosen = habits.filter { it.id in selected }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Your $monthName plan.",
                    color = Paper,
                    fontFamily = Display,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 34.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (chosen.size >= habits.size) {
                        "All ${chosen.size} habits pinned for $label."
                    } else {
                        "${chosen.size} habit${if (chosen.size == 1) "" else "s"} pinned for $label. The rest stay in the Habits tab."
                    },
                    color = Muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(16.dp))
                chosen.forEachIndexed { i, habit ->
                    Surface(
                        color = Panel,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, LineColor),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = (i + 1).toString().padStart(2, '0'),
                                color = Amber,
                                fontFamily = Display,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                modifier = Modifier.width(36.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = habit.title.uppercase(Locale.US),
                                    color = Paper,
                                    fontFamily = Display,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                )
                                Text(habit.rewardText, color = Amber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onDone(chosen.map { it.id }) },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isChange) "Save changes" else "Start $monthName",
                        fontFamily = Display,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { step = 0 }, modifier = Modifier.fillMaxWidth()) {
                    Text("Back", color = Muted, fontSize = 14.sp)
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (askOpen) {
        HabitRequestDialog(onDismiss = { askOpen = false })
    }
}
