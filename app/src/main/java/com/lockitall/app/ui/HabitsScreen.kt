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
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.lockitall.app.data.Habit
import com.lockitall.app.data.HabitKind
import com.lockitall.app.data.HabitRepo
import com.lockitall.app.data.PhotoCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.acos
import kotlin.math.sqrt

/**
 * Habits tab: real-world tasks that pay scrn points. 10 scrn points = 1 minute.
 */
@Composable
fun HabitsScreen() {
    val context = LocalContext.current
    var openHabit by remember { mutableStateOf<Habit?>(null) }
    var doneIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(refresh, openHabit) {
        if (openHabit == null) {
            val done = HabitRepo.habits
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

        HabitRepo.habits.forEach { habit ->
            val done = habit.id in doneIds
            Surface(
                color = Panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (done) WinGreen.copy(alpha = 0.45f) else LineColor),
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
                            onClick = { openHabit = habit },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = OnAmber)
                        ) {
                            Text("Start", fontFamily = Display, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Photo tasks: the photo is checked on your phone and sent to Groq's API. Journal and gratitude words stay on screen and are never saved or sent. The step count stays on your phone.",
            color = Faint,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        Spacer(Modifier.height(8.dp))
    }

    openHabit?.let { habit ->
        HabitDialog(habit = habit, onDismiss = { openHabit = null }, onRefresh = { refresh++ })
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
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, LineColor),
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
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Push-ups: front camera + on-device pose detection counts the reps
// ---------------------------------------------------------------------------

private data class PushupForm(val elbow: Float?, val body: Float?) {
    val bodyStraight: Boolean get() = body != null && body >= 165f
    val proper: Boolean get() = bodyStraight && elbow != null
}

@OptIn(ExperimentalGetImage::class)
private class PushupAnalyzer(
    private val detector: com.google.mlkit.vision.pose.PoseDetector,
    private val onForm: (PushupForm?) -> Unit
) : ImageAnalysis.Analyzer {
    override fun analyze(imageProxy: ImageProxy) {
        val media = imageProxy.image
        if (media == null) {
            imageProxy.close()
            return
        }
        val input = InputImage.fromMediaImage(media, imageProxy.imageInfo.rotationDegrees)
        detector.process(input)
            .addOnSuccessListener { pose -> onForm(readForm(pose)) }
            .addOnCompleteListener { imageProxy.close() }
    }

    /** Reads the elbow angle and the shoulder-hip-leg body line. */
    private fun readForm(pose: Pose): PushupForm? {
        val elbow = averageAngle(
            pose,
            listOf(
                Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST),
                Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST)
            )
        )
        val body = averageAngle(
            pose,
            listOf(
                Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_ANKLE),
                Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_ANKLE),
                Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE),
                Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE)
            )
        )
        if (elbow == null && body == null) return null
        return PushupForm(elbow, body)
    }

    private fun averageAngle(pose: Pose, points: List<Triple<Int, Int, Int>>): Float? {
        val angles = points.mapNotNull { (a, b, c) ->
            val p1 = pose.getPoseLandmark(a) ?: return@mapNotNull null
            val p2 = pose.getPoseLandmark(b) ?: return@mapNotNull null
            val p3 = pose.getPoseLandmark(c) ?: return@mapNotNull null
            if (p1.inFrameLikelihood < 0.5f || p2.inFrameLikelihood < 0.5f || p3.inFrameLikelihood < 0.5f) {
                return@mapNotNull null
            }
            angleDeg(
                p1.position.x - p2.position.x,
                p1.position.y - p2.position.y,
                p3.position.x - p2.position.x,
                p3.position.y - p2.position.y
            )
        }
        return if (angles.isEmpty()) null else angles.average().toFloat()
    }

    private fun angleDeg(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val magA = sqrt(ax * ax + ay * ay)
        val magB = sqrt(bx * bx + by * by)
        if (magA == 0f || magB == 0f) return Float.NaN
        val cos = ((ax * bx + ay * by) / (magA * magB)).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cos.toDouble())).toFloat()
    }
}

@Composable
private fun PushupTask(habit: Habit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var hasCam by remember { mutableStateOf(hasPermission(context, Manifest.permission.CAMERA)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> hasCam = granted }
    var form by remember { mutableStateOf<PushupForm?>(null) }
    var reps by remember { mutableIntStateOf(0) }
    var down by remember { mutableStateOf(false) }
    var goal by remember { mutableIntStateOf(HabitRepo.PUSHUP_DEFAULT_GOAL) }
    var earned by remember { mutableStateOf<Int?>(null) }
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }

    LaunchedEffect(Unit) { goal = HabitRepo.pushupGoal(context) }
    LaunchedEffect(hasCam) {
        if (!hasCam) permLauncher.launch(Manifest.permission.CAMERA)
    }

    if (earned != null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ResultPanel(
                won = (earned ?: 0) > 0,
                headline = "+${earned ?: 0} scrn points",
                title = "You did $reps proper push-ups",
                detail = "New balance includes ${earned ?: 0} scrn points. Convert them in the Convert tab. 10 scrn points = 1 minute.",
                buttonText = "Done",
                onButton = { earned = null; reps = 0; down = false; form = null }
            )
        }
        return
    }

    if (!hasCam) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("The front camera counts your push-ups.", color = Paper, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Keep your body straight and your whole body in view. Frames stay on the phone.", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Allow camera", fontFamily = Display, fontSize = 18.sp)
            }
        }
        return
    }

    LaunchedEffect(form) {
        val current = form
        if (current == null || !current.proper) {
            down = false
            return@LaunchedEffect
        }
        val elbow = current.elbow ?: return@LaunchedEffect
        if (elbow < 100f) down = true
        if (elbow > 150f && down) {
            down = false
            reps += 1
        }
    }

    // Bind the camera once. Re-binding on every state change broke the counter.
    DisposableEffect(hasCam, lifecycleOwner) {
        if (!hasCam) return@DisposableEffect onDispose { }
        var provider: ProcessCameraProvider? = null
        var detector: com.google.mlkit.vision.pose.PoseDetector? = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val p = future.get()
                provider = p
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val d = PoseDetection.getClient(
                    PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()
                )
                detector = d
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(ContextCompat.getMainExecutor(context), PushupAnalyzer(d) { f -> form = f }) }
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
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
                .background(Ink, RoundedCornerShape(10.dp))
                .border(1.dp, LineColor, RoundedCornerShape(10.dp))
        ) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(8.dp))
        val current = form
        Text(
            text = when {
                current == null -> "Set the phone so your whole body is in view."
                current.body == null -> "Show your shoulders, hips and legs in the frame."
                !current.bodyStraight -> "Keep your body straight — hips up or down does not count."
                current.elbow == null -> "Keep your arms in view."
                down -> "Down… now push up."
                else -> "Push up to start a rep."
            },
            color = if (current != null && !current.bodyStraight) Vermilion else Muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        current?.body?.let { body ->
            Text(
                text = "Body line: ${body.toInt()}° (straight = 165° or more)",
                color = if (current.bodyStraight) WinGreen else Vermilion,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val count = reps
                scope.launch { earned = HabitRepo.payPushups(context, count) }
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
// Photo tasks: phone label check + AI check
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
                    if (bitmap == null) null else PhotoCheck.check(bitmap, habit)
                }.getOrNull()
                withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                }
                if (result == null) {
                    stage = PhotoStage.IDLE
                    message = "Could not read that photo. Try again."
                } else {
                    verdict = result
                    if (result.passed) {
                        earned = HabitRepo.payOnce(context, habit.id, habit.dailyMax)
                        stage = PhotoStage.RESULT
                    } else {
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
                title = if (current.passed) "${habit.title} done" else "The photo did not show it",
                detail = buildString {
                    append("Phone check: ")
                    append(when (current.onDevicePass) { true -> "pass"; false -> "fail"; null -> "not run" })
                    append("  ·  AI check: ")
                    append(
                        when {
                            current.aiSkipped -> "skipped"
                            current.aiPass == true -> "PASS"
                            current.aiPass == false -> "FAIL"
                            else -> "not run"
                        }
                    )
                    val labels = if (current.labels.isEmpty()) "" else "\nPhone saw: " + current.labels.take(4).joinToString(", ")
                    append(labels)
                    if (!current.aiSkipped && current.aiNote.isNotBlank()) append("\nAI: " + current.aiNote)
                    if (current.passed) append("\n10 scrn points = 1 minute.")
                },
                buttonText = if (current.passed) "Done" else "Try another photo",
                onButton = {
                    if (current.passed) {
                        stage = PhotoStage.IDLE
                        verdict = null
                    } else {
                        verdict = null
                        stage = PhotoStage.IDLE
                        if (hasCam) takePhoto() else permLauncher.launch(Manifest.permission.CAMERA)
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
            text = "Every photo gets two checks: labels on your phone, then an AI check from Groq. The photo is not saved by LockItAll.",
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
        if (stage == PhotoStage.CHECKING) {
            Text("Checking the photo…", color = Amber, fontFamily = Display, fontSize = 20.sp)
        } else {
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
    val total = if (habit.id == "breathing") HabitRepo.TIMER_SECONDS else HabitRepo.READING_SECONDS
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
            Text("READING", color = Amber, fontFamily = Display, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(8.dp))
            Text("Open a book and read until the timer ends. Keep this screen open.", color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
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
// Writing tasks: journaling and gratitude (words are never saved)
// ---------------------------------------------------------------------------

@Composable
private fun WriteTask(habit: Habit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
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
                detail = if (current > 0) "Your words were not saved or sent. 10 scrn points = 1 minute." else "This task already paid today.",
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
        Button(
            onClick = {
                scope.launch { earned = HabitRepo.payOnce(context, habit.id, habit.dailyMax) }
            },
            enabled = canClaim,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Claim ${habit.dailyMax} scrn points", fontFamily = Display, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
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
// Permission helpers
// ---------------------------------------------------------------------------

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun hasStepsPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < 29 || hasPermission(context, Manifest.permission.ACTIVITY_RECOGNITION)
