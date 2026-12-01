package com.spatialmath.hanoi

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.ui.platform.LocalSpatialContainerStateManager

/** Only the main board owns suspension; support-window focus changes never enter this binding. */
internal class BoardWindowBinding(private val store: GameStore, private val lifecycle: Lifecycle) :
    LifecycleEventObserver, AutoCloseable {
    private var sighted = false
    private var everSighted = false
    private var attached = false

    fun attach() {
        if (attached) return
        attached = true
        lifecycle.addObserver(this)
    }
    fun onSighted(value: Boolean) {
        if (!attached) return
        sighted = value
        everSighted = everSighted || value
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            if (sighted) store.activateBoard()
            else if (everSighted) store.suspendBoard()
        }
    }
    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
        if (!attached) return
        when (event) {
            Lifecycle.Event.ON_START -> if (sighted) store.activateBoard()
            Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> store.suspendBoard()
            else -> Unit // ON_PAUSE can be a normal move of focus to another app window.
        }
    }
    override fun close() {
        if (!attached) return
        attached = false
        lifecycle.removeObserver(this)
        store.suspendBoard()
    }
}

@Composable
internal fun BoardWindowLifecycle(store: GameStore) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val sighted by LocalSpatialContainerStateManager.current.isSighted
    val binding = remember(store, lifecycle) { BoardWindowBinding(store, lifecycle) }
    DisposableEffect(binding) {
        binding.attach()
        onDispose { binding.close() }
    }
    LaunchedEffect(binding, sighted) { binding.onSighted(sighted) }
}
