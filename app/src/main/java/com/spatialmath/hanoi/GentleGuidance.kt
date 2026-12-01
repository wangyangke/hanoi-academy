package com.spatialmath.hanoi

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.spatialmath.hanoi.core.GentlePrompt
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

internal data class GentleVoiceRequest(val id: Long, val prompt: GentlePrompt) {
    val asset get() = "guidance/" + when (prompt) {
        GentlePrompt.Encouragement -> "encouragement.wav"
        GentlePrompt.HelpInvitation -> "invitation.wav"
        GentlePrompt.RuleReminder -> "rule.wav"
        GentlePrompt.PlacementReminder -> "placement.wav"
    }
    val text get() = when (prompt) {
        GentlePrompt.Encouragement -> "慢慢想，没关系。小星星陪着你，可以先看看最上面的圆环。"
        GentlePrompt.HelpInvitation -> "想听一点线索吗？可以点小星星的线索按钮，我们一起试试看。"
        GentlePrompt.RuleReminder -> "没关系，我们慢慢来。一次只搬最上面的一个圆环，下面大，上面小。"
        GentlePrompt.PlacementReminder -> "别着急。把圆环移到柱子上方，看到绿色光圈，再轻轻松开手。"
    }
}

/** One application-owned request can have only one speaker, even if a host is composed twice. */
internal class GentleVoicePlayer(context: Context) {
    private val context = context.applicationContext
    suspend fun play(store: GameStore, request: GentleVoiceRequest) {
        if (!store.claimGentleVoice(request.id)) return
        val audio = context.getSystemService(AudioManager::class.java)
        val retainedFocus = AtomicBoolean(true)
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener { state -> if (state != AudioManager.AUDIOFOCUS_GAIN) retainedFocus.set(false) }
            .build()
        val clip = OfflineAudioClip(context, request.asset)
        fun stillValid() = retainedFocus.get() && store.gentleRequest?.id == request.id && store.canPlayGentleVoice
        try {
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
            if (!stillValid() || !clip.prepare() || !stillValid()) return
            clip.play(gain = .72f)
            store.gentleVoiceStarted(request.id)
            Log.i("SpatialMath", "Gentle voice started: ${request.prompt}, id=${request.id}")
            while (stillValid() && clip.position().playing) delay(50)
        } finally {
            clip.close()
            audio.abandonAudioFocusRequest(focus)
            store.gentleVoiceFinished(request.id)
            Log.i("SpatialMath", "Gentle voice released: id=${request.id}")
        }
    }
}

/** Mounted only by BoardPage: auxiliary windows never create their own timer or player. */
@Composable
internal fun GentleGuidancePlayback(store: GameStore) {
    val context = LocalContext.current
    LaunchedEffect(store) {
        while (isActive) { store.tickGentleGuidance(); delay(250) }
    }
    val request = store.gentleRequest
    LaunchedEffect(store, request, store.canPlayGentleVoice) {
        if (request != null && store.canPlayGentleVoice) GentleVoicePlayer(context).play(store, request)
    }
}
