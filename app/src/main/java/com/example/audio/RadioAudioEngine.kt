package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class RadioAudioEngine(private val context: Context) {

  companion object {
    const val SAMPLE_RATE = 16000
    const val FRAME_SAMPLES = 320 // 20 ms at 16 kHz
    const val BAR_COUNT = 24
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

  private val playbackQueue =
    Channel<ShortArray>(capacity = 28, onBufferOverflow = BufferOverflow.DROP_OLDEST)

  private var playbackJob: Job? = null
  private var captureJob: Job? = null
  private var loopbackJob: Job? = null

  @Volatile private var micGain: Float = 1.25f

  @Volatile private var squelchLevel: Float = 0.08f

  @Volatile private var speakerphoneEnabled: Boolean = true

  @Volatile private var isTransmittingFlag: Boolean = false

  @Volatile private var isLoopbackActiveFlag: Boolean = false

  private var audioTrack: AudioTrack? = null

  fun updateAudioParams(
    micGain: Float,
    squelchLevel: Float,
    speakerphone: Boolean,
  ) {
    this.micGain = micGain
    val speakerChanged = this.speakerphoneEnabled != speakerphone
    this.squelchLevel = squelchLevel
    this.speakerphoneEnabled = speakerphone
    if (speakerChanged) {
      applyAudioRouting(speakerphone)
      restartPlaybackTrackIfNeeded()
    }
  }

  private fun applyAudioRouting(speakerphone: Boolean) {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (speakerphone) {
          audioManager.mode = AudioManager.MODE_NORMAL
          audioManager.clearCommunicationDevice()
        } else {
          audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
          val earpiece =
            audioManager.availableCommunicationDevices.firstOrNull {
              it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            }
          if (earpiece != null) {
            audioManager.setCommunicationDevice(earpiece)
          }
        }
      } else {
        @Suppress("DEPRECATION")
        if (speakerphone) {
          audioManager.mode = AudioManager.MODE_NORMAL
          audioManager.isSpeakerphoneOn = true
        } else {
          audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
          audioManager.isSpeakerphoneOn = false
        }
      }
    }
  }

  private fun buildAudioTrack(speakerphone: Boolean): AudioTrack {
    val minBuffer =
      AudioTrack.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    val bufferBytes = (minBuffer * 2).coerceAtLeast(FRAME_SAMPLES * 2 * 4)
    val usage =
      if (speakerphone) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_VOICE_COMMUNICATION
    val contentType =
      if (speakerphone) AudioAttributes.CONTENT_TYPE_SPEECH
      else AudioAttributes.CONTENT_TYPE_SPEECH

    return AudioTrack.Builder()
      .setAudioAttributes(
        AudioAttributes.Builder().setUsage(usage).setContentType(contentType).build()
      )
      .setAudioFormat(
        AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(SAMPLE_RATE)
          .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
          .build()
      )
      .setBufferSizeInBytes(bufferBytes)
      .setTransferMode(AudioTrack.MODE_STREAM)
      .build()
  }

  private fun restartPlaybackTrackIfNeeded() {
    if (playbackJob?.isActive == true) {
      startPlaybackLoop()
    }
  }

  fun startPlaybackLoop() {
    playbackJob?.cancel()
    applyAudioRouting(speakerphoneEnabled)
    val useSpeaker = speakerphoneEnabled
    playbackJob =
      scope.launch {
        val track = buildAudioTrack(useSpeaker)
        audioTrack = track
        runCatching { track.play() }
        try {
          for (chunk in playbackQueue) {
            if (!isActive) break
            if (chunk.isNotEmpty()) {
              track.write(chunk, 0, chunk.size, AudioTrack.WRITE_BLOCKING)
            }
          }
        } finally {
          runCatching {
            track.pause()
            track.flush()
            track.stop()
            track.release()
          }
          if (audioTrack === track) {
            audioTrack = null
          }
        }
      }
  }

  fun enqueueIncomingAudio(samples: ShortArray) {
    if (samples.isEmpty()) return
    playbackQueue.trySend(samples)
  }

  fun playRogerBeep() {
    playbackQueue.trySend(ToneSynthesizer.rogerBeepSamples())
  }

  fun playPttClick() {
    playbackQueue.trySend(ToneSynthesizer.pttClickSamples())
  }

  fun playCallAlert() {
    playbackQueue.trySend(ToneSynthesizer.callAlertSamples())
  }

  @SuppressLint("MissingPermission")
  fun startCapture(
    voxMode: Boolean,
    onLevelAndBars: (Float, List<Float>) -> Unit,
    onVoxStateChanged: (Boolean) -> Unit,
    onEncodedFrame: suspend (ByteArray) -> Unit,
  ) {
    stopCapture()
    isTransmittingFlag = !voxMode
    captureJob =
      scope.launch {
        val minBuf =
          AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        val bufferSize = (minBuf * 2).coerceAtLeast(FRAME_SAMPLES * 2 * 4)

        val recorder =
          try {
            AudioRecord(
              MediaRecorder.AudioSource.VOICE_COMMUNICATION,
              SAMPLE_RATE,
              AudioFormat.CHANNEL_IN_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
              bufferSize,
            )
          } catch (_: Throwable) {
            return@launch
          }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
          recorder.release()
          return@launch
        }

        val aec =
          if (AcousticEchoCanceler.isAvailable()) {
            runCatching { AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true } }
              .getOrNull()
          } else null
        val ns =
          if (NoiseSuppressor.isAvailable()) {
            runCatching { NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true } }
              .getOrNull()
          } else null

        val frameBuffer = ShortArray(FRAME_SAMPLES)
        var voxOpen = false
        var lastVoiceMs = 0L

        try {
          recorder.startRecording()
          while (isActive) {
            var readTotal = 0
            while (readTotal < FRAME_SAMPLES && isActive) {
              val n = recorder.read(frameBuffer, readTotal, FRAME_SAMPLES - readTotal)
              if (n <= 0) break
              readTotal += n
            }
            if (readTotal <= 0) continue

            // Apply mic gain
            val gain = micGain
            if (gain != 1.0f) {
              for (i in 0 until readTotal) {
                val boosted = (frameBuffer[i] * gain).roundToInt().coerceIn(-32768, 32767)
                frameBuffer[i] = boosted.toShort()
              }
            }

            val rms = ImaAdpcmCodec.calculateRmsNormalized(frameBuffer, readTotal)
            val bars = ImaAdpcmCodec.extractWaveformBars(frameBuffer, readTotal, BAR_COUNT)

            if (voxMode) {
              val now = System.currentTimeMillis()
              val threshold = (squelchLevel * 1.35f).coerceAtLeast(0.06f)
              if (rms >= threshold) {
                lastVoiceMs = now
                if (!voxOpen) {
                  voxOpen = true
                  isTransmittingFlag = true
                  onVoxStateChanged(true)
                }
              } else if (voxOpen && now - lastVoiceMs > 750L) {
                voxOpen = false
                isTransmittingFlag = false
                onVoxStateChanged(false)
              }

              if (voxOpen) {
                onLevelAndBars(rms, bars)
                val encoded = ImaAdpcmCodec.encode(frameBuffer, readTotal)
                onEncodedFrame(encoded)
              } else {
                onLevelAndBars(rms * 0.25f, List(BAR_COUNT) { 0.05f })
              }
            } else {
              onLevelAndBars(rms, bars)
              // Squelch noise gate during PTT if user sets squelch > 0
              if (rms >= squelchLevel * 0.5f) {
                val encoded = ImaAdpcmCodec.encode(frameBuffer, readTotal)
                onEncodedFrame(encoded)
              } else {
                // Send quiet comfort frame so stream stays contiguous without hiss
                val quiet = ShortArray(readTotal)
                val encoded = ImaAdpcmCodec.encode(quiet, readTotal)
                onEncodedFrame(encoded)
              }
            }
          }
        } finally {
          isTransmittingFlag = false
          runCatching {
            aec?.release()
            ns?.release()
            recorder.stop()
            recorder.release()
          }
        }
      }
  }

  fun stopCapture() {
    isTransmittingFlag = false
    captureJob?.cancel()
    captureJob = null
  }

  @SuppressLint("MissingPermission")
  fun startLoopbackTest(
    onLevelAndBars: (Float, List<Float>) -> Unit,
    onCompleted: () -> Unit,
  ) {
    stopLoopbackTest()
    stopCapture()
    isLoopbackActiveFlag = true

    loopbackJob =
      scope.launch {
        val minBuf =
          AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        val bufferSize = (minBuf * 2).coerceAtLeast(FRAME_SAMPLES * 2 * 4)

        val recorder =
          try {
            AudioRecord(
              MediaRecorder.AudioSource.VOICE_COMMUNICATION,
              SAMPLE_RATE,
              AudioFormat.CHANNEL_IN_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
              bufferSize,
            )
          } catch (_: Throwable) {
            isLoopbackActiveFlag = false
            onCompleted()
            return@launch
          }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
          recorder.release()
          isLoopbackActiveFlag = false
          onCompleted()
          return@launch
        }

        val frameBuffer = ShortArray(FRAME_SAMPLES)
        val delayQueue = ArrayDeque<ByteArray>()
        val delayFrames = 18 // ~360ms echo delay so user hears their voice clearly
        val startMs = System.currentTimeMillis()

        try {
          recorder.startRecording()
          // Run up to 8 seconds max if user doesn't stop manually
          while (isActive && System.currentTimeMillis() - startMs < 8000L) {
            var readTotal = 0
            while (readTotal < FRAME_SAMPLES && isActive) {
              val n = recorder.read(frameBuffer, readTotal, FRAME_SAMPLES - readTotal)
              if (n <= 0) break
              readTotal += n
            }
            if (readTotal <= 0) continue

            val rms = ImaAdpcmCodec.calculateRmsNormalized(frameBuffer, readTotal)
            val bars = ImaAdpcmCodec.extractWaveformBars(frameBuffer, readTotal, BAR_COUNT)
            onLevelAndBars(rms, bars)

            val encoded = ImaAdpcmCodec.encode(frameBuffer, readTotal)
            delayQueue.addLast(encoded)
            if (delayQueue.size > delayFrames) {
              val oldest = delayQueue.removeFirst()
              val decoded = ImaAdpcmCodec.decode(oldest, FRAME_SAMPLES)
              enqueueIncomingAudio(decoded)
            }
          }
          while (delayQueue.isNotEmpty() && isActive) {
            val oldest = delayQueue.removeFirst()
            val decoded = ImaAdpcmCodec.decode(oldest, FRAME_SAMPLES)
            enqueueIncomingAudio(decoded)
            delay(20L)
          }
        } finally {
          isLoopbackActiveFlag = false
          runCatching {
            recorder.stop()
            recorder.release()
          }
          onCompleted()
        }
      }
  }

  fun stopLoopbackTest() {
    isLoopbackActiveFlag = false
    loopbackJob?.cancel()
    loopbackJob = null
  }

  fun release() {
    stopLoopbackTest()
    stopCapture()
    playbackJob?.cancel()
    playbackJob = null
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        audioManager.clearCommunicationDevice()
      }
      audioManager.mode = AudioManager.MODE_NORMAL
    }
  }
}
