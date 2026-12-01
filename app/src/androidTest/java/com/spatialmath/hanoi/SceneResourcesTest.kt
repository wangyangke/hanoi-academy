package com.spatialmath.hanoi

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SceneResourcesTest {
    @Test fun entitiesReleaseFirstAndRepeatedDisposeIsSafe() {
        val events = mutableListOf<String>()
        val scope = SceneResources()
        scope.own(AutoCloseable { events += "mesh" })
        scope.ownEntity { events += "entity" }
        scope.own(AutoCloseable { events += "material" })
        scope.close(); scope.close()
        assertEquals(listOf("entity", "material", "mesh"), events)
        assertTrue(scope.closed)
    }
    @Test fun resourceCompletingAfterDisposalIsClosedImmediately() {
        val scope = SceneResources()
        scope.close()
        var releases = 0
        try { scope.own(AutoCloseable { releases++ }); fail("Disposed scope must reject late resource") }
        catch (_: CancellationException) { }
        assertEquals(1, releases)
        try { scope.ownEntity { releases++ }; fail("Disposed scope must reject late entity") }
        catch (_: CancellationException) { }
        assertEquals(2, releases)
        scope.close(); assertEquals(2, releases)
    }
}
