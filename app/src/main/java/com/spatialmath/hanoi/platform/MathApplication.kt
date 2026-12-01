package com.spatialmath.hanoi.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.launch
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity
import com.spatialmath.hanoi.GameStore
import com.spatialmath.hanoi.mainApp

class MathApplication : Application() {
    lateinit var game: GameStore
        private set

    override fun onCreate() {
        super.onCreate()
        game = GameStore(this)
        launch(::entryPoint)
    }

    private fun entryPoint(scope: SpatialAppScope) = mainApp(scope, game)
}

class LaunchActivity : SpatialLaunchActivity()
