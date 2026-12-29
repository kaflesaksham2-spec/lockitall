package com.lockitall.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.emptyPreferences
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.lockitall.app.R
import com.lockitall.app.data.Habit
import com.lockitall.app.data.HabitBrain
import com.lockitall.app.data.HabitKind
import com.lockitall.app.data.HabitRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.data.PhotoCheck
import com.lockitall.app.data.PhotoStats
import com.lockitall.app.data.UserData
import com.lockitall.app.data.dataStore
import com.lockitall.app.loki.LokiEvent
import com.lockitall.app.loki.LokiReactor
import com.lockitall.app.util.Mascot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Habits tab: real-world tasks that pay scrn points. 10 scrn points = 1 minute.
 */
@Composable
fun HabitsScreen(
    onChangeMonth: () -> Unit,
    autoOpenFocus: Boolean = false,
    onFocusConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs by context.dataStore.data.collectAsState(initial = emptyPreferences())
    val custom by HabitRepo.customHabits.collectAsState()
    val allHabits = HabitRepo.habits + custom
    var openHabit by remember { mutableStateOf<Habit?>(null) }
    var doneIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var doneDays by remember { mutableStateOf<Set<String>>(emptySet()) }
    var freezes by remember { mutableStateOf(0) }
    var picked by remember { mutableStateOf<List<String>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    var brain by remember { mutableStateOf<HabitBrain.Report?>(null) }
    var brainTick by remember { mutableIntStateOf(0) }
    var askOpen by remember { mutableStateOf(false) }
    var wrappedOpen by remember { mutableStateOf(false) }
    val month = UserData.monthKey()
    val monthLabel = UserData.monthLabel(month)
    val pinned = picked.mapNotNull { id -> allHabits.firstOrNull { it.id == id } }
    val others = allHabits.filter { h -> pinned.none { it.id == h.id } }
    val streak = UserData.streak(doneDays, freezes)

    LaunchedEffect(Unit) { HabitRepo.refreshCustom(context) }

    LaunchedEffect(doneDays, picked, freezes, custom, brainTick) {
        brain = HabitBrain.analyze(context)
    }

    LaunchedEffect(refresh, openHabit, custom) {
        if (openHabit == null) {
            picked = UserData.chosenFor(context, month)
            doneDays = UserData.doneDays(context)
            UserData.maybeAwardStreakFreeze(context, doneDays)
            freezes = UserData.streakFreezes(context)
            val done = allHabits
                .filter { it.kind != HabitKind.STEPS && it.kind != HabitKind.PUSHUP && HabitRepo.paidToday(context, it.id) > 0 }
                .map { it.id }
            doneIds = done.toSet()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "EARN scrn points · 10 scrn points = 1 MINUTE",
            color = Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Do a real-world task to earn scrn points. Convert them in the Convert tab: 10 scrn points = 1 minute of screen time.",
            color = Paper,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(12.dp))

        // This month + streak
        Surface(
            color = Panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, LineColor),
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("STREAK", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                        Text(
                            text = "${streak.first} day${if (streak.first == 1) "" else "s"}",
                            color = Flame,
                            fontFamily = Display,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 30.sp
                        )
                        Text("Best: ${streak.second} day${if (streak.second == 1) "" else "s"}", color = Faint, fontSize = 11.sp)
                        Text("Freezes: $freezes", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(Modifier.weight(1.4f)) {
                        Text(monthLabel.uppercase(Locale.US), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (pinned.isEmpty()) "No habits picked for this month." else pinned.joinToString(" · ") { it.title },
                            color = Paper,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = onChangeMonth,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                        ) {
                            Text("Change this month's habits", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Today's focus: the next habit to do, so a reminder tap lands on one clear task.
        val focusHabit = pinned.firstOrNull { it.id !in doneIds }
            ?: others.firstOrNull { it.id !in doneIds }
            ?: pinned.firstOrNull()
            ?: others.firstOrNull()
        val allDoneToday = pinned.isNotEmpty() && pinned.all { it.id in doneIds } && others.none { it.id !in doneIds }
        val doneToday = LocalDate.now().toString() in doneDays
        val ignored = if (doneToday) 0 else prefs[Keys.REMINDER_IGNORED] ?: 0
        val lokiMood = Mascot.mood(
            doneToday = doneToday,
            streak = streak.first,
            freezes = freezes,
            ignored = ignored,
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        )
        LaunchedEffect(autoOpenFocus) {
            if (autoOpenFocus) {
                val h = focusHabit
                if (h != null && h.id !in doneIds) openHabit = h
                onFocusConsumed()
            }
        }
        Surface(
            color = if (allDoneToday) AmberWash else Panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, if (allDoneToday) Amber else LineColor),
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (allDoneToday) Panel else AmberWash),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(lokiMood.res),
                        contentDescription = "Loki the Lock",
                        modifier = Modifier.size(46.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("TODAY'S FOCUS", color = if (allDoneToday) WinGreen else Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(2.dp))
                    if (allDoneToday) {
                        Text("All habits done today. Great work.", color = WinGreen, fontFamily = Display, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    } else if (focusHabit == null) {
                        Text("Pick habits for this month to get a focus.", color = Paper, fontSize = 14.sp)
                    } else {
                        Text(focusHabit.title.uppercase(Locale.US), color = Paper, fontFamily = Display, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, lineHeight = 22.sp)
                        Text(focusHabit.blurb, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                if (!allDoneToday && focusHabit != null) {
                    if (focusHabit.id in doneIds) {
                        Text("Done", color = WinGreen, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    } else {
                        ChunkyButton(
                            text = "Start",
                            onClick = { openHabit = focusHabit },
                            modifier = Modifier.width(92.dp),
                            height = 48.dp,
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }

        val wrappedKinds = remember { UserData.wrappedKindsToday() }
        if (wrappedKinds.isNotEmpty()) {
            val wrappedTitle = when {
                UserData.WrappedKind.YEAR in wrappedKinds -> "YOUR ${LocalDate.now().year} WRAPPED"
                UserData.WrappedKind.MONTH in wrappedKinds -> "THIS MONTH WRAPPED"
                else -> "THIS WEEK WRAPPED"
            }
            val wrappedSub = wrappedKinds.joinToString(" · ") { kind ->
                when (kind) {
                    UserData.WrappedKind.WEEK -> "Week"
                    UserData.WrappedKind.MONTH -> "Month"
                    UserData.WrappedKind.YEAR -> "Year"
                }
            }
            Surface(
                color = AmberWash,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Amber),
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { wrappedOpen = true }
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = wrappedTitle,
                            color = WinGreen,
                            fontFamily = Display,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text("$wrappedSub · habits, words and streaks.", color = Paper, fontSize = 12.sp)
                    }
                    Tag("OPEN", WinGreen)
                }
            }
        }

        CoachSection(onChanged = { refresh++; brainTick++ })

        BrainCard(report = brain, onChange = { brainTick++ }, onHabitsChanged = { refresh++ })

        if (pinned.isNotEmpty()) {
            Text(
                text = "YOUR ${monthLabel.uppercase(Locale.US)} · PINNED",
                color = Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(8.dp))
            pinned.forEach { habit ->
                HabitRow(habit = habit, done = habit.id in doneIds, onStart = { openHabit = habit })
            }
            if (others.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "ALL HABITS",
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        others.forEach { habit ->
            HabitRow(habit = habit, done = habit.id in doneIds, onStart = { openHabit = habit })
        }

        OutlinedButton(
            onClick = { askOpen = true },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Can't find your habit? Ask for it", color = Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Your account saves your scrn points, 13+ setting, goals, profile, monthly habits, habit history, usage events, and journal and gratitude words. Photo tasks: the AI check from Groq runs first, and the phone check is the offline fallback. The step count stays on your phone. The admin (kaflesaksham2@gmail.com) can read your saved data, except your journal and gratitude words.",
            color = Faint,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        Spacer(Modifier.height(8.dp))
    }

    openHabit?.let { habit ->
        HabitDialog(habit = habit, onDismiss = { openHabit = null }, onRefresh = { refresh++; brainTick++ })
    }
    if (askOpen) {
        HabitRequestDialog(onDismiss = { askOpen = false })
    }
    if (wrappedOpen) {
        WrappedDialog(onDismiss = { wrappedOpen = false })
    }
}

@Composable
private fun HabitRow(habit: Habit, done: Boolean, onStart: () -> Unit) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(2.dp, if (done) WinGreen.copy(alpha = 0.45f) else LineColor),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                    if (done) {
                        Spacer(Modifier.width(8.dp))
                        Tag("DONE TODAY", WinGreen)
                    }
                    if (habit.custom) {
                        Spacer(Modifier.width(6.dp))
                        Tag("NEW", WinGreen)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(habit.blurb, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(4.dp))
                Text(habit.rewardText, color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(10.dp))
            if (done) {
                Text("Done", color = WinGreen, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Button(
                    onClick = onStart,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = OnAmber)
                ) {
                    Text("Start", fontFamily = Display, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun HabitDialog(habit: Habit, onDismiss: () -> Unit, onRefresh: () -> Unit) {
    Dialog(
        onDismissRequest = { onRefresh(); onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, LineColor),
            modifier = Modifier.fillMaxWidth().padding(12.dp).height(640.dp)
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = habit.title.uppercase(Locale.US),
                            color = Paper,
                            fontFamily = Display,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(habit.rewardText, color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { onRefresh(); onDismiss() }) {
                        Text("Close", color = Muted)
                    }
                }
                HorizontalDivider(color = LineColor, modifier = Modifier.padding(vertical = 8.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (habit.kind) {
                        HabitKind.PUSHUP -> PushupTask(habit)
                        HabitKind.PHOTO -> PhotoTask(habit)
                        HabitKind.STEPS -> StepsTask(habit)
                        HabitKind.TIMER -> TimedTask(habit)
                        HabitKind.WRITE -> WriteTask(habit)
                        HabitKind.TAP -> TapTask(habit)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Push-ups: front camera + on-device pose detection counts the reps
// The user faces the phone, so the count uses the arms and shoulders.
// Hips and legs are optional: they only feed the body-line hint.
// ---------------------------------------------------------------------------

private const val PUSHUP_ELBOW_DOWN = 110f
private const val PUSHUP_ELBOW_UP = 136f
private const val PUSHUP_SQUEEZE_DOWN = 0.70f
private const val PUSHUP_SQUEEZE_UP = 1.10f
private const val PUSHUP_STRAIGHT_ANGLE = 155f
private const val PUSHUP_LOST_MS = 1200L

/** Joints that the skeleton overlay draws (head, arms, torso, legs). */
private val PUSHUP_JOINTS = listOf(
    PoseLandmark.NOSE,
    PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER,
    PoseLandmark.LEFT_ELBOW, PoseLandmark.RIGHT_ELBOW,
    PoseLandmark.LEFT_WRIST, PoseLandmark.RIGHT_WRIST,
    PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP,
    PoseLandmark.LEFT_KNEE, PoseLandmark.RIGHT_KNEE,
    PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE
)

/** Bones drawn over the preview: pairs of ML Kit landmark types. */
private val PUSHUP_BONES = listOf(
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW,
    PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
    PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW,
    PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP,
    PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
    PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP,
    PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE,
    PoseLandmark.LEFT_KNEE to PoseLandmark.LEFT_ANKLE,
    PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE,
    PoseLandmark.RIGHT_KNEE to PoseLandmark.RIGHT_ANKLE
)

/** One joint in the upright camera image. x and y are 0..1, y = 0 at the top. */
private data class PushupPoint(val x: Float, val y: Float)

/** The tracked pose for one frame, plus the image aspect (width / height). */
private data class PushupFrame(
    val points: Map<Int, PushupPoint> = emptyMap(),
    val aspect: Float = 0.75f
)

private data class PushupUpdate(
    val reps: Int = 0,
    val elbow: Float? = null,
    val squeeze: Float? = null,
    val body: Float? = null,
    val down: Boolean = false,
    val armsTracked: Boolean = false,
    val frame: PushupFrame = PushupFrame()
) {
    val bodyStraight: Boolean get() = body != null && body >= PUSHUP_STRAIGHT_ANGLE
}

@OptIn(ExperimentalGetImage::class)
private class PushupAnalyzer(
    private val detector: com.google.mlkit.vision.pose.PoseDetector,
    private val onUpdate: (PushupUpdate) -> Unit
) : ImageAnalysis.Analyzer {

    private var reps = 0
    private var down = false
    private var downSince = 0L
    private var lastRepAt = 0L
    private var lastSeenAt = 0L
    private var smoothElbow: Float? = null
    private var smoothSqueeze: Float? = null
    private var smoothBody: Float? = null
    private val tracked = HashMap<Int, PushupPoint>()
    private var frameW = 1
    private var frameH = 1

    override fun analyze(imageProxy: ImageProxy) {
        val media = imageProxy.image
        if (media == null) {
            imageProxy.close()
            return
        }
        val rotation = imageProxy.imageInfo.rotationDegrees
        // ML Kit returns landmarks in the upright image. Swap the sides when
        // the sensor image is turned 90 or 270 degrees.
        if (rotation == 90 || rotation == 270) {
            frameW = media.height
            frameH = media.width
        } else {
            frameW = media.width
            frameH = media.height
        }
        val input = InputImage.fromMediaImage(media, rotation)
        detector.process(input)
            .addOnSuccessListener { pose -> handle(pose) }
            .addOnCompleteListener { imageProxy.close() }
    }

    private fun handle(pose: Pose) {
        val now = android.os.SystemClock.elapsedRealtime()
        val frame = buildFrame(pose, now)
        val elbow = elbowAngle(frame)
        val squeeze = squeezeRatio(frame)
        val body = bodyAngle(frame)

        if (elbow == null && squeeze == null) {
            // Lost tracking: drop only a half-done rep, never the count.
            if (now - lastSeenAt > PUSHUP_LOST_MS) down = false
            onUpdate(
                PushupUpdate(
                    reps = reps, elbow = smoothElbow, squeeze = smoothSqueeze, body = smoothBody,
                    down = down, armsTracked = false, frame = frame
                )
            )
            return
        }
        lastSeenAt = now
        if (elbow != null) smoothElbow = smooth(smoothElbow, elbow, snap = 35f, rate = 0.55f)
        if (squeeze != null) smoothSqueeze = smooth(smoothSqueeze, squeeze, snap = 0.6f, rate = 0.5f)
        if (body != null) smoothBody = smooth(smoothBody, body, snap = 40f, rate = 0.45f)
        updateCounter(now)
        onUpdate(
            PushupUpdate(
                reps = reps, elbow = smoothElbow, squeeze = smoothSqueeze, body = smoothBody,
                down = down, armsTracked = true, frame = frame
            )
        )
    }

    /** Smooths small frame-to-frame jumps; a single bad frame cannot reset the rep. */
    private fun smooth(previous: Float?, fresh: Float, snap: Float, rate: Float): Float {
        if (previous == null) return fresh
        val delta = fresh - previous
        return if (kotlin.math.abs(delta) > snap) fresh else previous + delta * rate
    }

    /**
     * Counts one rep each time the chest goes down and comes back up.
     * Down = elbow bent (or, when the elbow is hidden, the shoulders close to
     * the hands). Up = arm straight again (or the shoulders far from the hands).
     */
    private fun updateCounter(now: Long) {
        val elbow = smoothElbow
        val squeeze = smoothSqueeze
        val isDown = (elbow != null && elbow <= PUSHUP_ELBOW_DOWN) ||
            (elbow == null && squeeze != null && squeeze <= PUSHUP_SQUEEZE_DOWN)
        val isUp = (elbow != null && elbow >= PUSHUP_ELBOW_UP) ||
            (elbow == null && squeeze != null && squeeze >= PUSHUP_SQUEEZE_UP)

        if (!down && isDown) {
            down = true
            downSince = now
        }
        if (down) {
            val rested = now - downSince >= 90L
            if (isUp && rested && now - lastRepAt >= 300L) {
                reps += 1
                down = false
                lastRepAt = now
            } else if (now - downSince > 8000L) {
                // Stuck in the low pose (resting on the floor, camera moved).
                down = false
            }
        }
    }

    /** Reads the visible joints, lightly smoothed, in 0..1 image coordinates. */
    private fun buildFrame(pose: Pose, now: Long): PushupFrame {
        val aspect = frameW.toFloat() / frameH.coerceAtLeast(1)
        if (now - lastSeenAt > PUSHUP_LOST_MS) tracked.clear()
        val out = HashMap<Int, PushupPoint>()
        for (type in PUSHUP_JOINTS) {
            val landmark = pose.getPoseLandmark(type) ?: continue
            // 0.35 keeps arms tracked in normal room light and at angles.
            if (landmark.inFrameLikelihood < 0.35f) continue
            val fresh = PushupPoint(
                (landmark.position.x / frameW).coerceIn(0f, 1f),
                (landmark.position.y / frameH).coerceIn(0f, 1f)
            )
            val previous = tracked[type]
            val point = if (previous == null) fresh else PushupPoint(
                previous.x + (fresh.x - previous.x) * 0.5f,
                previous.y + (fresh.y - previous.y) * 0.5f
            )
            out[type] = point
        }
        tracked.clear()
        tracked.putAll(out)
        return PushupFrame(out, aspect)
    }

    /** Isotropic point (units of image height), so the aspect does not skew angles. */
    private fun pt(frame: PushupFrame, type: Int): Offset? {
        val p = frame.points[type] ?: return null
        return Offset(p.x * frame.aspect, p.y)
    }

    private fun angleAt(a: Offset?, b: Offset?, c: Offset?): Float? {
        if (a == null || b == null || c == null) return null
        val ax = a.x - b.x
        val ay = a.y - b.y
        val cx = c.x - b.x
        val cy = c.y - b.y
        val magA = sqrt(ax * ax + ay * ay)
        val magC = sqrt(cx * cx + cy * cy)
        if (magA < 0.001f || magC < 0.001f) return null
        val cos = ((ax * cx + ay * cy) / (magA * magC)).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cos.toDouble())).toFloat()
    }

    /** Elbow angle: one arm is enough when the other arm is hidden. */
    private fun elbowAngle(frame: PushupFrame): Float? {
        val angles = listOfNotNull(
            angleAt(pt(frame, PoseLandmark.LEFT_SHOULDER), pt(frame, PoseLandmark.LEFT_ELBOW), pt(frame, PoseLandmark.LEFT_WRIST)),
            angleAt(pt(frame, PoseLandmark.RIGHT_SHOULDER), pt(frame, PoseLandmark.RIGHT_ELBOW), pt(frame, PoseLandmark.RIGHT_WRIST))
        )
        return if (angles.isEmpty()) null else angles.average().toFloat()
    }

    /**
     * Fallback when the elbow is hidden: how far the hands sit below the
     * shoulders, divided by the shoulder width. This grows at the top of a
     * push-up and shrinks when the chest is low.
     */
    private fun squeezeRatio(frame: PushupFrame): Float? {
        val ls = pt(frame, PoseLandmark.LEFT_SHOULDER)
        val rs = pt(frame, PoseLandmark.RIGHT_SHOULDER)
        val lw = pt(frame, PoseLandmark.LEFT_WRIST)
        val rw = pt(frame, PoseLandmark.RIGHT_WRIST)
        val shoulders = listOfNotNull(ls, rs)
        val wrists = listOfNotNull(lw, rw)
        if (shoulders.isEmpty() || wrists.isEmpty()) return null
        val shoulderY = shoulders.map { it.y }.average().toFloat()
        val wristY = wrists.map { it.y }.average().toFloat()
        val width = if (ls != null && rs != null) kotlin.math.abs(ls.x - rs.x) else 0.35f * frame.aspect
        if (width < 0.03f) return null
        return (wristY - shoulderY) / width
    }

    /**
     * Optional body line (shoulder-hip-knee or shoulder-hip-ankle). It only
     * shows when hips and legs are in view, and it never blocks a rep.
     */
    private fun bodyAngle(frame: PushupFrame): Float? {
        val left = sideBody(frame, PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_ANKLE)
        val right = sideBody(frame, PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE, PoseLandmark.RIGHT_ANKLE)
        val angles = listOfNotNull(left, right)
        return if (angles.isEmpty()) null else angles.average().toFloat()
    }

    private fun sideBody(frame: PushupFrame, shoulder: Int, hip: Int, knee: Int, ankle: Int): Float? {
        val s = pt(frame, shoulder)
        val h = pt(frame, hip)
        val angles = listOfNotNull(angleAt(s, h, pt(frame, knee)), angleAt(s, h, pt(frame, ankle)))
        return if (angles.isEmpty()) null else angles.average().toFloat()
    }
}

/**
 * Draws the tracked body as lines over the front-camera preview.
 * PreviewView mirrors the front camera and fills the box (center crop), so
 * the x axis is flipped here and the image is scaled to cover the canvas.
 */
private fun DrawScope.drawPushupSkeleton(update: PushupUpdate) {
    val frame = update.frame
    if (frame.points.isEmpty()) return
    val aspect = frame.aspect.coerceAtLeast(0.1f)
    val scale = max(size.width / aspect, size.height)
    val offX = (size.width - aspect * scale) / 2f
    val offY = (size.height - scale) / 2f
    fun map(type: Int): Offset? {
        val p = frame.points[type] ?: return null
        val x = offX + p.x * aspect * scale
        val y = offY + p.y * scale
        return Offset(size.width - x, y)
    }

    val lineColor = when {
        !update.armsTracked -> Amber
        update.body != null && !update.bodyStraight -> Vermilion
        update.down -> Amber
        else -> WinGreen
    }
    val shadow = Color.Black.copy(alpha = 0.45f)
    val boneWidth = 5.dp.toPx()
    val shadowWidth = 9.dp.toPx()
    val jointRadius = 6.dp.toPx()

    for ((from, to) in PUSHUP_BONES) {
        val a = map(from) ?: continue
        val b = map(to) ?: continue
        drawLine(shadow, a, b, strokeWidth = shadowWidth, cap = StrokeCap.Round)
        drawLine(lineColor, a, b, strokeWidth = boneWidth, cap = StrokeCap.Round)
    }
    for (type in PUSHUP_JOINTS) {
        val p = map(type) ?: continue
        val r = if (type == PoseLandmark.NOSE) jointRadius * 0.6f else jointRadius
        drawCircle(shadow, radius = r + 2.dp.toPx(), center = p)
        drawCircle(Paper, radius = r, center = p)
    }
}

@Composable
private fun PushupTask(habit: Habit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var hasCam by remember { mutableStateOf(hasPermission(context, Manifest.permission.CAMERA)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> hasCam = granted }
    var update by remember { mutableStateOf(PushupUpdate()) }
    var session by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var goal by remember { mutableIntStateOf(HabitRepo.PUSHUP_DEFAULT_GOAL) }
    var earned by remember { mutableStateOf<Int?>(null) }
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    val reps = update.reps.coerceAtLeast(0)

    LaunchedEffect(Unit) { goal = HabitRepo.pushupGoal(context) }
    LaunchedEffect(hasCam) {
        if (!hasCam) permLauncher.launch(Manifest.permission.CAMERA)
    }

    if (earned != null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ResultPanel(
                won = (earned ?: 0) > 0,
                headline = "+${earned ?: 0} scrn points",
                title = "You did $reps push-ups",
                detail = "New balance includes ${earned ?: 0} scrn points. Convert them in the Convert tab. 10 scrn points = 1 minute.",
                buttonText = "Done",
                onButton = {
                    earned = null
                    update = PushupUpdate()
                    cameraError = null
                    session += 1
                }
            )
        }
        return
    }

    if (!hasCam) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("The front camera counts your push-ups.", color = Paper, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Face the camera and keep your shoulders, arms and hands in view. Lines show the body it tracks. Frames stay on the phone.", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Allow camera", fontFamily = Display, fontSize = 18.sp)
            }
        }
        return
    }

    // Bind the camera once per session. A new session starts from zero reps.
    DisposableEffect(hasCam, lifecycleOwner, session) {
        if (!hasCam) return@DisposableEffect onDispose { }
        var provider: ProcessCameraProvider? = null
        var detector: com.google.mlkit.vision.pose.PoseDetector? = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val p = future.get()
                provider = p
                // Same 4:3 shape for the preview and the analysis frames, so the
                // skeleton lines sit exactly on the body in the preview.
                val selector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()
                val preview = Preview.Builder()
                    .setResolutionSelector(selector)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }
                val d = PoseDetection.getClient(
                    PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()
                )
                detector = d
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(selector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(ContextCompat.getMainExecutor(context), PushupAnalyzer(d) { u -> update = u }) }
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                cameraError = null
            } catch (_: Exception) {
                cameraError = "Could not start the front camera. Close other camera apps and try again."
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { provider?.unbindAll() }
            runCatching { detector?.close() }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Tag("REPS $reps / $goal", Amber)
            Tag("+${reps * HabitRepo.PUSHUP_TOKENS} scrn points", WinGreen)
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Text("GOAL · HOW MANY PUSH-UPS YOU WANT", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(4.dp))
        GoalRow(
            options = listOf(5, 10, 20, 30, 50),
            selected = goal,
            label = { "$it" },
            onSelect = { value ->
                goal = value
                scope.launch { HabitRepo.setPushupGoal(context, value) }
            }
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Ink, RoundedCornerShape(16.dp))
                .border(1.dp, LineColor, RoundedCornerShape(16.dp))
        ) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            val current = update
            Canvas(Modifier.fillMaxSize()) { drawPushupSkeleton(current) }
            if (reps > 0) {
                Text(
                    text = "$reps",
                    color = Paper,
                    fontFamily = Display,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                )
            }
            if (cameraError != null) {
                Text(
                    text = cameraError ?: "",
                    color = Vermilion,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        val current = update
        Text(
            text = when {
                cameraError != null -> cameraError ?: ""
                current.elbow == null && current.squeeze == null -> "Face the camera. Show your shoulders, arms and hands in the frame."
                current.down -> "Down… now push up."
                else -> "Push up to start a rep."
            },
            color = if (cameraError != null) Vermilion else Muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        val readings = buildList {
            current.elbow?.let { add("Elbow ${it.toInt()}°") }
            current.body?.let { add("Body line ${it.toInt()}°") }
            if (current.elbow == null && current.squeeze != null) add("Arms partly hidden · tracking hands")
        }
        if (readings.isNotEmpty()) {
            Text(
                text = readings.joinToString(" · "),
                color = if (current.body != null && !current.bodyStraight) Vermilion else Muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val count = reps
                if (count > 0) scope.launch { earned = HabitRepo.payPushups(context, count) }
            },
            enabled = reps > 0,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Finish · claim ${reps * HabitRepo.PUSHUP_TOKENS} scrn points", fontFamily = Display, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------------------------------------------------------------------------
// Photo tasks: AI check first, phone label check as offline fallback
// ---------------------------------------------------------------------------

private enum class PhotoStage { IDLE, CHECKING, RESULT }

@Composable
private fun PhotoTask(habit: Habit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasCam by remember { mutableStateOf(hasPermission(context, Manifest.permission.CAMERA)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> hasCam = granted }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var stage by remember { mutableStateOf(PhotoStage.IDLE) }
    var verdict by remember { mutableStateOf<PhotoCheck.Verdict?>(null) }
    var earned by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var progressText by remember { mutableStateOf("Checking the photo…") }

    val takeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingUri
        pendingUri = null
        if (ok && uri != null) {
            stage = PhotoStage.CHECKING
            scope.launch {
                val result = runCatching {
                    val bitmap = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    }
                    if (bitmap == null) null else PhotoCheck.check(bitmap, habit) { text -> progressText = text }
                }.getOrNull()
                withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                }
                if (result == null) {
                    stage = PhotoStage.IDLE
                    message = "Could not read that photo. Try again."
                } else {
                    runCatching { PhotoStats.record(context, result) }
                    verdict = result
                    scope.launch {
                        runCatching {
                            LokiReactor.react(
                                context,
                                when {
                                    result.passed -> LokiEvent.PHOTO_PASS
                                    result.retakeHint.isNotBlank() -> LokiEvent.PHOTO_RETAKE
                                    else -> LokiEvent.PHOTO_FAIL
                                }
                            )
                        }
                    }
                    if (result.passed) {
                        earned = HabitRepo.payOnce(context, habit.id, habit.dailyMax)
                        UserData.recordEvent(context, "photo_check", "pass ${habit.id}")
                        stage = PhotoStage.RESULT
                    } else {
                        UserData.recordEvent(context, "photo_check", "fail ${habit.id}")
                        stage = PhotoStage.RESULT
                    }
                }
            }
        }
    }

    fun takePhoto() {
        val dir = File(context.cacheDir, "proof").apply { mkdirs() }
        val file = File(dir, "proof_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        pendingUri = uri
        takeLauncher.launch(uri)
    }

    if (stage == PhotoStage.CHECKING) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(progressText, color = Amber, fontFamily = Display, fontSize = 20.sp)
            Spacer(Modifier.height(6.dp))
            Text("AI check first. If it cannot answer, the on-phone check runs.", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        return
    }

    val current = verdict
    if (stage == PhotoStage.RESULT && current != null) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ResultPanel(
                won = current.passed,
                headline = if (current.passed) "+$earned scrn points" else "NOT YET",
                title = if (current.passed) "${habit.title} done" else current.failText,
                detail = buildString {
                    if (!current.passed && current.retakeHint.isNotBlank()) append(current.retakeHint + "\n")
                    append("AI check: ")
                    append(
                        when {
                            current.aiSkipped -> "skipped"
                            current.aiPass == true -> "PASS"
                            current.aiPass == false -> "FAIL"
                            else -> "not run"
                        }
                    )
                    if (!current.aiSkipped && current.aiNote.isNotBlank()) append("\nAI: " + current.aiNote)
                    append("\nPhone check (offline fallback): ")
                    append(when (current.onDevicePass) { true -> "pass"; false -> "fail"; null -> "not run" })
                    val labels = if (current.labels.isEmpty()) "" else "\nPhone saw: " + current.labels.take(4).joinToString(", ")
                    append(labels)
                    if (current.passed) append("\n10 scrn points = 1 minute.")
                },
                buttonText = if (current.passed) "Done" else "Try again",
                onButton = {
                    if (current.passed) {
                        stage = PhotoStage.IDLE
                        verdict = null
                    } else {
                        verdict = null
                        stage = PhotoStage.IDLE
                        if (hasCam) takePhoto() else permLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                secondaryText = if (current.passed) null else "Back",
                onSecondary = if (current.passed) null else {
                    {
                        verdict = null
                        stage = PhotoStage.IDLE
                    }
                }
            )
        }
        return
    }

    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(habit.blurb, color = Paper, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "The AI check runs first and decides. Labels on your phone are the offline fallback. A dark or blurry photo asks for a retake before any AI call. The photo is not saved by LockItAll.",
            color = Muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )
        if (message != null) {
            Spacer(Modifier.height(8.dp))
            Text(message ?: "", color = Vermilion, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                message = null
                if (hasCam) takePhoto() else permLauncher.launch(Manifest.permission.CAMERA)
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Take a photo", fontFamily = Display, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------------------------------------------------------------------------
// Daily steps: the phone's step sensor
// ---------------------------------------------------------------------------

@Composable
private fun StepsTask(habit: Habit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasPerm by remember { mutableStateOf(hasStepsPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> hasPerm = granted }
    var sensorOk by remember { mutableStateOf(true) }
    var total by remember { mutableStateOf<Int?>(null) }
    var state by remember { mutableStateOf(HabitRepo.StepState(0, 0, 0)) }
    var goal by remember { mutableIntStateOf(HabitRepo.STEPS_DEFAULT_GOAL) }

    LaunchedEffect(Unit) { goal = HabitRepo.stepsGoal(context) }
    LaunchedEffect(hasPerm) {
        if (!hasPerm && Build.VERSION.SDK_INT >= 29) permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
    }

    DisposableEffect(hasPerm) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sm == null || sensor == null) {
            sensorOk = false
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                total = event.values[0].toInt()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (hasPerm) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sm.unregisterListener(listener) }
    }

    LaunchedEffect(total, hasPerm, goal) {
        val t = total
        if (t != null && hasPerm) {
            HabitRepo.ensureStepsDay(context, t)
            state = HabitRepo.stepState(context, t, goal)
        }
    }

    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!sensorOk) {
            Text("This phone has no step sensor, so this task cannot pay out.", color = Vermilion, fontSize = 14.sp, textAlign = TextAlign.Center)
            return
        }
        if (!hasPerm) {
            Text("LockItAll needs the activity permission to read the step sensor.", color = Paper, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { if (Build.VERSION.SDK_INT >= 29) permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) else hasPerm = true }) {
                Text("Allow activity", fontFamily = Display, fontSize = 18.sp)
            }
            return
        }
        Text("STEPS TODAY", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (total == null) "—" else state.stepsToday.toString(),
            color = Amber,
            fontFamily = Display,
            fontSize = 52.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 52.sp
        )
        Spacer(Modifier.height(6.dp))
        Text("1,000 steps = 10 scrn points", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text("GOAL · HOW MANY STEPS YOU WANT", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(4.dp))
        GoalRow(
            options = listOf(1000, 3000, 5000, 10000, 20000),
            selected = goal,
            label = { "${it / 1000}k" },
            onSelect = { value ->
                goal = value
                scope.launch { HabitRepo.setStepsGoal(context, value) }
            }
        )
        Spacer(Modifier.height(8.dp))
        Text("Goal: $goal steps · Paid today: ${state.tokensToday} scrn points", color = Paper, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Step data is read on this phone only and is not synced.",
            color = Faint,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        val goalTokens = (goal / 1000) * HabitRepo.STEPS_POINTS_PER_1000
        val goalReached = state.tokensToday >= goalTokens
        Button(
            onClick = {
                val t = total ?: return@Button
                scope.launch { state = HabitRepo.claimSteps(context, t, goal) }
            },
            enabled = state.tokensReady > 0,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = when {
                    state.tokensReady > 0 -> "Claim ${state.tokensReady} scrn points"
                    goalReached -> "Goal reached"
                    else -> "Walk 1,000 steps to earn"
                },
                fontFamily = Display,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Timed tasks: reading and deep breathing
// ---------------------------------------------------------------------------

@Composable
private fun TimedTask(habit: Habit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val total = if (habit.seconds > 0) habit.seconds else if (habit.id == "breathing") HabitRepo.TIMER_SECONDS else HabitRepo.READING_SECONDS
    var left by remember { mutableIntStateOf(total) }
    var running by remember { mutableStateOf(false) }
    var earned by remember { mutableStateOf<Int?>(null) }
    var paidBefore by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        paidBefore = HabitRepo.paidToday(context, habit.id) > 0
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (left > 0) {
            delay(1000)
            left -= 1
        }
        running = false
        val paid = HabitRepo.payOnce(context, habit.id, habit.dailyMax)
        paidBefore = paid > 0 || paidBefore
        earned = paid
    }

    val current = earned
    if (current != null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            ResultPanel(
                won = current > 0,
                headline = "+$current scrn points",
                title = "${habit.title} done",
                detail = if (current > 0) "10 scrn points = 1 minute." else "This task already paid today.",
                buttonText = "Done",
                onButton = { earned = null; left = total }
            )
        }
        return
    }

    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (paidBefore) {
            Text("This task already paid today. Come back tomorrow.", color = Muted, fontSize = 15.sp, textAlign = TextAlign.Center)
            return
        }
        if (habit.id == "breathing") {
            val elapsed = total - left
            val inPhase = running && ((elapsed / 4) % 2 == 0)
            Text(
                text = if (running) (if (inPhase) "BREATHE IN" else "BREATHE OUT") else "READY",
                color = Amber,
                fontFamily = Display,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("Follow the words with your breath for 2 minutes.", color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
        } else {
            val isReading = habit.id == "reading"
            Text(if (isReading) "READING" else "TIMER", color = Amber, fontFamily = Display, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                if (isReading) "Open a book and read until the timer ends. Keep this screen open." else "${habit.blurb} Keep this screen open.",
                color = Muted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = String.format(Locale.US, "%d:%02d", left / 60, left % 60),
            color = Paper,
            fontFamily = Display,
            fontSize = 58.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 58.sp
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                if (running) {
                    running = false
                    left = total
                } else {
                    left = total
                    running = true
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp),
            colors = if (running) ButtonDefaults.buttonColors(containerColor = PanelRaised, contentColor = Paper) else ButtonDefaults.buttonColors()
        ) {
            Text(
                text = if (running) "Stop and reset" else "Start timer",
                fontFamily = Display,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Writing tasks: journaling and gratitude (words are saved with the account)
// ---------------------------------------------------------------------------

@Composable
private fun WriteTask(habit: Habit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var historyOpen by remember { mutableStateOf(false) }
    var earned by remember { mutableStateOf<Int?>(null) }
    var paidBefore by remember { mutableStateOf(false) }
    val isGratitude = habit.id == "gratitude"

    LaunchedEffect(Unit) {
        paidBefore = HabitRepo.paidToday(context, habit.id) > 0
    }

    val canClaim = if (isGratitude) {
        text.lines().count { it.isNotBlank() } >= 3
    } else {
        text.trim().length >= 120
    }

    val current = earned
    if (current != null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            ResultPanel(
                won = current > 0,
                headline = "+$current scrn points",
                title = "${habit.title} done",
                detail = if (current > 0) "Saved to your account. 10 scrn points = 1 minute." else "This task already paid today.",
                buttonText = "Done",
                onButton = { earned = null; text = "" }
            )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        if (paidBefore) {
            Text("This task already paid today. Come back tomorrow.", color = Muted, fontSize = 15.sp)
            return@Column
        }
        Text(habit.blurb, color = Paper, fontSize = 15.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().weight(1f),
            placeholder = {
                Text(
                    if (isGratitude) "One thing you are thankful for on each line. Three lines." else "Write a few lines about your day. At least 120 characters.",
                    color = Faint,
                    fontSize = 14.sp
                )
            },
            textStyle = androidx.compose.ui.text.TextStyle(color = Paper, fontSize = 15.sp, lineHeight = 22.sp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (isGratitude) "${text.lines().count { it.isNotBlank() }} of 3 lines"
            else "${text.trim().length} of 120 characters",
            color = Muted,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { historyOpen = true }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
            Text("View past entries", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                scope.launch {
                    val paid = HabitRepo.payOnce(context, habit.id, habit.dailyMax)
                    if (paid > 0) UserData.saveWriting(context, habit.id, text)
                    earned = paid
                }
            },
            enabled = canClaim,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Claim ${habit.dailyMax} scrn points", fontFamily = Display, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        }
        if (historyOpen) {
            WriteHistoryDialog(kind = if (isGratitude) "gratitude" else "journal", onDismiss = { historyOpen = false })
        }
    }
}

// ---------------------------------------------------------------------------
// Past entries: view and edit saved journal or gratitude words
// ---------------------------------------------------------------------------

@Composable
private fun WriteHistoryDialog(kind: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<UserData.WriteEntry>>(emptyList()) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(refresh) {
        entries = UserData.writes(context).filter { it.kind == kind }.sortedByDescending { it.at }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = Panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, LineColor),
            modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 560.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (kind == "gratitude") "PAST GRATITUDE" else "PAST JOURNAL",
                        color = Amber,
                        fontFamily = Display,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) { Text("Close", color = Muted) }
                }
                Spacer(Modifier.height(6.dp))
                if (entries.isEmpty()) {
                    Text("No saved entries yet.", color = Muted, fontSize = 14.sp)
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        entries.forEach { entry ->
                            Surface(
                                color = PanelRaised,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(2.dp, LineColor),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("${entry.date}", color = Faint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(4.dp))
                                    if (editingId == entry.id) {
                                        OutlinedTextField(
                                            value = editText,
                                            onValueChange = { editText = it },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                                            textStyle = androidx.compose.ui.text.TextStyle(color = Paper, fontSize = 14.sp, lineHeight = 20.sp)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        UserData.updateWriting(context, entry.id, editText)
                                                        editingId = null
                                                        refresh++
                                                    }
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = OnAmber)
                                            ) {
                                                Text("Save", fontFamily = Display, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            TextButton(onClick = { editingId = null }) {
                                                Text("Cancel", color = Muted)
                                            }
                                        }
                                    } else {
                                        Text(entry.text, color = Paper, fontSize = 13.sp, lineHeight = 19.sp)
                                        Spacer(Modifier.height(4.dp))
                                        TextButton(
                                            onClick = { editingId = entry.id; editText = entry.text },
                                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                                        ) {
                                            Text("Edit", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tap-done habits: custom habits the admin marked as "tap done"
// ---------------------------------------------------------------------------

@Composable
private fun TapTask(habit: Habit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var earned by remember { mutableStateOf<Int?>(null) }
    var paidBefore by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        paidBefore = HabitRepo.paidToday(context, habit.id) > 0
    }

    val current = earned
    if (current != null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            ResultPanel(
                won = current > 0,
                headline = "+$current scrn points",
                title = "${habit.title} done",
                detail = if (current > 0) "10 scrn points = 1 minute." else "This habit already paid today.",
                buttonText = "Done",
                onButton = { earned = null }
            )
        }
        return
    }

    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(habit.title.uppercase(Locale.US), color = Amber, fontFamily = Display, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(8.dp))
        Text(habit.blurb, color = Paper, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
        Spacer(Modifier.height(8.dp))
        Text("This habit has no photo or timer check. Tap done when you finish it.", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp)
        Spacer(Modifier.height(18.dp))
        if (paidBefore) {
            Text("This habit already paid today. Come back tomorrow.", color = Muted, fontSize = 15.sp, textAlign = TextAlign.Center)
        } else {
            Button(
                onClick = {
                    scope.launch { earned = HabitRepo.payOnce(context, habit.id, habit.dailyMax) }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Mark done · +${habit.dailyMax} scrn points", fontFamily = Display, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun GoalRow(
    options: List<Int>,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (on) Amber else PanelRaised)
                    .border(1.dp, if (on) Amber else LineStrong, RoundedCornerShape(6.dp))
                    .clickable { onSelect(option) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(option),
                    color = if (on) OnAmber else Paper,
                    fontFamily = Display,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Habit coach (LockItUp): local-only rules. No network, no upload.
// ---------------------------------------------------------------------------

@Composable
private fun BrainCard(
    report: HabitBrain.Report?,
    onChange: () -> Unit,
    onHabitsChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val r = report ?: return
    DuoCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "HABIT COACH · ON THIS PHONE",
                        color = Muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Level ${r.level}",
                        color = WinGreen,
                        fontFamily = Display,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp
                    )
                }
                Tag(r.difficulty.label.uppercase(Locale.US), WinGreen)
                Spacer(Modifier.width(6.dp))
                Tag(r.profile.uppercase(Locale.US), Amber)
            }
            Spacer(Modifier.height(8.dp))
            ProgressPill(
                progress = r.xpIntoLevel.toFloat() / r.xpForNext.coerceAtLeast(1),
                fill = Amber,
                height = 14.dp
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "${r.xpIntoLevel} / ${r.xpForNext} XP to level ${r.level + 1} · XP is separate from scrn points",
                color = Faint,
                fontSize = 11.sp
            )

            if (!r.enabled) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Habit coach is off. Turn it on for daily missions and ideas.",
                    color = Muted,
                    fontSize = 13.sp
                )
                TextButton(
                    onClick = { scope.launch { HabitBrain.setEnabled(context, true); onChange() } },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                ) {
                    Text("Turn on", color = Amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                return@Column
            }

            Spacer(Modifier.height(10.dp))
            Text(text = r.insight, color = Paper, fontSize = 13.sp, lineHeight = 18.sp)

            if (r.missions.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "TODAY'S MISSIONS",
                    color = Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                r.missions.forEach { m ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = m.title,
                                color = if (m.done) WinGreen else Paper,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(text = m.detail, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                        }
                        if (m.done) {
                            Text("Done", color = WinGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            TextButton(
                                onClick = { scope.launch { HabitBrain.rejectMission(context, m.id); onChange() } },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Not for me", color = Faint, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "THIS WEEK",
                color = Muted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(text = r.quest.title, color = Paper, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(text = r.quest.detail, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(6.dp))
            ProgressPill(
                progress = r.quest.progress.toFloat() / r.quest.target.coerceAtLeast(1),
                fill = Blue,
                height = 12.dp
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Good focus window: ${r.focusWindow}" +
                    (if (r.topHabitTitle.isNotBlank()) " · Top habit lately: ${r.topHabitTitle}" else "") +
                    (if (r.strongestDay.isNotBlank()) " · Best day: ${r.strongestDay}" else ""),
                color = Muted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )

            if (r.badges.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = r.badges.joinToString("  ·  "),
                    color = Amber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (r.suggestions.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "IDEAS FOR YOU",
                    color = Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                r.suggestions.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(text = s.title, color = Paper, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = s.reason, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    HabitBrain.acceptSuggestion(context, s.habitId)
                                    onHabitsChanged()
                                    onChange()
                                }
                            },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text("Add", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(
                            onClick = { scope.launch { HabitBrain.dismissSuggestion(context, s.habitId); onChange() } },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("No thanks", color = Faint, fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Private. Nothing leaves this phone.",
                    color = Faint,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { scope.launch { HabitBrain.resetChoices(context); onChange() } },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("Reset", color = Muted, fontSize = 11.sp)
                }
                TextButton(
                    onClick = { scope.launch { HabitBrain.setEnabled(context, false); onChange() } },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("Turn off", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Permission helpers
// ---------------------------------------------------------------------------

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun hasStepsPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < 29 || hasPermission(context, Manifest.permission.ACTIVITY_RECOGNITION)
