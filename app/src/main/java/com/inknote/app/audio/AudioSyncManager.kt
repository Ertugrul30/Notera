package com.inknote.app.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Ses kaydı ve yazı senkronizasyonu (Audio Sync) anlık durumu.
 */
@Immutable
data class AudioSyncState(
    val isRecording: Boolean = false,
    val isPlaying: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val playbackPositionMs: Long = 0L,
    val playbackDurationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val activeAudioFilePath: String? = null
)

/**
 * [MediaRecorder] ve [MediaPlayer] ile ders/toplantı sesi kaydeden,
 * `1.0x / 1.5x / 2.0x` oynatma hızı, ileri/geri sarma (`seekTo`) ve
 * el yazısı vuruşlarının zaman damgasıyla (`audioTimestampMs`) tam senkronize
 * oynatma sağlayan yönetici sınıf.
 */
class AudioSyncManager(
    private val appContext: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(AudioSyncState())
    val state: StateFlow<AudioSyncState> = _state.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null
    private var recordStartRealtimeMs: Long = 0L

    fun setLoadedAudioFile(path: String?) {
        val validPath = path?.takeIf { File(it).exists() }
        _state.update { it.copy(activeAudioFilePath = validPath) }
    }

    /**
     * Yeni bir ses kaydı başlatır ve geçen süreyi (`recordingElapsedMs`) canlı günceller.
     * [noiseSuppressionEnabled] açıkken Android'in donanım gürültü bastırma ve otomatik kazanç
     * kontrolü sağlayan `VOICE_COMMUNICATION` ses kaynağını kullanır; desteklemeyen cihazlarda
     * güvenli biçimde `MIC` kaynağına düşer.
     */
    fun startRecording(noteId: String, noiseSuppressionEnabled: Boolean = true): Result<String> = runCatching {
        stopPlayback()
        stopRecordingInternal()

        val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
        val outputFile = File(audioDir, "${noteId}_${System.currentTimeMillis()}.m4a")

        fun buildAndStart(audioSource: Int): MediaRecorder {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            return rec.apply {
                setAudioSource(audioSource)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
        }

        val recorder = if (noiseSuppressionEnabled) {
            runCatching { buildAndStart(MediaRecorder.AudioSource.VOICE_COMMUNICATION) }
                .getOrElse { buildAndStart(MediaRecorder.AudioSource.MIC) }
        } else {
            buildAndStart(MediaRecorder.AudioSource.MIC)
        }

        mediaRecorder = recorder
        recordStartRealtimeMs = SystemClock.elapsedRealtime()

        _state.update {
            it.copy(
                isRecording = true,
                isPlaying = false,
                recordingElapsedMs = 0L,
                activeAudioFilePath = outputFile.absolutePath
            )
        }

        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && _state.value.isRecording) {
                val elapsed = SystemClock.elapsedRealtime() - recordStartRealtimeMs
                _state.update { it.copy(recordingElapsedMs = elapsed) }
                delay(100L)
            }
        }

        outputFile.absolutePath
    }

    /** Aktif ses kaydını durdurur; dosya yolu ve toplam süreyi döndürür. */
    fun stopRecording(): Pair<String?, Long> {
        val path = _state.value.activeAudioFilePath
        val duration = _state.value.recordingElapsedMs
        stopRecordingInternal()
        _state.update { it.copy(isRecording = false) }
        return path to duration
    }

    /** Ses kaydını belirtilen [positionMs] milisaniyesinden başlatarak oynatır. */
    fun playFrom(filePath: String, positionMs: Long = 0L): Result<Unit> = runCatching {
        val file = File(filePath)
        require(file.exists()) { "Ses kaydı dosyası bulunamadı." }

        if (_state.value.isRecording) {
            stopRecording()
        }
        stopPlayback()

        val speed = _state.value.playbackSpeed
        val player = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            prepare()
            val safeSeek = positionMs.toInt().coerceIn(0, duration.coerceAtLeast(0))
            seekTo(safeSeek)
            runCatching {
                playbackParams = playbackParams.setSpeed(speed)
            }
            setOnCompletionListener {
                stopPlayback()
            }
            start()
        }

        mediaPlayer = player
        _state.update {
            it.copy(
                isPlaying = true,
                activeAudioFilePath = filePath,
                playbackDurationMs = player.duration.toLong().coerceAtLeast(1L),
                playbackPositionMs = positionMs
            )
        }

        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && _state.value.isPlaying) {
                val pos = runCatching { mediaPlayer?.currentPosition?.toLong() }.getOrNull() ?: break
                _state.update { it.copy(playbackPositionMs = pos) }
                delay(100L)
            }
        }
    }

    fun togglePlayback(filePath: String) {
        val current = _state.value
        if (current.isPlaying && current.activeAudioFilePath == filePath) {
            stopPlayback()
        } else {
            playFrom(filePath, 0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val safe = positionMs.toInt().coerceIn(0, player.duration.coerceAtLeast(0))
        runCatching {
            player.seekTo(safe)
            _state.update { it.copy(playbackPositionMs = safe.toLong()) }
        }
    }

    fun cyclePlaybackSpeed() {
        val nextSpeed = when (_state.value.playbackSpeed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _state.update { it.copy(playbackSpeed = nextSpeed) }
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.playbackParams = player.playbackParams.setSpeed(nextSpeed)
                }
            }
        }
    }

    fun stopPlayback() {
        tickerJob?.cancel()
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        _state.update { it.copy(isPlaying = false, playbackPositionMs = 0L) }
    }

    private fun stopRecordingInternal() {
        tickerJob?.cancel()
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        }
        mediaRecorder = null
    }

    fun release() {
        stopRecordingInternal()
        stopPlayback()
    }
}
