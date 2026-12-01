package com.spatialmath.hanoi.data.repository

import com.spatialmath.hanoi.SavedSession

/** Persistence boundary for the single shared Hanoi session. */
internal interface HanoiRepository {
    fun load(): SavedSession
    fun save(value: SavedSession)
    fun flushForTests()
}
