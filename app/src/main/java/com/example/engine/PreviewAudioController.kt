package com.example.engine

import android.media.MediaPlayer
import com.example.model.AudioTrackClip
import com.example.model.VideoProject
import kotlin.math.abs

class PreviewAudioController {

  private val players = mutableMapOf<String, MediaPlayer>()
  private var isPlaying = false

  fun sync(project: VideoProject, timeMs: Long, playing: Boolean) {
    isPlaying = playing
    val activeIds = project.audioClips.map { it.id }.toSet()

    // Release removed clips
    val toRemove = players.keys.filter { it !in activeIds }
    toRemove.forEach { id ->
      runCatching {
        players.remove(id)?.apply {
          if (isPlaying) stop()
          release()
        }
      }
    }

    for (clip in project.audioClips) {
      val shouldBeActive = playing && timeMs in clip.startTimeMs..clip.endTimeMs
      if (!shouldBeActive) {
        players[clip.id]?.let { mp ->
          if (mp.isPlaying) runCatching { mp.pause() }
        }
        continue
      }

      val mp = players.getOrPut(clip.id) { createPlayer(clip) ?: return@sync }
      val targetPosMs = (timeMs - clip.startTimeMs + clip.trimStartMs).toInt().coerceAtLeast(0)
      val gain = computeAudioGain(clip, timeMs)
      runCatching { mp.setVolume(gain, gain) }

      if (!mp.isPlaying) {
        runCatching {
          mp.seekTo(targetPosMs)
          mp.start()
        }
      } else {
        val drift = abs(mp.currentPosition - targetPosMs)
        if (drift > 180) {
          runCatching { mp.seekTo(targetPosMs) }
        }
      }
    }
  }

  fun pauseAll() {
    isPlaying = false
    players.values.forEach { mp ->
      if (mp.isPlaying) runCatching { mp.pause() }
    }
  }

  fun release() {
    players.values.forEach { mp ->
      runCatching {
        if (mp.isPlaying) mp.stop()
        mp.release()
      }
    }
    players.clear()
  }

  private fun createPlayer(clip: AudioTrackClip): MediaPlayer? {
    return runCatching {
      MediaPlayer().apply {
        setDataSource(clip.localPath)
        prepare()
      }
    }.getOrNull()
  }

  private fun computeAudioGain(clip: AudioTrackClip, timeMs: Long): Float {
    val local = timeMs - clip.startTimeMs
    val inGain = if (clip.fadeInMs > 0L) (local.toFloat() / clip.fadeInMs).coerceIn(0f, 1f) else 1f
    val rem = clip.endTimeMs - timeMs
    val outGain = if (clip.fadeOutMs > 0L) (rem.toFloat() / clip.fadeOutMs).coerceIn(0f, 1f) else 1f
    return (clip.volume * minOf(inGain, outGain)).coerceIn(0f, 1f)
  }
}
