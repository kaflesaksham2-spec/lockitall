package com.lockitall.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.lockitall.app.data.AuthRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.dataStore
import com.lockitall.app.service.ShieldService
import com.lockitall.app.util.SystemUtils
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun AppRoot(openTab: StateFlow<String?>, onTabConsumed: () -> Unit) {
    val context = LocalContext.current
    val prefs by context.dataStore.data.collectAsState(initial = emptyPreferences())
    val minutes by MinutesRepo.minutes.collectAsState()
    val scope = rememberCoroutineScope()
    val user by AuthRepo.userFlow.collectAsState(initial = AuthRepo.currentUser())

    val setupDone = prefs[Keys.SETUP_DONE] ?: false
    val blocked = prefs[Keys.BLOCKED] ?: emptySet()
    val age13 = prefs[Keys.AGE_13] ?: false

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
    LaunchedEffect(blocked, hasUsage, hasOverlay, signedIn) {
        if (signedIn && blocked.isNotEmpty() && hasUsage && hasOverlay) {
            ShieldService.start(context)
        } else {
            ShieldService.stop(context)
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        if (user == null) {
            SignInScreen(lastMethod = prefs[Keys.LAST_METHOD])
        } else if (!setupDone) {
            SetupScreen(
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
                    scope.launch { context.dataStore.edit { it[Keys.SETUP_DONE] = true } }
                },
                accountEmail = user?.email.orEmpty(),
                onSignOut = { scope.launch { AuthRepo.signOut(context) } },
                onDeleteAccount = {
                    runCatching { AuthRepo.deleteAccount(context) }
                        .exceptionOrNull()
                        ?.let { it.message ?: "Could not delete the account. Try again." }
                }
            )
        } else {
            MainScaffold(
                minutes = minutes,
                blocked = blocked,
                age13 = age13,
                openTab = openTab,
                onTabConsumed = onTabConsumed,
                hasUsage = hasUsage,
                hasOverlay = hasOverlay,
                onOpenSetup = {
                    scope.launch { context.dataStore.edit { it[Keys.SETUP_DONE] = false } }
                },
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
    }
}

@Composable
private fun MainScaffold(
    minutes: Int,
    blocked: Set<String>,
    age13: Boolean,
    openTab: StateFlow<String?>,
    onTabConsumed: () -> Unit,
    hasUsage: Boolean,
    hasOverlay: Boolean,
    onOpenSetup: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenOverlay: () -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
    onAgeChange: (Boolean) -> Unit
) {
    var mainTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Block list, 1 = Arcade
    var arcadeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Minigames, 1 = Skill, 2 = Chance

    val requested by openTab.collectAsState()
    LaunchedEffect(requested) {
        when (requested) {
            ShieldService.TAB_ARCADE -> {
                mainTab = 1; arcadeTab = 0; onTabConsumed()
            }
            ShieldService.TAB_SKILL -> {
                mainTab = 1; arcadeTab = 1; onTabConsumed()
            }
            ShieldService.TAB_CHANCE -> {
                mainTab = 1; arcadeTab = 2; onTabConsumed()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Ink)) {
        TopBar(
            minutes = minutes,
            onOpenSetup = onOpenSetup,
            modifier = Modifier.statusBarsPadding()
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (mainTab == 0) {
                BlockListScreen(
                    blocked = blocked,
                    protectionReady = hasUsage && hasOverlay,
                    onFixPermissions = { if (!hasUsage) onOpenUsage() else onOpenOverlay() },
                    onToggle = onToggleBlock
                )
            } else {
                ArcadeScreen(
                    minutes = minutes,
                    selectedTab = arcadeTab,
                    onTabSelected = { arcadeTab = it },
                    age13 = age13,
                    onAgeChange = onAgeChange
                )
            }
        }
        BottomBar(
            selected = mainTab,
            onSelect = { mainTab = it },
            modifier = Modifier.navigationBarsPadding()
        )
    }
}

@Composable
private fun TopBar(minutes: Int, onOpenSetup: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().background(Ink)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "LOCKITALL",
                color = Amber,
                fontFamily = Display,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            BalanceChip(minutes)
            TextButton(onClick = onOpenSetup) {
                Text("Setup", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        HorizontalDivider(color = LineColor)
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().background(Ink)) {
        HorizontalDivider(color = LineColor)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            BottomItem(R.drawable.ic_nav_block, "Block list", selected == 0, { onSelect(0) }, Modifier.weight(1f))
            BottomItem(R.drawable.ic_nav_arcade, "Arcade", selected == 1, { onSelect(1) }, Modifier.weight(1f))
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
    val color = if (selected) Amber else Muted
    Column(
        modifier = modifier
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .width(22.dp)
                .height(2.dp)
                .background(if (selected) Amber else Color.Transparent)
        )
        Spacer(Modifier.height(8.dp))
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = color,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
