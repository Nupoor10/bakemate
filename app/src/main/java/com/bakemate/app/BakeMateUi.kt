package com.bakemate.app

import android.os.Build
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

private val Paper = Color(0xFFF9F5ED)
private val Ink = Color(0xFF35271F)
private val Muted = Color(0xFF756457)
private val Brown = Color(0xFF754B34)
private val Clay = Color(0xFFAD6445)
private val Cream = Color(0xFFEEE0CE)
private val Line = Color(0xFFE3D8C8)
private val White = Color(0xFFFFFCF7)
private val Sage = Color(0xFF526C59)
private val Round = RoundedCornerShape(24.dp)

@Composable
fun BakeMateApp(s: BakeState, sensor: SensorState, model: BakeViewModel, sensors: SmartSpectraController,
                speech: ReadAloudController, toggleRead: () -> Unit,
                voiceCommands: VoiceCommandController) {
    val context = LocalContext.current
    val microphonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voiceCommands.toggleWindow() else voiceCommands.permissionDenied()
    }
    LaunchedEffect(sensor.voiceCommandTriggerCount) {
        if (sensor.voiceCommandTriggerCount > 0) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                voiceCommands.toggleWindow()
            else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    LaunchedEffect(s.screen, s.detailFromBake) {
        val inBakingFlow = s.screen == Screen.BAKE ||
            (s.screen == Screen.RECIPE_DETAIL && s.detailFromBake)
        if (!inBakingFlow && voiceCommands.listening) voiceCommands.stop("Listening stopped.")
    }
    MaterialTheme(colorScheme = lightColorScheme(primary = Brown, background = Paper, surface = White,
        onPrimary = Color.White, onBackground = Ink, onSurface = Ink)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Paper) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    Header(s, model)
                    val scroll = rememberScrollState()
                    LaunchedEffect(s.screen, s.stepIndex) { scroll.scrollTo(0) }
                    val padding = Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 18.dp)
                    if (s.screen == Screen.BAKE) {
                        Column(padding.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Bake(s, sensor, model, sensors, speech, toggleRead, voiceCommands)
                        }
                    } else if (s.screen == Screen.UNWIND) {
                        Column(padding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Unwind(s, sensor, model, sensors, voiceCommands)
                        }
                    } else {
                        Column(padding.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            when (s.screen) {
                                Screen.HOME -> Home(s, sensor, model)
                                Screen.RECIPES -> RecipeList(model)
                                Screen.RECIPE_DETAIL -> RecipeDetail(s, model, sensor, sensors, voiceCommands)
                                Screen.CALIBRATION -> Calibration(s, sensor, model, sensors)
                                Screen.BAKE -> Bake(s, sensor, model, sensors, speech, toggleRead, voiceCommands)
                                Screen.TIMERS -> Timers(s, model)
                                Screen.HELP -> Help(model)
                                Screen.UNWIND -> Unwind(s, sensor, model, sensors, voiceCommands)
                                Screen.SUMMARY -> Summary(s, model)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(state: BakeState, model: BakeViewModel) {
    val screen = state.screen
    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (screen != Screen.HOME) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(White).border(1.dp, Line, CircleShape)
                .clickable { model.back() }, contentAlignment = Alignment.Center) {
                Text("‹", modifier = Modifier.offset(y = (-2).dp), fontSize = 29.sp, color = Brown)
            }
            Spacer(Modifier.width(12.dp))
        } else {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Brown),
                contentAlignment = Alignment.Center) {
                Text("B", color = White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 25.sp)
            }
            Spacer(Modifier.width(10.dp))
        }
        Text("BakeMate", color = Ink, fontFamily = FontFamily.Serif, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        if (screen == Screen.HOME || screen == Screen.BAKE) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(White).border(1.dp, Line, CircleShape)
                .clickable { model.help() }, contentAlignment = Alignment.Center) {
                Text("?", color = Brown, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.padding(top = 6.dp, end = 7.dp)) {
                Box(Modifier.height(42.dp).clip(RoundedCornerShape(14.dp)).background(White)
                    .border(1.dp, Line, RoundedCornerShape(14.dp)).clickable { model.openTimers(false) }
                    .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BellIcon(Modifier.size(22.dp))
                        Text("Timer", color = Brown, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
                Box(Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-6).dp)
                    .defaultMinSize(minWidth = 23.dp).height(23.dp).clip(CircleShape)
                    .background(Clay).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                    Text("${state.activeTimers.size}", color = White, fontWeight = FontWeight.Bold,
                        fontSize = 11.sp, lineHeight = 11.sp, maxLines = 1,
                        modifier = Modifier.offset(y = (-1).dp))
                    }
                }
        } else Text(when (screen) {
            Screen.HOME -> ""
            Screen.RECIPES -> "RECIPES"
            Screen.RECIPE_DETAIL -> "RECIPE"
            Screen.CALIBRATION -> "READY TO BAKE"
            Screen.BAKE -> "BAKE MODE"
            Screen.TIMERS -> "TIMERS"
            Screen.HELP -> "HELP"
            Screen.UNWIND -> "UNWIND"
            Screen.SUMMARY -> "SUMMARY"
        }, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp)
    }
}

@Composable
private fun BellIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val bell = Path().apply {
            moveTo(w * .22f, h * .72f)
            quadraticTo(w * .32f, h * .62f, w * .32f, h * .40f)
            quadraticTo(w * .34f, h * .17f, w * .50f, h * .17f)
            quadraticTo(w * .67f, h * .17f, w * .68f, h * .40f)
            quadraticTo(w * .68f, h * .62f, w * .78f, h * .72f)
            close()
        }
        drawPath(bell, Brown)
        drawLine(Brown, Offset(w * .18f, h * .78f), Offset(w * .82f, h * .78f), strokeWidth = w * .08f)
        drawCircle(Brown, radius = w * .07f, center = Offset(w * .50f, h * .87f))
    }
}

@Composable
private fun Heading(kicker: String, title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (kicker.isNotBlank()) Text(kicker.uppercase(), color = Clay, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Text(title, color = Ink, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 39.sp)
        Text(subtitle, color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(Round).background(White).border(1.dp, Line, Round).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun Action(label: String, onClick: () -> Unit, secondary: Boolean = false,
                   modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (secondary) Cream else Brown,
            contentColor = if (secondary) Brown else Color.White)) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
private fun Pill(label: String, color: Color = Sage) {
    Text(label, Modifier.clip(CircleShape).background(color.copy(alpha = .12f)).padding(horizontal = 12.dp, vertical = 6.dp),
        color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Home(s: BakeState, sensor: SensorState, model: BakeViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("Your baking companion", color = Ink, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold, fontSize = 38.sp, lineHeight = 44.sp)
        Text("Follow a recipe hands-free and take a mindful pause along the way.",
            color = Muted, fontSize = 16.sp, lineHeight = 23.sp)
    }
    if (s.restoring) {
        Panel { Text("Restoring your baking session…", color = Muted, fontSize = 15.sp) }
    } else {
        if (s.sessionPhase != null) {
            Panel {
                Text(if (s.sessionPhase == BakeSessionPhase.CHECKLIST) "Your recipe is ready when you are" else "Pick up where you left off",
                    color = Ink, fontFamily = FontFamily.Serif, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("${s.recipe.name} · ${s.checklistChecked} of ${s.checklistTotal} checklist items done" +
                    if (s.sessionPhase == BakeSessionPhase.BAKING) " · Step ${s.stepIndex + 1} of ${s.recipe.steps.size}" else "",
                    color = Muted, fontSize = 14.sp)
                Action(if (s.sessionPhase == BakeSessionPhase.CHECKLIST) "Resume checklist" else "Resume baking", {
                    model.resumeSession(sensor.calibrated && sensor.tiltReady && !sensor.failed)
                })
            }
        }
        Column(Modifier.fillMaxWidth().clip(Round).background(Brush.linearGradient(listOf(Color(0xFFE6C49F), Color(0xFFF3E1C8))))
            .padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RecipePhoto("home_baking_hero", "Freshly baked bread on a kitchen counter", 145.dp)
            Text("Ready to bake?", color = Ink, fontFamily = FontFamily.Serif, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Choose a recipe and let BakeMate guide each step.", color = Brown, fontSize = 15.sp)
            Action("Start baking", model::recipes)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniCard("01", "My recipes", "Browse recipes", Modifier.weight(1f), model::recipes)
            MiniCard("02", "Unwind", "Take a breather", Modifier.weight(1f), model::standaloneUnwind)
        }
    }
}

@Composable
private fun Calibration(s: BakeState, sensor: SensorState, model: BakeViewModel, sensors: SmartSpectraController) {
    val context = LocalContext.current
    var permissionRefresh by remember { mutableIntStateOf(0) }
    val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val notificationPermissionGranted = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val timerChannelEnabled = Build.VERSION.SDK_INT < 26 ||
        context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(TimerAlarmReceiver.CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    val notificationsEnabled = notificationPermissionGranted &&
        NotificationManagerCompat.from(context).areNotificationsEnabled() && timerChannelEnabled
    val exactAlarmsAllowed = Build.VERSION.SDK_INT < 31 ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    val permissionsToRequest = buildList {
        if (!cameraGranted) add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 33 && !notificationPermissionGranted)
            add(Manifest.permission.POST_NOTIFICATIONS)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionRefresh++
    }
    val exactAlarmLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        permissionRefresh++
    }
    LaunchedEffect(Unit) {
        if (permissionsToRequest.isNotEmpty()) {
            delay(500)
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }
    LaunchedEffect(permissionRefresh, cameraGranted, sensor.calibrated, sensor.calibrating) {
        if (cameraGranted && BuildConfig.SMARTSPECTRA_API_KEY.isNotBlank() &&
            !sensor.calibrated && !sensor.calibrating) sensors.calibrate()
    }
    LaunchedEffect(sensor.calibrated) {
        if (sensor.calibrated) sensors.setTiltEnabled(true)
    }

    Heading("Before you bake", "Quick hands-free check", "We’ll check your camera and gestures now. You can still bake with the buttons.")
    if (cameraGranted && BuildConfig.SMARTSPECTRA_API_KEY.isNotBlank()) {
        CameraPanel(Screen.BAKE, sensor, sensors, setupPreview = true)
        when {
            !sensor.calibrated -> {
                Text("Step 1: Eye calibration", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text("Please face the camera and keep both eyes open.", color = Muted, fontSize = 14.sp)
                if (sensor.calibrating) Text("Hold still for two seconds.", color = Sage, fontSize = 13.sp)
                else Action("Try eye calibration again", sensors::calibrate, secondary = true)
            }
            !sensor.tiltReady -> {
                Text("Step 2: Head tilt calibration", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(sensor.tiltHint, color = Sage, fontSize = 13.sp)
            }
            else -> Text("All set. Hands-free controls are ready.", color = Sage, fontWeight = FontWeight.SemiBold)
        }
        if (sensor.failed) Action("Retry camera", sensors::retry, secondary = true)
    } else {
        Text(if (BuildConfig.SMARTSPECTRA_API_KEY.isBlank())
            "Camera gestures aren’t configured on this build. You can continue with buttons."
        else "Camera access is needed for gesture calibration. You can continue with buttons.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
        if (!cameraGranted) Action("Allow camera", onClick = {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
        })
    }
    Panel {
        Text("Timer notifications", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(when {
            !notificationPermissionGranted -> "Allow notifications so BakeMate can alert you when a timer finishes."
            !notificationsEnabled -> "Timer notifications are disabled in Android settings."
            else -> "Timer-finished alerts are enabled."
        }, color = if (notificationsEnabled) Sage else Muted, fontSize = 14.sp, lineHeight = 20.sp)
        if (Build.VERSION.SDK_INT >= 33 && !notificationPermissionGranted) {
            Action("Allow notifications", onClick = {
                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }, secondary = true)
            Action("Open notification settings", onClick = {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                context.startActivity(intent)
            }, secondary = true)
        } else if (!notificationsEnabled) {
            Action("Open notification settings", onClick = {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                context.startActivity(intent)
            }, secondary = true)
        }
        if (!exactAlarmsAllowed) {
            Text("Allow alarms and reminders for the most reliable timer delivery. Without access, Android may delay alerts.",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Action("Allow precise timer alarms", onClick = {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                exactAlarmLauncher.launch(intent)
            }, secondary = true)
        }
    }
    Action(if (s.resumingSession) "Continue baking" else "Start baking", model::startBaking,
        enabled = sensor.calibrated && sensor.tiltReady && !sensor.failed)
    Action(if (s.resumingSession) "Continue with buttons" else "Use buttons for this bake",
        model::startBaking, secondary = true)
    Action("Back to checklist", model::cancelCalibration, secondary = true)
}

@Composable
private fun Help(model: BakeViewModel) {
    Heading("Quick guide", "Using BakeMate", "Prepare a recipe, follow the gestures, and take a timed breathing break. On-screen controls are always available.")
    Panel {
        Text("Choose a recipe", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Open My recipes, choose a recipe, then review its ingredients, equipment, and prep checklist before starting. If items are unchecked, you can review the list or choose Start anyway. A saved bake can be resumed from Home.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Panel {
        Text("Set up gestures", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Before hands-free baking, allow camera access and complete the eye and head-tilt checks. Face the camera with both eyes open during eye calibration, then follow the on-screen prompts. If camera sensing is unavailable, use the on-screen buttons.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Panel {
        Text("Head tilts · baking steps", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Tilt toward your right shoulder to advance one step, or toward your left shoulder to go back. Return your head to center between tilts.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Panel {
        Text("Blink hold · step timer", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("While baking, close both eyes for about one second and release to start or pause the current step’s suggested timer. Use the on-screen timer controls for other timers.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Panel {
        Text("Double blink · read aloud", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("While baking, blink both eyes twice quickly to read the current step aloud. Double blink again to stop reading.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Panel {
        Text("Long wink · Bake & Unwind", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Hold one eye closed while keeping the other open to switch from an active bake to Unwind. Wink again during Unwind to return to the same baking step. If you opened Unwind from Home, use Back to leave it.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Panel {
        Text("Unwind · three-minute session", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Before starting, center your face in the camera preview, keep your face and upper chest in frame, and place your phone steadily at eye level. Press Start when positioned. Live breathing readings may take time to load; you can begin while they connect. The camera preview is hidden during the session. Pause or resume, finish early, or let the session end and show its summary after three minutes.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Panel {
        Text("Timers", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Timed recipe steps have suggested timers. Open All timers to add a labeled kitchen timer, then pause, resume, or remove it with the on-screen controls. Timer alerts may require notification permission.",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Action("Back", model::back, secondary = true)
}

@Composable
private fun Timers(s: BakeState, model: BakeViewModel) {
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var label by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("10") }
    Heading("", "All timers", "Run a recipe timer and other kitchen tasks at the same time.")
    Action("Add a timer", { showAdd = true })
    val active = s.activeTimers
    if (active.isEmpty()) Panel { Text("No timers are running.", color = Muted) }
    active.forEach { timer ->
        val remaining = timer.remainingAt(s.nowEpochMs)
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(timer.label, color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(timer.recipeName, color = Muted, fontSize = 12.sp)
                }
                Text(formatTimer(remaining), color = Brown, fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold, fontSize = 24.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action(if (timer.endsAtEpochMs != null) "Pause" else "Resume",
                    { model.toggleTimer(timer.id) }, secondary = true, modifier = Modifier.weight(1f))
                Action("Remove", { model.removeTimer(timer.id) }, secondary = true, modifier = Modifier.weight(1f))
            }
        }
    }
    val completed = s.timers.filter { it.completed }
    if (completed.isNotEmpty()) {
        Text("Finished", color = Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        completed.forEach { timer ->
            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${timer.label} finished", color = Sage, modifier = Modifier.weight(1f))
                    TextButton(onClick = { model.removeTimer(timer.id) }) { Text("Dismiss") }
                }
            }
        }
    }
    Action("Back to baking", model::back, secondary = true)
    if (showAdd) AlertDialog(
        onDismissRequest = { showAdd = false },
        title = { Text("Add kitchen timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it },
                    label = { Text("Task name") }, singleLine = true)
                OutlinedTextField(value = minutes, onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
                    label = { Text("Minutes") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val duration = minutes.toIntOrNull()
                if (!label.isBlank() && duration != null && duration in 1..999) {
                    model.addCustomTimer(label, duration * 60)
                    showAdd = false
                    label = ""
                }
            }) { Text("Start timer") }
        },
        dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
    )
}

@Composable
private fun MiniCard(number: String, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(Round).background(White).border(1.dp, Line, Round).clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(number, color = Clay, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(title, color = Ink, fontFamily = FontFamily.Serif, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(sub, color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun RecipePhoto(resourceName: String, description: String, height: androidx.compose.ui.unit.Dp,
                        modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val imageId = remember(resourceName) {
        context.resources.getIdentifier(resourceName, "drawable", context.packageName)
    }
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(17.dp))) {
        if (imageId != 0) {
            Image(painterResource(imageId), contentDescription = description,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(
                listOf(Color(0xFFEBDCCB), Color(0xFFF5EDE2)))), contentAlignment = Alignment.Center) {
                Text("RECIPE PHOTO", color = Muted.copy(alpha = .75f), fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
            }
        }
    }
}

private fun formatRecipeTime(minutes: Int): String {
    val hours = minutes / 60
    val remainder = minutes % 60
    return when {
        hours == 0 -> "$minutes min"
        remainder == 0 -> "${hours}h"
        else -> "${hours}h ${remainder}m"
    }
}

@Composable
private fun RecipeMetric(label: String, value: String, tint: Color, icon: RecipeMetricIcon,
                         modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(tint).padding(horizontal = 9.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            RecipeMetricIconView(icon, Modifier.size(13.dp))
            Text(label.uppercase(), color = Muted, fontSize = 9.sp,
                fontWeight = FontWeight.Bold, letterSpacing = .7.sp, maxLines = 1)
        }
        Text(value, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
    }
}

private enum class RecipeMetricIcon { CLOCK, OVEN, YIELD, CALORIES }

@Composable
private fun RecipeMetricIconView(icon: RecipeMetricIcon, modifier: Modifier = Modifier, color: Color = Brown) {
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        val strokeWidth = size.minDimension * .09f
        val stroke = Stroke(strokeWidth)
        when (icon) {
            RecipeMetricIcon.CLOCK -> {
                drawCircle(color, radius = size.minDimension * .4f, style = stroke)
                drawLine(color, Offset(width * .5f, height * .5f), Offset(width * .5f, height * .25f), strokeWidth)
                drawLine(color, Offset(width * .5f, height * .5f), Offset(width * .7f, height * .6f), strokeWidth)
            }
            RecipeMetricIcon.OVEN -> {
                drawRect(color, Offset(width * .12f, height * .12f), Size(width * .76f, height * .76f), style = stroke)
                drawCircle(color, radius = strokeWidth, center = Offset(width * .32f, height * .29f))
                drawCircle(color, radius = strokeWidth, center = Offset(width * .5f, height * .29f))
                drawCircle(color, radius = strokeWidth, center = Offset(width * .68f, height * .29f))
                drawLine(color, Offset(width * .25f, height * .48f), Offset(width * .75f, height * .48f), strokeWidth)
                drawLine(color, Offset(width * .25f, height * .7f), Offset(width * .75f, height * .7f), strokeWidth)
            }
            RecipeMetricIcon.YIELD -> {
                val cake = Path().apply {
                    moveTo(width * .12f, height * .38f)
                    lineTo(width * .68f, height * .38f)
                    lineTo(width * .9f, height * .2f)
                    lineTo(width * .34f, height * .2f)
                    close()
                    moveTo(width * .12f, height * .38f)
                    lineTo(width * .12f, height * .78f)
                    lineTo(width * .68f, height * .78f)
                    lineTo(width * .68f, height * .38f)
                    moveTo(width * .68f, height * .38f)
                    lineTo(width * .9f, height * .2f)
                    lineTo(width * .9f, height * .6f)
                    lineTo(width * .68f, height * .78f)
                }
                drawPath(cake, color, style = stroke)
                drawLine(color, Offset(width * .12f, height * .57f),
                    Offset(width * .68f, height * .57f), strokeWidth)
            }
            RecipeMetricIcon.CALORIES -> {
                val flame = Path().apply {
                    moveTo(width * .52f, height * .08f)
                    cubicTo(width * .56f, height * .34f, width * .9f, height * .42f, width * .82f, height * .7f)
                    quadraticTo(width * .75f, height * .96f, width * .5f, height * .94f)
                    quadraticTo(width * .19f, height * .92f, width * .18f, height * .65f)
                    cubicTo(width * .17f, height * .43f, width * .4f, height * .34f, width * .43f, height * .17f)
                    quadraticTo(width * .58f, height * .37f, width * .57f, height * .53f)
                    quadraticTo(width * .72f, height * .37f, width * .52f, height * .08f)
                    close()
                }
                drawPath(flame, color)
            }
        }
    }
}

@Composable
private fun RecipeList(model: BakeViewModel) {
    Heading("Recipe library", "Pick a recipe", "Choose a guided baking session.")
    recipes.forEachIndexed { index, recipe ->
        Column(Modifier.fillMaxWidth().clip(Round).background(White).border(1.dp, Line, Round).padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box {
                RecipePhoto(recipe.imageResourceName, recipe.name, 170.dp)
                Box(Modifier.align(Alignment.TopEnd).padding(9.dp).clip(CircleShape)
                    .background(White.copy(alpha = .94f)).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("${recipe.steps.size} steps", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(recipe.name, color = Ink, fontFamily = FontFamily.Serif, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(recipe.description, color = Muted, fontSize = 14.sp, lineHeight = 19.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                RecipeMetric("Prep", "${recipe.prepMinutes} min", Color(0xFFF8E6EF),
                    RecipeMetricIcon.CLOCK, Modifier.weight(1f))
                RecipeMetric("Cook", "${recipe.cookMinutes} min", Color(0xFFE3F1F8),
                    RecipeMetricIcon.OVEN, Modifier.weight(1f))
                RecipeMetric("Yield", recipe.yieldLabel, Color(0xFFE8F3D9),
                    RecipeMetricIcon.YIELD, Modifier.weight(1.2f))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    RecipeMetricIconView(RecipeMetricIcon.CLOCK)
                    Text("Total ${formatRecipeTime(recipe.prepMinutes + recipe.cookMinutes)}",
                        color = Brown, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.clip(CircleShape).background(Clay.copy(alpha = .12f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    RecipeMetricIconView(RecipeMetricIcon.CALORIES, Modifier.size(14.dp), Clay)
                    Text("${recipe.nutrition.calories} kcal / serving", color = Clay,
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Action("View recipe", { model.openRecipe(index) }, secondary = true)
        }
    }
    Action("Back to home", model::home, secondary = true)
}

@Composable
private fun RecipeDetail(s: BakeState, model: BakeViewModel, sensor: SensorState,
                         sensors: SmartSpectraController, voiceCommands: VoiceCommandController) {
    val recipe = s.recipe
    Column(Modifier.fillMaxWidth().clip(Round).background(White).border(1.dp, Line, Round).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)) {
        RecipePhoto(recipe.imageResourceName, recipe.name, 205.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(recipe.name, color = Ink, fontFamily = FontFamily.Serif, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text(recipe.description, color = Muted, fontSize = 14.sp, lineHeight = 19.sp)
            Text("${recipe.servings} · ${recipe.pan}", color = Muted, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecipeMetric("Prep", "${recipe.prepMinutes} min", Color(0xFFF8E6EF),
                RecipeMetricIcon.CLOCK, Modifier.weight(1f))
            RecipeMetric("Cook", "${recipe.cookMinutes} min", Color(0xFFE3F1F8),
                RecipeMetricIcon.OVEN, Modifier.weight(1f))
            RecipeMetric("Yield", recipe.yieldLabel, Color(0xFFE8F3D9),
                RecipeMetricIcon.YIELD, Modifier.weight(1.2f))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RecipeMetricIconView(RecipeMetricIcon.CLOCK)
            Text("Total time · ${formatRecipeTime(recipe.prepMinutes + recipe.cookMinutes)}",
                color = Brown, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Text("Estimated nutrition per serving", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RecipeMetricIconView(RecipeMetricIcon.CALORIES, color = Clay)
            Text("${recipe.nutrition.calories} kcal  ·  Protein ${recipe.nutrition.proteinGrams} g  ·  Carbs ${recipe.nutrition.carbsGrams} g  ·  Fat ${recipe.nutrition.fatGrams} g",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
    Panel {
        Text("Prep checklist", color = Ink, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Text("${s.checklistChecked} of ${s.checklistTotal} items checked", color = Sage,
            fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Action(if (s.checklistComplete) "Clear all" else "Select all", model::selectAllChecklist, secondary = true)
    }
    ChecklistGroup("Ingredients", recipe.ingredients, s.checkedIngredients, model::toggleIngredient)
    ChecklistGroup("Equipment", recipe.equipment, s.checkedEquipment, model::toggleEquipment)
    ChecklistGroup("Prep", recipe.prep, s.checkedPrep, model::togglePrep)
    Panel {
        Text("Baking steps", color = Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        Text("${recipe.steps.size} steps · timers are available during baking.", color = Muted)
    }
    if (s.detailFromBake) Action("Return to baking", model::closeRecipeDetail)
    else Action("Start baking", model::requestStartRecipe)
    if (s.detailFromBake) Panel {
        Text("Hands-free controls", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Voice commands are temporarily on hold. Double blink to read the current step aloud or stop reading; long wink to switch between baking and Unwind.",
            color = Muted, fontSize = 14.sp)
        Text(voiceCommands.status, color = if (voiceCommands.listening) Sage else Muted, fontSize = 13.sp)
        CameraPanel(Screen.BAKE, sensor, sensors)
    }
    if (s.incompleteChecklistWarning) AlertDialog(
        onDismissRequest = model::dismissChecklistWarning,
        title = { Text("Checklist isn't complete") },
        text = { Text("You still have ${s.checklistTotal - s.checklistChecked} unchecked items. Review them or start baking anyway.") },
        confirmButton = { TextButton(onClick = model::startAnyway) { Text("Start anyway") } },
        dismissButton = { TextButton(onClick = model::dismissChecklistWarning) { Text("Review checklist") } }
    )
}

@Composable
private fun ChecklistGroup(title: String, items: List<String>, checkedItems: Set<Int>, onToggle: (Int) -> Unit) {
    Panel {
        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        items.forEachIndexed { index, item ->
            val checked = index in checkedItems
            Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox) { onToggle(index) }
                .padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Checkbox(checked = checked, onCheckedChange = null)
                Text(item, color = if (checked) Sage else Ink, fontSize = 14.sp, lineHeight = 19.sp)
            }
        }
    }
}

@Composable
private fun Bake(s: BakeState, sensor: SensorState, model: BakeViewModel, sensors: SmartSpectraController,
                 speech: ReadAloudController, toggleRead: () -> Unit,
                 voiceCommands: VoiceCommandController) {
    if (s.message.isNotEmpty()) {
        LaunchedEffect(s.message, s.stepIndex) {
            delay(3000)
            model.clearMessage(s.message)
        }
        Pill(s.message)
    }
    if (voiceCommands.listening) Pill(voiceCommands.status, Sage)
    Text(s.recipe.name, color = Ink, fontFamily = FontFamily.Serif, fontSize = 23.sp, fontWeight = FontWeight.Bold)
    if (BuildConfig.SMARTSPECTRA_API_KEY.isNotBlank() &&
        ContextCompat.checkSelfPermission(LocalContext.current, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
        CameraPanel(Screen.BAKE, sensor, sensors)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("STEP ${s.stepIndex + 1} / ${s.recipe.steps.size}", color = Clay,
            fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = model::previous, enabled = s.stepIndex > 0,
            modifier = Modifier.size(42.dp), contentPadding = PaddingValues(0.dp)) {
            Text("‹", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = model::next, enabled = s.stepIndex < s.recipe.steps.lastIndex,
            modifier = Modifier.size(42.dp), contentPadding = PaddingValues(0.dp)) {
            Text("›", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        }
    }
    LinearProgressIndicator(progress = { (s.stepIndex + 1).toFloat() / s.recipe.steps.size },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = Clay, trackColor = Cream)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Panel(Modifier.weight(1f)) {
            Text(s.step.title, color = Ink, fontFamily = FontFamily.Serif, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(s.step.instruction, color = Muted, fontSize = 15.sp, lineHeight = 21.sp)
            if (s.step.seconds > 0) {
                val timer = s.currentStepTimer
                val remaining = timer?.remainingAt(s.nowEpochMs) ?: s.step.seconds * 1000L
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatTimer(remaining), color = Brown, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.weight(1f))
                    Button(onClick = model::toggleCurrentStepTimer, shape = RoundedCornerShape(13.dp)) {
                        Text(if (timer?.endsAtEpochMs != null) "Pause timer" else if (timer == null || timer.completed)
                            "Start ${s.step.seconds / 60} min timer" else "Resume timer")
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = toggleRead, modifier = Modifier.weight(1f)) {
                    Text(if (speech.playing) "Stop reading" else "Read step")
                }
                TextButton(onClick = model::showIngredients, modifier = Modifier.weight(1f)) { Text("Checklist") }
            }
        }
    }
    Action("Bake & Unwind", model::unwind, secondary = true)
}

@Composable
private fun Stepper(current: Int, count: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            if (index > 0) LinearProgressIndicator(
                progress = { if (index <= current) 1f else 0f },
                modifier = Modifier.weight(1f).height(4.dp), color = Clay, trackColor = Cream)
            Box(Modifier.size(30.dp).clip(CircleShape)
                .background(if (index <= current) Clay else Cream), contentAlignment = Alignment.Center) {
                Text("${index + 1}", color = if (index <= current) White else Muted,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatTimer(milliseconds: Long): String {
    val totalSeconds = ceil(milliseconds.coerceAtLeast(0) / 1000.0).toLong()
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
private fun CameraPanel(screen: Screen, sensor: SensorState, sensors: SmartSpectraController,
                        setupPreview: Boolean = false, hidden: Boolean = false,
                        previewFillsParent: Boolean = false) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    if (BuildConfig.SMARTSPECTRA_API_KEY.isBlank()) {
        Text("SmartSpectra key is missing. Configure secrets.properties and rebuild.", color = Clay, fontSize = 14.sp)
    } else if (!granted) {
        Action("Allow camera", { launcher.launch(Manifest.permission.CAMERA) }, secondary = true)
    } else {
        val view = remember(sensors, context) { sensors.previewView(context) }
        DisposableEffect(view, screen) {
            sensors.attach(view, screen)
            onDispose { sensors.detach(view) }
        }
        val previewModifier = when {
            hidden -> Modifier.size(1.dp).alpha(0f)
            previewFillsParent -> Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
            else -> Modifier.fillMaxWidth().height(if (setupPreview) 170.dp else 150.dp)
                .clip(RoundedCornerShape(14.dp))
        }
        AndroidView(factory = { view }, modifier = previewModifier)
        if (!hidden && !previewFillsParent && sensor.failed) Action("Retry camera", sensors::retry, secondary = true)
        if (!hidden && !previewFillsParent && sensor.detectedGesture != null) Pill(sensor.detectedGesture!!)
        else if (hidden || previewFillsParent) Unit
        else if (screen == Screen.BAKE) {
            if (sensor.status != "Signal positioned correctly")
                Text(sensor.status, color = if (sensor.failed) Clay else Muted, fontSize = 12.sp)
        } else if (screen == Screen.UNWIND) {
            Unit
        } else {
            Text(sensor.status, color = if (sensor.failed) Clay else Muted, fontSize = 12.sp)
            Text(sensor.tiltHint, color = if (sensor.tiltReady) Sage else Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Unwind(s: BakeState, sensor: SensorState, model: BakeViewModel, sensors: SmartSpectraController,
                   voiceCommands: VoiceCommandController) {
    LaunchedEffect(sensor.breathing.quality, s.breathingStarted) {
        if (sensor.breathing.quality == BreathingQuality.READY) model.noteBreathingSignal()
    }
    val reading = sensor.breathing
    val cameraConfigured = BuildConfig.SMARTSPECTRA_API_KEY.isNotBlank()
    if (!s.breathingSessionStarted) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(0.45f).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color(0xFFEDE8E9))) {
                if (cameraConfigured) {
                    CameraPanel(Screen.UNWIND, sensor, sensors, setupPreview = true, previewFillsParent = true)
                } else {
                    Text("Camera access and a configured SmartSpectra key are needed for live breathing feedback.",
                        Modifier.align(Alignment.Center).padding(20.dp), color = Muted, fontSize = 14.sp)
                }
            }
            Column(Modifier.weight(0.55f).fillMaxWidth().padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Take a mindful pause", color = Ink, fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold, fontSize = 23.sp)
                Text("Center your face in the camera view, keep your face and upper chest in frame, and place your phone steadily at eye level. You can begin while the live breathing signal connects.",
                    color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
                Text("Camera stays on during your breathing session to measure and display your breathing waveform. The live camera preview will be hidden.",
                    color = Brown, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(unwindSignalMessage(sensor, reading),
                    color = if (reading.quality == BreathingQuality.LOST) Clay else Muted, fontSize = 12.sp)
                if (sensor.failed) Action("Retry camera", sensors::retry, secondary = true)
                Spacer(Modifier.weight(1f))
                Action("Start 3-minute session", model::beginBreathing)
            }
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BreathingGuideSection(s, Modifier.weight(1f).fillMaxWidth())
                BreathingMetricsSection(s, sensor, model, Modifier.weight(1f).fillMaxWidth())
            }
            if (cameraConfigured) {
                Box(Modifier.size(1.dp).alpha(0f)) {
                    CameraPanel(Screen.UNWIND, sensor, sensors, hidden = true)
                }
            }
        }
    }
}

@Composable
private fun BreathingGuideSection(s: BakeState, modifier: Modifier = Modifier) {
    val remainingMs = (BREATHING_SESSION_DURATION_MS - s.breathingElapsedMs).coerceAtLeast(0)
    val phase = breathingGuide(s.breathingElapsedMs)
    val expansion by animateFloatAsState(
        targetValue = phase.expansion,
        animationSpec = tween(350, easing = LinearEasing), label = "Breathing guide"
    )
    val dotIndex = ((s.breathingElapsedMs % 10_000L) / 2_500L).toInt().coerceIn(0, 3)

    Column(modifier.clip(RoundedCornerShape(22.dp))
        .background(Brush.verticalGradient(listOf(Color(0xFFFFE2EB), Color(0xFFFFF0E3))))
        .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Enjoy a deep breath", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text("3-minute session · ${formatTimer(remainingMs)} remaining",
            color = Muted, fontSize = 12.sp)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val diameter = minOf(maxWidth, maxHeight).coerceAtMost(220.dp)
            Canvas(Modifier.size(diameter)) {
                val radius = size.minDimension * .46f
                val ringWidth = 13.dp.toPx()
                drawCircle(Color(0xFFF6A9CE), radius, style = Stroke(ringWidth))
                drawArc(Color(0xFFE950A0), -90f, (phase.progress * 360f).coerceAtLeast(10f),
                    false, style = Stroke(ringWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                drawCircle(Color(0xFFFFFCF7), radius * .72f)
                val orbRadius = radius * (.32f + .16f * expansion)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA15E), Color(0xFFF26A32))),
                    orbRadius, center = center)
            }
        }
        Text(if (!s.breathingStarted) "Paused" else if (phase.inhaling) "Breathe in" else "Breathe out",
            color = Ink, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(top = 5.dp)) {
            repeat(4) { index ->
                Box(Modifier.size(8.dp).clip(CircleShape)
                    .background(if (index == dotIndex) Color(0xFFE950A0) else Color(0xFFD7CED1)))
            }
        }
    }
}

@Composable
private fun BreathingMetricsSection(s: BakeState, sensor: SensorState, model: BakeViewModel,
                                    modifier: Modifier = Modifier) {
    val reading = sensor.breathing
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(White).border(1.dp, Line, RoundedCornerShape(22.dp))
        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("Measured breathing waveform", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        if (reading.trace.isEmpty()) {
            Row(Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Clay, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Waiting for live breathing data…", color = Muted, fontSize = 13.sp)
            }
        } else {
            Waveform(reading.trace, false, height = 88.dp)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(unwindSignalMessage(sensor, reading),
                color = if (reading.quality == BreathingQuality.LOST) Clay else Muted,
                fontSize = 12.sp, modifier = Modifier.weight(1f))
            if (reading.quality == BreathingQuality.READY && reading.rate != null)
                Text("${reading.rate} breaths/min", color = Sage, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Action(if (s.breathingStarted) "Pause" else "Resume",
                if (s.breathingStarted) model::pauseBreathing else model::beginBreathing,
                secondary = true, modifier = Modifier.weight(1f))
            Action("Finish", model::finishBreak, modifier = Modifier.weight(1f))
        }
    }
}

private fun signalMessage(reading: BreathingReading): String = when (reading.quality) {
    BreathingQuality.WAITING -> "Waiting for the camera signal."
    BreathingQuality.COLLECTING -> if (reading.trace.isNotEmpty()) "Live signal · settling" else "Finding a clear signal…"
    BreathingQuality.READY -> "Signal ready"
    BreathingQuality.LOST -> "Signal unavailable · reposition and stay still."
}

private fun unwindSignalMessage(sensor: SensorState, reading: BreathingReading): String = when {
    sensor.failed -> sensor.status
    reading.quality == BreathingQuality.WAITING && sensor.status != "Signal positioned correctly" -> sensor.status
    else -> signalMessage(reading)
}

@Composable
private fun Waveform(trace: List<Float>, demo: Boolean, height: androidx.compose.ui.unit.Dp = 132.dp) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(demo) {
        if (demo) {
            val start = withFrameNanos { it }
            while (true) withFrameNanos { time = ((it - start) / 1_000_000_000.0).toFloat() }
        }
    }
    Canvas(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(16.dp)).background(Color(0xFFF1E8DB))) {
        val w = size.width
        val h = size.height
        for (i in 1..3) drawLine(Line, Offset(0f,h*i/4), Offset(w,h*i/4), 1f)
        val values = if (demo) List(120) { i -> sin(i * 0.11 + time * (2 * PI / 10)).toFloat() } else trace
        if (values.size > 1) {
            val min = values.minOrNull() ?: 0f
            val max = values.maxOrNull() ?: 1f
            val range = (max - min).coerceAtLeast(0.0001f)
            val path = Path()
            values.forEachIndexed { i, value ->
                val x = w * i / (values.size - 1)
                val y = h * .85f - ((value - min) / range) * h * .7f
                if (i == 0) path.moveTo(x,y) else path.lineTo(x,y)
            }
            drawPath(path, Sage, style = Stroke(width = 3.dp.toPx()))
        }
    }
}

@Composable
private fun Summary(s: BakeState, model: BakeViewModel) {
    Heading("Session summary", "Nicely done.", "Your session has ended.")
    Panel {
        if (s.breathingSummary) {
            Pill("Breathing break")
            Text("Session complete", color = Ink, fontFamily = FontFamily.Serif, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Duration · %02d:%02d".format(s.breathingSeconds / 60, s.breathingSeconds % 60), color = Muted)
            Text(when {
                s.breathingHadSignal -> "A reliable live signal was available during the session."
                else -> "No reliable live reading was captured."
            }, color = Muted)
        } else if (s.completed) {
            Pill("Recipe complete")
            Text(s.recipe.name, color = Ink, fontFamily = FontFamily.Serif, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("${s.completedSteps.size} of ${s.recipe.steps.size} steps completed", color = Muted)
            Text("${s.timers.count { it.completed }} timers finished · ${s.breathingSessions} breathing sessions",
                color = Muted, fontSize = 14.sp)
            Text("${s.checkedIngredients.size} ingredients checked", color = Muted, fontSize = 14.sp)
        } else Text("Breathing session · ${s.breathingSeconds}s", color = Muted)
    }
    if (s.breathingSummary) Action(if (s.unwindFromBake) "Resume baking" else "Back to home", model::closeBreathingSummary)
    else Action("Back to home", model::home)
}
