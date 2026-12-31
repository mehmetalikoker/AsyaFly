package com.example.asyafly

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.asyafly.ui.theme.AsyaFlyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AsyaFlyTheme {
                AsyaFlyApp()
            }
        }
    }
}

private fun gamePrefs(context: Context) = context.getSharedPreferences("game", Context.MODE_PRIVATE)

@Composable
private fun AsyaFlyApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var face by remember { mutableStateOf(FaceStore.load(context, FaceSlot.NORMAL)) }
    var scoreFace by remember { mutableStateOf(FaceStore.load(context, FaceSlot.SCORE)) }
    var recordFace by remember { mutableStateOf(FaceStore.load(context, FaceSlot.RECORD)) }
    var screen by rememberSaveable { mutableStateOf(Screen.GAME) }
    var slot by rememberSaveable { mutableStateOf(FaceSlot.NORMAL) }
    var picked by remember { mutableStateOf<Bitmap?>(null) }
    val photoError = stringResource(R.string.photo_error)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            picked = withContext(Dispatchers.IO) { runCatching { FaceStore.decode(context, uri) }.getOrNull() }
            if (picked == null) Toast.makeText(context, photoError, Toast.LENGTH_LONG).show()
        }
    }

    val source = picked
    if (source != null) {
        CropScreen(
            source = source,
            onCancel = { picked = null },
            onDone = { cropped ->
                val target = slot
                when (target) {
                    FaceSlot.NORMAL -> face = cropped
                    FaceSlot.SCORE -> scoreFace = cropped
                    FaceSlot.RECORD -> recordFace = cropped
                }
                picked = null
                scope.launch(Dispatchers.IO) { FaceStore.save(context, target, cropped) }
            }
        )
    } else {
        when (screen) {
            Screen.GAME -> GameScreen(face, scoreFace) { screen = it }
            Screen.OPTIONS -> OptionsScreen(
                face, scoreFace, recordFace,
                onPickPhoto = { chosen ->
                    slot = chosen
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onBack = { screen = Screen.GAME }
            )
            Screen.FAMILY -> FamilyScreen { screen = Screen.GAME }
            Screen.RECORDS -> RecordsScreen(gamePrefs(context).getInt("best", 0), recordFace ?: face) { screen = Screen.GAME }
        }
    }
}

@Composable
private fun GameScreen(face: Bitmap?, scoreFace: Bitmap?, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember { gamePrefs(context) }
    val faceImage = remember(face) { face?.asImageBitmap() }
    val scoreFaceImage = remember(scoreFace) { scoreFace?.asImageBitmap() }
    val sounds = remember { GameSounds() }
    val effects = remember { Effects() }
    var engine by remember { mutableStateOf(GameEngine()) }
    var playing by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(prefs.getInt("best", 0)) }
    var finished by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(Tuning.GAME_SECONDS) }
    var bestBefore by remember { mutableIntStateOf(best) }
    var praise by remember { mutableStateOf<GameEvent.Scored?>(null) }
    var weather by remember {
        mutableStateOf(Weather.entries.find { it.name == prefs.getString("weather", null) } ?: Weather.SUNNY)
    }
    var frame by remember { mutableLongStateOf(0L) }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            sounds.release()
        }
    }

    // Durum çubuğu simgeleri gökyüzünün üzerinde okunabilsin.
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(weather) {
        activity?.setStatusBarIcons(dark = weather.lightSky)
        onDispose { activity?.setStatusBarIcons(dark = false) }
    }

    fun newGame(start: Boolean) {
        engine = GameEngine()
        playing = start
        finished = false
        score = 0
        secondsLeft = engine.secondsLeft
        bestBefore = best
        praise = null
        effects.reset()
    }

    BackHandler(enabled = playing) { newGame(start = false) }

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        var praiseUntil = 0f
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                last = now
                effects.update(dt)
                if (playing) {
                    engine.update(dt)
                    secondsLeft = engine.secondsLeft
                    while (engine.events.isNotEmpty()) {
                        when (val event = engine.events.removeFirst()) {
                            is GameEvent.Scored -> {
                                effects.onScore()
                                sounds.score(event.combo > 0)
                                effects.burst(event.x, event.y, 10 + 6 * event.combo.coerceAtMost(5))
                                score = engine.score
                                praise = event
                                praiseUntil = effects.time + 0.9f
                                if (score > best) {
                                    best = score
                                    prefs.edit().putInt("best", best).apply()
                                }
                            }
                            is GameEvent.Countdown -> sounds.countdown(event.secondsLeft)
                            GameEvent.TimeUp -> {
                                sounds.timeUp()
                                finished = true
                            }
                            GameEvent.Missed -> sounds.miss()
                            GameEvent.RimHit -> sounds.rim()
                            GameEvent.FloorBounce -> sounds.floor()
                        }
                    }
                }
                if (praise != null && effects.time > praiseUntil) praise = null
                frame = now
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        if (finished) return@awaitEachGesture
                        playing = true
                        engine.flap()
                        effects.sinceFlap = 0f
                        sounds.flap()
                    }
                }
        ) {
            frame // her karede yeniden çiz
            val shown = if (effects.showScoreFace) scoreFaceImage ?: faceImage else faceImage
            drawGame(engine, effects, shown, weather, playing)
        }

        Column(
            Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (playing) {
                val ending = secondsLeft <= Tuning.COUNTDOWN_SECONDS
                Text(
                    "%d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                    color = if (ending) weather.accent else weather.text,
                    fontSize = if (ending) 44.sp else 24.sp, fontWeight = FontWeight.Black
                )
                Text("$score", color = weather.text, fontSize = 72.sp, fontWeight = FontWeight.Black)
                praise?.let {
                    val word = if (it.combo > 0) stringResource(R.string.perfect) + " " else ""
                    Text("$word+${it.points}", color = weather.accent, fontSize = 30.sp, fontWeight = FontWeight.Black)
                }
            } else {
                Text(stringResource(R.string.app_name), color = weather.accent, fontSize = 60.sp, fontWeight = FontWeight.Black)
            }
        }

        if (finished) {
            ResultCard(
                score = score,
                newRecord = score > bestBefore,
                onReplay = { newGame(start = true) },
                onMenu = { newGame(start = false) },
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (!playing) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = 130.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.tap_to_start),
                    color = weather.text, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 20.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    Weather.entries.forEach { option ->
                        WeatherButton(option, selected = option == weather) {
                            weather = option
                            prefs.edit().putString("weather", option.name).apply()
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MenuButton(R.string.options) { onOpen(Screen.OPTIONS) }
                    MenuButton(R.string.records) { onOpen(Screen.RECORDS) }
                }
                MenuButton(R.string.family, Modifier.padding(top = 10.dp).width(332.dp)) { onOpen(Screen.FAMILY) }
            }
        }
    }
}

internal fun ComponentActivity.setStatusBarIcons(dark: Boolean) {
    val clear = android.graphics.Color.TRANSPARENT
    enableEdgeToEdge(
        statusBarStyle = if (dark) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
    )
}

@Composable
private fun WeatherButton(option: Weather, selected: Boolean, onClick: () -> Unit) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = if (selected) 1f else 0.6f),
        contentColor = ink,
        border = if (selected) BorderStroke(4.dp, pink) else null
    ) {
        Column(
            Modifier
                .width(78.dp)
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(option.icon, fontSize = 28.sp)
            Text(stringResource(option.label), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun ResultCard(
    score: Int, newRecord: Boolean, onReplay: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier
) {
    // Süre biterken yapılan hızlı dokunuşlar düğmelere basmasın.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1000)
        ready = true
    }
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = Color.White, contentColor = ink) {
        Column(
            Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.time_up), fontSize = 32.sp, fontWeight = FontWeight.Black)
            Text("$score", color = pink, fontSize = 72.sp, fontWeight = FontWeight.Black)
            if (newRecord) {
                Text(stringResource(R.string.new_record), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            MenuButton(R.string.play_again) { if (ready) onReplay() }
            MenuButton(R.string.main_menu) { if (ready) onMenu() }
        }
    }
}

@Composable
private fun MenuButton(label: Int, modifier: Modifier = Modifier.width(160.dp), onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = pink, contentColor = Color.White),
        modifier = modifier
    ) {
        Text(
            stringResource(label), fontSize = 18.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, modifier = Modifier.padding(vertical = 8.dp)
        )
    }
}
