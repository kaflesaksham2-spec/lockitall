package com.lockitall.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.lockitall.app.util.SystemUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap
)

@Composable
fun BlockListScreen(
    blocked: Set<String>,
    protectionReady: Boolean,
    onFixPermissions: () -> Unit,
    onToggle: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadApps(context) }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(18.dp))
        Text(
            text = "BLOCK LIST",
            color = Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Choose apps to lock",
            color = Paper,
            fontFamily = Display,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 30.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${blockedCountText(blocked)} · Saved on this phone automatically",
            color = Muted,
            fontSize = 13.sp
        )

        if (!protectionReady) {
            Spacer(Modifier.height(12.dp))
            Surface(
                color = VermilionWash,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Vermilion.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Protection is off. Usage access and Display over other apps must be on.",
                        color = Paper,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onFixPermissions) {
                        Text(
                            text = "Fix",
                            color = Vermilion,
                            fontFamily = Display,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search apps", color = Muted) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Paper,
                unfocusedTextColor = Paper,
                cursorColor = Blue,
                focusedBorderColor = Blue,
                unfocusedBorderColor = LineColor,
                focusedContainerColor = Panel,
                unfocusedContainerColor = Panel,
                focusedPlaceholderColor = Muted,
                unfocusedPlaceholderColor = Muted
            )
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Only apps you can open from the home screen are listed. Settings, the phone dialer, emergency screens and LockItAll itself are never blocked.",
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(10.dp))

        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Amber)
            }
        } else {
            val filtered = remember(list, query) {
                val q = query.trim()
                if (q.isEmpty()) list
                else list.filter {
                    it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
                }
            }
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(top = 32.dp), contentAlignment = Alignment.TopCenter) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (list.isEmpty()) "No apps found." else "No app matches \"$query\".",
                            color = Paper,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (list.isEmpty()) "Apps you can open from the home screen will show up here." else "Check the spelling, or clear the search.",
                            color = Muted,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        AppRow(
                            app = app,
                            checked = app.packageName in blocked,
                            onToggle = onToggle
                        )
                        HorizontalDivider(color = LineColor, thickness = 2.dp)
                    }
                }
            }
        }
    }
}

private fun blockedCountText(blocked: Set<String>): String =
    if (blocked.size == 1) "1 app blocked" else "${blocked.size} apps blocked"

@Composable
private fun AppRow(app: AppEntry, checked: Boolean, onToggle: (String, Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(app.packageName, !checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(5.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(50))
                .background(if (checked) Amber else Color.Transparent)
        )
        Spacer(Modifier.width(11.dp))
        Image(
            bitmap = app.icon,
            contentDescription = null,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(16.dp))
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = app.label,
            color = Paper,
            fontSize = 15.sp,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle(app.packageName, it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnAmber,
                checkedTrackColor = Amber,
                checkedBorderColor = Amber,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = LineColor,
                uncheckedBorderColor = LineColor
            )
        )
    }
}

/** Lists apps that have a launcher icon. Background system apps stay hidden. */
private fun loadApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val protected = SystemUtils.protectedPackages(context)
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = try {
        pm.queryIntentActivities(intent, 0)
    } catch (e: Exception) {
        emptyList()
    }
    val seen = HashMap<String, AppEntry>()
    for (ri in resolved) {
        val pkg = ri.activityInfo.packageName
        if (pkg == context.packageName || pkg in protected || seen.containsKey(pkg)) continue
        try {
            val label = ri.loadLabel(pm).toString().trim().ifEmpty { pkg }
            val icon = ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
            seen[pkg] = AppEntry(pkg, label, icon)
        } catch (_: Exception) {
        }
    }
    return seen.values.sortedBy { it.label.lowercase() }
}
