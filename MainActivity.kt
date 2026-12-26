package com.digitaldelay.max

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Process
import android.os.StrictMode
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.bgs.updater.AppUpdateManager
import com.bgs.updater.UpdateConfig
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.*

data class DelayPreset(
    val id: Int,
    val category: String,
    val modeName: String,
    val name: String,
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
    val textMain: Color,
    val accentBlue: Color,
    val knobTop: Color,
    val knobEdge: Color
)

enum class KnobStyleOption(val label: String) {
    NORMAL("Normal"),
    PREMIUM("Premium"),
    ULTRA_PREMIUM("Ultra Premium")
}

data class SavedRecordingItem(
    val name: String,
    val uri: Uri,
    val file: File?,
    val sizeBytes: Long,
    val dateModifiedMs: Long
)

data class KnobSizeOption(val label: String, val outerDp: Dp, val capDp: Dp, val modeDp: Dp)

data class ButtonSizeOption(
    val label: String,
    val btnWidth: Dp,
    val btnHeight: Dp,
    val btnText: TextUnit,
    val pillPadH: Dp,
    val pillPadV: Dp,
    val pedalHeight: Dp
)

val CHASSIS_THEMES = listOf(
    ChassisTheme("Classic Cream", Color(0xFFF3EFE2), Color(0xFFD6CEBA), Color(0xFF141417), Color(0xFF1E293B), Color(0xFF2554C7), Color(0xFF7488CC), Color(0xFF465899)),
    ChassisTheme("Emerald Gold", Color(0xFF136F4A), Color(0xFF0D4F34), Color(0xFF111614), Color(0xFFECFDF5), Color(0xFFD97706), Color(0xFFFBBF24), Color(0xFFB45309)),
    ChassisTheme("Midnight Black", Color(0xFF181A20), Color(0xFF2E323D), Color(0xFF0D0E12), Color(0xFFF8FAFC), Color(0xFF0284C7), Color(0xFF38BDF8), Color(0xFF0369A1)),
    ChassisTheme("Ivory Silver", Color(0xFFF4F5F7), Color(0xFFCBD5E1), Color(0xFF18181B), Color(0xFF0F172A), Color(0xFF334155), Color(0xFFCBD5E1), Color(0xFF64748B)),
    ChassisTheme("Royal Crimson", Color(0xFF7F1D1D), Color(0xFF450A0A), Color(0xFF140C0E), Color(0xFFFEF2F2), Color(0xFFF59E0B), Color(0xFFFCA5A5), Color(0xFFB91C1C)),
    ChassisTheme("Sapphire Studio", Color(0xFF1E3A8A), Color(0xFF172554), Color(0xFF0B1120), Color(0xFFEFF6FF), Color(0xFF38BDF8), Color(0xFF93C5FD), Color(0xFF1D4ED8)),
    ChassisTheme("Rose Champagne", Color(0xFFFCE7F3), Color(0xFFFBCFE8), Color(0xFF1C141A), Color(0xFF4C0519), Color(0xFFBE185D), Color(0xFFF472B6), Color(0xFF9D174D)),
    ChassisTheme("Desert Copper", Color(0xFF292524), Color(0xFF57534E), Color(0xFF12100E), Color(0xFFFAFAF9), Color(0xFFEA580C), Color(0xFFFB923C), Color(0xFF9A3412))
)

data class DelayModeSpec(val name: String, val maxMs: Float, val angleDeg: Float)

val DELAY_MODES = listOf(
    DelayModeSpec("50ms", 50f, -135f),
    DelayModeSpec("200ms", 200f, -85f),
    DelayModeSpec("800ms", 800f, -35f),
    DelayModeSpec("3200ms", 3200f, 25f),
    DelayModeSpec("MOD", 800f, 80f),
    DelayModeSpec("ANALOG", 650f, 135f)
)

val PRO_PRESETS = listOf(
    DelayPreset(1, "Naat", "800ms", "Mehfil-e-Milad Hall", 5.5f, 5.0f, 4.2f, true),
    DelayPreset(2, "Naat", "800ms", "Madinah Munawarah Dome", 6.5f, 6.2f, 6.0f, true),
    DelayPreset(3, "Naat", "800ms", "Soft Hamd & Durood", 4.8f, 4.2f, 3.8f, false),
    DelayPreset(4, "Naat", "ANALOG", "Warm Naat Khawan", 5.2f, 4.8f, 4.4f, false),
    DelayPreset(5, "Naat", "800ms", "Grand Masjid Echo", 6.8f, 6.5f, 6.5f, true),
    DelayPreset(6, "Naat", "200ms", "Crisp Studio Mic", 4.2f, 3.4f, 5.5f, false),
    DelayPreset(7, "Naat", "3200ms", "Deep Munajat Tail", 7.0f, 7.2f, 3.2f, true),
    DelayPreset(8, "Naat", "ANALOG", "Classic Tape Recitation", 5.6f, 5.2f, 4.6f, false),
    DelayPreset(9, "Naat", "800ms", "Haramain Courtyard", 6.2f, 5.8f, 5.4f, true),
    DelayPreset(10, "Naat", "200ms", "Clear Tajweed Vocal", 3.8f, 2.8f, 4.8f, false),
    DelayPreset(11, "Naat", "MOD", "Ethereal Salam Chorus", 5.8f, 5.5f, 4.9f, true),
    DelayPreset(12, "Qasida", "800ms", "Qasida Burda Grand", 6.0f, 5.6f, 5.0f, true),
    DelayPreset(13, "Qasida", "ANALOG", "Rhythmic Sufi Qawwali", 5.4f, 4.6f, 3.6f, true),
    DelayPreset(14, "Qasida", "200ms", "Solo Vocal Chants", 4.5f, 3.8f, 6.2f, false),
    DelayPreset(15, "Studio FX", "50ms", "Studio Vocal Doubler", 4.5f, 1.8f, 6.0f, false),
    DelayPreset(16, "Studio FX", "200ms", "Crisp Slapback Echo", 5.0f, 2.2f, 5.2f, false),
    DelayPreset(17, "Studio FX", "800ms", "Stereo Ping-Pong Lead", 5.5f, 5.0f, 4.5f, true),
    DelayPreset(18, "Studio FX", "3200ms", "Infinite Ambient Pad", 7.2f, 8.0f, 4.5f, true),
    DelayPreset(19, "Studio FX", "ANALOG", "Warm Analog BBD", 5.0f, 5.5f, 4.2f, true),
    DelayPreset(20, "Studio FX", "800ms", "Reggae Dub Master", 7.0f, 8.5f, 5.2f, true),
    DelayPreset(21, "Studio FX", "200ms", "Country Chicken Pick", 6.5f, 2.0f, 6.5f, true),
    DelayPreset(22, "Studio FX", "MOD", "Dreamy Mod Chorus", 6.0f, 5.0f, 5.0f, true)
)

class BiquadFilter {
    private var b0 = 1f; private var b1 = 0f; private var b2 = 0f
    private var a1 = 0f; private var a2 = 0f
    private var x1 = 0f; private var x2 = 0f
    private var y1 = 0f; private var y2 = 0f

    fun configurePeaking(sampleRate: Float, freq: Float, q: Float, gainDb: Float) {
        val a = 10.0.pow(gainDb / 40.0).toFloat()
        val w0 = (2.0 * Math.PI * freq / sampleRate).toFloat()
        val alpha = sin(w0) / (2f * q)
        val cosW0 = cos(w0)
        val a0 = 1f + alpha / a
        b0 = (1f + alpha * a) / a0
        b1 = (-2f * cosW0) / a0
        b2 = (1f - alpha * a) / a0
        a1 = (-2f * cosW0) / a0
        a2 = (1f - alpha / a) / a0
    }

    fun process(x: Float): Float {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1; x1 = x
        y2 = y1; y1 = y
        return y
    }
}

class DigitalDelayEngine {
    @Volatile var isEngineRunning = false
    @Volatile var micEnabled = false
    @Volatile var btMicEnabled = false
    @Volatile var isBypassed = true
    @Volatile var echoLevel = 0.50f
    @Volatile var feedback = 0.45f
    @Volatile var delayMs = 412f
    @Volatile var analogTone = false
    @Volatile var modTone = false
    @Volatile var holdLoop = false
    @Volatile var pingPong = false
    @Volatile var isRecordingWav = false

    @Volatile var micBoostDb = 0f
    @Volatile var outputBoostDb = 0f
    @Volatile var noiseGateEnabled = false
    @Volatile var compressorEnabled = true
    @Volatile var reverbEnabled = false

    @Volatile var filePcmFile: File? = null
    @Volatile var fileTotalSamples: Long = 0L
    @Volatile var isFilePlaying = false
    @Volatile var fileLoop = true
    @Volatile var fileVolume = 1.0f
    @Volatile var filePositionSamples: Long = 0L

    fun setLoadedPcmFile(newFile: File?, totalSamples: Long) {
        val old = filePcmFile
        filePcmFile = newFile
        fileTotalSamples = totalSamples.coerceAtLeast(0L)
        filePositionSamples = 0L
        if (old != null && old != newFile) {
            try { old.delete() } catch (_: Throwable) {}
        }
    }

    fun loadDemoPhrase(context: Context): Boolean {
        val samples = generateDemoNaatPhrase()
        val outFile = File(context.cacheDir, "decoded_demo_${System.currentTimeMillis()}.pcm")
        try {
            BufferedOutputStream(FileOutputStream(outFile), 16384).use { bos ->
                val bb = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                for (s in samples) {
                    bb.putShort((s.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                }
                bos.write(bb.array())
            }
            setLoadedPcmFile(outFile, samples.size.toLong())
            return true
        } catch (_: Throwable) {
            return false
        }
    }

    @Volatile var inputPeak = 0f
    @Volatile var outputPeak = 0f

    val sampleRate = 48000
    private val maxDelaySamples = sampleRate * 4
    private val bufferL = FloatArray(maxDelaySamples)
    private val bufferR = FloatArray(maxDelaySamples)
    private var writeIndex = 0
    private var lowPassL = 0f
    private var lowPassR = 0f
    private var lfoPhase = 0.0

    private val revComb1 = FloatArray(1557)
    private val revComb2 = FloatArray(1617)
    private val revComb3 = FloatArray(1491)
    private val revComb4 = FloatArray(1422)
    private var revCombIdx1 = 0
    private var revCombIdx2 = 0
    private var revCombIdx3 = 0
    private var revCombIdx4 = 0
    private val revAp1 = FloatArray(225)
    private val revAp2 = FloatArray(556)
    private var revApIdx1 = 0
    private var revApIdx2 = 0
    private var revDampL = 0f
    private var revDampR = 0f

    val eqGains = floatArrayOf(0f, -1f, 2f, 3f, 2f)
    private val eqFreqs = floatArrayOf(80f, 250f, 1000f, 4000f, 10000f)
    private val eqFilters = Array(5) { idx ->
        BiquadFilter().apply { configurePeaking(48000f, eqFreqs[idx], 1.1f, eqGains[idx]) }
    }

    private var recTempFile: File? = null
    private var recBufferedStream: BufferedOutputStream? = null
    private var recDataBytes: Long = 0L

    fun setEqBand(band: Int, gainDb: Float) {
        if (band in 0..4) {
            eqGains[band] = gainDb
            eqFilters[band].configurePeaking(sampleRate.toFloat(), eqFreqs[band], 1.1f, gainDb)
        }
    }

    fun startRecording(context: Context? = null) {
        try {
            val baseDir = context?.cacheDir ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val tmp = File(baseDir, "live_rec_${System.currentTimeMillis()}.pcm")
            recTempFile = tmp
            recBufferedStream = BufferedOutputStream(FileOutputStream(tmp), 16384)
            recDataBytes = 0L
            isRecordingWav = true
        } catch (_: Throwable) {
            recTempFile = null
            recBufferedStream = null
            isRecordingWav = false
        }
    }

    fun stopAndSaveRecording(context: Context): String? {
        isRecordingWav = false
        val stream = recBufferedStream
        val tmp = recTempFile
        recBufferedStream = null
        recTempFile = null
        try {
            stream?.flush()
            stream?.close()
        } catch (_: Throwable) {}
        if (tmp == null || !tmp.exists() || recDataBytes <= 0L) {
            try { tmp?.delete() } catch (_: Throwable) {}
            return null
        }
        val savedPath = writeWavFileFromPcmFile(
            context,
            "DigitalDelayMAX_Live_${System.currentTimeMillis()}.wav",
            tmp,
            recDataBytes.toInt().coerceAtLeast(0)
        )
        try { tmp.delete() } catch (_: Throwable) {}
        return savedPath
    }

    fun listSavedWavFiles(context: Context): List<SavedRecordingItem> {
        val list = mutableListOf<SavedRecordingItem>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val proj = arrayOf(
                    MediaStore.Downloads._ID,
                    MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE,
                    MediaStore.Downloads.DATE_MODIFIED
                )
                val sel = "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
                val args = arrayOf("DigitalDelayMAX_%.wav")
                context.contentResolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    proj, sel, args,
                    "${MediaStore.Downloads.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: continue
                        val uri = android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
                        list.add(
                            SavedRecordingItem(
                                name = name,
                                uri = uri,
                                file = null,
                                sizeBytes = cursor.getLong(sizeCol),
                                dateModifiedMs = cursor.getLong(dateCol) * 1000L
                            )
                        )
                    }
                }
            } catch (_: Throwable) {}
        }
        try {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                ?.listFiles { f -> f.isFile && f.name.startsWith("DigitalDelayMAX_") && f.name.endsWith(".wav") }
                ?.forEach { f ->
                    if (list.none { it.name == f.name }) {
                        list.add(SavedRecordingItem(f.name, Uri.fromFile(f), f, f.length(), f.lastModified()))
                    }
                }
        } catch (_: Throwable) {}
        try {
            context.getExternalFilesDir(null)
                ?.listFiles { f -> f.isFile && f.name.startsWith("DigitalDelayMAX_") && f.name.endsWith(".wav") }
                ?.forEach { f ->
                    if (list.none { it.name == f.name }) {
                        list.add(SavedRecordingItem(f.name, Uri.fromFile(f), f, f.length(), f.lastModified()))
                    }
                }
        } catch (_: Throwable) {}
        return list.sortedByDescending { it.dateModifiedMs }
    }

    fun deleteSavedRecording(context: Context, item: SavedRecordingItem): Boolean {
        return try {
            if (item.file != null && item.file.exists()) {
                item.file.delete()
            } else {
                context.contentResolver.delete(item.uri, null, null) > 0
            }
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun applyBluetoothScoRouting(context: Context, enableBt: Boolean) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (enableBt) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val btDevice = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                    if (btDevice != null) {
                        am.setCommunicationDevice(btDevice)
                    }
                }
                am.startBluetoothSco()
                am.isBluetoothScoOn = true
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                }
                am.isBluetoothScoOn = false
                am.stopBluetoothSco()
            }
        } catch (_: Throwable) {}
    }

    private fun createSafeAudioTrack(minPlayBuf: Int): AudioTrack? {
        val bufSize = minPlayBuf.coerceAtLeast(4096)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        try {
            val lowLat = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
            if (lowLat.state == AudioTrack.STATE_INITIALIZED) return lowLat
            lowLat.release()
        } catch (_: Throwable) {}

        return try {
            val standard = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            if (standard.state == AudioTrack.STATE_INITIALIZED) standard else null
        } catch (_: Throwable) {
            null
        }
    }

    @Synchronized
    @SuppressLint("MissingPermission")
    fun ensureStarted(context: Context) {
        if (isEngineRunning) return
        isEngineRunning = true

        thread(start = true, name = "Studio-DSP-Thread") {
            try {
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
                } catch (_: Throwable) {}

                val minRecBuf = AudioRecord.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)
                val minPlayBuf = AudioTrack.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                var recorder: AudioRecord? = null

                fun rebuildRecorder(useBt: Boolean): AudioRecord? {
                    val desiredSource = if (useBt) MediaRecorder.AudioSource.VOICE_COMMUNICATION else MediaRecorder.AudioSource.VOICE_RECOGNITION
                    return try {
                        val rec = AudioRecord(
                            desiredSource,
                            sampleRate,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            minRecBuf
                        )
                        if (rec.state == AudioRecord.STATE_INITIALIZED) rec else {
                            rec.release()
                            null
                        }
                    } catch (_: Throwable) {
                        null
                    }
                }

                val player = createSafeAudioTrack(minPlayBuf)
                if (player == null) {
                    isEngineRunning = false
                    return@thread
                }

                val frameSize = 256
                val micBuf = ShortArray(frameSize)
                val outBuf = ShortArray(frameSize * 2)
                val fileReadBytes = ByteArray(frameSize * 2)
                var openedPcmFile: File? = null
                var fileRaf: RandomAccessFile? = null
                var recActive = false
                var lastBtPref = btMicEnabled
                player.play()

                while (isEngineRunning) {
                    if (btMicEnabled != lastBtPref) {
                        lastBtPref = btMicEnabled
                        applyBluetoothScoRouting(context, btMicEnabled)
                        if (recActive) {
                            try { recorder?.stop() } catch (_: Throwable) {}
                            recActive = false
                        }
                        try { recorder?.release() } catch (_: Throwable) {}
                        recorder = null
                    }

                    if (micEnabled && !recActive) {
                        if (recorder == null) recorder = rebuildRecorder(btMicEnabled)
                        try {
                            recorder?.startRecording()
                            recActive = (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                        } catch (_: Throwable) {
                            recActive = false
                        }
                    } else if (!micEnabled && recActive) {
                        try { recorder?.stop() } catch (_: Throwable) {}
                        recActive = false
                    }

                    val targetPcm = filePcmFile
                    if (targetPcm != openedPcmFile) {
                        try { fileRaf?.close() } catch (_: Throwable) {}
                        fileRaf = null
                        openedPcmFile = targetPcm
                        if (targetPcm != null && targetPcm.exists()) {
                            try { fileRaf = RandomAccessFile(targetPcm, "r") } catch (_: Throwable) {}
                        }
                    }

                    val readCount = if (recActive && recorder != null) {
                        recorder.read(micBuf, 0, frameSize).coerceIn(0, frameSize)
                    } else {
                        frameSize
                    }

                    var fileChunkCount = 0
                    val totalFileSamp = fileTotalSamples
                    if (isFilePlaying && fileRaf != null && totalFileSamp > 0L && EngineHolder.appMasterEnabled) {
                        var pos = filePositionSamples
                        if (pos >= totalFileSamp) {
                            if (fileLoop) {
                                pos = 0L
                                filePositionSamples = 0L
                            } else {
                                isFilePlaying = false
                            }
                        }
                        if (isFilePlaying) {
                            val remain = (totalFileSamp - pos).coerceAtMost(readCount.toLong()).toInt()
                            if (remain > 0) {
                                try {
                                    fileRaf!!.seek(pos * 2L)
                                    val bytesRead = fileRaf!!.read(fileReadBytes, 0, remain * 2)
                                    if (bytesRead > 0) {
                                        fileChunkCount = bytesRead / 2
                                        filePositionSamples = pos + fileChunkCount
                                    }
                                } catch (_: Throwable) {}
                            }
                        }
                    }

                    var inMax = 0f
                    var outMax = 0f
                    val micLinearGain = 10.0.pow(micBoostDb / 20.0).toFloat()
                    val outLinearGain = 10.0.pow(outputBoostDb / 20.0).toFloat() * GlobalAudioBooster.volumeBooster
                    val masterActive = EngineHolder.appMasterEnabled

                    for (i in 0 until readCount) {
                        var dry = if (masterActive && recActive && i < micBuf.size) ((micBuf[i] / 32768f) * micLinearGain) else 0f

                        if (noiseGateEnabled && abs(dry) < 0.015f) {
                            dry = 0f
                        }

                        if (masterActive && i < fileChunkCount) {
                            val b0 = fileReadBytes[i * 2].toInt() and 0xFF
                            val b1 = fileReadBytes[i * 2 + 1].toInt()
                            val sampleF = ((b1 shl 8) or b0) / 32768f
                            dry += sampleF * fileVolume
                        }

                        for (b in 0..4) {
                            dry = eqFilters[b].process(dry)
                        }

                        if (compressorEnabled) {
                            dry = tanh(dry * 1.25f)
                        }
                        dry = dry.coerceIn(-1f, 1f)

                        val absDry = abs(dry)
                        if (absDry > inMax) inMax = absDry

                        var modOffset = 0f
                        if (modTone) {
                            lfoPhase += 2.0 * Math.PI * 1.6 / sampleRate
                            if (lfoPhase > 2.0 * Math.PI) lfoPhase -= 2.0 * Math.PI
                            modOffset = (sin(lfoPhase) * 3.5).toFloat()
                        }

                        val delaySamplesF = (((delayMs + modOffset) / 1000f) * sampleRate)
                            .coerceIn(1f, (maxDelaySamples - 2).toFloat())
                        val delayInt = delaySamplesF.toInt()
                        val frac = delaySamplesF - delayInt

                        var readIdx0 = writeIndex - delayInt
                        if (readIdx0 < 0) readIdx0 += maxDelaySamples
                        var readIdx1 = readIdx0 - 1
                        if (readIdx1 < 0) readIdx1 += maxDelaySamples

                        var dL = bufferL[readIdx0] * (1f - frac) + bufferL[readIdx1] * frac
                        var dR = bufferR[readIdx0] * (1f - frac) + bufferR[readIdx1] * frac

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

                        var outL = if (isBypassed) dry else (dry + dL * echoLevel)
                        var outR = if (isBypassed) dry else (dry + dR * echoLevel)

                        if (reverbEnabled && !isBypassed) {
                            val revIn = (outL + outR) * 0.25f
                            val c1 = revComb1[revCombIdx1]
                            val c2 = revComb2[revCombIdx2]
                            val c3 = revComb3[revCombIdx3]
                            val c4 = revComb4[revCombIdx4]
                            revDampL += 0.35f * ((c1 + c2) * 0.5f - revDampL)
                            revDampR += 0.35f * ((c3 + c4) * 0.5f - revDampR)
                            revComb1[revCombIdx1] = (revIn + c1 * 0.78f).coerceIn(-0.95f, 0.95f)
                            revComb2[revCombIdx2] = (revIn + c2 * 0.76f).coerceIn(-0.95f, 0.95f)
                            revComb3[revCombIdx3] = (revIn + c3 * 0.74f).coerceIn(-0.95f, 0.95f)
                            revComb4[revCombIdx4] = (revIn + c4 * 0.72f).coerceIn(-0.95f, 0.95f)
                            revCombIdx1 = (revCombIdx1 + 1) % revComb1.size
                            revCombIdx2 = (revCombIdx2 + 1) % revComb2.size
                            revCombIdx3 = (revCombIdx3 + 1) % revComb3.size
                            revCombIdx4 = (revCombIdx4 + 1) % revComb4.size

                            val combMixL = (c1 + c2 + revDampL) * 0.22f
                            val combMixR = (c3 + c4 + revDampR) * 0.22f
                            val ap1Out = revAp1[revApIdx1]
                            val ap1In = combMixL + ap1Out * 0.5f
                            revAp1[revApIdx1] = ap1In.coerceIn(-0.95f, 0.95f)
                            val diffusedL = ap1Out - ap1In * 0.5f
                            revApIdx1 = (revApIdx1 + 1) % revAp1.size

                            val ap2Out = revAp2[revApIdx2]
                            val ap2In = combMixR + ap2Out * 0.5f
                            revAp2[revApIdx2] = ap2In.coerceIn(-0.95f, 0.95f)
                            val diffusedR = ap2Out - ap2In * 0.5f
                            revApIdx2 = (revApIdx2 + 1) % revAp2.size

                            outL += diffusedL * 0.32f
                            outR += diffusedR * 0.32f
                        }

                        outL = (outL * outLinearGain).coerceIn(-1f, 1f)
                        outR = (outR * outLinearGain).coerceIn(-1f, 1f)

                        val absOut = max(abs(outL), abs(outR))
                        if (absOut > outMax) outMax = absOut

                        val sL = (outL * 32767f).toInt().toShort()
                        val sR = (outR * 32767f).toInt().toShort()
                        outBuf[i * 2] = sL
                        outBuf[i * 2 + 1] = sR

                        if (isRecordingWav) {
                            recBufferedStream?.let { bs ->
                                bs.write(sL.toInt() and 0xFF)
                                bs.write((sL.toInt() shr 8) and 0xFF)
                                bs.write(sR.toInt() and 0xFF)
                                bs.write((sR.toInt() shr 8) and 0xFF)
                                recDataBytes += 4L
                            }
                        }
                    }

                    inputPeak = inMax
                    outputPeak = outMax
                    if (readCount > 0) {
                        if (player.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            try { player.play() } catch (_: Throwable) {}
                        }
                        val written = player.write(outBuf, 0, readCount * 2)
                        if (written < 0) {
                            Thread.sleep(10)
                        }
                    } else {
                        Thread.sleep(5)
                    }
                }

                try {
                    fileRaf?.close()
                    if (recActive) recorder?.stop()
                    recorder?.release()
                    player.stop()
                    player.release()
                } catch (_: Throwable) {}
            } catch (_: Throwable) {
                isEngineRunning = false
            }
        }
    }

    fun renderFileWithEchoToWav(context: Context, onProgress: (Float) -> Unit = {}): String? {
        val srcFile = filePcmFile ?: return null
        val srcSamples = fileTotalSamples
        if (!srcFile.exists() || srcSamples <= 0L) return null

        val tailSamples = (sampleRate * 2.5f).toLong()
        val total = srcSamples + tailSamples
        val dBufL = FloatArray(maxDelaySamples)
        val dBufR = FloatArray(maxDelaySamples)
        var wIdx = 0
        var lpL = 0f; var lpR = 0f
        val delaySamp = ((delayMs / 1000f) * sampleRate).toInt().coerceIn(1, maxDelaySamples - 1)
        val fb = feedback * 0.88f
        val stepNotify = (total / 40L).coerceAtLeast(1024L)

        val tmpOutPcm = File(context.cacheDir, "render_echo_${System.currentTimeMillis()}.pcm")
        onProgress(0f)
        try {
            FileInputStream(srcFile).use { fis ->
                BufferedOutputStream(FileOutputStream(tmpOutPcm), 32768).use { bos ->
                    val inBuf = ByteArray(8192)
                    val outBuf = ByteArray(4)
                    var inPos = 0
                    var inBytes = 0
                    var i = 0L
                    while (i < total) {
                        var dry = 0f
                        if (i < srcSamples) {
                            if (inPos + 1 >= inBytes) {
                                inBytes = fis.read(inBuf)
                                inPos = 0
                            }
                            if (inPos + 1 < inBytes) {
                                val b0 = inBuf[inPos].toInt() and 0xFF
                                val b1 = inBuf[inPos + 1].toInt()
                                dry = (((b1 shl 8) or b0) / 32768f) * fileVolume
                                inPos += 2
                            }
                        }
                        var rIdx = wIdx - delaySamp
                        if (rIdx < 0) rIdx += maxDelaySamples
                        var dL = dBufL[rIdx]
                        var dR = dBufR[rIdx]
                        if (analogTone) {
                            lpL += 0.24f * (dL - lpL)
                            lpR += 0.24f * (dR - lpR)
                            dL = lpL; dR = lpR
                        }
                        if (pingPong) {
                            dBufL[wIdx] = (dry + dR * fb).coerceIn(-0.98f, 0.98f)
                            dBufR[wIdx] = (dL * fb).coerceIn(-0.98f, 0.98f)
                        } else {
                            val nxt = (dry + dL * fb).coerceIn(-0.98f, 0.98f)
                            dBufL[wIdx] = nxt; dBufR[wIdx] = nxt
                        }
                        wIdx = (wIdx + 1) % maxDelaySamples
                        val outL = (dry + dL * echoLevel).coerceIn(-1f, 1f)
                        val outR = (dry + dR * echoLevel).coerceIn(-1f, 1f)
                        val sL = (outL * 32767f).toInt().toShort()
                        val sR = (outR * 32767f).toInt().toShort()
                        outBuf[0] = (sL.toInt() and 0xFF).toByte()
                        outBuf[1] = ((sL.toInt() shr 8) and 0xFF).toByte()
                        outBuf[2] = (sR.toInt() and 0xFF).toByte()
                        outBuf[3] = ((sR.toInt() shr 8) and 0xFF).toByte()
                        bos.write(outBuf)
                        if (i % stepNotify == 0L) {
                            onProgress((i.toFloat() / total.toFloat()) * 0.92f)
                        }
                        i++
                    }
                }
            }
            val pcmByteSize = (total * 4L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val savedPath = writeWavFileFromPcmFile(
                context,
                "DigitalDelayMAX_Echo_${System.currentTimeMillis()}.wav",
                tmpOutPcm,
                pcmByteSize
            )
            onProgress(1f)
            return savedPath
        } catch (_: Throwable) {
            return null
        } finally {
            try { tmpOutPcm.delete() } catch (_: Throwable) {}
        }
    }

    private fun buildWavHeader(pcmByteSize: Int): ByteArray {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + pcmByteSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1)
        header.putShort(2)
        header.putInt(sampleRate)
        header.putInt(sampleRate * 4)
        header.putShort(4)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(pcmByteSize)
        return header.array()
    }

    private fun writeWavFileFromPcmFile(context: Context, fileName: String, pcmFile: File, pcmByteSize: Int): String? {
        val header = buildWavHeader(pcmByteSize)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(header)
                        FileInputStream(pcmFile).use { fis -> fis.copyTo(out, 32768) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    return "Downloads/$fileName"
                }
            } catch (_: Throwable) {}
        }
        fun copyInto(target: File): String? {
            FileOutputStream(target).use { fos ->
                fos.write(header)
                FileInputStream(pcmFile).use { fis -> fis.copyTo(fos, 32768) }
            }
            return target.absolutePath
        }
        return try {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            copyInto(File(dir, fileName))
        } catch (_: Throwable) {
            try {
                copyInto(File(context.getExternalFilesDir(null), fileName))
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun writeWavToDownloads(context: Context, fileName: String, pcmData: ByteArray): String? {
        val header = buildWavHeader(pcmData.size)
        return try {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { fos ->
                fos.write(header)
                fos.write(pcmData)
            }
            outFile.absolutePath
        } catch (_: Throwable) {
            try {
                val fallback = File(context.getExternalFilesDir(null), fileName)
                FileOutputStream(fallback).use { fos ->
                    fos.write(header)
                    fos.write(pcmData)
                }
                fallback.absolutePath
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun generateDemoNaatPhrase(): FloatArray {
        val len = sampleRate * 3
        val out = FloatArray(len)
        val notes = floatArrayOf(293.66f, 329.63f, 392.00f, 440.00f, 392.00f)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val idx = (t / 0.55f).toInt().coerceIn(0, notes.size - 1)
            val localT = t % 0.55f
            val env = if (localT < 0.42f) sin((localT / 0.42f) * Math.PI).toFloat() else 0f
            val vibrato = 1f + 0.012f * sin(2.0 * Math.PI * 5.5 * t).toFloat()
            out[i] = 0.35f * env * sin(2.0 * Math.PI * notes[idx] * vibrato * t).toFloat()
        }
        return out
    }

    fun getDisplayName(context: Context, uri: Uri): String {
        try {
            if (uri.scheme == "content") {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Throwable) {}
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Audio_Track.mp3"
    }

    private fun writeResampledChunkToStream(
        src: FloatArray,
        srcCount: Int,
        srcRate: Int,
        bos: BufferedOutputStream
    ): Long {
        if (srcCount <= 0 || srcRate <= 0) return 0L
        if (srcRate == sampleRate) {
            val outBytes = ByteArray(srcCount * 2)
            for (i in 0 until srcCount) {
                val s = (src[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                outBytes[i * 2] = (s.toInt() and 0xFF).toByte()
                outBytes[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
            }
            bos.write(outBytes)
            return srcCount.toLong()
        }
        val ratio = srcRate.toDouble() / sampleRate.toDouble()
        val outLen = (srcCount / ratio).toInt().coerceAtLeast(1)
        val outBytes = ByteArray(outLen * 2)
        for (idx in 0 until outLen) {
            val pos = idx * ratio
            val i0 = pos.toInt().coerceIn(0, srcCount - 1)
            val i1 = (i0 + 1).coerceIn(0, srcCount - 1)
            val frac = (pos - i0).toFloat()
            val v = (src[i0] * (1f - frac) + src[i1] * frac).coerceIn(-1f, 1f)
            val s = (v * 32767f).toInt().toShort()
            outBytes[idx * 2] = (s.toInt() and 0xFF).toByte()
            outBytes[idx * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
        }
        bos.write(outBytes)
        return outLen.toLong()
    }

    private fun parseWavFileToPcm(
        wavFile: File,
        outPcmFile: File,
        onProgress: (Float) -> Unit = {}
    ): Long {
        val fileLen = wavFile.length()
        if (fileLen < 44L) return -1L
        RandomAccessFile(wavFile, "r").use { raf ->
            val hdr = ByteArray(12)
            if (raf.read(hdr) != 12) return -1L
            if (hdr[0] != 'R'.code.toByte() || hdr[1] != 'I'.code.toByte() ||
                hdr[2] != 'F'.code.toByte() || hdr[3] != 'F'.code.toByte()) return -1L

            var pos = 12L
            var audioFormat = 1
            var channels = 1
            var srcRate = 48000
            var bitsPerSample = 16
            var dataOffset = -1L
            var dataSize = 0L
            val chunkHdr = ByteArray(8)

            while (pos + 8L <= fileLen) {
                raf.seek(pos)
                if (raf.read(chunkHdr) != 8) break
                val id = String(chunkHdr, 0, 4, Charsets.US_ASCII)
                val bb = ByteBuffer.wrap(chunkHdr).order(ByteOrder.LITTLE_ENDIAN)
                val chunkSize = (bb.getInt(4).toLong() and 0xFFFFFFFFL)
                if (id == "fmt " && chunkSize >= 16L && pos + 24L <= fileLen) {
                    val fmtBuf = ByteArray(16)
                    raf.read(fmtBuf)
                    val fbb = ByteBuffer.wrap(fmtBuf).order(ByteOrder.LITTLE_ENDIAN)
                    audioFormat = fbb.getShort(0).toInt() and 0xFFFF
                    channels = (fbb.getShort(2).toInt() and 0xFFFF).coerceAtLeast(1)
                    srcRate = fbb.getInt(4).coerceAtLeast(8000)
                    bitsPerSample = (fbb.getShort(14).toInt() and 0xFFFF).coerceAtLeast(8)
                } else if (id == "data") {
                    dataOffset = pos + 8L
                    dataSize = if (chunkSize > 0L) chunkSize.coerceAtMost(fileLen - dataOffset) else (fileLen - dataOffset)
                    break
                }
                pos += 8L + chunkSize + (chunkSize and 1L)
            }

            if (dataOffset < 0L || dataSize <= 0L) return -1L
            val bytesPerSample = (bitsPerSample / 8).coerceAtLeast(1)
            val frameBytes = bytesPerSample * channels
            val totalFrames = dataSize / frameBytes
            if (totalFrames <= 0L) return -1L

            raf.seek(dataOffset)
            val framesPerChunk = 8192
            val readBuf = ByteArray(framesPerChunk * frameBytes)
            val monoChunk = FloatArray(framesPerChunk)
            var framesProcessed = 0L
            var totalOutSamples = 0L
            var lastReported = 0f

            BufferedOutputStream(FileOutputStream(outPcmFile), 65536).use { bos ->
                while (framesProcessed < totalFrames) {
                    val toReadFrames = (totalFrames - framesProcessed).coerceAtMost(framesPerChunk.toLong()).toInt()
                    val toReadBytes = toReadFrames * frameBytes
                    val readBytes = raf.read(readBuf, 0, toReadBytes)
                    if (readBytes <= 0) break
                    val gotFrames = readBytes / frameBytes
                    val bb = ByteBuffer.wrap(readBuf, 0, gotFrames * frameBytes).order(ByteOrder.LITTLE_ENDIAN)

                    for (f in 0 until gotFrames) {
                        var sum = 0f
                        val base = f * frameBytes
                        for (c in 0 until channels) {
                            val off = base + c * bytesPerSample
                            val sample = when {
                                audioFormat == 3 && bitsPerSample == 32 -> bb.getFloat(off)
                                bitsPerSample == 16 -> bb.getShort(off) / 32768f
                                bitsPerSample == 24 -> {
                                    val b0 = readBuf[off].toInt() and 0xFF
                                    val b1 = readBuf[off + 1].toInt() and 0xFF
                                    val b2 = readBuf[off + 2].toInt()
                                    ((b2 shl 16) or (b1 shl 8) or b0) / 8388608f
                                }
                                bitsPerSample == 32 -> bb.getInt(off) / 2147483648f
                                bitsPerSample == 8 -> ((readBuf[off].toInt() and 0xFF) - 128) / 128f
                                else -> 0f
                            }
                            sum += sample
                        }
                        monoChunk[f] = (sum / channels).coerceIn(-1f, 1f)
                    }
                    totalOutSamples += writeResampledChunkToStream(monoChunk, gotFrames, srcRate, bos)
                    framesProcessed += gotFrames
                    val p = (framesProcessed.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f)
                    if (p - lastReported >= 0.01f) {
                        lastReported = p
                        onProgress(p)
                    }
                }
            }
            onProgress(1f)
            return totalOutSamples
        }
    }

    fun decodeAudioUri(context: Context, uri: Uri, onProgress: (Float) -> Unit = {}): Boolean {
        var tempFile: File? = null
        val outPcmFile = File(context.cacheDir, "decoded_track_${System.currentTimeMillis()}.pcm")
        try {
            onProgress(0.01f)
            var totalUriBytes = -1L
            try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (idx >= 0 && !c.isNull(idx)) totalUriBytes = c.getLong(idx)
                    }
                }
            } catch (_: Throwable) {}

            // Copy URI stream into local cache in 64KB chunks (supports 2.0 GB+ files without OOM)
            val cacheCopy = File(context.cacheDir, "import_track_${System.currentTimeMillis()}.tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                BufferedOutputStream(FileOutputStream(cacheCopy), 65536).use { output ->
                    val buf = ByteArray(65536)
                    var copied = 0L
                    var lastCopyProg = 0f
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        output.write(buf, 0, r)
                        copied += r
                        if (totalUriBytes > 0L) {
                            val p = (copied.toFloat() / totalUriBytes.toFloat()).coerceIn(0f, 1f) * 0.15f
                            if (p - lastCopyProg >= 0.01f) {
                                lastCopyProg = p
                                onProgress(p)
                            }
                        }
                    }
                }
            }
            if (!cacheCopy.exists() || cacheCopy.length() == 0L) {
                try { outPcmFile.delete() } catch (_: Throwable) {}
                return false
            }
            tempFile = cacheCopy
            onProgress(0.15f)

            // Streaming WAV path (supports 2.0 GB+ WAVs)
            val headerBytes = ByteArray(12)
            FileInputStream(cacheCopy).use { it.read(headerBytes) }
            if (headerBytes[0] == 'R'.code.toByte() && headerBytes[1] == 'I'.code.toByte() &&
                headerBytes[2] == 'F'.code.toByte() && headerBytes[3] == 'F'.code.toByte()) {
                val wavSamples = parseWavFileToPcm(cacheCopy, outPcmFile) { wp ->
                    onProgress(0.15f + wp * 0.85f)
                }
                if (wavSamples > 0L) {
                    setLoadedPcmFile(outPcmFile, wavSamples)
                    onProgress(1f)
                    return true
                }
            }

            // Universal streaming MediaExtractor + MediaCodec path for MP3, AAC, M4A, OGG, Opus, FLAC, 3GP
            val extractor = MediaExtractor()
            extractor.setDataSource(cacheCopy.absolutePath)

            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) {
                extractor.release()
                try { outPcmFile.delete() } catch (_: Throwable) {}
                return false
            }

            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: "audio/mpeg"
            var srcRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val chunkBuffer = FloatArray(16384)
            var chunkCount = 0
            var totalOutSamples = 0L
            val info = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false
            var safetyCycles = 0
            var lastReported = 0.15f

            BufferedOutputStream(FileOutputStream(outPcmFile), 65536).use { bos ->
                while (!sawOutputEOS && safetyCycles < 10_000_000) {
                    safetyCycles++
                    if (!sawInputEOS) {
                        val inIdx = codec.dequeueInputBuffer(10000)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val sampleSize = extractor.readSampleData(inBuf, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    sawInputEOS = true
                                } else {
                                    val pts = extractor.sampleTime.coerceAtLeast(0L)
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                    if (durationUs > 0L) {
                                        val p = 0.15f + (pts.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f) * 0.80f
                                        if (p - lastReported >= 0.01f) {
                                            lastReported = p
                                            onProgress(p)
                                        }
                                    }
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10000)
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    } else if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)

                            if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                val floatCount = info.size / 4
                                var i = 0
                                while (i < floatCount) {
                                    var sum = 0f
                                    for (c in 0 until channels) {
                                        if (i + c < floatCount) sum += outBuf.getFloat()
                                    }
                                    chunkBuffer[chunkCount++] = (sum / channels).coerceIn(-1f, 1f)
                                    if (chunkCount >= chunkBuffer.size) {
                                        totalOutSamples += writeResampledChunkToStream(chunkBuffer, chunkCount, srcRate, bos)
                                        chunkCount = 0
                                    }
                                    i += channels
                                }
                            } else {
                                val shortCount = info.size / 2
                                var i = 0
                                while (i < shortCount) {
                                    var sum = 0f
                                    for (c in 0 until channels) {
                                        if (i + c < shortCount) sum += outBuf.getShort() / 32768f
                                    }
                                    chunkBuffer[chunkCount++] = (sum / channels).coerceIn(-1f, 1f)
                                    if (chunkCount >= chunkBuffer.size) {
                                        totalOutSamples += writeResampledChunkToStream(chunkBuffer, chunkCount, srcRate, bos)
                                        chunkCount = 0
                                    }
                                    i += channels
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEOS = true
                        }
                    }
                }
                if (chunkCount > 0) {
                    totalOutSamples += writeResampledChunkToStream(chunkBuffer, chunkCount, srcRate, bos)
                }
            }

            try {
                codec.stop()
                codec.release()
                extractor.release()
            } catch (_: Throwable) {}

            if (totalOutSamples <= 0L) {
                try { outPcmFile.delete() } catch (_: Throwable) {}
                return false
            }
            setLoadedPcmFile(outPcmFile, totalOutSamples)
            onProgress(1f)
            return true
        } catch (_: Throwable) {
            try { outPcmFile.delete() } catch (_: Throwable) {}
            return false
        } finally {
            try { tempFile?.delete() } catch (_: Throwable) {}
        }
    }

    fun stopAll(context: Context) {
        applyBluetoothScoRouting(context, false)
        isEngineRunning = false
    }
}

class MainActivity : ComponentActivity() {
    private val dspEngine: DigitalDelayEngine
        get() = EngineHolder.engine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!dspEngine.isEngineRunning) {
            EngineHolder.appMasterEnabled = true
            EngineHolder.backgroundModeEnabled = true
        }
        AppUpdateManager.checkOnFreshLaunch(
            this,
            this,
            UpdateConfig("ayankhatri655-wq", "Digital-delay-experiment-", "Digital Delay MAX")
        )
        try {
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().build())
        } catch (_: Throwable) {}

        var startupError by mutableStateOf<String?>(null)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (thread.name == "main") {
                startupError = "${throwable.javaClass.simpleName}: ${throwable.message}"
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }

        setContent {
            if (startupError != null) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xFF111827)).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Startup Notice:\n$startupError",
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }
            } else {
                DigitalDelayMaxCloneApp(dspEngine)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations && !EngineHolder.backgroundModeEnabled) {
            DelayAudioService.stop(this)
            dspEngine.stopAll(this)
        }
    }
}

@Composable
fun DigitalDelayMaxCloneApp(engine: DigitalDelayEngine) {
    val context = LocalContext.current
    val view = LocalView.current

    var micOn by remember { mutableStateOf(false) }
    var btMicOn by remember { mutableStateOf(false) }
    var isBypassed by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var pingPong by remember { mutableStateOf(false) }
    var holdLoop by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var langIdx by remember { mutableIntStateOf(0) }

    var level by remember { mutableFloatStateOf(0.50f) }
    var feedback by remember { mutableFloatStateOf(0.45f) }
    var timeNorm by remember { mutableFloatStateOf(0.50f) }
    var modeIdx by remember { mutableIntStateOf(2) }
    var themeIdx by remember { mutableIntStateOf(0) }
    var darkDeckMode by remember { mutableStateOf(false) }
    var knobSizeScale by remember { mutableFloatStateOf(1.0f) }
    var buttonSizeScale by remember { mutableFloatStateOf(1.0f) }
    var knobStyleOption by remember { mutableStateOf(KnobStyleOption.PREMIUM) }
    var activeTab by remember { mutableIntStateOf(0) }

    val knobSizeOption = remember(knobSizeScale) {
        KnobSizeOption(
            label = "${(knobSizeScale * 100).roundToInt()}%",
            outerDp = (64f * knobSizeScale).dp,
            capDp = (46f * knobSizeScale).dp,
            modeDp = (58f * knobSizeScale).dp
        )
    }
    val buttonSizeOption = remember(buttonSizeScale) {
        ButtonSizeOption(
            label = "${(buttonSizeScale * 100).roundToInt()}%",
            btnWidth = (44f * buttonSizeScale).dp,
            btnHeight = (30f * buttonSizeScale).dp,
            btnText = (10f * buttonSizeScale.coerceIn(0.85f, 1.15f)).sp,
            pedalHeight = (54f * buttonSizeScale).dp,
            pillPadH = (11f * buttonSizeScale).dp,
            pillPadV = (5f * buttonSizeScale).dp
        )
    }

    var micBoostDb by remember { mutableFloatStateOf(0f) }
    var outBoostDb by remember { mutableFloatStateOf(0f) }
    var noiseGateOn by remember { mutableStateOf(false) }
    var compressorOn by remember { mutableStateOf(true) }
    var reverbOn by remember { mutableStateOf(false) }

    var inPeakUi by remember { mutableFloatStateOf(0f) }
    var outPeakUi by remember { mutableFloatStateOf(0f) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    var loadedFileName by remember { mutableStateOf("No audio file loaded") }
    var filePlaying by remember { mutableStateOf(false) }
    var fileLoop by remember { mutableStateOf(true) }
    var trackVol by remember { mutableFloatStateOf(1.0f) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }
    var timeDisplayStr by remember { mutableStateOf("00:00 / 00:00") }
    var savedRecordings by remember { mutableStateOf<List<SavedRecordingItem>>(emptyList()) }
    var selectedRecordingForAction by remember { mutableStateOf<SavedRecordingItem?>(null) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    val appPrefs = remember { context.getSharedPreferences("digital_delay_prefs", Context.MODE_PRIVATE) }
    var showAppTour by remember { mutableStateOf(!appPrefs.getBoolean("onboarding_seen", false)) }

    var isDecodingAudio by remember { mutableStateOf(false) }
    var decodeProgress by remember { mutableFloatStateOf(0f) }
    var isExportingWav by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var backgroundModeOn by remember { mutableStateOf(EngineHolder.backgroundModeEnabled) }
    var appMasterOn by remember { mutableStateOf(EngineHolder.appMasterEnabled) }

    var presetQuery by remember { mutableStateOf("") }
    var presetCategory by remember { mutableStateOf("All") }

    val eqValues = remember { mutableStateListOf(0f, -1f, 2f, 3f, 2f) }
    val eq10Bands = remember { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f) }
    var eqMasterOn by remember { mutableStateOf(GlobalAudioBooster.eqEnabled) }
    var bassBoostOn by remember { mutableStateOf(GlobalAudioBooster.bassBoostEnabled) }
    var bassStrength by remember { mutableFloatStateOf(GlobalAudioBooster.bassBoostStrength) }
    var loudnessOn by remember { mutableStateOf(GlobalAudioBooster.loudnessEnabled) }
    var loudnessStrength by remember { mutableFloatStateOf(GlobalAudioBooster.loudnessStrength) }
    var virtualizerOn by remember { mutableStateOf(GlobalAudioBooster.virtualizerEnabled) }
    var virtualizerStrength by remember { mutableFloatStateOf(GlobalAudioBooster.virtualizerStrength) }
    var volumeBoost by remember { mutableFloatStateOf(GlobalAudioBooster.volumeBooster) }

    var editKnobTitle by remember { mutableStateOf<String?>(null) }
    var editKnobInput by remember { mutableStateOf("") }

    val baseTheme = CHASSIS_THEMES[themeIdx]
    val lowerChassisBg = if (darkDeckMode) Color(0xFF16181F) else baseTheme.chassisBg
    val lowerTextMain = if (darkDeckMode) Color(0xFFF1F5F9) else baseTheme.textMain
    val lowerAccent = if (darkDeckMode && themeIdx == 0) Color(0xFF60A5FA) else baseTheme.accentBlue

    val modeSpec = DELAY_MODES[modeIdx]
    val activeMs = (25f + timeNorm * (modeSpec.maxMs - 25f)).toInt()
    val bpm = (60000 / activeMs.coerceAtLeast(30)).coerceIn(20, 999)

    LaunchedEffect(Unit) {
        GlobalAudioBooster.register(context)
        engine.ensureStarted(context)
        savedRecordings = engine.listSavedWavFiles(context)
        while (true) {
            kotlinx.coroutines.delay(50)
            inPeakUi = engine.inputPeak
            outPeakUi = engine.outputPeak
            filePlaying = engine.isFilePlaying
            isBypassed = engine.isBypassed
            val totSamples = engine.fileTotalSamples
            if (totSamples > 0L) {
                val curSec = engine.filePositionSamples / engine.sampleRate
                val totSec = totSamples / engine.sampleRate
                scrubProgress = (engine.filePositionSamples.toDouble() / totSamples.toDouble()).toFloat().coerceIn(0f, 1f)
                timeDisplayStr = String.format("%02d:%02d / %02d:%02d", curSec / 60, curSec % 60, totSec / 60, totSec % 60)
            }
        }
    }

    LaunchedEffect(level, feedback, timeNorm, modeIdx, isBypassed, pingPong, holdLoop, btMicOn, micBoostDb, outBoostDb, noiseGateOn, compressorOn, reverbOn) {
        engine.echoLevel = level
        engine.feedback = feedback
        engine.delayMs = activeMs.toFloat()
        engine.isBypassed = isBypassed
        engine.pingPong = pingPong
        engine.holdLoop = holdLoop
        engine.btMicEnabled = btMicOn
        engine.micBoostDb = micBoostDb
        engine.outputBoostDb = outBoostDb
        engine.noiseGateEnabled = noiseGateOn
        engine.compressorEnabled = compressorOn
        engine.reverbEnabled = reverbOn
        engine.analogTone = (modeSpec.name == "ANALOG")
        engine.modTone = (modeSpec.name == "MOD")
    }

    LaunchedEffect(micOn, filePlaying, isBypassed, activeMs, backgroundModeOn) {
        EngineHolder.backgroundModeEnabled = backgroundModeOn
        if (backgroundModeOn && (micOn || filePlaying)) {
            DelayAudioService.startOrUpdate(context)
        } else if (!backgroundModeOn && EngineHolder.isServiceRunning) {
            DelayAudioService.stop(context)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (backgroundModeOn && (micOn || filePlaying)) {
            DelayAudioService.startOrUpdate(context)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            engine.ensureStarted(context)
            micOn = true
            engine.micEnabled = true
            isBypassed = false
            if (backgroundModeOn) DelayAudioService.startOrUpdate(context)
            Toast.makeText(context, "Live Mic Active — Use wired earphones!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Microphone permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            engine.ensureStarted(context)
            val displayName = engine.getDisplayName(context, uri)
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            loadedFileName = "Decoding $displayName..."
            isDecodingAudio = true
            decodeProgress = 0.01f
            thread {
                val ok = engine.decodeAudioUri(context, uri) { p ->
                    mainHandler.post { decodeProgress = p.coerceIn(0f, 1f) }
                }
                mainHandler.post {
                    isDecodingAudio = false
                    if (ok && engine.fileTotalSamples > 0L) {
                        decodeProgress = 1f
                        engine.filePositionSamples = 0L
                        loadedFileName = displayName
                        isBypassed = false
                        Toast.makeText(context, "✅ Loaded (100%): $displayName", Toast.LENGTH_SHORT).show()
                    } else {
                        decodeProgress = 0f
                        loadedFileName = "Unsupported or empty audio file"
                        Toast.makeText(context, "⚠️ Could not decode $displayName", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
            .padding(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(32.dp))
                .background(lowerChassisBg)
                .border(3.dp, baseTheme.chassisBorder, RoundedCornerShape(32.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(baseTheme.deckBg)
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
                    .padding(11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LedMeter8(label = "IN", peak = inPeakUi)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (isBypassed) Color(0xFF7F1D1D) else Color(0xFF34D399))
                                .border(1.dp, if (isBypassed) Color(0xFFB91C1C) else Color(0xFFA7F3D0), CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("CHECK", color = Color(0xFFE5E7EB), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    }

                    LedMeter8(label = "OUT", peak = outPeakUi)
                }

                Spacer(Modifier.height(8.dp))

                val lblELevel = when (langIdx) { 1 -> "इको लेवल"; 2 -> "گونج لیول"; else -> "E.LEVEL" }
                val lblFb = when (langIdx) { 1 -> "फीडबैक"; 2 -> "تکرار"; else -> "FEEDBACK" }
                val lblTime = when (langIdx) { 1 -> "समय"; 2 -> "وقفہ"; else -> "TIME" }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StudioHardwareKnob(
                        label = lblELevel,
                        value = level,
                        sizeSpec = knobSizeOption,
                        knobStyle = knobStyleOption,
                        knobTop = baseTheme.knobTop,
                        knobEdge = baseTheme.knobEdge,
                        arcColor = Color(0xFF38BDF8),
                        locked = isLocked,
                        onValueChange = { level = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editKnobTitle = "E.LEVEL"
                                editKnobInput = String.format("%.1f", level * 10f)
                            }
                        }
                    )
                    StudioHardwareKnob(
                        label = lblFb,
                        value = feedback,
                        sizeSpec = knobSizeOption,
                        knobStyle = knobStyleOption,
                        knobTop = baseTheme.knobTop,
                        knobEdge = baseTheme.knobEdge,
                        arcColor = Color(0xFF34D399),
                        locked = isLocked,
                        onValueChange = { feedback = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editKnobTitle = "FEEDBACK"
                                editKnobInput = String.format("%.1f", feedback * 10f)
                            }
                        }
                    )
                    StudioHardwareKnob(
                        label = lblTime,
                        value = timeNorm,
                        sizeSpec = knobSizeOption,
                        knobStyle = knobStyleOption,
                        knobTop = baseTheme.knobTop,
                        knobEdge = baseTheme.knobEdge,
                        arcColor = Color(0xFFFBBF24),
                        locked = isLocked,
                        onValueChange = { timeNorm = it },
                        onTapNumber = {
                            if (!isLocked) {
                                editKnobTitle = "TIME"
                                editKnobInput = String.format("%.1f", timeNorm * 10f)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(0.26f)) {
                        Text("TAP: SET", color = Color(0xFF9CA3AF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text("TEMPO", color = Color(0xFF9CA3AF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text("($bpm BPM)", color = Color(0xFF38BDF8), fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    Column(
                        modifier = Modifier.weight(0.48f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            ModeTextPill("800ms", modeIdx == 2) { if (!isLocked) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); modeIdx = 2 } }
                            Text("•", color = Color(0xFF6B7280), fontSize = 8.sp)
                            ModeTextPill("3200ms", modeIdx == 3) { if (!isLocked) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); modeIdx = 3 } }
                            Text("•", color = Color(0xFF6B7280), fontSize = 8.sp)
                            ModeTextPill("MOD", modeIdx == 4) { if (!isLocked) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); modeIdx = 4 } }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(vertical = 3.dp)
                        ) {
                            ModeTextPill("200ms", modeIdx == 1) { if (!isLocked) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); modeIdx = 1 } }

                            Box(
                                modifier = Modifier
                                    .size(knobSizeOption.modeDp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(listOf(baseTheme.knobTop, baseTheme.knobEdge, Color(0xFF1E2436)))
                                    )
                                    .clickable {
                                        if (!isLocked) {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            modeIdx = (modeIdx + 1) % DELAY_MODES.size
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val rad = Math.toRadians((modeSpec.angleDeg - 90f).toDouble())
                                    val rOut = size.minDimension * 0.44f
                                    val rIn = size.minDimension * 0.14f
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(center.x + (rIn * cos(rad)).toFloat(), center.y + (rIn * sin(rad)).toFloat()),
                                        end = Offset(center.x + (rOut * cos(rad)).toFloat(), center.y + (rOut * sin(rad)).toFloat()),
                                        strokeWidth = 3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }

                            ModeTextPill("ANALOG", modeIdx == 5) { if (!isLocked) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); modeIdx = 5 } }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            ModeTextPill("50ms", modeIdx == 0) { if (!isLocked) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); modeIdx = 0 } }
                            Text("|", color = Color(0xFF4B5563), fontSize = 9.sp)
                            Text("${activeMs}ms", color = Color(0xFF38BDF8), fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }

                    Column(modifier = Modifier.weight(0.26f), horizontalAlignment = Alignment.End) {
                        Text("HOLD: ECHO", color = Color(0xFF9CA3AF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text("LOOP", color = Color(0xFF9CA3AF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (holdLoop) "HOLDING" else "READY",
                            color = Color(0xFF34D399),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (appMasterOn) Color(0xFF059669) else Color(0xFF475569))
                            .clickable {
                                val next = !appMasterOn
                                appMasterOn = next
                                EngineHolder.appMasterEnabled = next
                                if (next) engine.ensureStarted(context)
                                GlobalAudioBooster.applyAll()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            if (appMasterOn) "🔊 ENGINE: ON" else "🔇 ENGINE: OFF",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1A1B20))
                            .border(1.dp, Color(0xFF2D313B), CircleShape)
                            .clickable { showExitConfirmDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(18.dp)) {
                            val strokeW = 2.2.dp.toPx()
                            val iconColor = Color(0xFFAE4646)
                            val inset = 2.dp.toPx()
                            drawArc(
                                color = iconColor,
                                startAngle = -52f,
                                sweepAngle = 284f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - inset * 2, size.height - inset * 2),
                                style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                            )
                            drawLine(
                                color = iconColor,
                                start = Offset(center.x, 0f),
                                end = Offset(center.x, center.y),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Butt
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("RECORD", color = lowerAccent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        Text(if (isRecording) "(REC...)" else "(LIVE MIC)", color = lowerTextMain.copy(alpha = 0.75f), fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BlueTactileBtn(
                            label = if (isRecording) "■" else "●",
                            btnSize = buttonSizeOption,
                            textColor = if (isRecording) Color.White else Color(0xFFFB7185)
                        ) {
                            if (!isRecording) {
                                engine.ensureStarted(context)
                                engine.startRecording(context)
                                isRecording = true
                                Toast.makeText(context, "🔴 Recording Live Output...", Toast.LENGTH_SHORT).show()
                            } else {
                                isRecording = false
                                val path = engine.stopAndSaveRecording(context)
                                savedRecordings = engine.listSavedWavFiles(context)
                                Toast.makeText(context, if (path != null) "Saved WAV to Downloads!" else "Nothing recorded", Toast.LENGTH_LONG).show()
                            }
                        }
                        BlueTactileBtn(label = "L ↔ R", btnSize = buttonSizeOption) {
                            pingPong = !pingPong
                        }
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text("PING-PONG", color = lowerAccent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        Text(if (pingPong) "(ON)" else "(OFF)", color = lowerTextMain.copy(alpha = 0.75f), fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TAP TEMPO", color = lowerAccent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        Text("($bpm BPM)", color = lowerTextMain.copy(alpha = 0.75f), fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BlueTactileBtn(label = "TAP", btnSize = buttonSizeOption) {
                            val now = System.currentTimeMillis()
                            if (lastTapMs > 0 && (now - lastTapMs) in 50..2500) {
                                val interval = (now - lastTapMs).toFloat().coerceIn(25f, modeSpec.maxMs)
                                timeNorm = ((interval - 25f) / (modeSpec.maxMs - 25f)).coerceIn(0f, 1f)
                            }
                            lastTapMs = now
                        }
                        BlueTactileBtn(label = "LOOP", btnSize = buttonSizeOption) {
                            holdLoop = !holdLoop
                        }
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text("HOLD", color = lowerAccent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        Text(if (holdLoop) "(ACTIVE)" else "(ECHO LOOP)", color = lowerTextMain.copy(alpha = 0.75f), fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("RESET", color = lowerAccent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        Text("(ALL)", color = lowerTextMain.copy(alpha = 0.75f), fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BlueTactileBtn(label = "↻", btnSize = buttonSizeOption) {
                            isLocked = false; holdLoop = false; pingPong = false
                            modeIdx = 2; level = 0.50f; feedback = 0.45f; timeNorm = 0.50f
                            Toast.makeText(context, "Reset to Studio Default", Toast.LENGTH_SHORT).show()
                        }
                        BlueTactileBtn(label = when (langIdx) { 1 -> "HI"; 2 -> "UR"; else -> "EN" }, btnSize = buttonSizeOption) {
                            langIdx = (langIdx + 1) % 3
                        }
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text("LANGUAGE", color = lowerAccent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        Text(when (langIdx) { 1 -> "(हिंदी)"; 2 -> "(اردو)"; else -> "(English)" }, color = lowerTextMain.copy(alpha = 0.75f), fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Digital Delay MAX",
                    color = lowerAccent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (micOn) Color(0xFF059669) else Color(0xFFE11D48))
                            .clickable {
                                if (!micOn) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        engine.ensureStarted(context)
                                        micOn = true
                                        engine.micEnabled = true
                                        isBypassed = false
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                } else {
                                    micOn = false
                                    engine.micEnabled = false
                                }
                            }
                            .padding(horizontal = buttonSizeOption.pillPadH, vertical = buttonSizeOption.pillPadV)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (micOn) "MIC: ON" else "MIC: OFF",
                                color = Color.White,
                                fontSize = buttonSizeOption.btnText,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (btMicOn) Color(0xFF0284C7) else Color(0xFF334155))
                            .clickable {
                                btMicOn = !btMicOn
                                Toast.makeText(
                                    context,
                                    if (btMicOn) "📶 Bluetooth Mic Input ON" else "🎙️ Phone Studio Mic Input",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(horizontal = buttonSizeOption.pillPadH, vertical = buttonSizeOption.pillPadV),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            if (btMicOn) "BT MIC: ON" else "BT MIC: OFF",
                            color = Color.White,
                            fontSize = buttonSizeOption.btnText,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(if (btMicOn) Color(0xFF38BDF8) else Color(0xFF1E293B))
                                .padding(2.dp),
                            contentAlignment = if (btMicOn) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF2554C7))
                            .clickable { activeTab = 2 }
                            .padding(horizontal = buttonSizeOption.pillPadH, vertical = buttonSizeOption.pillPadV)
                    ) {
                        Text("FX", color = Color.White, fontSize = buttonSizeOption.btnText, fontWeight = FontWeight.ExtraBold)
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF2554C7))
                            .clickable { isLocked = !isLocked }
                            .padding(horizontal = buttonSizeOption.pillPadH, vertical = buttonSizeOption.pillPadV)
                    ) {
                        Text(
                            if (isLocked) "🔒" else "🔓",
                            color = Color.White,
                            fontSize = buttonSizeOption.btnText,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(buttonSizeOption.pedalHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1A1A20))
                    .border(2.dp, Color(0xFF3F3F46), RoundedCornerShape(16.dp))
                    .clickable {
                        if (!micOn && engine.fileTotalSamples <= 0L) {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                engine.ensureStarted(context)
                                micOn = true
                                engine.micEnabled = true
                                isBypassed = false
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        } else {
                            isBypassed = !isBypassed
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    var y = 8.dp.toPx()
                    while (y < size.height - 6.dp.toPx()) {
                        drawLine(
                            color = Color(0xFF101014),
                            start = Offset(6.dp.toPx(), y),
                            end = Offset(size.width - 6.dp.toPx(), y),
                            strokeWidth = 2.dp.toPx()
                        )
                        y += 6.dp.toPx()
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.82f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 16.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isBypassed) Color(0xFFEF4444) else Color(0xFF34D399))
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        if (isBypassed) "BYPASS OFF" else "EFFECT ON",
                        color = if (isBypassed) Color(0xFFD4D4D8) else Color(0xFF34D399),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.12f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val tabs = listOf(
                    "🎙️" to "Pedal",
                    "🎵" to "File",
                    "🎛️" to "Presets",
                    "🎚️" to "Equalizer",
                    "🎨" to "Themes",
                    "⚙️" to "Settings"
                )
                tabs.forEachIndexed { idx, (icon, label) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (activeTab == idx) Color.White.copy(alpha = 0.88f) else Color.Transparent)
                            .clickable {
                                if (idx == 1) savedRecordings = engine.listSavedWavFiles(context)
                                activeTab = idx
                            }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(icon, fontSize = 13.sp)
                        Text(
                            label,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (activeTab == idx) Color(0xFF0F172A) else lowerTextMain.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (activeTab != 0) {
            var drawerDragY by remember(activeTab) { mutableFloatStateOf(0f) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, drawerDragY.roundToInt().coerceAtLeast(0)) }
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xFFF5F1E6))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(activeTab) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (drawerDragY > 180f) {
                                        activeTab = 0
                                    }
                                    drawerDragY = 0f
                                },
                                onDragCancel = { drawerDragY = 0f }
                            ) { change, dragAmount ->
                                change.consume()
                                drawerDragY = (drawerDragY + dragAmount).coerceAtLeast(0f)
                            }
                        }
                        .padding(top = 2.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF94A3B8))
                    )
                }
                when (activeTab) {
                    1 -> {
                        DrawerHeader("File echo", "MP3, WAV, M4A, OGG & FLAC DECK") { activeTab = 0 }
                        Spacer(Modifier.height(8.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { audioPickerLauncher.launch(arrayOf("audio/*", "*/*")) },
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2554C7))
                            ) {
                                Text("📄 Choose Audio File (MP3 / WAV / M4A)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color(0xFFD6D3D1), RoundedCornerShape(12.dp))
                                    .padding(11.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "🎵 $loadedFileName",
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = Color(0xFF334155),
                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                        )
                                        if (isDecodingAudio) {
                                            Text(
                                                "${(decodeProgress * 100).toInt()}%",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color(0xFF2554C7)
                                            )
                                        }
                                    }
                                    if (isDecodingAudio) {
                                        LinearProgressIndicator(
                                            progress = { decodeProgress },
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                            color = Color(0xFF2554C7),
                                            trackColor = Color(0xFFE2E8F0)
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        if (engine.fileTotalSamples <= 0L) {
                                            Toast.makeText(context, "Load a file or tap Load Demo first", Toast.LENGTH_SHORT).show()
                                        } else {
                                            EngineHolder.appMasterEnabled = true
                                            appMasterOn = true
                                            engine.ensureStarted(context)
                                            if (!engine.isFilePlaying && engine.filePositionSamples >= engine.fileTotalSamples - 256L) {
                                                engine.filePositionSamples = 0L
                                            }
                                            engine.isFilePlaying = !engine.isFilePlaying
                                            isBypassed = false
                                            engine.isBypassed = false
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6D3D1))
                                ) {
                                    Text(if (filePlaying) "⏸ PAUSE" else "▶ PLAY", color = Color(0xFF1E293B), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }

                                Button(
                                    onClick = {
                                        engine.ensureStarted(context)
                                        if (engine.loadDemoPhrase(context)) {
                                            loadedFileName = "Demo_Naat_Vocal_Phrase.wav"
                                            isBypassed = false
                                            Toast.makeText(context, "Demo Vocal Phrase Loaded!", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6D3D1))
                                ) {
                                    Text("🎵 Load Demo", color = Color(0xFF1E293B), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Loop Playback", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF1E293B))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (fileLoop) Color(0xFF2554C7) else Color(0xFF94A3B8))
                                        .clickable {
                                            fileLoop = !fileLoop
                                            engine.fileLoop = fileLoop
                                        }
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(if (fileLoop) "ON" else "OFF", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("Full Audio Engine", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF1E293B))
                                    Text("Master ON/OFF for deck playback, mic & FX", fontSize = 10.sp, color = Color(0xFF64748B))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (appMasterOn) Color(0xFF059669) else Color(0xFFE11D48))
                                        .clickable {
                                            val next = !appMasterOn
                                            appMasterOn = next
                                            EngineHolder.appMasterEnabled = next
                                            if (next) engine.ensureStarted(context)
                                            GlobalAudioBooster.applyAll()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(if (appMasterOn) "ON" else "OFF", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("Background Playback & FX", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF1E293B))
                                    Text("Keep delay & ongoing audio active when minimized", fontSize = 10.sp, color = Color(0xFF64748B))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (backgroundModeOn) Color(0xFF059669) else Color(0xFF94A3B8))
                                        .clickable {
                                            val next = !backgroundModeOn
                                            backgroundModeOn = next
                                            EngineHolder.backgroundModeEnabled = next
                                            if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                            ) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(if (backgroundModeOn) "ON" else "OFF", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(10.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Scrub Audio", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF334155))
                                    Text("${(scrubProgress * 100).toInt()}% • $timeDisplayStr", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF2554C7), fontFamily = FontFamily.Monospace)
                                }
                                Slider(
                                    value = scrubProgress,
                                    onValueChange = { p ->
                                        scrubProgress = p
                                        val total = engine.fileTotalSamples
                                        if (total > 0L) engine.filePositionSamples = (p.toDouble() * total.toDouble()).toLong().coerceIn(0L, total - 1L)
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🔊 VOL", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF334155))
                                Slider(
                                    value = trackVol,
                                    onValueChange = { trackVol = it; engine.fileVolume = it },
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                                )
                                Text("${(trackVol * 100).toInt()}%", fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }

                            Button(
                                onClick = {
                                    if (engine.fileTotalSamples <= 0L) {
                                        Toast.makeText(context, "Load an audio file or Demo first!", Toast.LENGTH_SHORT).show()
                                    } else if (!isExportingWav) {
                                        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
                                        isExportingWav = true
                                        exportProgress = 0f
                                        thread {
                                            val savedPath = engine.renderFileWithEchoToWav(context) { p ->
                                                mainHandler.post { exportProgress = p.coerceIn(0f, 1f) }
                                            }
                                            mainHandler.post {
                                                isExportingWav = false
                                                savedRecordings = engine.listSavedWavFiles(context)
                                                Toast.makeText(
                                                    context,
                                                    if (savedPath != null) "✅ Saved WAV to Downloads!" else "Export failed",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))
                            ) {
                                Text(
                                    if (isExportingWav) "⏳ RENDERING WAV... ${(exportProgress * 100).toInt()}%" else "⬇ SAVE WITH ECHO (WAV)",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                            if (isExportingWav) {
                                LinearProgressIndicator(
                                    progress = { exportProgress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = Color(0xFF059669),
                                    trackColor = Color(0xFFE2E8F0)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color(0xFFD6D3D1), RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("📂 SAVED RECORDINGS (${savedRecordings.size})", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF2554C7))
                                        Text("Stored in Downloads folder", fontSize = 9.sp, color = Color(0xFF64748B))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFFE2E8F0))
                                                .clickable { savedRecordings = engine.listSavedWavFiles(context) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("↻", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF1E293B))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF2554C7))
                                                .clickable {
                                                    try {
                                                        val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                        context.startActivity(intent)
                                                    } catch (_: Throwable) {
                                                        Toast.makeText(context, "Open Files → Downloads folder", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Text("Open Folder", fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White)
                                        }
                                    }
                                }

                                if (savedRecordings.isEmpty()) {
                                    Text(
                                        "No recordings yet. Tap ● RECORD on the pedal or SAVE WITH ECHO above!",
                                        fontSize = 11.sp,
                                        color = Color(0xFF64748B)
                                    )
                                } else {
                                    Text("Hold any recording for Share / Delete options", fontSize = 9.sp, color = Color(0xFF64748B))
                                    val dateFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                                    savedRecordings.forEach { item ->
                                        val kbSize = (item.sizeBytes / 1024L).coerceAtLeast(1L)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFFF8FAFC))
                                                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
                                                .pointerInput(item.uri) {
                                                    detectTapGestures(
                                                        onLongPress = {
                                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                            selectedRecordingForAction = item
                                                        }
                                                    )
                                                }
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                                Text(item.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${dateFmt.format(Date(item.dateModifiedMs))} • ${kbSize} KB", fontSize = 9.sp, color = Color(0xFF64748B))
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(Color(0xFF059669))
                                                        .clickable {
                                                            engine.ensureStarted(context)
                                                            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
                                                            isDecodingAudio = true
                                                            decodeProgress = 0.01f
                                                            loadedFileName = "Decoding ${item.name}..."
                                                            thread {
                                                                val ok = engine.decodeAudioUri(context, item.uri) { p ->
                                                                    mainHandler.post { decodeProgress = p.coerceIn(0f, 1f) }
                                                                }
                                                                mainHandler.post {
                                                                    isDecodingAudio = false
                                                                    if (ok && engine.fileTotalSamples > 0L) {
                                                                        decodeProgress = 1f
                                                                        engine.filePositionSamples = 0L
                                                                        engine.isFilePlaying = true
                                                                        loadedFileName = item.name
                                                                        isBypassed = false
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                                ) {
                                                    Text("▶", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(Color(0xFF0284C7))
                                                        .clickable { selectedRecordingForAction = item }
                                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                                ) {
                                                    Text("•••", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        PresetRackDrawer(
                            presetQuery = presetQuery,
                            onPresetQueryChange = { presetQuery = it },
                            presetCategory = presetCategory,
                            onPresetCategoryChange = { presetCategory = it },
                            onSelectPreset = { p ->
                                val foundMode = DELAY_MODES.indexOfFirst { it.name == p.modeName }
                                if (foundMode >= 0) modeIdx = foundMode
                                level = p.level / 10f
                                feedback = p.feedback / 10f
                                timeNorm = p.time / 10f
                                pingPong = p.pingPong
                                isBypassed = false
                                activeTab = 0
                                Toast.makeText(context, "Loaded: ${p.name}", Toast.LENGTH_SHORT).show()
                            },
                            onClose = { activeTab = 0 }
                        )
                    }

                    3 -> {
                        EqualizerDrawer(
                            engine = engine,
                            appMasterOn = appMasterOn,
                            onAppMasterChange = { en ->
                                appMasterOn = en
                                EngineHolder.appMasterEnabled = en
                                GlobalAudioBooster.applyAll()
                            },
                            backgroundModeOn = backgroundModeOn,
                            onBackgroundModeChange = { en ->
                                backgroundModeOn = en
                                EngineHolder.backgroundModeEnabled = en
                                if (en && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            eqBands = eq10Bands,
                            eqEnabled = eqMasterOn,
                            onEqEnabledChange = { en ->
                                eqMasterOn = en
                                GlobalAudioBooster.eqEnabled = en
                                GlobalAudioBooster.applyAll()
                            },
                            bassBoostOn = bassBoostOn,
                            onBassBoostOnChange = { en ->
                                bassBoostOn = en
                                GlobalAudioBooster.bassBoostEnabled = en
                                GlobalAudioBooster.applyAll()
                            },
                            bassStrength = bassStrength,
                            onBassStrengthChange = { v ->
                                bassStrength = v
                                GlobalAudioBooster.bassBoostStrength = v
                                GlobalAudioBooster.applyAll()
                            },
                            loudnessOn = loudnessOn,
                            onLoudnessOnChange = { en ->
                                loudnessOn = en
                                GlobalAudioBooster.loudnessEnabled = en
                                GlobalAudioBooster.applyAll()
                            },
                            loudnessStrength = loudnessStrength,
                            onLoudnessStrengthChange = { v ->
                                loudnessStrength = v
                                GlobalAudioBooster.loudnessStrength = v
                                GlobalAudioBooster.applyAll()
                            },
                            virtualizerOn = virtualizerOn,
                            onVirtualizerOnChange = { en ->
                                virtualizerOn = en
                                GlobalAudioBooster.virtualizerEnabled = en
                                GlobalAudioBooster.applyAll()
                            },
                            virtualizerStrength = virtualizerStrength,
                            onVirtualizerStrengthChange = { v ->
                                virtualizerStrength = v
                                GlobalAudioBooster.virtualizerStrength = v
                                GlobalAudioBooster.applyAll()
                            },
                            volumeBoost = volumeBoost,
                            onVolumeBoostChange = { v ->
                                volumeBoost = v
                                GlobalAudioBooster.volumeBooster = v
                                GlobalAudioBooster.applyAll()
                            },
                            onClose = { activeTab = 0 }
                        )
                    }

                    4 -> {
                        ThemesDrawer(
                            darkDeckMode = darkDeckMode,
                            onDarkDeckModeChange = { darkDeckMode = it },
                            themeIdx = themeIdx,
                            onSelectTheme = { idx -> themeIdx = idx; activeTab = 0 },
                            onClose = { activeTab = 0 }
                        )
                    }

                    5 -> {
                        DrawerHeader("Studio Settings", "KNOB DESIGN, SIZE SLIDERS, BT MIC, EQ & FX") { activeTab = 0 }
                        Spacer(Modifier.height(10.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(12.dp)
                            ) {
                                Text("✨ KNOB DESIGN STYLE", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF2554C7))
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    KnobStyleOption.values().forEach { style ->
                                        val isSel = knobStyleOption == style
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSel) Color(0xFF2554C7) else Color(0xFFF1F5F9))
                                                .border(1.dp, if (isSel) Color(0xFF1D4ED8) else Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                                .clickable { knobStyleOption = style }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                style.label,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSel) Color.White else Color(0xFF1E293B),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("🎛️ HARDWARE SIZE SLIDERS", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF2554C7))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Knob Size", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(82.dp))
                                    Slider(
                                        value = knobSizeScale,
                                        onValueChange = { knobSizeScale = it },
                                        valueRange = 0.70f..1.25f,
                                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                                    )
                                    Text("${(knobSizeScale * 100).roundToInt()}%", fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(42.dp), textAlign = TextAlign.End)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Button Size", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(82.dp))
                                    Slider(
                                        value = buttonSizeScale,
                                        onValueChange = { buttonSizeScale = it },
                                        valueRange = 0.75f..1.25f,
                                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                                    )
                                    Text("${(buttonSizeScale * 100).roundToInt()}%", fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(42.dp), textAlign = TextAlign.End)
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("📶 MASTER, BACKGROUND & PRO FX SWITCHES", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF2554C7))

                                SwitchSettingRow(
                                    title = "Full App Audio Engine",
                                    subtitle = "Master ON/OFF switch for all audio & booster FX",
                                    checked = appMasterOn,
                                    onCheckedChange = { enabled ->
                                        appMasterOn = enabled
                                        EngineHolder.appMasterEnabled = enabled
                                        GlobalAudioBooster.applyAll()
                                    }
                                )
                                SwitchSettingRow(
                                    title = "Background FX (Ongoing Audio)",
                                    subtitle = "Keep live mic & audio deck FX running when screen is off",
                                    checked = backgroundModeOn,
                                    onCheckedChange = { enabled ->
                                        backgroundModeOn = enabled
                                        EngineHolder.backgroundModeEnabled = enabled
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                )
                                SwitchSettingRow(
                                    title = "Bluetooth Headset Mic (BT SCO)",
                                    subtitle = "Use connected Bluetooth microphone for input",
                                    checked = btMicOn,
                                    onCheckedChange = { btMicOn = it }
                                )
                                SwitchSettingRow(
                                    title = "Studio Hall Reverb",
                                    subtitle = "Lush acoustic dome tail layered with delay",
                                    checked = reverbOn,
                                    onCheckedChange = { reverbOn = it }
                                )
                                SwitchSettingRow(
                                    title = "Vocal Compressor",
                                    subtitle = "Smooth dynamic leveling for loud recitations",
                                    checked = compressorOn,
                                    onCheckedChange = { compressorOn = it }
                                )
                                SwitchSettingRow(
                                    title = "Noise Gate",
                                    subtitle = "Cuts background room hiss between phrases",
                                    checked = noiseGateOn,
                                    onCheckedChange = { noiseGateOn = it }
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("🔊 PREAMP & OUTPUT BOOST", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF2554C7))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Mic Boost", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(68.dp))
                                    Slider(
                                        value = micBoostDb,
                                        onValueChange = { micBoostDb = it },
                                        valueRange = 0f..24f,
                                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                                    )
                                    Text("+${micBoostDb.roundToInt()}dB", fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Out Boost", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(68.dp))
                                    Slider(
                                        value = outBoostDb,
                                        onValueChange = { outBoostDb = it },
                                        valueRange = 0f..12f,
                                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                                    )
                                    Text("+${outBoostDb.roundToInt()}dB", fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                                }
                            }

                            val bandLabels = listOf("80 Hz", "250 Hz", "1 kHz", "4 kHz", "10 kHz")
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("🎚️ 5-BAND VOCAL EQUALIZER", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF2554C7))
                                bandLabels.forEachIndexed { idx, freqLbl ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(freqLbl, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(52.dp))
                                        Slider(
                                            value = eqValues[idx],
                                            onValueChange = { v ->
                                                eqValues[idx] = v
                                                engine.setEqBand(idx, v)
                                            },
                                            valueRange = -12f..12f,
                                            modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                                        )
                                        val dbInt = eqValues[idx].roundToInt()
                                        Text(
                                            "${if (dbInt > 0) "+" else ""}${dbInt}dB",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.width(42.dp),
                                            textAlign = TextAlign.End
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = { showAppTour = true },
                                modifier = Modifier.fillMaxWidth().height(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F172A))
                            ) {
                                Text("📖 Show App Tour & Feature Guide", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        if (showAppTour) {
            AppTourDialog(
                onFinishOrSkip = {
                    appPrefs.edit().putBoolean("onboarding_seen", true).apply()
                    showAppTour = false
                }
            )
        }

        if (editKnobTitle != null) {
            AlertDialog(
                onDismissRequest = { editKnobTitle = null },
                title = { Text("Set $editKnobTitle (0.0 – 10.0)", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = editKnobInput,
                        onValueChange = { editKnobInput = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val parsed = editKnobInput.toFloatOrNull()?.coerceIn(0f, 10f)
                        if (parsed != null) {
                            when (editKnobTitle) {
                                "E.LEVEL" -> level = parsed / 10f
                                "FEEDBACK" -> feedback = parsed / 10f
                                "TIME" -> timeNorm = parsed / 10f
                            }
                        }
                        editKnobTitle = null
                    }) { Text("Apply") }
                },
                dismissButton = {
                    TextButton(onClick = { editKnobTitle = null }) { Text("Cancel") }
                }
            )
        }

        if (showExitConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showExitConfirmDialog = false },
                title = { Text("Turn Off & Leave App?", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) },
                text = {
                    Text(
                        "Would you like to turn off the full app, stop all background and foreground audio/FX, and leave the app?",
                        fontSize = 13.sp,
                        color = Color(0xFF334155)
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showExitConfirmDialog = false
                        EngineHolder.appMasterEnabled = false
                        EngineHolder.backgroundModeEnabled = false
                        engine.micEnabled = false
                        engine.isFilePlaying = false
                        engine.isBypassed = true
                        GlobalAudioBooster.applyAll()
                        GlobalAudioBooster.releaseEffects()
                        DelayAudioService.stop(context)
                        engine.stopAll(context)
                        (context as? android.app.Activity)?.finishAffinity()
                    }) {
                        Text("Yes", color = Color(0xFFDC2626), fontWeight = FontWeight.ExtraBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExitConfirmDialog = false }) {
                        Text("No", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        if (selectedRecordingForAction != null) {
            val item = selectedRecordingForAction!!
            AlertDialog(
                onDismissRequest = { selectedRecordingForAction = null },
                title = { Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                text = { Text("Choose an action for this recording:", fontSize = 12.sp, color = Color(0xFF475569)) },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            selectedRecordingForAction = null
                            try {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "audio/wav"
                                    putExtra(Intent.EXTRA_STREAM, item.uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share WAV Recording"))
                            } catch (_: Throwable) {
                                Toast.makeText(context, "Unable to share recording", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("📤 Share", fontWeight = FontWeight.Bold) }
                        TextButton(onClick = {
                            selectedRecordingForAction = null
                            if (engine.deleteSavedRecording(context, item)) {
                                savedRecordings = engine.listSavedWavFiles(context)
                                Toast.makeText(context, "Deleted recording", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Could not delete recording", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("🗑️ Delete", color = Color(0xFFE11D48), fontWeight = FontWeight.Bold) }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedRecordingForAction = null }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
fun AppTourDialog(onFinishOrSkip: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val steps = listOf(
        Triple(
            "1/4 • Studio Delay Pedal",
            "Live Echo, Tap Tempo & 3 Knob Styles",
            "Turn E.LEVEL, FEEDBACK, and TIME (or tap any number to type exact values). Use TAP TEMPO, PING-PONG stereo bounce, HOLD loop, and toggle 🔊 ENGINE: ON right from the main screen."
        ),
        Triple(
            "2/4 • File Echo & 2.0 GB+ Deck",
            "Stream Large Audio + Live % Progress",
            "Load MP3, WAV, M4A, OGG, or FLAC files up to 2.0 GB+ with live % decode progress. Scrub playback, export with echo directly to Downloads, and long-press saved recordings to Share or Delete."
        ),
        Triple(
            "3/4 • Equalizer & Volume Booster",
            "10-Band EQ, Bass, Loudness & Virtualizer",
            "Open the Equalizer tab in the bottom bar to sculpt sound with the 10-band interactive curve, presets, Bass Boost, Loudness, Virtualizer, and 0–200% Volume Booster."
        ),
        Triple(
            "4/4 • Background FX & Quick Exit",
            "Keep Playing Screen-Off or Stop Cleanly",
            "Background Mode keeps your audio and effects running with notification controls. Customize Knob Design (Normal / Premium / Ultra Premium) & Size Sliders in Settings, or tap the red Power icon to turn off & exit."
        )
    )
    val (title, subtitle, body) = steps[step]

    AlertDialog(
        onDismissRequest = onFinishOrSkip,
        title = {
            Column {
                Text(title, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2554C7))
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(body, fontSize = 13.sp, color = Color(0xFF334155), lineHeight = 19.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    steps.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (idx <= step) Color(0xFF2554C7) else Color(0xFFE2E8F0))
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (step < steps.lastIndex) step++ else onFinishOrSkip()
            }) {
                Text(
                    if (step < steps.lastIndex) "Next →" else "Get Started",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF2554C7)
                )
            }
        },
        dismissButton = {
            Row {
                if (step > 0) {
                    TextButton(onClick = { step-- }) {
                        Text("Back", fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = onFinishOrSkip) {
                    Text("Skip", fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                }
            }
        }
    )
}

@Composable
fun ColumnScope.PresetRackDrawer(
    presetQuery: String,
    onPresetQueryChange: (String) -> Unit,
    presetCategory: String,
    onPresetCategoryChange: (String) -> Unit,
    onSelectPreset: (DelayPreset) -> Unit,
    onClose: () -> Unit
) {
    DrawerHeader("Preset Rack", "22 PRO PRESETS — NAAT, QASIDA & STUDIO FX", onClose)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = presetQuery,
        onValueChange = onPresetQueryChange,
        placeholder = { Text("Search kalam or preset name...", fontSize = 12.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    )
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("All" to "All (22)", "Naat" to "Naat (11)", "Qasida" to "Qasida (3)", "Studio FX" to "Studio FX (8)").forEach { (key, label) ->
            val selected = presetCategory == key
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) Color(0xFF2554C7) else Color(0xFFE7E5E4))
                    .clickable { onPresetCategoryChange(key) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(label, color = if (selected) Color.White else Color(0xFF334155), fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val filtered = PRO_PRESETS.filter {
            (presetCategory == "All" || it.category == presetCategory) &&
            (it.name.contains(presetQuery, ignoreCase = true) || it.category.contains(presetQuery, ignoreCase = true))
        }
        filtered.forEach { p ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFE7E5E4), RoundedCornerShape(14.dp))
                    .clickable { onSelectPreset(p) }
                    .padding(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${p.category.uppercase()} • ${p.modeName}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                    Text("● READY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                }
                Spacer(Modifier.height(3.dp))
                Text("${p.id}. ${p.name}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFF1F5F9))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("E.LVL ${p.level}", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text("FB ${p.feedback}", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text("TIME ${p.time}", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text("PP ${if (p.pingPong) "ON" else "OFF"}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2554C7))
                }
            }
        }
    }
}

@Composable
fun ColumnScope.ThemesDrawer(
    darkDeckMode: Boolean,
    onDarkDeckModeChange: (Boolean) -> Unit,
    themeIdx: Int,
    onSelectTheme: (Int) -> Unit,
    onClose: () -> Unit
) {
    DrawerHeader("Themes", "8 STUDIO FINISHES + LIGHT & DARK DECK", onClose)
    Spacer(Modifier.height(10.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("Dark Studio Chassis", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = Color(0xFF0F172A))
            Text("Switch lower pedal body between Light & Dark", fontSize = 10.sp, color = Color(0xFF64748B))
        }
        Switch(checked = darkDeckMode, onCheckedChange = onDarkDeckModeChange)
    }

    Spacer(Modifier.height(10.dp))
    Column(
        modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val rows = CHASSIS_THEMES.chunked(2)
        rows.forEachIndexed { rIdx, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEachIndexed { cIdx, item ->
                    val idx = rIdx * 2 + cIdx
                    val selected = themeIdx == idx
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .border(2.dp, if (selected) Color(0xFF2554C7) else Color(0xFFE7E5E4), RoundedCornerShape(16.dp))
                            .clickable { onSelectTheme(idx) }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(item.chassisBg)
                                .border(1.dp, item.chassisBorder, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(25.dp)
                                    .background(item.deckBg),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(3) {
                                    Box(Modifier.size(9.dp).clip(CircleShape).background(item.knobTop))
                                }
                            }
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Delay", color = item.accentBlue, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(item.name, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF1E293B))
                    }
                }
            }
        }
    }
}

@Composable
fun SwitchSettingRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF0F172A))
            Text(subtitle, fontSize = 10.sp, color = Color(0xFF64748B))
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun LedMeter8(label: String, peak: Float) {
    val litCount = ((peak / 0.45f) * 8f).roundToInt().coerceIn(0, 8)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Color(0xFF9CA3AF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (i in 0 until 8) {
                val barColor = when {
                    i >= litCount -> Color(0xFF262626)
                    i < 5 -> Color(0xFF34D399)
                    i < 7 -> Color(0xFFFBBF24)
                    else -> Color(0xFFF43F5E)
                }
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
fun StudioHardwareKnob(
    label: String,
    value: Float,
    sizeSpec: KnobSizeOption,
    knobStyle: KnobStyleOption = KnobStyleOption.PREMIUM,
    knobTop: Color,
    knobEdge: Color,
    arcColor: Color,
    locked: Boolean,
    onValueChange: (Float) -> Unit,
    onTapNumber: () -> Unit
) {
    val clamped = value.coerceIn(0f, 1f)
    val latestVal by rememberUpdatedState(clamped)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color(0xFFE5E7EB), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(sizeSpec.outerDp)
                .pointerInput(locked) {
                    if (!locked) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = (-dragAmount.y + dragAmount.x * 0.4f) / 360f
                            onValueChange((latestVal + delta).coerceIn(0f, 1f))
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tickCount = if (knobStyle == KnobStyleOption.ULTRA_PREMIUM) 20 else 10
                for (t in 0..tickCount) {
                    val deg = 135f + (t / tickCount.toFloat()) * 270f
                    val rad = Math.toRadians(deg.toDouble())
                    val r1 = size.minDimension * 0.44f
                    val r2 = size.minDimension * 0.49f
                    val isLit = (t / tickCount.toFloat()) <= clamped
                    drawLine(
                        color = if (knobStyle == KnobStyleOption.ULTRA_PREMIUM && isLit) arcColor else Color(0xFF64748B),
                        start = Offset(center.x + (r1 * cos(rad)).toFloat(), center.y + (r1 * sin(rad)).toFloat()),
                        end = Offset(center.x + (r2 * cos(rad)).toFloat(), center.y + (r2 * sin(rad)).toFloat()),
                        strokeWidth = if (knobStyle == KnobStyleOption.ULTRA_PREMIUM) 1.8.dp.toPx() else 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                val stroke = when (knobStyle) {
                    KnobStyleOption.NORMAL -> 2.5.dp.toPx()
                    KnobStyleOption.PREMIUM -> 3.4.dp.toPx()
                    KnobStyleOption.ULTRA_PREMIUM -> 4.2.dp.toPx()
                }
                val inset = 7.dp.toPx()
                drawArc(
                    color = Color(0xFF1E293B),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                if (knobStyle == KnobStyleOption.ULTRA_PREMIUM) {
                    drawArc(
                        color = arcColor.copy(alpha = 0.25f),
                        startAngle = 135f,
                        sweepAngle = 270f * clamped,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        style = Stroke(width = stroke * 2.1f, cap = StrokeCap.Round)
                    )
                }
                drawArc(
                    color = arcColor,
                    startAngle = 135f,
                    sweepAngle = 270f * clamped,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }

            val capBrush = when (knobStyle) {
                KnobStyleOption.NORMAL -> Brush.verticalGradient(listOf(knobTop, knobEdge))
                KnobStyleOption.PREMIUM -> Brush.radialGradient(listOf(knobTop, knobEdge, Color(0xFF1E2436)))
                KnobStyleOption.ULTRA_PREMIUM -> Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.9f), knobTop, knobEdge, Color(0xFF0B0F19))
                )
            }
            Box(
                modifier = Modifier
                    .size(sizeSpec.capDp)
                    .clip(CircleShape)
                    .background(capBrush)
                    .then(
                        if (knobStyle == KnobStyleOption.ULTRA_PREMIUM) {
                            Modifier.border(1.5.dp, arcColor.copy(alpha = 0.7f), CircleShape)
                        } else if (knobStyle == KnobStyleOption.PREMIUM) {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val rad = Math.toRadians((135f + clamped * 270f).toDouble())
                    val rOut = size.minDimension * 0.43f
                    val rIn = size.minDimension * 0.12f
                    drawLine(
                        color = if (knobStyle == KnobStyleOption.ULTRA_PREMIUM) arcColor else Color.White,
                        start = Offset(center.x + (rIn * cos(rad)).toFloat(), center.y + (rIn * sin(rad)).toFloat()),
                        end = Offset(center.x + (rOut * cos(rad)).toFloat(), center.y + (rOut * sin(rad)).toFloat()),
                        strokeWidth = if (knobStyle == KnobStyleOption.ULTRA_PREMIUM) 3.dp.toPx() else 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "−",
                color = Color(0xFF9CA3AF),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { if (!locked) onValueChange((clamped - 0.01f).coerceIn(0f, 1f)) }
                    .padding(horizontal = 4.dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable { onTapNumber() }
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    String.format("%.1f", clamped * 10f),
                    color = Color(0xFFE5E7EB),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Text(
                "+",
                color = Color(0xFF9CA3AF),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { if (!locked) onValueChange((clamped + 0.01f).coerceIn(0f, 1f)) }
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
fun ModeTextPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (selected) Color(0xFF38BDF8) else Color(0xFF9CA3AF),
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
        fontSize = 8.sp,
        modifier = Modifier.clickable { onClick() }
    )
}

@Composable
fun BlueTactileBtn(label: String, btnSize: ButtonSizeOption, textColor: Color = Color.White, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(btnSize.btnWidth)
            .height(btnSize.btnHeight)
            .clip(RoundedCornerShape(7.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3568D4), Color(0xFF234BA8))))
            .border(1.dp, Color(0xFF163172), RoundedCornerShape(7.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = textColor, fontSize = btnSize.btnText, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun DrawerHeader(title: String, subtitle: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
            Text(subtitle, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B), letterSpacing = 0.8.sp)
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.1f))
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Text("✕", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF334155))
        }
    }
}
// === END OF FILE ===
