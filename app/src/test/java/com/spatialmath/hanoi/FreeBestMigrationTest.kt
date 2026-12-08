package com.spatialmath.hanoi

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure-function checks for legacy best3/best4 → freeBest migration and best-route merge. */
class FreeBestMigrationTest {
    @Test fun migratesLegacyBest3Best4IntoFreeBest() {
        val result = SessionRepository.migrateFreeBest(7, 15, emptyMap())
        assertEquals(7, result[3])
        assertEquals(15, result[4])
        assertEquals(null, result[5])
    }

    @Test fun keepsShorterRouteAndDoesNotDowngradeStored() {
        val result = SessionRepository.migrateFreeBest(9, 20, mapOf(3 to 7, 5 to 31))
        assertEquals(7, result[3])
        assertEquals(20, result[4])
        assertEquals(31, result[5])
    }

    @Test fun zeroLegacyValuesAreNotStoredAndOutOfRangeKeysDropped() {
        val result = SessionRepository.migrateFreeBest(0, 0, mapOf(2 to 5, 8 to 9))
        assertEquals(emptyMap<Int, Int>(), result)
    }
}
