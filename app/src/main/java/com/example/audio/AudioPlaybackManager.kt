package com.example.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.domain.model.CallRecording
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AudioPlaybackState(
    val activeRecordingId: Long? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

class AudioPlaybackManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var progressJob: Job? = null

    private val _playbackState = MutableStateFlow(AudioPlaybackState())
    val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        val existing = player
        if (existing != null) return existing
        return ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _playbackState.update { it.copy(isPlaying = isPlaying) }
                    if (isPlaying) {
                        startProgressLoop()
                    } else {
                        progressJob?.cancel()
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        val dur = duration.coerceAtLeast(0L)
                        _playbackState.update { it.copy(durationMs = dur, errorMessage = null) }
                    } else if (playbackState == Player.STATE_ENDED) {
                        progressJob?.cancel()
                        seekTo(0L)
                        pause()
                        _playbackState.update {
                            it.copy(isPlaying = false, currentPositionMs = 0L)
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    progressJob?.cancel()
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            errorMessage = "Error al reproducir MP3: ${error.localizedMessage ?: "archivo dañado"}"
                        )
                    }
                }
            })
            player = this
        }
    }

    fun togglePlayPause(recording: CallRecording) {
        val file = File(recording.filePath)
        if (!file.exists() || file.length() == 0L) {
            _playbackState.update {
                it.copy(
                    activeRecordingId = recording.id,
                    isPlaying = false,
                    errorMessage = "El archivo MP3 no existe o está vacío."
                )
            }
            return
        }

        val exo = ensurePlayer()
        val currentState = _playbackState.value

        if (currentState.activeRecordingId == recording.id) {
            if (exo.isPlaying) {
                exo.pause()
            } else {
                exo.play()
            }
            return
        }

        runCatching {
            exo.stop()
            exo.clearMediaItems()
            exo.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            exo.playbackParameters = PlaybackParameters(currentState.playbackSpeed)
            exo.prepare()
            exo.play()
            _playbackState.update {
                it.copy(
                    activeRecordingId = recording.id,
                    currentPositionMs = 0L,
                    durationMs = (recording.durationSeconds * 1000L).coerceAtLeast(0L),
                    errorMessage = null
                )
            }
        }.onFailure { err ->
            _playbackState.update {
                it.copy(
                    activeRecordingId = recording.id,
                    isPlaying = false,
                    errorMessage = "No se pudo abrir el audio: ${err.message}"
                )
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val exo = player ?: return
        val clamped = positionMs.coerceIn(0L, exo.duration.coerceAtLeast(0L))
        exo.seekTo(clamped)
        _playbackState.update { it.copy(currentPositionMs = clamped) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val normalized = speed.coerceIn(0.5f, 2.5f)
        player?.playbackParameters = PlaybackParameters(normalized)
        _playbackState.update { it.copy(playbackSpeed = normalized) }
    }

    fun stopIfPlaying(recordingId: Long) {
        if (_playbackState.value.activeRecordingId == recordingId) {
            progressJob?.cancel()
            player?.stop()
            _playbackState.value = AudioPlaybackState(playbackSpeed = _playbackState.value.playbackSpeed)
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val exo = player ?: break
                _playbackState.update { state ->
                    state.copy(
                        currentPositionMs = exo.currentPosition.coerceAtLeast(0L),
                        durationMs = exo.duration.coerceAtLeast(state.durationMs)
                    )
                }
                delay(200L)
            }
        }
    }

    fun release() {
        progressJob?.cancel()
        player?.release()
        player = null
        _playbackState.value = AudioPlaybackState()
    }
}
