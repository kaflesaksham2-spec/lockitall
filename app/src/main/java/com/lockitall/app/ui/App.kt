package com.lockitall.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lockitall.app.R
import com.lockitall.app.data.AnalyticsRepo
import com.lockitall.app.data.AuthRepo
import com.lockitall.app.data.HabitRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.SyncManager
import com.lockitall.app.data.SyncStatus
import com.lockitall.app.data.UpdateChecker
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.lockitall.app.data.UserData
import com.lockitall.app.data.dataStore
import com.lockitall.app.service.LokiNotificationScheduler
import com.lockitall.app.service.ReminderScheduler
import com.lockitall.app.loki.LokiEvent
import com.lockitall.app.loki.LokiReactor
import com.lockitall.app.loki.LokiRepo
import com.lockitall.app.loki.LokiReactions
import com.lockitall.app.service.ShieldService
import com.lockitall.app.util.SystemUtils
import com.lockitall.app.widget.LockWidget
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

@Composable
fun AppRoot(openTab: StateFlow<String?>, onTabConsumed: () -> Unit) {
    val context = LocalContext.current
    val prefs by context.dataStore.data.collectAsState(initial = emptyPreferences())
    val tokens by MinutesRepo.tokens.collectAsState()
    val screenMinutes by MinutesRepo.screenMinutes.collectAsState()
    val scope = rememberCoroutineScope()
    val user by AuthRepo.userFlow.collectAsState(initial = AuthRepo.currentUser())
    val customHabits by HabitRepo.customHabits.collectAsState()
    val syncStatus by SyncManager.status.collectAsState()

    val setupDone = prefs[Keys.SETUP_DONE] ?: false
    val blocked = prefs[Keys.BLOCKED] ?: emptySet()
    val age13 = prefs[Keys.AGE_13] ?: false
    val consentAt = prefs[Keys.CONSENT_AT] ?: 0L
    val currentMonth = remember { UserData.monthKey() }
    val monthHabits = remember(prefs[Keys.MONTH_HABITS]) { UserData.parseMonthHabits(prefs[Keys.MONTH_HABITS]) }
    val picked = monthHabits[currentMonth].orEmpty()
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }

    // Re-check the Android permissions every time the user comes back to the app.
    var permTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasUsage = remember(permTick) { SystemUtils.hasUsageAccess(context) }
    val hasOverlay = remember(permTick) { SystemUtils.hasOverlay(context) }
    val hasNotif = remember(permTick) { SystemUtils.notificationsEnabled(context) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permTick++ }

    // The shield runs only for a signed-in user who has a block list and both permissions.
    val signedIn = user != null
    val consentGiven = consentAt > 0L
    LaunchedEffect(blocked, hasUsage, hasOverlay, signedIn) {
        if (signedIn && blocked.isNotEmpty() && hasUsage && hasOverlay) {
            ShieldService.start(context)
        } else {
            ShieldService.stop(context)
        }
    }

    val dob = prefs[Keys.DOB] ?: ""
    val name = prefs[Keys.NAME] ?: ""
    val adminAccount = UserData.isAdmin(user)
    val profileReady = name.isNotBlank() && UserData.validDob(dob)

    // Crash reporting follows consent: on only after the user agrees.
    LaunchedEffect(signedIn, consentGiven) {
        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(signedIn && consentGiven)
    }

    // Keep the home widget fresh when points or habits change.
    LaunchedEffect(tokens, prefs[Keys.DONE_DAYS], prefs[Keys.STREAK_FREEZES], prefs[Keys.MONTH_HABITS], prefs[Keys.NAME], prefs[Keys.REMINDER_IGNORED]) {
        LockWidget.updateAll(context)
    }

    // On sign-in (with consent): analytics on, app-open event, custom habits, reminders, install list.
    LaunchedEffect(signedIn, consentGiven, profileReady) {
        if (signedIn && consentGiven) {
            AnalyticsRepo.setEnabled(context, true)
            FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(true)
            UserData.recordEvent(context, "app_open")
            UserData.noteAppOpen(context)
            HabitRepo.refreshCustom(context)
            // Reminders are always on while signed in. No separate switch.
            val time = UserData.reminderTime(context)
            if (time.isEmpty()) UserData.setReminderTime(context, "08:00") else scope.launch {
                ReminderScheduler.cancel(context)
                LokiNotificationScheduler.scheduleNext(context)
            }
            UserData.registerInstall(context)
            LockWidget.updateAll(context)
            scope.launch {
                // Rotate Loki's name on open when the 14-day window ends.
                runCatching { LokiRepo.identity(context, autoRotate = true) }
                val stats = runCatching { LokiRepo.stats(context) }.getOrNull()
                if (stats?.firstMetDay.isNullOrBlank()) {
                    runCatching { LokiReactor.react(context, LokiEvent.FIRST_MEET) }
                } else {
                    runCatching { LokiReactor.maybeWelcomeBack(context) }
                }
            }
        }
    }

    val bdayAck = prefs[Keys.BDAY_ACK_YEAR] ?: ""
    val showBirthday = signedIn && consentGiven && UserData.isBirthdayToday(dob) && bdayAck != LocalDate.now().year.toString()
    LaunchedEffect(showBirthday) {
        if (showBirthday) UserData.recordEvent(context, "birthday_wish_shown")
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        Box(Modifier.fillMaxSize()) {
        when {
            user == null -> SignInScreen(lastMethod = prefs[Keys.LAST_METHOD])
            !consentGiven -> ConsentScreen(
                email = user?.email.orEmpty(),
                onAgree = { scope.launch { UserData.giveConsent(context) } },
                onSignOut = { scope.launch { AuthRepo.signOut(context) } }
            )
            !adminAccount && !profileReady -> ProfileSetupScreen(
                onDone = { n, d, goal, wake, sleep ->
                    scope.launch {
                        UserData.setProfile(context, n, d)
                        UserData.setOnboarding(context, goal, wake, sleep)
                        UserData.registerInstall(context)
                    }
                },
                onSignOut = { scope.launch { AuthRepo.signOut(context) } }
            )
            picked.isEmpty() || pickerOpen -> {
                val waiting = picked.isEmpty() && syncStatus == SyncStatus.SYNCING
                if (waiting) {
                    LoadingAccount()
                } else {
                    val allHabits = HabitRepo.habits + customHabits
                    val validPicked = picked.filter { id -> allHabits.any { it.id == id } }
                    HabitPickerScreen(
                        habits = allHabits,
                        month = currentMonth,
                        initialSelected = validPicked.toSet(),
                        isChange = pickerOpen && picked.isNotEmpty(),
                        onDone = { ids ->
                            scope.launch { UserData.setMonthHabits(context, currentMonth, ids) }
                            pickerOpen = false
                        },
                        onCancel = if (pickerOpen && picked.isNotEmpty()) {
                            { pickerOpen = false }
                        } else null,
                        onSignOut = { scope.launch { AuthRepo.signOut(context) } },
                        onStarterPack = { name ->
                            scope.launch { UserData.grantStarterFreeze(context, name) }
                        }
                    )
                }
            }
            !setupDone || aboutOpen -> SetupScreen(
                firstRun = !setupDone && !aboutOpen,
                hasUsage = hasUsage,
                hasOverlay = hasOverlay,
                hasNotif = hasNotif,
                onOpenUsage = { SystemUtils.openUsageAccess(context) },
                onOpenOverlay = { SystemUtils.openOverlaySettings(context) },
                onAskNotifications = {
                    if (Build.VERSION.SDK_INT >= 33 && !hasNotif) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        SystemUtils.openNotificationSettings(context)
                    }
                },
                onContinue = {
                    aboutOpen = false
                    scope.launch { context.dataStore.edit { it[Keys.SETUP_DONE] = true } }
                },
                accountEmail = user?.email.orEmpty(),
                onSignOut = { scope.launch { AuthRepo.signOut(context) } },
                onDeleteAccount = {
                    runCatching { AuthRepo.deleteAccount(context) }
                        .exceptionOrNull()
                        ?.let { it.message ?: "Could not delete the account. Try again." }
                },
                onChangeMonth = { pickerOpen = true }
            )
            else -> MainScaffold(
                tokens = tokens,
                screenMinutes = screenMinutes,
                blocked = blocked,
                age13 = age13,
                openTab = openTab,
                onTabConsumed = onTabConsumed,
                hasUsage = hasUsage,
                hasOverlay = hasOverlay,
                isAdmin = adminAccount,
                birthdayName = if (showBirthday) name.ifBlank { "Friend" } else null,
                onBirthdayAck = { scope.launch { UserData.ackBirthday(context) } },
                onChangeMonth = { pickerOpen = true },
                onOpenSetup = { aboutOpen = true },
                onOpenUsage = { SystemUtils.openUsageAccess(context) },
                onOpenOverlay = { SystemUtils.openOverlaySettings(context) },
                onToggleBlock = { pkg, on ->
                    scope.launch {
                        context.dataStore.edit { p ->
                            val set = (p[Keys.BLOCKED] ?: emptySet()).toMutableSet()
                            if (on) set.add(pkg) else set.remove(pkg)
                            p[Keys.BLOCKED] = set
                        }
                    }
                },
                onAgeChange = { value ->
                    scope.launch { context.dataStore.edit { it[Keys.AGE_13] = value } }
                }
            )
        }
        LokiReactionHost()
        }
    }
}

@Composable
private fun LoadingAccount() {
    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
        Text("Loading your account…", color = Muted, fontSize = 14.sp)
    }
}

@Composable
private fun MainScaffold(
    tokens: Int,
    screenMinutes: Int,
    blocked: Set<String>,
    age13: Boolean,
    openTab: StateFlow<String?>,
    onTabConsumed: () -> Unit,
    hasUsage: Boolean,
    hasOverlay: Boolean,
    isAdmin: Boolean,
    birthdayName: String?,
    onBirthdayAck: () -> Unit,
    onChangeMonth: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenOverlay: () -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
    onAgeChange: (Boolean) -> Unit
) {
    var mainTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Block, 1 = Habits, 2 = Arcade, 3 = Convert, 4 = Admin
    var focusNext by remember { mutableStateOf(false) }
    var arcadeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Minigames, 1 = Skill, 2 = Chance
    var update by remember { mutableStateOf<UpdateChecker.Update?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tabNames = listOf("block", "habits", "arcade", "convert", "admin")

    LaunchedEffect(Unit) { update = UpdateChecker.check() }

    val requested by openTab.collectAsState()
    LaunchedEffect(requested) {
        when (requested) {
            ShieldService.TAB_TASKS -> {
                mainTab = 1; onTabConsumed()
            }
            ShieldService.TAB_TASKS_FOCUS -> {
                mainTab = 1; focusNext = true; onTabConsumed()
                scope.launch { UserData.noteReminderTap(context) }
            }
            ShieldService.TAB_ARCADE -> {
                mainTab = 2; arcadeTab = 0; onTabConsumed()
            }
            ShieldService.TAB_SKILL -> {
                mainTab = 2; arcadeTab = 1; onTabConsumed()
            }
            ShieldService.TAB_CHANCE -> {
                mainTab = 2; arcadeTab = 2; onTabConsumed()
            }
            ShieldService.TAB_CONVERT -> {
                mainTab = 3; onTabConsumed()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Ink)) {
        TopBar(
            tokens = tokens,
            screenMinutes = screenMinutes,
            onOpenSetup = onOpenSetup,
            modifier = Modifier.statusBarsPadding()
        )
        update?.let { info ->
            UpdateBanner(info = info, onClick = { openUrl(context, info.downloadUrl) })
        }
        birthdayName?.let { who ->
            BirthdayBanner(name = who, onAck = onBirthdayAck)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (mainTab) {
                0 -> BlockListScreen(
                    blocked = blocked,
                    protectionReady = hasUsage && hasOverlay,
                    onFixPermissions = { if (!hasUsage) onOpenUsage() else onOpenOverlay() },
                    onToggle = onToggleBlock
                )
                1 -> HabitsScreen(onChangeMonth = onChangeMonth, autoOpenFocus = focusNext, onFocusConsumed = { focusNext = false })
                2 -> ArcadeScreen(
                    tokens = tokens,
                    selectedTab = arcadeTab,
                    onTabSelected = { arcadeTab = it },
                    age13 = age13,
                    onAgeChange = onAgeChange
                )
                3 -> ConvertScreen(tokens = tokens, screenMinutes = screenMinutes)
                else -> AdminScreen()
            }
        }
        BottomBar(
            selected = mainTab,
            isAdmin = isAdmin,
            onSelect = { tab ->
                mainTab = tab
                scope.launch { UserData.recordEvent(context, "tab_open", tabNames.getOrElse(tab) { "tab" }) }
            },
            modifier = Modifier.navigationBarsPadding()
        )
    }
}

@Composable
private fun BirthdayBanner(name: String, onAck: () -> Unit) {
    Surface(
        color = AmberWash,
        border = BorderStroke(2.dp, Amber.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "HAPPY BIRTHDAY, ${name.uppercase(Locale.US)}!",
                    color = WinGreen,
                    fontFamily = Display,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Text("Have a great day. Keep your streak going.", color = Paper, fontSize = 12.sp)
            }
            TextButton(onClick = onAck) {
                Text("Thanks", color = WinGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun UpdateBanner(info: UpdateChecker.Update, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BlueWash)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "NEW RELEASE ${info.name.uppercase(Locale.US)}",
                color = Blue,
                fontFamily = Display,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Text("Tap to download the new version.", color = Paper, fontSize = 12.sp)
        }
        Tag("DOWNLOAD", Blue)
    }
    HorizontalDivider(color = LineColor, thickness = 2.dp)
}

@Composable
private fun TopBar(tokens: Int, screenMinutes: Int, onOpenSetup: () -> Unit, modifier: Modifier = Modifier) {
    val sync by SyncManager.status.collectAsState()
    val syncLabel = when (sync) {
        SyncStatus.SYNCED -> "SYNCED TO ACCOUNT"
        SyncStatus.SYNCING -> "SYNCING…"
        SyncStatus.OFFLINE -> "OFFLINE · WILL SYNC"
        SyncStatus.SIGNED_OUT -> "LOCAL ONLY"
    }
    val syncColor = when (sync) {
        SyncStatus.SYNCED -> WinGreen
        SyncStatus.SYNCING -> Flame
        SyncStatus.OFFLINE -> Vermilion
        SyncStatus.SIGNED_OUT -> Faint
    }
    Column(modifier = modifier.fillMaxWidth().background(Ink)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = "LockItAll logo",
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "LOCKITALL",
                    color = Amber,
                    fontFamily = Display,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = syncLabel,
                    color = syncColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BalanceChip(tokens, screenMinutes)
            TextButton(onClick = onOpenSetup) {
                Text("About", color = Blue, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        HorizontalDivider(color = LineColor, thickness = 2.dp)
    }
}

@Composable
private fun BottomBar(selected: Int, isAdmin: Boolean, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().background(Ink)) {
        HorizontalDivider(color = LineColor, thickness = 2.dp)
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp, horizontal = 4.dp)) {
            BottomItem(R.drawable.ic_nav_block, "Block list", selected == 0, { onSelect(0) }, Modifier.weight(1f))
            BottomItem(R.drawable.ic_nav_habits, "Habits", selected == 1, { onSelect(1) }, Modifier.weight(1f))
            BottomItem(R.drawable.ic_nav_arcade, "Arcade", selected == 2, { onSelect(2) }, Modifier.weight(1f))
            BottomItem(R.drawable.ic_nav_convert, "Convert", selected == 3, { onSelect(3) }, Modifier.weight(1f))
            if (isAdmin) {
                BottomItem(R.drawable.ic_nav_admin, "Admin", selected == 4, { onSelect(4) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BottomItem(
    iconRes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (selected) Blue else Faint
    Column(
        modifier = modifier
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Active tab sits in a light-blue pill, like the Duolingo tab bar.
        Column(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) BlueWash else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(23.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                color = color,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}


@Composable
private fun LokiReactionHost() {
    val moment by LokiReactions.current.collectAsState()
    val currentMoment = moment
    if (currentMoment != null) {
        LaunchedEffect(currentMoment) {
            delay(4200)
            LokiReactions.clear()
        }
        Surface(
            color = Panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, Amber),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(currentMoment.expression.res),
                    contentDescription = currentMoment.expression.name,
                    modifier = Modifier.size(52.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(currentMoment.name, color = Amber, fontFamily = Display, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(currentMoment.line, color = Paper, fontSize = 13.sp, lineHeight = 18.sp)
                }
                TextButton(onClick = { LokiReactions.clear() }) { Text("OK", color = Muted) }
            }
        }
    }
}
