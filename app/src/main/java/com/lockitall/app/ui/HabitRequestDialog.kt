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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lockitall.app.data.UserData
import kotlinx.coroutines.launch
import java.util.Locale

/** "My habit is not in the list": sends a request to the admin and shows the user's own requests. */
@Composable
fun HabitRequestDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageOk by remember { mutableStateOf(false) }
    var mine by remember { mutableStateOf<List<UserData.HabitRequest>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(refresh) {
        mine = UserData.myHabitRequests()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, LineColor),
            modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 640.dp)
        ) {
            Column(
                Modifier.padding(16.dp).verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "ASK FOR A HABIT",
                        color = Paper,
                        fontFamily = Display,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Muted)
                    }
                }
                Text(
                    text = "Not in the list? Tell the admin what habit you want. If it is approved, it is added to the habit list for everyone.",
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    label = { Text("Habit name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("What does it mean? (optional)") },
                    modifier = Modifier.fillMaxWidth().height(96.dp)
                )
                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = if (messageOk) WinGreen else Vermilion, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (sending) return@Button
                        sending = true
                        message = null
                        scope.launch {
                            val err = UserData.submitHabitRequest(context, title, description)
                            sending = false
                            if (err == null) {
                                title = ""
                                description = ""
                                message = "Request sent to the admin."
                                messageOk = true
                                refresh++
                            } else {
                                message = err
                                messageOk = false
                            }
                        }
                    },
                    enabled = title.trim().length >= 2 && !sending,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (sending) "Sending…" else "Send request",
                        fontFamily = Display,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (mine.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = LineColor, thickness = 2.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "YOUR REQUESTS",
                        color = Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    mine.forEach { r ->
                        Column(Modifier.padding(top = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = r.title,
                                    color = Paper,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Tag(
                                    r.status.uppercase(Locale.US),
                                    when (r.status) {
                                        "approved" -> WinGreen
                                        "declined" -> Vermilion
                                        else -> Amber
                                    }
                                )
                            }
                            if (r.adminNote.isNotBlank()) {
                                Text(r.adminNote, color = Muted, fontSize = 12.sp)
                            }
                            if (r.status == "approved") {
                                Text("Approved. It is in the habit list now.", color = WinGreen, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
