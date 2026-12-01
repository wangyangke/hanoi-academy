package com.spatialmath.hanoi

import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Actual debug control-window pixels; this is not a spatial-headset screenshot. */
@RunWith(AndroidJUnit4::class)
class UiPreviewTest {
    @Test fun refinedMapWindowCanBeCaptured() = capture(false)
    @Test fun boardInteractionControlsCanBeCaptured() = capture(true)
    @Test fun completionFeedbackCanBeCaptured() = capture(true, complete = true)
    @Test fun workspaceTaskWindowCanBeCaptured() = capture(false, "tasks")
    @Test fun workspaceCompanionWindowCanBeCaptured() = capture(false, "companion")
    @Test fun workspaceGuideWindowCanBeCaptured() = capture(false, "guide")
    @Test fun workspaceReplayWindowCanBeCaptured() = capture(false, "replay")
    private fun capture(boardControls: Boolean, panel: String? = null, complete: Boolean = false) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, ControlsTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("mapPreview", !boardControls)
            .putExtra("boardControls", boardControls).putExtra("workspacePanel", panel)
            .putExtra("complete", complete)) as ControlsTestActivity
        try {
            instrumentation.waitForIdleSync()
            Thread.sleep(800)
            var bitmap: Bitmap? = null
            var result = -1
            val done = CountDownLatch(1)
            instrumentation.runOnMainSync {
                val view = activity.window.decorView
                bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                PixelCopy.request(activity.window, bitmap!!, { result = it; done.countDown() }, Handler(Looper.getMainLooper()))
            }
            assertTrue("PixelCopy did not finish", done.await(10, TimeUnit.SECONDS))
            assertEquals("Actual window capture unavailable", PixelCopy.SUCCESS, result)
            val panelWidth = if (panel == "guide" || panel == "replay") 660 else if (boardControls) 900 else 580
            val panelHeight = when (panel) { "guide" -> 590; "replay" -> 660; else -> 880 }
            val width = minOf(bitmap!!.width, (panelWidth * activity.resources.displayMetrics.density).toInt())
            val height = if (panel == null) bitmap!!.height else minOf(bitmap!!.height, (panelHeight * activity.resources.displayMetrics.density).toInt())
            val cropped = Bitmap.createBitmap(bitmap!!, (bitmap!!.width - width) / 2, if (panel == null) 0 else (bitmap!!.height - height) / 2, width, height)
            val colors = (0..15).flatMap { x -> (0..15).map { y -> cropped.getPixel(x * (cropped.width - 1) / 15, y * (cropped.height - 1) / 15) } }.toSet()
            assertTrue("Capture is blank", colors.size > 8)
            activity.openFileOutput(if (panel != null) "workspace-$panel-preview.png" else if (complete) "completion-feedback-preview.png" else if (boardControls) "board-interaction-preview.png" else "refined-map-preview.png", 0)
                .use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
            cropped.recycle(); bitmap!!.recycle()
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
}
