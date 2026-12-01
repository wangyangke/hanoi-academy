package com.spatialmath.hanoi.core

import org.junit.Assert.*
import org.junit.Test

class StallGuidanceTest {
    @Test fun waitsThenInvitesOnceWithGlobalCooldown() {
        val policy = StallGuidancePolicy()
        assertNull(policy.poll(0, true))
        assertNull(policy.poll(44_999, true))
        assertEquals(GentlePrompt.Encouragement, policy.poll(45_000, true))
        assertNull(policy.poll(75_000, true))
        assertEquals(GentlePrompt.HelpInvitation, policy.poll(105_000, true))
        assertNull(policy.poll(600_000, true))
    }
    @Test fun backgroundAndOtherBusyIntervalsNeverAccumulateOrCatchUp() {
        val policy = StallGuidancePolicy()
        policy.poll(0, true)
        policy.poll(40_000, false)
        assertNull(policy.poll(500_000, true))
        assertNull(policy.poll(544_999, true))
        assertEquals(GentlePrompt.Encouragement, policy.poll(545_000, true))
        policy.reset(546_000)
        assertNull(policy.poll(546_000, true))
        assertNull(policy.poll(591_000, true)) // A reset cannot bypass the speech cooldown.
    }
    @Test fun everyAttemptAndLegalDetourGivesThePlayerMoreThinkingTime() {
        val policy = StallGuidancePolicy()
        policy.poll(0, true)
        for (now in 30_000L..300_000L step 30_000L) {
            policy.activity(now)
            policy.progress(now) // Any successful move, including a detour or undo.
            assertNull(policy.poll(now, true))
        }
        assertNull(policy.poll(344_999, true))
        assertEquals(GentlePrompt.Encouragement, policy.poll(345_000, true))
    }
    @Test fun burstFailuresAreTypedAndWaitUntilThePlayerStopsTrying() {
        for (kind in MoveFailure.entries) {
            val policy = StallGuidancePolicy()
            policy.poll(0, true)
            policy.failure(1_000, kind); policy.failure(4_000, kind); policy.failure(8_000, kind)
            assertNull(policy.poll(9_499, true))
            assertEquals(if (kind == MoveFailure.Rule) GentlePrompt.RuleReminder else GentlePrompt.PlacementReminder,
                policy.poll(9_500, true))
            assertNull(policy.poll(10_000, true))
        }
    }
    @Test fun staleMixedOrRecoveredFailuresCannotTriggerARuleReminder() {
        val policy = StallGuidancePolicy()
        policy.poll(0, true)
        policy.failure(1_000, MoveFailure.Rule); policy.failure(3_000, MoveFailure.Placement)
        policy.failure(5_000, MoveFailure.Rule)
        assertNull(policy.poll(7_000, true))
        policy.failure(30_000, MoveFailure.Rule)
        assertNull(policy.poll(32_000, true))
        policy.failure(33_000, MoveFailure.Rule); policy.failure(34_000, MoveFailure.Rule)
        policy.progress(35_000)
        assertNull(policy.poll(37_000, true))
        policy.failure(38_000, MoveFailure.Rule); policy.failure(39_000, MoveFailure.Rule)
        policy.failure(40_000, MoveFailure.Rule); policy.activity(41_000)
        assertNull(policy.poll(43_000, true))
    }
}
