package com.spatialmath.hanoi

import kotlinx.coroutines.CancellationException

/** Handles resources arriving after disposal; entities are always removed before their resources. */
internal class SceneResources : AutoCloseable {
    private val lock = Any()
    private val resources = mutableListOf<AutoCloseable>()
    private val entities = mutableListOf<() -> Unit>()
    @Volatile var closed = false
        private set
    fun ensureOpen() { if (closed) throw CancellationException("Spatial scene disposed") }
    fun <T : AutoCloseable> own(value: T): T {
        synchronized(lock) {
            if (!closed) { resources += value; return value }
        }
        runCatching { value.close() }
        throw CancellationException("Resource completed after scene disposal")
    }
    fun ownEntity(cleanup: () -> Unit) {
        synchronized(lock) {
            if (!closed) { entities += cleanup; return }
        }
        runCatching(cleanup)
        throw CancellationException("Entity completed after scene disposal")
    }
    override fun close() {
        val cleanup = synchronized(lock) {
            if (closed) return
            closed = true
            (entities.asReversed().toList() to resources.asReversed().toList()).also {
                entities.clear(); resources.clear()
            }
        }
        cleanup.first.forEach { runCatching(it) }
        cleanup.second.forEach { runCatching { it.close() } }
    }
}
