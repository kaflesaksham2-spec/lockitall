package com.lockitall.app.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lockitall.app.data.AdminRepo
import com.lockitall.app.data.AuthRepo
import com.lockitall.app.data.UserData
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Admin tab. Only the verified kaflesaksham2@gmail.com account can use it:
 * the app checks the email here and the Firestore rules check it on the server.
 */
@Composable
fun AdminScreen() {
    val user by AuthRepo.userFlow.collectAsState(initial = AuthRepo.currentUser())
    if (!UserData.isAdmin(user)) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text(
                text = "ADMIN ONLY",
                color = Amber,
                fontFamily = Display,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Sign in with ${UserData.ADMIN_EMAIL} and a verified email to open the admin tab. No other account can open it.",
                color = Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }
        return
    }
    var section by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Users", "Requests", "Habits").forEachIndexed { i, name ->
                val on = section == i
                Box(
                    Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (on) Amber else PanelRaised)
                        .clickable { section = i },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = name.uppercase(Locale.US),
                        color = if (on) OnAmber else Paper,
                        fontFamily = Display,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (section) {
                0 -> AdminUsers()
                1 -> AdminRequests()
                else -> AdminHabits()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Users
// ---------------------------------------------------------------------------

@Composable
private fun AdminUsers() {
    var users by remember { mutableStateOf<List<AdminRepo.AdminUser>?>(null) }
    var installs by remember { mutableStateOf<List<AdminRepo.InstallRow>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var detailUid by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(refresh) {
        failed = false
        val loadedUsers = AdminRepo.loadUsers()
        val loadedInstalls = AdminRepo.loadInstalls()
        failed = loadedUsers == null
        users = loadedUsers ?: emptyList()
        installs = loadedInstalls ?: emptyList()
    }

    val open = detailUid
    if (open != null) {
        AdminUserDetail(uid = open, onBack = { detailUid = null; refresh++ })
        return
    }

    val now = System.currentTimeMillis()
    val week = 7L * 24 * 60 * 60 * 1000
    val installList = installs ?: emptyList()
    val activePhones = installList.count { now - it.lastSeenAt <= week }
    val accountCount = users?.size ?: 0

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "OVERVIEW",
                color = Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { refresh++ }) {
                Text("Refresh", color = Amber, fontSize = 13.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("PHONES", if (installs == null) "…" else installList.size.toString(), "installed", Modifier.weight(1f))
            StatCard("ACTIVE", if (installs == null) "…" else activePhones.toString(), "used in 7 days", Modifier.weight(1f))
            StatCard("USERS", if (users == null) "…" else accountCount.toString(), "signed in", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Read-only view. You can see everything here, but you cannot change another user's points or data.",
            color = Faint,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
        if (failed) {
            Spacer(Modifier.height(6.dp))
            Text("Could not load the list. Check your connection.", color = Vermilion, fontSize = 12.sp)
        }

        AdminSection("PHONES ($activePhones active of ${installs?.size ?: "…"})")
        val phones = installs
        if (phones == null) {
            Text("Loading phones…", color = Muted, fontSize = 13.sp)
        } else if (phones.isEmpty()) {
            Text("No phones yet. A phone shows up here after the user adds name and date of birth.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        phones?.forEach { p ->
            val active = now - p.lastSeenAt <= week
            Surface(
                color = Panel,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, LineColor),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable(enabled = p.uid.isNotBlank()) { detailUid = p.uid }
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = p.name.ifBlank { "No name yet" },
                            color = Paper,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Tag(if (active) "USING" else "IDLE", if (active) WinGreen else Faint)
                    }
                    Text(p.email.ifBlank { "(no email saved yet)" }, color = Muted, fontSize = 12.sp)
                    Text(
                        text = "${p.model.ifBlank { "Phone" }} · Android ${p.android} · app ${p.appVersion.ifBlank { "?" }}",
                        color = Muted,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "First open: ${AdminTime.format(p.firstSeenAt)} · Last open: ${AdminTime.format(p.lastSeenAt)}",
                        color = Faint,
                        fontSize = 11.sp
                    )
                }
            }
        }

        AdminSection("USERS (${users?.size ?: "…"})")
        val list = users
        if (list == null) {
            Text("Loading users…", color = Muted, fontSize = 13.sp)
        } else if (list.isEmpty()) {
            Text("No users yet.", color = Muted, fontSize = 13.sp)
        }
        list?.forEach { u ->
            Surface(
                color = Panel,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, LineColor),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { detailUid = u.uid }
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        text = u.email.ifBlank { "(no email saved yet)" },
                        color = Paper,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${u.name.ifBlank { "No name" }} · ${u.tokens} scrn points · ${u.screenMinutes} min",
                        color = Muted,
                        fontSize = 12.sp
                    )
                    if (u.dob.isNotBlank()) {
                        Text("Date of birth: ${u.dob}", color = Faint, fontSize = 11.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun StatCard(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, LineColor),
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(label, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            Text(value, color = Amber, fontFamily = Display, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
            Text(sub, color = Faint, fontSize = 10.sp)
        }
    }
}

@Composable
private fun AdminUserDetail(uid: String, onBack: () -> Unit) {
    var detail by remember { mutableStateOf<AdminRepo.UserDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(uid, refresh) {
        loading = true
        detail = AdminRepo.loadUserDetail(uid)
        loading = false
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
                Text("← Back", color = Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { refresh++ }) {
                Text("Refresh", color = Muted, fontSize = 13.sp)
            }
        }
        val d = detail
        if (loading && d == null) {
            Text("Loading user…", color = Muted, fontSize = 13.sp)
            return@Column
        }
        if (d == null) {
            Text("Could not load this user.", color = Vermilion, fontSize = 13.sp)
            return@Column
        }

        // Profile (read-only)
        Text(
            text = d.user.email.ifBlank { "(no email saved yet)" },
            color = Paper,
            fontFamily = Display,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Name: ${d.user.name.ifBlank { "—" }}  ·  Date of birth: ${d.user.dob.ifBlank { "—" }}",
            color = Muted,
            fontSize = 13.sp
        )
        Text(text = "UID: ${d.user.uid}", color = Faint, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Read-only. Scrn points: ${d.user.tokens} · Screen time: ${d.user.screenMinutes} min.",
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )

        // Journal and gratitude words are private; the admin cannot read them.
        Text(
            text = "Journal and gratitude words are private. The admin cannot read them; only their counts feed Wrapped.",
            color = Faint,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
        Spacer(Modifier.height(6.dp))

        AdminSection("HABIT HISTORY (${d.habitLog.size})")
        if (d.habitLog.isEmpty()) Text("No habits logged.", color = Faint, fontSize = 12.sp)
        d.habitLog.forEach { l ->
            Text(
                text = "${l.date} · ${l.habitId} · +${l.points} scrn points",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        AdminSection("USAGE EVENTS (${d.events.size})")
        if (d.events.isEmpty()) Text("No events saved.", color = Faint, fontSize = 12.sp)
        d.events.forEach { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(e.type, color = Paper, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(130.dp))
                Text(
                    text = listOf(e.detail, e.date, AdminTime.format(e.at)).filter { it.isNotBlank() }.joinToString(" · "),
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        AdminSection("MONTHLY HABITS")
        if (d.monthHabits.isEmpty()) Text("Nothing picked yet.", color = Faint, fontSize = 12.sp)
        d.monthHabits.toSortedMap().forEach { (month, ids) ->
            Text("$month: ${ids.joinToString(", ")}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
        }
        Text(
            text = "Habit days: " + d.habitDays.entries.sortedBy { it.key }.joinToString(", ") { "${it.key}=${it.value}" },
            color = Faint,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = "Blocked apps (${d.blockedApps.size}): " + d.blockedApps.joinToString(", "),
            color = Faint,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )
    }
}

@Composable
private fun AdminSection(title: String) {
    Spacer(Modifier.height(14.dp))
    Text(
        text = title,
        color = Muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun OutlinedAction(label: String, onClick: () -> Unit) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, LineStrong),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = Paper,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

private object AdminTime {
    fun format(at: Long): String {
        if (at <= 0L) return ""
        return runCatching {
            java.text.SimpleDateFormat("MMM d, HH:mm", Locale.US).format(java.util.Date(at))
        }.getOrDefault("")
    }
}

// ---------------------------------------------------------------------------
// Habit requests
// ---------------------------------------------------------------------------

@Composable
private fun AdminRequests() {
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<UserData.HabitRequest>?>(null) }
    var approveTarget by remember { mutableStateOf<UserData.HabitRequest?>(null) }
    var declineTarget by remember { mutableStateOf<UserData.HabitRequest?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(refresh) {
        list = AdminRepo.loadAllRequests()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "HABIT REQUESTS (${list?.size ?: "…"})",
                color = Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { refresh++ }) {
                Text("Refresh", color = Amber, fontSize = 13.sp)
            }
        }
        message?.let {
            Text(it, color = if (it.startsWith("Done")) WinGreen else Vermilion, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
        }
        val requests = list
        if (requests == null) {
            Text("Loading requests…", color = Muted, fontSize = 13.sp)
        } else if (requests.isEmpty()) {
            Text("No habit requests yet.", color = Muted, fontSize = 13.sp)
        }
        requests?.forEach { r ->
            Surface(
                color = Panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (r.status == "pending") Amber.copy(alpha = 0.5f) else LineColor),
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = r.title,
                            color = Paper,
                            fontFamily = Display,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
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
                    if (r.description.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(r.description, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${r.email.ifBlank { r.uid }} · ${AdminTime.format(r.createdAt)}",
                        color = Faint,
                        fontSize = 11.sp
                    )
                    if (r.adminNote.isNotBlank()) {
                        Text("Note: ${r.adminNote}", color = Muted, fontSize = 12.sp)
                    }
                    if (r.status == "pending") {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { approveTarget = r },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = OnAmber)
                            ) {
                                Text("Approve…", fontFamily = Display, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(
                                onClick = { declineTarget = r },
                                colors = ButtonDefaults.textButtonColors(contentColor = Vermilion)
                            ) {
                                Text("Decline…", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    approveTarget?.let { req ->
        ApproveRequestDialog(
            req = req,
            onDismiss = { approveTarget = null },
            onResult = { err ->
                approveTarget = null
                message = if (err == null) "Done: '${req.title}' approved and added to the habit list." else err
                refresh++
            }
        )
    }
    declineTarget?.let { req ->
        DeclineRequestDialog(
            req = req,
            onDismiss = { declineTarget = null },
            onResult = { err ->
                declineTarget = null
                message = if (err == null) "Done: '${req.title}' declined." else err
                refresh++
            }
        )
    }
}

@Composable
private fun ApproveRequestDialog(
    req: UserData.HabitRequest,
    onDismiss: () -> Unit,
    onResult: (String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf("PHOTO") }
    var points by remember { mutableStateOf("20") }
    var seconds by remember { mutableStateOf("120") }
    var blurb by remember { mutableStateOf("") }
    var task by remember {
        mutableStateOf(
            "show ${req.description.ifBlank { req.title }} clearly in the photo. The photo must show the real thing, not a screen, a printed picture or an unrelated object"
        )
    }
    var words by remember {
        mutableStateOf(
            req.title.lowercase(Locale.US).split(Regex("[^a-z]+")).filter { it.length >= 3 }.distinct().joinToString(", ")
        )
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = Panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, LineColor),
            modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 640.dp)
        ) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "APPROVE: ${req.title.uppercase(Locale.US)}",
                        color = Paper,
                        fontFamily = Display,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) { Text("Close", color = Muted) }
                }
                Text("How should this habit be checked?", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                KindChips(kind) { kind = it }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = points,
                        onValueChange = { points = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Points (1–200)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    if (kind == "TIMER") {
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = seconds,
                            onValueChange = { seconds = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Seconds") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = blurb,
                    onValueChange = { blurb = it.take(200) },
                    label = { Text("Short description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (kind == "PHOTO") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = task,
                        onValueChange = { task = it.take(600) },
                        label = { Text("What the photo must show") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = words,
                        onValueChange = { words = it.take(300) },
                        label = { Text("Photo words, comma separated") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = Vermilion, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (busy) return@Button
                        busy = true
                        error = null
                        scope.launch {
                            val err = AdminRepo.approveRequest(
                                req = req,
                                kind = kind,
                                points = points.toIntOrNull() ?: 20,
                                seconds = seconds.toIntOrNull() ?: 120,
                                blurb = blurb,
                                photoTask = task,
                                photoWords = words.split(",").map { w -> w.trim() }.filter { w -> w.isNotEmpty() }
                            )
                            busy = false
                            if (err == null) onResult(null) else error = err
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (busy) "Approving…" else "Approve & add habit",
                        fontFamily = Display,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DeclineRequestDialog(
    req: UserData.HabitRequest,
    onDismiss: () -> Unit,
    onResult: (String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = Panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, LineColor),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "DECLINE: ${req.title.uppercase(Locale.US)}",
                    color = Paper,
                    fontFamily = Display,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Short reason (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = Vermilion, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (busy) return@Button
                            busy = true
                            error = null
                            scope.launch {
                                val err = AdminRepo.declineRequest(req, note)
                                busy = false
                                if (err == null) onResult(null) else error = err
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Vermilion, contentColor = Ink)
                    ) {
                        Text(if (busy) "Sending…" else "Decline", fontFamily = Display, fontSize = 16.sp)
                    }
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) }
                }
            }
        }
    }
}

@Composable
private fun KindChips(selected: String, onSelect: (String) -> Unit) {
    val kinds = listOf("PHOTO" to "Photo check", "TIMER" to "Timer", "TAP" to "Tap done")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        kinds.forEach { (value, label) ->
            val on = selected == value
            Box(
                Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (on) Amber else PanelRaised)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (on) OnAmber else Paper,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared habit list
// ---------------------------------------------------------------------------

@Composable
private fun AdminHabits() {
    val scope = rememberCoroutineScope()
    var habits by remember { mutableStateOf<List<AdminRepo.AdminHabit>?>(null) }
    var createOpen by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(refresh) {
        habits = AdminRepo.loadHabits()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "CUSTOM HABITS (${habits?.size ?: "…"})",
                color = Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { refresh++ }) {
                Text("Refresh", color = Amber, fontSize = 13.sp)
            }
        }
        message?.let {
            Text(it, color = if (it.startsWith("Done")) WinGreen else Vermilion, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
        }
        Button(
            onClick = { createOpen = true },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("+ Add a habit", fontFamily = Display, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        val list = habits
        if (list == null) {
            Text("Loading habits…", color = Muted, fontSize = 13.sp)
        } else if (list.isEmpty()) {
            Text("No custom habits yet. Approve a request or add one.", color = Muted, fontSize = 13.sp)
        }
        list?.forEach { h ->
            Surface(
                color = Panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, LineColor),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = h.title,
                            color = Paper,
                            fontFamily = Display,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Tag(h.kind.ifBlank { "?" }, Amber)
                        Spacer(Modifier.width(6.dp))
                        Tag(if (h.active) "ACTIVE" else "PAUSED", if (h.active) WinGreen else Faint)
                    }
                    Text("${h.points} scrn points · once a day", color = Muted, fontSize = 12.sp)
                    h.habit?.let { habit ->
                        if (habit.blurb.isNotBlank()) Text(habit.blurb, color = Faint, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedAction(if (h.active) "Pause" else "Activate") {
                            if (busy) return@OutlinedAction
                            busy = true
                            message = null
                            scope.launch {
                                val ok = AdminRepo.setHabitActive(h.id, !h.active)
                                busy = false
                                message = if (ok) "Done: habit updated." else "Failed to update habit."
                                refresh++
                            }
                        }
                        OutlinedAction("Delete") {
                            if (busy) return@OutlinedAction
                            busy = true
                            message = null
                            scope.launch {
                                val ok = AdminRepo.deleteHabit(h.id)
                                busy = false
                                message = if (ok) "Done: habit deleted." else "Failed to delete habit."
                                refresh++
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    if (createOpen) {
        CreateHabitDialog(
            onDismiss = { createOpen = false },
            onResult = { err ->
                createOpen = false
                message = if (err == null) "Done: habit added to the list." else err
                refresh++
            }
        )
    }
}

@Composable
private fun CreateHabitDialog(
    onDismiss: () -> Unit,
    onResult: (String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("PHOTO") }
    var points by remember { mutableStateOf("20") }
    var seconds by remember { mutableStateOf("120") }
    var blurb by remember { mutableStateOf("") }
    var task by remember { mutableStateOf("") }
    var words by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = Panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, LineColor),
            modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 640.dp)
        ) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "NEW HABIT",
                        color = Paper,
                        fontFamily = Display,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) { Text("Close", color = Muted) }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    label = { Text("Habit name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("How is it checked?", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                KindChips(kind) { kind = it }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = points,
                        onValueChange = { points = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Points (1–200)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    if (kind == "TIMER") {
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = seconds,
                            onValueChange = { seconds = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Seconds") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = blurb,
                    onValueChange = { blurb = it.take(200) },
                    label = { Text("Short description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (kind == "PHOTO") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = task,
                        onValueChange = { task = it.take(600) },
                        label = { Text("What the photo must show") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = words,
                        onValueChange = { words = it.take(300) },
                        label = { Text("Photo words, comma separated") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = Vermilion, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (busy) return@Button
                        busy = true
                        error = null
                        scope.launch {
                            val err = AdminRepo.createHabit(
                                title = title,
                                blurb = blurb,
                                kind = kind,
                                points = points.toIntOrNull() ?: 20,
                                seconds = seconds.toIntOrNull() ?: 120,
                                photoTask = task,
                                photoWords = words.split(",").map { w -> w.trim() }.filter { w -> w.isNotEmpty() }
                            )
                            busy = false
                            if (err == null) onResult(null) else error = err
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (busy) "Saving…" else "Add habit",
                        fontFamily = Display,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
