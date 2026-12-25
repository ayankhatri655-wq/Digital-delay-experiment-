package com.digitaldelay.max

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object GlobalAudioBooster {
    @Volatile var eqEnabled = true
    @Volatile var bassBoostEnabled = false
    @Volatile var bassBoostStrength = 0.75f
    @Volatile var loudnessEnabled = false
    @Volatile var loudnessStrength = 0.40f
    @Volatile var virtualizerEnabled = false
    @Volatile var virtualizerStrength = 0.70f
    @Volatile var volumeBooster = 1.0f // 0.0f..2.0f (100%..200%)
    @Volatile var activeExternalSessionId: Int = 0
    @Volatile var attachedPackageName: String = "Global Mix (Session 0)"

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudness: LoudnessEnhancer? = null
    private var virtualizer: Virtualizer? = null
    private var receiverRegistered = false

    val bandFreqLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    val bandGainsDb = FloatArray(10) { 0f }

    private val sessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
            val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "External Player"
            when (intent.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    if (sessionId > 0) {
                        activeExternalSessionId = sessionId
                        attachedPackageName = pkg
                        attachToSession(sessionId)
                    }
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    if (sessionId == activeExternalSessionId) {
                        activeExternalSessionId = 0
                        attachedPackageName = "Global Mix (Session 0)"
                        attachToSession(0)
                    }
                }
            }
        }
    }

    fun register(context: Context) {
        if (receiverRegistered) return
        try {
            val filter = IntentFilter().apply {
                addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.applicationContext.registerReceiver(sessionReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.applicationContext.registerReceiver(sessionReceiver, filter)
            }
            receiverRegistered = true
        } catch (_: Throwable) {}
        attachToSession(activeExternalSessionId)
    }

    fun attachToSession(sessionId: Int) {
        releaseEffects()
        try {
            equalizer = Equalizer(0, sessionId).apply { enabled = eqEnabled && EngineHolder.appMasterEnabled }
        } catch (_: Throwable) { equalizer = null }
        try {
            bassBoost = BassBoost(0, sessionId).apply { enabled = bassBoostEnabled && EngineHolder.appMasterEnabled }
        } catch (_: Throwable) { bassBoost = null }
        try {
            loudness = LoudnessEnhancer(sessionId).apply { enabled = loudnessEnabled && EngineHolder.appMasterEnabled }
        } catch (_: Throwable) { loudness = null }
        try {
            virtualizer = Virtualizer(0, sessionId).apply { enabled = virtualizerEnabled && EngineHolder.appMasterEnabled }
        } catch (_: Throwable) { virtualizer = null }
        applyAll()
    }

    fun applyAll() {
        val master = EngineHolder.appMasterEnabled
        try {
            equalizer?.let { eq ->
                eq.enabled = master && eqEnabled
                val bands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toFloat()
                val maxMb = range[1].toFloat()
                for (b in 0 until bands) {
                    val mappedIdx = ((b.toFloat() / bands.coerceAtLeast(1)) * 9f).roundToInt().coerceIn(0, 9)
                    val db = bandGainsDb[mappedIdx]
                    val mb = (db * 100f).coerceIn(minMb, maxMb).toInt().toShort()
                    eq.setBandLevel(b.toShort(), mb)
                }
            }
        } catch (_: Throwable) {}

        try {
            bassBoost?.let { bb ->
                bb.enabled = master && bassBoostEnabled
                if (bb.strengthSupported) {
                    bb.setStrength((bassBoostStrength * 1000f).toInt().coerceIn(0, 1000).toShort())
                }
            }
        } catch (_: Throwable) {}

        try {
            loudness?.let { le ->
                le.enabled = master && loudnessEnabled
                val gainMb = ((loudnessStrength * 1500f) + ((volumeBooster - 1f).coerceAtLeast(0f) * 1500f))
                    .toInt().coerceIn(0, 3000)
                le.setTargetGain(gainMb)
            }
        } catch (_: Throwable) {}

        try {
            virtualizer?.let { vz ->
                vz.enabled = master && virtualizerEnabled
                if (vz.strengthSupported) {
                    vz.setStrength((virtualizerStrength * 1000f).toInt().coerceIn(0, 1000).toShort())
                }
            }
        } catch (_: Throwable) {}
    }

    private fun releaseEffects() {
        try { equalizer?.release() } catch (_: Throwable) {}
        try { bassBoost?.release() } catch (_: Throwable) {}
        try { loudness?.release() } catch (_: Throwable) {}
        try { virtualizer?.release() } catch (_: Throwable) {}
        equalizer = null; bassBoost = null; loudness = null; virtualizer = null
    }
}

private val EQ_PRESETS: List<Pair<String, List<Float>>> = listOf(
    "Custom" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    "Vocal / Naat" to listOf(-2f, 0f, 1.5f, 3f, 4f, 5f, 4f, 2f, 3f, 2f),
    "Bass Boost" to listOf(8f, 7f, 5f, 2f, 0f, 0f, 1f, 2f, 2f, 1f),
    "Studio" to listOf(4f, 3f, 0f, -1f, 2f, 4f, 3f, 1f, 5f, 4f),
    "Rock" to listOf(6f, 4f, -3f, -2f, 1f, 4f, 5f, 6f, 5f, 4f),
    "Flat" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
)

@Composable
fun ColumnScope.EqualizerDrawer(
    engine: DigitalDelayEngine,
    appMasterOn: Boolean,
    onAppMasterChange: (Boolean) -> Unit,
    backgroundModeOn: Boolean,
    onBackgroundModeChange: (Boolean) -> Unit,
    eqBands: MutableList<Float>,
    eqEnabled: Boolean,
    onEqEnabledChange: (Boolean) -> Unit,
    bassBoostOn: Boolean,
    onBassBoostOnChange: (Boolean) -> Unit,
    bassStrength: Float,
    onBassStrengthChange: (Float) -> Unit,
    loudnessOn: Boolean,
    onLoudnessOnChange: (Boolean) -> Unit,
    loudnessStrength: Float,
    onLoudnessStrengthChange: (Float) -> Unit,
    virtualizerOn: Boolean,
    onVirtualizerOnChange: (Boolean) -> Unit,
    virtualizerStrength: Float,
    onVirtualizerStrengthChange: (Float) -> Unit,
    volumeBoost: Float,
    onVolumeBoostChange: (Float) -> Unit,
    onClose: () -> Unit
) {
    var selectedPreset by remember { mutableStateOf("Custom") }
    val coralRed = Color(0xFFEF4444)

    DrawerHeader("Equalizer", "10-BAND EQ, BASS, LOUDNESS & VOLUME BOOSTER", onClose)
    Spacer(Modifier.height(8.dp))

    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Master Full App & Background FX Quick Switches
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⚡ MASTER & BACKGROUND FX", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF2554C7))
                Text(
                    GlobalAudioBooster.attachedPackageName,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF059669)
                )
            }
            SwitchSettingRow(
                title = "Full App Audio Engine",
                subtitle = "Master ON/OFF switch for all audio & booster FX",
                checked = appMasterOn,
                onCheckedChange = onAppMasterChange
            )
            SwitchSettingRow(
                title = "Background FX",
                subtitle = "Keep EQ, Bass Boost & Delay running in background",
                checked = backgroundModeOn,
                onCheckedChange = onBackgroundModeChange
            )
        }

        // 10-Band Curve Equalizer Card (Matching Reference Design)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Equalizer", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Switch(
                    checked = eqEnabled,
                    onCheckedChange = onEqEnabledChange,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = coralRed)
                )
            }

            Spacer(Modifier.height(6.dp))

            // dB values row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                eqBands.forEach { db ->
                    Text(
                        text = "${if (db > 0.05f) "+" else ""}${String.format("%.1f", db)}",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF475569),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Interactive 10-band curve + vertical bars
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val x = change.position.x.coerceIn(0f, size.width.toFloat())
                            val y = change.position.y.coerceIn(0f, size.height.toFloat())
                            val bandIdx = ((x / size.width.toFloat()) * 10f).toInt().coerceIn(0, 9)
                            val gainDb = (1f - (y / size.height.toFloat())) * 30f - 15f
                            val clamped = gainDb.coerceIn(-15f, 15f)
                            eqBands[bandIdx] = clamped
                            selectedPreset = "Custom"
                            GlobalAudioBooster.bandGainsDb[bandIdx] = clamped
                            GlobalAudioBooster.applyAll()
                            engine.setEqBand((bandIdx / 2).coerceIn(0, 4), clamped.coerceIn(-12f, 12f))
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val pts = eqBands.mapIndexed { idx, db ->
                        val cx = (idx + 0.5f) / 10f * w
                        val norm = ((db + 15f) / 30f).coerceIn(0f, 1f)
                        val cy = h * (1f - norm)
                        Offset(cx, cy)
                    }

                    // Draw vertical track lines & active stems
                    pts.forEach { p ->
                        drawLine(Color(0xFFE2E8F0), Offset(p.x, 0f), Offset(p.x, h), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(coralRed.copy(alpha = 0.75f), Offset(p.x, h), p, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    }

                    // Smooth curve path + gradient fill
                    if (pts.size >= 2) {
                        val curvePath = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            for (i in 0 until pts.size - 1) {
                                val midX = (pts[i].x + pts[i + 1].x) / 2f
                                cubicTo(midX, pts[i].y, midX, pts[i + 1].y, pts[i + 1].x, pts[i + 1].y)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(curvePath)
                            lineTo(pts.last().x, h)
                            lineTo(pts.first().x, h)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(listOf(coralRed.copy(alpha = 0.35f), Color.Transparent))
                        )
                        drawPath(
                            path = curvePath,
                            color = coralRed,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    pts.forEach { p ->
                        drawCircle(Color.White, radius = 5.5.dp.toPx(), center = p)
                        drawCircle(coralRed, radius = 4.dp.toPx(), center = p)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Frequency labels row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                GlobalAudioBooster.bandFreqLabels.forEach { freq ->
                    Text(
                        text = freq,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Presets row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Presets:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                EQ_PRESETS.forEach { (name, values) ->
                    val sel = selectedPreset == name
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) coralRed else Color(0xFFF1F5F9))
                            .clickable {
                                selectedPreset = name
                                if (name != "Custom") {
                                    values.forEachIndexed { idx, v ->
                                        eqBands[idx] = v
                                        GlobalAudioBooster.bandGainsDb[idx] = v
                                    }
                                    for (b in 0..4) {
                                        engine.setEqBand(b, values[b * 2].coerceIn(-12f, 12f))
                                    }
                                    GlobalAudioBooster.applyAll()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else Color(0xFF334155))
                    }
                }
            }
        }

        // 3 Rotary Dial Cards: Bass Boost, Loudness, Virtualizer
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EqArcDialCard(
                title = "Bass Boost",
                value = bassStrength,
                enabled = bassBoostOn,
                accent = coralRed,
                onValueChange = onBassStrengthChange,
                onToggle = onBassBoostOnChange,
                modifier = Modifier.weight(1f)
            )
            EqArcDialCard(
                title = "Loudness",
                value = loudnessStrength,
                enabled = loudnessOn,
                accent = coralRed,
                onValueChange = onLoudnessStrengthChange,
                onToggle = onLoudnessOnChange,
                modifier = Modifier.weight(1f)
            )
            EqArcDialCard(
                title = "Virtualizer",
                value = virtualizerStrength,
                enabled = virtualizerOn,
                accent = coralRed,
                onValueChange = onVirtualizerStrengthChange,
                onToggle = onVirtualizerOnChange,
                modifier = Modifier.weight(1f)
            )
        }

        // Volume Booster Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .padding(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Volume Booster", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text("${(volumeBoost * 100).roundToInt()}%", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, color = coralRed)
            }
            Slider(
                value = volumeBoost,
                onValueChange = onVolumeBoostChange,
                valueRange = 0f..2f,
                colors = SliderDefaults.colors(thumbColor = coralRed, activeTrackColor = coralRed)
            )
        }
    }
}

@Composable
fun EqArcDialCard(
    title: String,
    value: Float,
    enabled: Boolean,
    accent: Color,
    onValueChange: (Float) -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    val latest by rememberUpdatedState(clamped)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val delta = (-drag.y + drag.x * 0.4f) / 200f
                        onValueChange((latest + delta).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 4.dp.toPx()
                val inset = 6.dp.toPx()
                drawArc(
                    color = Color(0xFFE2E8F0),
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = if (enabled) accent else Color(0xFF94A3B8),
                    startAngle = 140f,
                    sweepAngle = 260f * clamped,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                val rad = Math.toRadians((140f + 260f * clamped).toDouble())
                val r = (size.minDimension - inset * 2) / 2f
                drawCircle(
                    color = if (enabled) accent else Color(0xFF64748B),
                    radius = 5.dp.toPx(),
                    center = Offset(center.x + (r * cos(rad)).toFloat(), center.y + (r * sin(rad)).toFloat())
                )
            }
            Text("${(clamped * 100).roundToInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
        }
        Spacer(Modifier.height(4.dp))
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent)
        )
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A), maxLines = 1)
    }
}
