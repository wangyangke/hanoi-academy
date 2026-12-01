package com.spatialmath.hanoi

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import java.io.File

internal fun captureSpatialFrame(name: String) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val token = InstrumentationRegistry.getArguments().getString("captureToken") ?: return
    val ack = File(instrumentation.targetContext.filesDir, "capture-$token-$name.done")
    ack.delete()
    instrumentation.waitForIdleSync()
    android.util.Log.i("SpatialMath", "Spatial capture $token|$name")
    val deadline = android.os.SystemClock.elapsedRealtime() + 40000
    while (!ack.exists() && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(100)
    assertTrue("Host did not finish capturing the spatial scene", ack.exists())
    ack.delete()
}
