package com.spatialmath.hanoi

/** One SDK gesture stream. Late callbacks may only affect its own grab token. */
internal class RingDragSession(private val store: GameStore) {
    private var token: Long? = null

    fun start(disk: Int?) { token = disk?.let(store::beginDrag) }
    fun shift(x: Float, y: Float, z: Float) { store.shift(token, x, y, z) }
    fun end() { store.drop(token); token = null }
    fun interrupted() { token?.let(store::interruptDrag); token = null }
}
