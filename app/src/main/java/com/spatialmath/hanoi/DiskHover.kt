package com.spatialmath.hanoi

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent

/** Keep the system's aim feedback on selectable rings, independent of their material glow. */
internal fun Entity.setDiskHover(enabled: Boolean) {
    if (components.has<HoverEffectComponent>() == enabled) return
    if (enabled) components.set(HoverEffectComponent())
    else components.remove(HoverEffectComponent::class.java)
}
