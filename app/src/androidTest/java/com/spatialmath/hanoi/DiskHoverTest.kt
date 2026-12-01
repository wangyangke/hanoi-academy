package com.spatialmath.hanoi

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Uses actual SDK component operations; does not claim to measure a user's gaze or its pixels. */
@RunWith(AndroidJUnit4::class)
class DiskHoverTest {
    @Test fun hoverCanBeEnabledAndRemovedWithoutReplacingInteraction() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val entity = Entity()
            try {
                val interactable = InteractableComponent()
                entity.components.set(interactable)
                entity.setDiskHover(true)
                val effect = entity.components.get<HoverEffectComponent>()
                assertNotNull(effect)
                entity.setDiskHover(true)
                assertSame(effect, entity.components.get<HoverEffectComponent>())
                entity.setDiskHover(false); entity.setDiskHover(false)
                assertFalse(entity.components.has<HoverEffectComponent>())
                assertSame(interactable, entity.components.get<InteractableComponent>())
                entity.setDiskHover(true)
                assertTrue(entity.components.has<HoverEffectComponent>())
            } finally { if (entity.valid) entity.destroy() }
        }
    }
}
