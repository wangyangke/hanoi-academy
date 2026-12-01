package com.spatialmath.hanoi

import com.pico.spatial.ui.foundation.dsl.SpatialAppScope

/** Thin entry bridge; the five linked Hanoi windows share one application-owned session. */
fun mainApp(scope: SpatialAppScope, store: GameStore) = mathApp(scope, store)

typealias MathApplication = com.spatialmath.hanoi.platform.MathApplication
typealias LaunchActivity = com.spatialmath.hanoi.platform.LaunchActivity
