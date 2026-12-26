package com.bakemate.app

import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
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
    LaunchedEffect(sensor.voiceTriggerCount) {
        if (sensor.voiceTriggerCount > 0) {
            toggleRead()
        }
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
    val microphoneGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionRefresh++
    }
    LaunchedEffect(Unit) {
        if (!cameraGranted || !microphoneGranted) {
            delay(500)
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }
    LaunchedEffect(permissionRefresh, cameraGranted) {
        if (cameraGranted && BuildConfig.SMARTSPECTRA_API_KEY.isNotBlank()) sensors.calibrate()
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
        if (!cameraGranted || !microphoneGranted) Action("Allow camera and microphone", onClick = {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        })
    }
    Action(if (s.resumingSession) "Continue baking" else "Start baking", model::startBaking,
        enabled = sensor.calibrated && sensor.tiltReady && !sensor.failed)
    Action(if (s.resumingSession) "Continue with buttons" else "Use buttons for this bake",
        model::startBaking, secondary = true)
    Action("Back to checklist", model::cancelCalibration, secondary = true)
}

@Composable
private fun Help(model: BakeViewModel) {
    Heading("Quick guide", "Hands-free controls", "Calibrate once before cooking. You can always use the on-screen buttons.")
    Panel {
        Text("Head tilt right", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Move your head toward your right shoulder to go to the next recipe step. Return to center between tilts.",
            color = Muted, fontSize = 14.sp)
    }
    Panel {
        Text("Head tilt left", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Tilt toward your left shoulder to go back one step, then return to center.",
            color = Muted, fontSize = 14.sp)
    }
    Panel {
        Text("Blink hold", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Close both eyes for about one second and release to start or pause the timer for the current step.",
            color = Muted, fontSize = 14.sp)
    }
    Panel {
        Text("Long wink", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Hold one eye closed for about a second to read the current recipe step aloud. Wink again to stop.",
            color = Muted, fontSize = 13.sp)
    }
    Panel {
        Text("Voice commands", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Blink both eyes twice quickly to start or stop listening. Say “checklist” or “baking”.",
            color = Muted, fontSize = 14.sp)
    }
    Panel {
        Text("Timers", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Use the timer suggested for a timed recipe step. Open All timers to add another labeled timer for a task such as icing.",
            color = Muted, fontSize = 14.sp)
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
private fun RecipeMetric(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(tint).padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label.uppercase(), color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
        Text(value, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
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
                RecipeMetric("Prep", "${recipe.prepMinutes} min", Color(0xFFF8E6EF), Modifier.weight(1f))
                RecipeMetric("Cook", "${recipe.cookMinutes} min", Color(0xFFE3F1F8), Modifier.weight(1f))
                RecipeMetric("Yield", recipe.yieldLabel, Color(0xFFE8F3D9), Modifier.weight(1.2f))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Total ${formatRecipeTime(recipe.prepMinutes + recipe.cookMinutes)}",
                    color = Brown, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Pill("${recipe.nutrition.calories} kcal / serving", Clay)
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
            RecipeMetric("Prep", "${recipe.prepMinutes} min", Color(0xFFF8E6EF), Modifier.weight(1f))
            RecipeMetric("Cook", "${recipe.cookMinutes} min", Color(0xFFE3F1F8), Modifier.weight(1f))
            RecipeMetric("Yield", recipe.yieldLabel, Color(0xFFE8F3D9), Modifier.weight(1.2f))
        }
        Text("Total time · ${formatRecipeTime(recipe.prepMinutes + recipe.cookMinutes)}",
            color = Brown, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text("Estimated nutrition per serving", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text("${recipe.nutrition.calories} kcal  ·  Protein ${recipe.nutrition.proteinGrams} g  ·  Carbs ${recipe.nutrition.carbsGrams} g  ·  Fat ${recipe.nutrition.fatGrams} g",
            color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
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
        Text("Hands-free voice shortcuts", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Blink both eyes twice quickly to start or stop listening. Say “checklist” or “baking”.",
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
                        setupPreview: Boolean = false, hidden: Boolean = false) {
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
        AndroidView(factory = { view }, modifier = Modifier.fillMaxWidth()
            .height(if (hidden) 1.dp else if (setupPreview) 170.dp else 150.dp)
            .then(if (hidden) Modifier else Modifier.clip(RoundedCornerShape(14.dp))))
        if (!hidden && sensor.failed) Action("Retry camera", sensors::retry, secondary = true)
        if (!hidden && sensor.detectedGesture != null) Pill(sensor.detectedGesture!!)
        else if (hidden) Unit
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
    if (cameraConfigured) CameraPanel(Screen.UNWIND, sensor, sensors,
        setupPreview = !s.breathingSessionStarted, hidden = s.breathingSessionStarted)
    else if (!s.breathingSessionStarted) Text("Camera access and a configured SmartSpectra key are needed for live breathing feedback.",
        color = Muted, fontSize = 13.sp)
    if (!s.breathingSessionStarted) {
        Text("Take a mindful pause", color = Ink, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold, fontSize = 23.sp)
        Text("Place your phone steadily with your face and upper chest in view. We’ll check the live signal before you begin.",
            color = Muted, fontSize = 14.sp)
        Text(unwindSignalMessage(sensor, reading), color = if (reading.quality == BreathingQuality.LOST) Clay else Muted,
            fontSize = 13.sp)
        Action("Start session", model::beginBreathing, enabled = reading.quality == BreathingQuality.READY)
    } else {
        val phase = breathingGuide(s.breathingElapsedMs)
        val expansion by animateFloatAsState(
            targetValue = phase.expansion,
            animationSpec = tween(200, easing = LinearEasing), label = "Breathing guide"
        )
        val measuredLevel = reading.trace.takeLast(60).let { samples ->
            if (samples.size < 2) .5f else {
                val low = samples.minOrNull() ?: 0f
                val high = samples.maxOrNull() ?: 1f
                ((samples.last() - low) / (high - low).coerceAtLeast(.0001f)).coerceIn(0f, 1f)
            }
        }
        val measuredExpansion by animateFloatAsState(
            targetValue = measuredLevel, animationSpec = tween(350, easing = LinearEasing), label = "Measured breathing"
        )
        Text("Follow a comfortable pace. Stop if anything feels uncomfortable.", color = Muted, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            Canvas(Modifier.size(148.dp)) {
                val radius = size.minDimension / 2
                val currentRadius = radius * (.34f + .44f * expansion)
                drawCircle(Color(0xFFF2C6D9), radius * .92f, style = Stroke(8.dp.toPx()))
                drawCircle(Color(0xFFF2C6D9).copy(alpha = .28f), radius * .68f)
                drawCircle(Color(0xFFEA78AA), currentRadius, style = Stroke(5.dp.toPx()))
                val feedbackRadius = radius * (.22f + .24f * measuredExpansion)
                drawCircle(Color(0xFFF4A5C6).copy(alpha = .55f), feedbackRadius)
                drawCircle(Color(0xFFFFFCF7), feedbackRadius * .56f)
            }
        }
        Text(if (!s.breathingStarted) "Paused" else if (phase.inhaling) "Breathe in" else "Breathe out",
            modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = Brown, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Text("Measured breathing waveform", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Waveform(reading.trace, false, height = 78.dp)
        Text(unwindSignalMessage(sensor, reading), color = if (reading.quality == BreathingQuality.LOST) Clay else Muted,
            fontSize = 12.sp)
        if (reading.quality == BreathingQuality.READY && reading.rate != null)
            Text("${reading.rate} breaths/min", color = Sage, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
