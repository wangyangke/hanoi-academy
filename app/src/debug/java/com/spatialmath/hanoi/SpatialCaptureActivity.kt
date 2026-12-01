package com.spatialmath.hanoi

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** Shell-only launcher for compositor QA outside Android instrumentation. */
class SpatialCaptureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, LaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }
}
