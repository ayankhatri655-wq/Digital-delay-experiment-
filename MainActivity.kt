package com.digitaldelay.max

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.*
import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread
import kotlin.math.cos
import kotlin.math.sin

data class DelayPreset(
    val id: Int,
    val category: String,
    val name: String,
    val modeIdx: Int,
    val level: Float,
    val feedback: Float,
    val time: Float,
    val pingPong: Boolean
)

data class ChassisTheme(
    val name: String,
    val chassisBg: Color,
    val chassisBorder: Color,
    val deckBg: Color,
    val accent: Color,
    val knobColor: Color
)

val CHASSIS_THEMES = listOf(
    ChassisTheme("Classic Cream", Color(0xFFF3EFE2), Color(0xFFD6CEBA), Color(0xFF141417), Color(0xFF2554C7), Color(0xFF7488CC)),
    ChassisTheme("Emerald Gold", Color(0xFF136F4A), Color(0xFF0D4F34), Color(0xFF111614), Color(0xFFD97706), Color(0xFFFBBF24)),
    ChassisTheme("Midnight Black", Color(0xFF181A20), Color(0xFF2E323D), Color(0xFF0D0E12), Color(0xFF0284C7), Color(0xFF38BDF8)),
    ChassisTheme("Ivory Silver", Color(0xFFF4F5F7), Color(0xFFCBD5E1), Color(0xFF18181B), Color(0xFF334155), Color(0xFFCBD5E1))
)

val DELAY_MODES = listOf(
    "50ms" to 50f,
    "200ms" to 200f,
    "800ms" to 800f,
    "3200ms" to 3200f,
    "MOD" to 800f,
    "ANALOG" to 650f
)

val PRO_PRESETS = listOf(
    DelayPreset(1, "Naat", "Mehfil-e-Milad Hall", 2, 0.55f, 0.50f, 0.42f, true),
    DelayPreset(2, "Naat", "Madinah Munawarah Dome", 2, 0.65f, 0.62f, 0.60f, true),
    DelayPreset(3, "Naat", "Soft Hamd & Durood", 2, 0.48f, 0.42f, 0.38f, false),
    DelayPreset(4, "Naat", "Warm Naat Khawan", 5, 0.52f, 0.48f, 0.44f, false),
    DelayPreset(5, "Naat", "Grand Masjid Echo", 2, 0.68f, 0.65f, 0.65f, true),
    DelayPreset(6, "Naat", "Crisp Studio Mic", 1, 0.42f, 0.34f, 0.55f, false),
    DelayPreset(7, "Qasida", "Qasida Burda Grand", 2, 0.60f, 0.56f, 0.50f, true),
    DelayPreset(8, "Qasida", "Rhythmic Sufi Qawwali", 5, 0.54f, 0.46f, 0.36f, true),
    DelayPreset(9, "Studio FX", "Studio Vocal Doubler", 0, 0.45f, 0.18f, 0.60f, false),
    DelayPreset(10, "Studio FX", "Warm Analog BBD", 5, 0.50f, 0.55f, 0.42f, true),
    DelayPreset(11, "Studio FX", "Reggae Dub Master", 2, 0.70f, 0.82f, 0.52f, true),
    DelayPreset(12, "Studio FX", "Dreamy Mod Chorus", 4, 0.60f, 0.50f, 0.50f, true)
)

class DigitalDelayEngine {
    @Volatile var isRunning = false
    @Volatile var isBypassed = true
    @Volatile var echoLevel = 0.50f
    @Volatile var feedback = 0.45f
    @Volatile var delayMs = 412f
    @Volatile var analogTone = false
    @Volatile var modTone = false
    @Volatile var holdLoop = false
    @Volatile var pingPong = false

    private val sampleRate = 48000
    private val maxDelaySamples = sampleRate * 4
    private val bufferL = FloatArray(maxDelaySamples)
    private val bufferR = FloatArray(maxDelaySamples)
    private var writeIndex = 0
    private var lowPassL = 0f
    private var lowPassR = 0f
    private var lfoPhase = 0.0

    @SuppressLint("MissingPermission")
    fun start() {
        if (isRunning) return
        isRunning = true

        thread(start = true, name = "DSP-Audio-Thread") {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

            val minRecBuf = AudioRecord.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            val minPlayBuf = AudioTrack.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT
            )

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minRecBuf.coerceAtLeast(1024)
            )

            val player = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minPlayBuf.coerceAtLeast(2048))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()

            val inBuf = ShortArray(256)
            val outBuf = ShortArray(512)
            recorder.startRecording()
            player.play()

            while (isRunning) {
                val readCount = recorder.read(inBuf, 0, inBuf.size)
                if (readCount > 0) {
                    for (i in 0 until readCount) {
                        val dry = inBuf[i] / 32768f

                        var modOffset = 0f
                        if (modTone) {
                            lfoPhase += 2.0 * Math.PI * 1.6 / sampleRate
                            if (lfoPhase > 2.0 * Math.PI) lfoPhase -= 2.0 * Math.PI
                            modOffset = (sin(lfoPhase) * 3.5).toFloat()
                        }

                        val delaySamples = (((delayMs + modOffset) / 1000f) * sampleRate)
                            .toInt().coerceIn(1, maxDelaySamples - 1)

                        var readIdx = writeIndex - delaySamples
                        if (readIdx < 0) readIdx += maxDelaySamples

                        var dL = bufferL[readIdx]
                        var dR = bufferR[readIdx]

                        if (analogTone) {
                            lowPassL += 0.24f * (dL - lowPassL)
                            lowPassR += 0.24f * (dR - lowPassR)
                            dL = lowPassL
                            dR = lowPassR
                        }

                        val fb = if (holdLoop) 0.97f else (feedback * 0.88f)
                        if (pingPong) {
                            bufferL[writeIndex] = (dry + dR * fb).coerceIn(-0.98f, 0.98f)
                            bufferR[writeIndex] = (dL * fb).coerceIn(-0.98f, 0.98f)
                        } else {
                            val nextSample = (dry + dL * fb).coerceIn(-0.98f, 0.98f)
                            bufferL[writeIndex] = nextSample
                            bufferR[writeIndex] = nextSample
                        }

                        writeIndex = (writeIndex + 1) % maxDelaySamples

                        val outL = if (isBypassed) dry else (dry + dL * echoLevel).coerceIn(-1f, 1f)
                        val outR = if (isBypassed) dry else (dry + dR * echoLevel).coerceIn(-1f, 1f)

                        outBuf[i * 2] = (outL * 32767f).toInt().toShort()
                        outBuf[i * 2 + 1] = (outR * 32767f).toInt().toShort()
                    }
                    player.write(outBuf, 0, readCount * 2)
                }
            }

            recorder.stop()
            recorder.release()
            player.stop()
            player.release()
        }
    }

    fun stop() {
        isRunning = false
    }
}

class MainActivity : ComponentActivity() {
    private val dspEngine = DigitalDelayEngine()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DigitalDelayMaxScreen(dspEngine)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        dspEngine.stop()
    }
}

@Composable
fun DigitalDelayMaxScreen(engine: DigitalDelayEngine) {
    val context = LocalContext.current
    var micOn by remember { mutableStateOf(false) }
    var isBypassed by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var pingPong by remember { mutableStateOf(false) }
    var holdLoop by remember { mutableStateOf(false) }
    var urduMode by remember { mutableStateOf(false) }

    var level by remember { mutableFloatStateOf(0.50f) }
    var feedback by remember { mutableFloatStateOf(0.45f) }
    var timeNorm by remember { mutableFloatStateOf(0.50f) }
    var modeIdx by remember { mutableIntStateOf(2) }
    var themeIdx by remember { mutableIntStateOf(0) }

    var showPresets by remember { mutableStateOf(false) }
    var showThemes by remember { mutableStateOf(false) }
    var editingKnobLabel by remember { mutableStateOf<String?>(null) }
    var editingKnobText by remember { mutableStateOf("") }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val theme = CHASSIS_THEMES[themeIdx]
    val modeName = DELAY_MODES[modeIdx].first
    val maxMs = DELAY_MODES[modeIdx].second
    val activeMs = (25f + timeNorm * (maxMs - 25f)).toInt()
    val bpm = (60000 / activeMs.coerceAtLeast(30)).coerceIn(20, 999)

    LaunchedEffect(level, feedback, timeNorm, modeIdx, isBypassed, pingPong, holdLoop) {
        engine.echoLevel = level
        engine.feedback = feedback
        engine.delayMs = activeMs.toFloat()
        engine.isBypassed = isBypassed
        engine.pingPong = pingPong
        engine.holdLoop = holdLoop
        engine.analogTone = (modeName == "ANALOG")
        engine.modTone = (modeName == "MOD")
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micOn = true
            isBypassed = false
            engine.start()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090B))
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(32.dp))
                .background(theme.chassisBg)
                .border(3.dp, theme.chassisBorder, RoundedCornerShape(32.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(theme.deckBg)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("IN ●●●", color = Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (isBypassed) Color(0xFF7F1D1D) else Color(0xFF22C55E))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("CHECK", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("OUT ●●●", color = Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProRotaryKnob(
                        label = if (urduMode) "گونج" else "E.LEVEL",
                        value = level,
                        knobColor = theme.knobColor,
                        arcColor = Color(0xFF38BDF8),
                        locked = isLocked,
                        onValueChange = { level = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editingKnobLabel = "E.LEVEL"
                                editingKnobText = String.format("%.1f", level * 10f)
                            }
                        }
                    )
                    ProRotaryKnob(
                        label = if (urduMode) "تکرار" else "FEEDBACK",
                        value = feedback,
                        knobColor = theme.knobColor,
                        arcColor = Color(0xFF34D399),
                        locked = isLocked,
                        onValueChange = { feedback = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editingKnobLabel = "FEEDBACK"
                                editingKnobText = String.format("%.1f", feedback * 10f)
                            }
                        }
                    )
                    ProRotaryKnob(
                        label = if (urduMode) "وقفہ" else "TIME",
                        value = timeNorm,
                        knobColor = theme.knobColor,
                        arcColor = Color(0xFFFBBF24),
                        locked = isLocked,
                        onValueChange = { timeNorm = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editingKnobLabel = "TIME"
                                editingKnobText = String.format("%.1f", timeNorm * 10f)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("TAP: SET", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("($bpm BPM)", color = Color(0xFF38BDF8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(theme.knobColor)
                                .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                                .clickable { if (!isLocked) modeIdx = (modeIdx + 1) % DELAY_MODES.size },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(modeName, color = Color(0xFF0F172A), fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("${activeMs}ms", color = Color(0xFF38BDF8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text("HOLD: LOOP", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(if (holdLoop) "HOLDING" else "READY", color = Color(0xFF34D399), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TactilePillButton("TAP ($bpm)", theme.accent) {
                        val now = System.currentTimeMillis()
                        if (lastTapMs > 0 && (now - lastTapMs) in 50..2500) {
                            val interval = (now - lastTapMs).toFloat().coerceIn(25f, maxMs)
                            timeNorm = ((interval - 25f) / (maxMs - 25f)).coerceIn(0f, 1f)
                        }
                        lastTapMs = now
                    }
                    TactilePillButton(if (pingPong) "L ↔ R: ON" else "L ↔ R: OFF", theme.accent) {
                        pingPong = !pingPong
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TactilePillButton(if (holdLoop) "LOOP: ON" else "LOOP", theme.accent) {
                        holdLoop = !holdLoop
                    }
                    TactilePillButton("↻ RESET", theme.accent) {
                        isLocked = false; holdLoop = false; pingPong = false
                        modeIdx = 2; level = 0.50f; feedback = 0.45f; timeNorm = 0.50f
                    }
                    TactilePillButton(if (urduMode) "UR" else "EN", theme.accent) {
                        urduMode = !urduMode
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Digital Delay MAX",
                    color = theme.accent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (!micOn) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    micOn = true
                                    isBypassed = false
                                    engine.start()
                       }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090B))
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(32.dp))
                .background(theme.chassisBg)
                .border(3.dp, theme.chassisBorder, RoundedCornerShape(32.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(theme.deckBg)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("IN ●●●", color = Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (isBypassed) Color(0xFF7F1D1D) else Color(0xFF22C55E))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("CHECK", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("OUT ●●●", color = Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProRotaryKnob(
                        label = if (urduMode) "گونج" else "E.LEVEL",
                        value = level,
                        knobColor = theme.knobColor,
                        arcColor = Color(0xFF38BDF8),
                        locked = isLocked,
                        onValueChange = { level = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editingKnobLabel = "E.LEVEL"
                                editingKnobText = String.format("%.1f", level * 10f)
                            }
                        }
                    )
                    ProRotaryKnob(
                        label = if (urduMode) "تکرار" else "FEEDBACK",
                        value = feedback,
                        knobColor = theme.knobColor,
                        arcColor = Color(0xFF34D399),
                        locked = isLocked,
                        onValueChange = { feedback = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editingKnobLabel = "FEEDBACK"
                                editingKnobText = String.format("%.1f", feedback * 10f)
                            }
                        }
                    )
                    ProRotaryKnob(
                        label = if (urduMode) "وقفہ" else "TIME",
                        value = timeNorm,
                        knobColor = theme.knobColor,
                        arcColor = Color(0xFFFBBF24),
                        locked = isLocked,
                        onValueChange = { timeNorm = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editingKnobLabel = "TIME"
                                editingKnobText = String.format("%.1f", timeNorm * 10f)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("TAP: SET", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("($bpm BPM)", color = Color(0xFF38BDF8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(theme.knobColor)
                                .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                                .clickable { if (!isLocked) modeIdx = (modeIdx + 1) % DELAY_MODES.size },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(modeName, color = Color(0xFF0F172A), fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("${activeMs}ms", color = Color(0xFF38BDF8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text("HOLD: LOOP", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(if (holdLoop) "HOLDING" else "READY", color = Color(0xFF34D399), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TactilePillButton("TAP ($bpm)", theme.accent) {
                        val now = System.currentTimeMillis()
                        if (lastTapMs > 0 && (now - lastTapMs) in 50..2500) {
                            val interval = (now - lastTapMs).toFloat().coerceIn(25f, maxMs)
                            timeNorm = ((interval - 25f) / (maxMs - 25f)).coerceIn(0f, 1f)
                        }
                        lastTapMs = now
                    }
                    TactilePillButton(if (pingPong) "L ↔ R: ON" else "L ↔ R: OFF", theme.accent) {
                        pingPong = !pingPong
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TactilePillButton(if (holdLoop) "LOOP: ON" else "LOOP", theme.accent) {
                        holdLoop = !holdLoop
                    }
                    TactilePillButton("↻ RESET", theme.accent) {
                        isLocked = false; holdLoop = false; pingPong = false
                        modeIdx = 2; level = 0.50f; feedback = 0.45f; timeNorm = 0.50f
                    }
                    TactilePillButton(if (urduMode) "UR" else "EN", theme.accent) {
                        urduMode = !urduMode
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Digital Delay MAX",
                    color = theme.accent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (!micOn) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    micOn = true
                                    isBypassed = false
                                    engine.start()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            } else {
                                micOn = false
                                engine.stop()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (micOn) Color(0xFF10B981) else Color(0xFFE11D48)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (micOn) "MIC: ON" else "MIC: OFF",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }

                    TactilePillButton("FX", theme.accent) { showPresets = true }
                    TactilePillButton(if (isLocked) "🔒 LOCKED" else "🔓 LOCK", theme.accent) {
                        isLocked = !isLocked
                    }
                    TactilePillButton("🎨", theme.accent) { showThemes = true }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF18181B))
                    .border(2.dp, Color(0xFF3F3F46), RoundedCornerShape(18.dp))
                    .clickable {
                        if (!micOn) {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                micOn = true
                                isBypassed = false
                                engine.start()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        } else {
                            isBypassed = !isBypassed
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isBypassed) Color(0xFFEF4444) else Color(0xFF22C55E))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isBypassed) "BYPASS OFF" else "EFFECT ON",
                        color = if (isBypassed) Color(0xFFD4D4D8) else Color(0xFF4ADE80),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (showPresets) {
            AlertDialog(
                onDismissRequest = { showPresets = false },
                title = { Text("Naat, Qasida & Studio FX Presets", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PRO_PRESETS.forEach { p ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        modeIdx = p.modeIdx
                                        level = p.level
                                        feedback = p.feedback
                                        timeNorm = p.time
                                        pingPong = p.pingPong
                                        isBypassed = false
                                        showPresets = false
                                    }
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("${p.id}. ${p.name}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        "${p.category} • E.LVL ${String.format("%.1f", p.level*10)} • FB ${String.format("%.1f", p.feedback*10)} • TIME ${String.format("%.1f", p.time*10)}",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPresets = false }) { Text("Close") }
                }
            )
        }

        if (showThemes) {
            AlertDialog(
                onDismissRequest = { showThemes = false },
                title = { Text("4 Custom Chassis Finishes", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CHASSIS_THEMES.forEachIndexed { index, t ->
                            Button(
                                onClick = { themeIdx = index; showThemes = false },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = t.accent)
                            ) {
                                Text(t.name, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showThemes = false }) { Text("Close") }
                }
            )
        }

        if (editingKnobLabel != null) {
            AlertDialog(
                onDismissRequest = { editingKnobLabel = null },
                title = { Text("Set $editingKnobLabel (0.0 – 10.0)", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = editingKnobText,
                        onValueChange = { editingKnobText = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val parsed = editingKnobText.toFloatOrNull()?.coerceIn(0f, 10f)
                        if (parsed != null) {
                            when (editingKnobLabel) {
                                "E.LEVEL" -> level = parsed / 10f
                                "FEEDBACK" -> feedback = parsed / 10f
                                "TIME" -> timeNorm = parsed / 10f
                            }
                        }
                        editingKnobLabel = null
                    }) { Text("Apply") }
                },
                dismissButton = {
                    TextButton(onClick = { editingKnobLabel = null }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
fun ProRotaryKnob(
    label: String,
    value: Float,
    knobColor: Color,
    arcColor: Color,
    locked: Boolean,
    onValueChange: (Float) -> Unit,
    onTapNumber: () -> Unit
) {
    val clamped = value.coerceIn(0f, 1f)
    val latestVal by rememberUpdatedState(clamped)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color(0xFFE2E8F0), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(72.dp)
                .pointerInput(locked) {
                    if (!locked) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = (-dragAmount.y + dragAmount.x * 0.4f) / 420f
                            onValueChange((latestVal + delta).coerceIn(0f, 1f))
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 4.dp.toPx()
                drawArc(
                    color = Color(0xFF1E293B),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(stroke, stroke),
                    size = Size(size.width - stroke * 2, size.height - stroke * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = arcColor,
                    startAngle = 135f,
                    sweepAngle = 270f * clamped,
                    useCenter = false,
                    topLeft = Offset(stroke, stroke),
                    size = Size(size.width - stroke * 2, size.height - stroke * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(knobColor),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val angleRad = Math.toRadians((135f + clamped * 270f).toDouble())
                    val rOuter = size.minDimension * 0.42f
                    val rInner = size.minDimension * 0.12f
                    drawLine(
                        color = Color.White,
                        start = Offset(center.x + (rInner * cos(angleRad)).toFloat(), center.y + (rInner * sin(angleRad)).toFloat()),
                        end = Offset(center.x + (rOuter * cos(angleRad)).toFloat(), center.y + (rOuter * sin(angleRad)).toFloat()),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .clickable { onTapNumber() }
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                String.format("%.1f", clamped * 10f),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun TactilePillButton(text: String, bgColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
    }
}
// === END OF FILE ===
```