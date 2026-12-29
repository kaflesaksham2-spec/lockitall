package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.R
import com.lockitall.app.data.UserData
import java.util.Locale

/** Three small boxes for day, month and year, so typing a date of birth is easy. */
@Composable
fun DobFields(
    day: String,
    month: String,
    year: String,
    onDay: (String) -> Unit,
    onMonth: (String) -> Unit,
    onYear: (String) -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = day,
            onValueChange = { onDay(it.filter { c -> c.isDigit() }.take(2)) },
            label = { Text("Day") },
            placeholder = { Text("DD", color = Faint) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = month,
            onValueChange = { onMonth(it.filter { c -> c.isDigit() }.take(2)) },
            label = { Text("Month") },
            placeholder = { Text("MM", color = Faint) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = year,
            onValueChange = { onYear(it.filter { c -> c.isDigit() }.take(4)) },
            label = { Text("Year") },
            placeholder = { Text("YYYY", color = Faint) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1.5f)
        )
    }
}

/** Joins the three boxes into "YYYY-MM-DD". Returns "" when a box is empty or not a number. */
fun joinDob(day: String, month: String, year: String): String {
    val d = day.toIntOrNull() ?: return ""
    val m = month.toIntOrNull() ?: return ""
    val y = year.toIntOrNull() ?: return ""
    if (year.length != 4) return ""
    return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
}

/** Splits "YYYY-MM-DD" into day, month and year text for [DobFields]. Empty text when unset. */
fun splitDob(dob: String): Triple<String, String, String> {
    if (dob.length != 10 || dob[4] != '-' || dob[7] != '-') return Triple("", "", "")
    val y = dob.substring(0, 4)
    val m = dob.substring(5, 7)
    val d = dob.substring(8, 10)
    if (y.any { !it.isDigit() } || m.any { !it.isDigit() } || d.any { !it.isDigit() }) return Triple("", "", "")
    return Triple(d, m, y)
}

/**
 * First-run details screen, shown after consent and before everything else.
 * Name and date of birth are required here.
 */
@Composable
fun ProfileSetupScreen(
    onDone: (name: String, dob: String, goal: String, wake: String, sleep: String) -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("") }
    var month by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("Screen time") }
    var wake by remember { mutableStateOf("08:00") }
    var sleep by remember { mutableStateOf("22:00") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_mascot_happy),
                contentDescription = "Loki the Lock, the LockItAll mascot",
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = "LOCKITALL",
                color = Amber,
                fontFamily = Display,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.8.sp
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "First, your details.",
            color = Paper,
            fontFamily = Display,
            fontSize = 31.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 32.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Tell Loki a little about you, then add your name and date of birth to continue. They are saved with your account.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(18.dp))
        Text("What is your main goal?", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        ChoiceGrid(
            options = listOf("Screen time", "Focus", "Fitness", "Sleep"),
            selected = goal,
            onSelect = { goal = it }
        )
        Spacer(Modifier.height(12.dp))
        Text("When do you wake up?", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        ChoiceGrid(
            options = listOf("06:00", "07:00", "08:00", "09:00"),
            selected = wake,
            onSelect = { wake = it }
        )
        Spacer(Modifier.height(12.dp))
        Text("When do you go to sleep?", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        ChoiceGrid(
            options = listOf("21:00", "22:00", "23:00", "00:00"),
            selected = sleep,
            onSelect = { sleep = it }
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Text("Date of birth", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        DobFields(
            day = day,
            month = month,
            year = year,
            onDay = { day = it; error = null },
            onMonth = { month = it; error = null },
            onYear = { year = it; error = null }
        )
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Vermilion, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                val cleanName = name.trim()
                if (cleanName.isEmpty()) {
                    error = "Type your name to continue."
                    return@Button
                }
                val dob = joinDob(day, month, year)
                if (!UserData.validDob(dob)) {
                    error = "Enter a real date of birth. For example: day 27, month 12, year 2010. It cannot be in the future."
                    return@Button
                }
                onDone(cleanName, dob, goal, wake, sleep)
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "Continue",
                fontFamily = Display,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = onSignOut,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = Muted),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sign out", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ChoiceGrid(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { option ->
                    val on = option == selected
                    Surface(
                        color = if (on) Amber else PanelRaised,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(2.dp, if (on) Amber else LineStrong),
                        modifier = Modifier.weight(1f).height(42.dp).clickable { onSelect(option) }
                    ) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option,
                                color = if (on) OnAmber else Paper,
                                fontFamily = Display,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
