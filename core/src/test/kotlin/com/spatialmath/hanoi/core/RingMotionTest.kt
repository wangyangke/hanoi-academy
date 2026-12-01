package com.spatialmath.hanoi.core

import org.junit.Assert.*
import org.junit.Test

class RingMotionTest {
    @Test fun `releasing a ring preserves its pose before settling instead of instantly falling`() {
        val motion = RingMotion()
        val held = RingPose(BoardLayout.x(1) + .03f, .25f, .04f)
        val rest = RingPose(BoardLayout.x(1), BoardLayout.restHeight, 0f)
        assertEquals(held, motion.sample(1, held, true, true, 0))
        assertEquals("release must not teleport from the hand to the bottom", held,
            motion.sample(1, rest, false, true, 10))
        val halfway = motion.sample(1, rest, false, true, 160)
        assertTrue(halfway.y > rest.y && halfway.y <= held.y)
        assertEquals(rest, motion.sample(1, rest, false, true, 400))
    }
    @Test fun `ring centers horizontally before descending and never goes below the destination`() {
        val motion = RingMotion()
        val from = RingPose(.02f, .25f, .04f)
        val to = RingPose(0f, .08f, 0f)
        motion.sample(1, from, true, true, 0)
        motion.sample(1, to, false, true, 1)
        val aligned = motion.sample(1, to, false, true, 121)
        assertEquals(to.x, aligned.x, .000001f); assertEquals(to.z, aligned.z, .000001f)
        assertEquals(from.y, aligned.y, .000001f)
        var previousY = from.y
        for (time in 122L..301L) {
            val pose = motion.sample(1, to, false, true, time)
            assertTrue(pose.y >= to.y && pose.y <= previousY)
            previousY = pose.y
        }
        assertFalse(motion.moving)
    }
    @Test fun `new grabs supersede a landing while teaching and forgotten rings snap to their own poses`() {
        val motion = RingMotion()
        val held = RingPose(.1f, .22f, .02f)
        val rest = RingPose(0f, .03f, 0f)
        motion.sample(1, held, true, true, 0)
        motion.sample(1, rest, false, true, 10)
        assertTrue(motion.moving)
        val nextGrab = RingPose(.08f, .19f, -.02f)
        assertEquals(nextGrab, motion.sample(1, nextGrab, true, true, 50))
        assertFalse(motion.moving)
        assertEquals(rest, motion.sample(1, rest, false, false, 60))
        assertFalse(motion.movingOrHeld)
        motion.sample(2, held, true, true, 70); motion.forget(2)
        assertEquals(rest, motion.sample(2, rest, false, true, 80))
        motion.clear(); assertFalse(motion.movingOrHeld)
    }
    @Test fun `reset or undo supersedes a previous landing destination`() {
        val motion = RingMotion()
        val held = RingPose(.2f, .25f, .02f)
        val to = RingPose(.24f, .03f, 0f)
        val reset = RingPose(-.24f, .11f, 0f)
        motion.sample(1, held, true, true, 0)
        motion.sample(1, to, false, true, 10)
        assertEquals(reset, motion.sample(1, reset, false, true, 20))
        assertFalse(motion.moving)
    }
    @Test fun `reset clears an old landing even when its final pose is identical`() {
        val motion = RingMotion()
        val first = Game().move(1, 1)!!
        motion.observeBoard(first.board, first.history)
        motion.sample(1, RingPose(-.2f, .3f, .02f), true, true, 0)
        val returned = first.move(1, 0)!!
        motion.observeBoard(returned.board, returned.history)
        val destination = RingPose(BoardLayout.x(0), BoardLayout.y(returned.board, 1), 0f)
        motion.sample(1, destination, false, true, 10)
        assertTrue(motion.moving)
        motion.observeBoard(Board.initial(), emptyList())
        assertEquals(destination, motion.sample(1, destination, false, true, 20))
        assertFalse(motion.moving)
    }
    @Test fun `larger rings remain separate on every pair of neighboring rods and inside the board`() {
        assertTrue(BoardLayout.radius(1) * 2 >= .145f)
        assertTrue(BoardLayout.radius(4) * 2 >= .23f)
        for (disk in 1..7) {
            assertTrue(BoardLayout.diskHeight < BoardLayout.heightStep)
            assertTrue(BoardLayout.diskCollisionHeight < BoardLayout.heightStep)
            assertTrue(kotlin.math.abs(BoardLayout.x(0)) + BoardLayout.radius(disk) < BoardLayout.minimumVolumeWidth / 2 - .01f)
            for (other in 1..7) if (disk != other) {
                assertTrue(BoardLayout.radius(disk) + BoardLayout.radius(other) + .006f < BoardLayout.spacing)
            }
            if (disk > 1) assertTrue(BoardLayout.radius(disk) > BoardLayout.radius(disk - 1))
        }
    }
}
