package com.spatialmath.hanoi

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

internal data class AudioPosition(val elapsedMs: Int, val playing: Boolean)

/** All MediaPlayer calls, including preparation and release, use the same background thread. */
internal class OfflineAudioClip(context: Context, private val asset: String) : AutoCloseable {
    private val assets = context.applicationContext.assets
    private val closed = AtomicBoolean(false)
    private var player: MediaPlayer? = null
    var durationMs = 0
        private set
    suspend fun prepare(): Boolean = try {
        withContext(dispatcher) {
            if (closed.get()) return@withContext false
            if (player != null) return@withContext true
            val created = MediaPlayer()
            player = created
            livePlayers.incrementAndGet()
            assets.openFd(asset).use { created.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            created.prepare()
            durationMs = created.duration
            !closed.get()
        }
    } catch (error: Exception) {
        close()
        if (error is CancellationException) throw error
        Log.w("SpatialMath", "Offline voice unavailable; text remains active", error)
        false
    }
    suspend fun play(elapsedMs: Int = 0, audible: Boolean = true, gain: Float = 1f) = withContext(dispatcher) {
        if (!closed.get()) player?.let {
            val volume = if (audible && gain.isFinite()) gain.coerceIn(0f, 1f) else 0f
            it.setVolume(volume, volume)
            it.seekTo(elapsedMs.coerceIn(0, durationMs))
            it.start()
        }
    }
    suspend fun pause() = withContext(dispatcher) { if (!closed.get()) player?.let { if (it.isPlaying) it.pause() } }
    suspend fun position(): AudioPosition = withContext(dispatcher) {
        if (closed.get()) AudioPosition(0, false) else player?.let { AudioPosition(it.currentPosition, it.isPlaying) } ?: AudioPosition(0, false)
    }
    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        executor.execute {
            player?.let { runCatching { it.release() }; livePlayers.decrementAndGet() }
            player = null
        }
    }
    companion object {
        private val executor = Executors.newSingleThreadExecutor { task -> Thread(task, "hanoi-audio").apply { isDaemon = true } }
        private val dispatcher = executor.asCoroutineDispatcher()
        internal val livePlayers = AtomicInteger(0)
        internal suspend fun awaitReleaseForTests() { withContext(dispatcher) {} }
    }
}
