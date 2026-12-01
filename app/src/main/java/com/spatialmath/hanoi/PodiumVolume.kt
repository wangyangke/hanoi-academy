package com.spatialmath.hanoi

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import kotlinx.coroutines.CancellationException

/**
 * 3D 成长领奖台与三色星章展示
 * 挂载于成长塔台顶部，将文字成就转化为实体 3D 空间仪式
 */
@Composable
internal fun PodiumVolume(
    bestCount: Int,
    stars: Int,
    modifier: Modifier = Modifier.fillMaxWidth().height(160.dp)
) {
    var scene by remember { mutableStateOf<PodiumScene?>(null) }
    val owner = remember { PodiumSceneOwner() }

    DisposableEffect(Unit) {
        onDispose {
            owner.disposed = true
            owner.scene?.close()
            owner.scene = null
            scene = null
        }
    }

    Box(modifier) {
        SpatialView(
            modifier = Modifier.matchParentSize(),
            initial = { content, _ ->
                val created = PodiumScene(content)
                try {
                    if (owner.disposed) throw CancellationException("Podium view disposed before loading")
                    owner.scene?.close()
                    owner.scene = created
                    created.initialize()
                    scene = created
                    Log.i("SpatialMath", "Podium 3D scene loaded successfully")
                } catch (e: Exception) {
                    created.close()
                    if (e is CancellationException) throw e
                    Log.w("SpatialMath", "Failed to load 3D podium models", e)
                }
            },
            update = { _, _ ->
                scene?.sync(bestCount, stars)
            }
        )
    }
}

private class PodiumSceneOwner {
    var disposed = false
    var scene: PodiumScene? = null
}

private class PodiumScene(private val content: SpatialViewContent) : AutoCloseable {
    private val resources = SceneResources()
    private var podiumEntity: Entity? = null
    private var goldMedal: Entity? = null
    private var silverMedal: Entity? = null
    private var bronzeMedal: Entity? = null
    private val closed get() = resources.closed

    suspend fun initialize() {
        resources.ensureOpen()

        // 主直射光源（柔和暖光）
        val light = Entity()
        resources.ownEntity { runCatching { light.removeFromParent() }; if (light.valid) light.destroy() }
        light.components.set(DirectionalLightComponent(Color4(1f, 0.98f, 0.94f, 1f), 1500f))
        light.components.set(TransformComponent().setPosition(Vector3(0.2f, 0.5f, 0.8f)))
        content.addEntity(light)

        // 异步加载三层阶梯领奖台
        try {
            val podium = Entity.loadSuspend("asset://models/trophy_podium.glb")
            resources.ownEntity { runCatching { podium.removeFromParent() }; if (podium.valid) podium.destroy() }
            podium.components.get<TransformComponent>()?.apply {
                setPosition(Vector3(0f, -0.06f, 0f))
                setScaleVector(Vector3(0.35f, 0.30f, 0.35f))
            }
            content.addEntity(podium)
            podiumEntity = podium
        } catch (e: Exception) {
            Log.w("SpatialMath", "Podium model load skipped", e)
        }

        // 加载 3 套星章（金、银、铜三色）分别卡入领奖台凹槽
        // 金色 - 中间最高台阶
        goldMedal = loadMedal(Vector3(0f, 0.045f, 0f), 0.11f)
        // 银色 - 左侧第二台阶
        silverMedal = loadMedal(Vector3(-0.11f, 0.02f, 0f), 0.095f)
        // 铜色 - 右侧第三台阶
        bronzeMedal = loadMedal(Vector3(0.11f, -0.005f, 0f), 0.085f)
    }

    private suspend fun loadMedal(pos: Vector3, scale: Float): Entity? {
        return try {
            val medal = Entity.loadSuspend("asset://models/star_medal.glb")
            resources.ownEntity { runCatching { medal.removeFromParent() }; if (medal.valid) medal.destroy() }
            medal.components.get<TransformComponent>()?.apply {
                setPosition(pos)
                setScaleVector(Vector3(scale, scale, scale))
            }
            content.addEntity(medal)
            medal
        } catch (e: Exception) {
            Log.w("SpatialMath", "Star medal model load failed", e)
            null
        }
    }

    fun sync(bestCount: Int, stars: Int) {
        if (closed) return
        val now = android.os.SystemClock.uptimeMillis()
        val spinBase = (now % 8000L) / 8000f * (Math.PI * 2).toFloat()

        // 金奖章：通关最优解点亮并缓慢自转
        goldMedal?.components?.get<TransformComponent>()?.apply {
            val floatY = 0.045f + kotlin.math.sin(now / 500.0).toFloat() * 0.006f
            setPosition(Vector3(0f, floatY, 0f))
        }

        // 银奖章：独立解
        silverMedal?.components?.get<TransformComponent>()?.apply {
            val floatY = 0.02f + kotlin.math.sin((now + 600) / 520.0).toFloat() * 0.005f
            setPosition(Vector3(-0.11f, floatY, 0f))
        }

        // 铜奖章：通关
        bronzeMedal?.components?.get<TransformComponent>()?.apply {
            val floatY = -0.005f + kotlin.math.sin((now + 1200) / 540.0).toFloat() * 0.004f
            setPosition(Vector3(0.11f, floatY, 0f))
        }
    }

    override fun close() {
        resources.close()
    }
}
