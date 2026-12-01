package com.spatialmath.hanoi

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.gesture.data.InteractionKind
import com.spatialmath.hanoi.core.Board
import com.spatialmath.hanoi.core.BoardLayout
import com.spatialmath.hanoi.core.Move
import com.spatialmath.hanoi.core.DragBounds
import com.spatialmath.hanoi.core.RingMotion
import com.spatialmath.hanoi.core.RingPose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BoardVolume(store: GameStore, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val depthPx = with(LocalDensity.current) { 960.dp.toPx() }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var scene by remember { mutableStateOf<BoardScene?>(null) }
    val owner = remember { SceneOwner() }
    var loadError by remember { mutableStateOf<String?>(null) }
    var loadingStage by remember { mutableStateOf("准备小岛") }
    var motionFrame by remember { mutableLongStateOf(0L) }
    // A bounded frame clock runs only for a drag's visual landing, not for idle boards.
    LaunchedEffect(scene, store.displayDrag == null, store.displayBoard, store.boardActive, store.inTutorial, store.replayIndex) {
        val current = scene ?: return@LaunchedEffect
        if (store.displayDrag != null || !store.boardActive || store.inTutorial || store.replayIndex != null) return@LaunchedEffect
        // A held pose also requests the first release frame; don't race native view updates.
        while (current.movingOrHeld) {
            withFrameNanos { motionFrame++ }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            store.cancel()
            store.boardReady = false
            store.pauseTutorial()
            owner.disposed = true
            owner.scene?.close()
            owner.scene = null
            scene = null
        }
    }
    LaunchedEffect(scene, viewport, depthPx) {
        val current = scene ?: return@LaunchedEffect
        if (viewport.width > 0 && viewport.height > 0) {
            current.bounds(viewport, depthPx)?.let(store::setVolumeBounds)
        }
    }
    Box(modifier) {
        SpatialView(
            modifier = Modifier.fillMaxSize().onSizeChanged { viewport = it }.pointerInput(scene) {
                val current = scene ?: return@pointerInput
                // A consumed drag cancels the tap detector, preventing a drop from also selecting.
                detectSpatialTapGesture(context, TargetEntity.any { current.diskFor(it) != null }) { value ->
                    value.targetEntity?.let(current::diskFor)?.let(store::selectDisk)
                }
            }.pointerInput(scene) {
                val current = scene ?: return@pointerInput
                val gesture = RingDragSession(store)
                detectSpatialDragGesture(
                    context = context,
                    targetedToEntity = TargetEntity.any { current.diskFor(it) != null },
                    onDragStart = { _, value ->
                        gesture.start(if (value.interactionKind == InteractionKind.Poke) null
                            else value.targetEntity?.let(current::diskFor))
                    },
                    onDrag = { value ->
                        val delta = current.localDelta(value.dragAmount.x, value.dragAmount.y, value.dragAmount.z)
                        gesture.shift(delta.x, delta.y, delta.z)
                    },
                    onDragEnd = { gesture.end() },
                    onDragCancel = { gesture.interrupted() },
                )
            },
            initial = { content, attachments ->
                val created = BoardScene(content)
                val started = android.os.SystemClock.elapsedRealtime()
                try {
                    if (owner.disposed) throw CancellationException("Window disposed before loading")
                    owner.scene?.close()
                    store.cancel(); store.boardReady = false; scene = null
                    owner.scene = created
                    created.initialize { loadingStage = it }
                    created.ensureOpen()
                    scene = created
                    store.boardReady = true
                    Log.i("SpatialMath", "Board ready (${android.os.SystemClock.elapsedRealtime() - started} ms)")
                    for (column in 0..2) {
                        attachments.entity("column_$column")?.apply {
                            components.get<TransformComponent>()?.setPosition(Vector3(
                                BoardLayout.x(column), scaled(-0.06f), scaled(0.12f)))
                            content.addEntity(this)
                        }
                    }
                } catch (error: Exception) {
                    created.close()
                    if (error is CancellationException) throw error
                    Log.e("SpatialMath", "Unable to initialize board", error)
                    loadError = "操作台加载失败，请关闭并重新打开应用。"
                }
            },
            update = { _, _ ->
                motionFrame // Keep native transforms subscribed to the short render-only landing clock.
                // SpatialView tracks snapshot reads inside its AndroidView update callback.
                // Reading before this callback leaves the native scene without those subscriptions.
                val tutorialStep = store.tutorialStep
                val hint = if (store.inTutorial) when (tutorialStep) {
                    0 -> Move(1, 0, 2)
                    1 -> Move(1, 0, 1)
                    3 -> Move(2, 0, 2)
                    4 -> Move(1, 1, 2)
                    else -> if (store.tutorialFinished) Move(1, 1, 2) else null
                } else store.hint
                scene?.sync(store.displayBoard, store.displayDrag, hint, store.selectedDisk,
                    store.canInteractBoard || store.hintLevel == 1, store.game.history, store.soundEnabled,
                    store.replayIndex != null || store.inTutorial, if (tutorialStep == 2) 1 else null,
                    store.canInteractBoard, store.boardActive, store.completed)
            },
            attachments = {
                for (column in 0..2) {
                    AttachmentPanel(id = "column_$column") {
                        StationAction(store, column)
                    }
                }
            },
        )
        if (scene == null && loadError == null) {
            Column(Modifier.align(Alignment.Center)
                // design-style: design-surface listen-button
                .background(KidsColors.cream, RoundedCornerShape(32.dp)).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StarFriend(Modifier.size(80.dp))
                Text("小星星正在$loadingStage…", color = KidsColors.violet, fontSize = 28.sp)
                Text("一次搬一个，先拿最上面的圆环。", color = KidsColors.ink, fontSize = 24.sp)
                Text("小圆环可以站在大圆环上面。", color = KidsColors.muted, fontSize = 22.sp)
            }
        }
        loadError?.let { Text(it, color = Color.White, fontSize = 24.sp) }
    }
}

private class SceneOwner {
    var disposed = false
    var scene: BoardScene? = null
}

private fun scaled(value: Float) = value * BoardLayout.visualScale

private class BoardScene(private val content: SpatialViewContent) : AutoCloseable {
    private val ringMotion = RingMotion()
    val movingOrHeld get() = ringMotion.movingOrHeld
    private val resources = SceneResources()
    private val disks = mutableMapOf<Int, Entity>()
    private val diskMaterials = mutableMapOf<Int, PhysicallyBasedMaterial>()
    private val pads = mutableMapOf<Int, PhysicallyBasedMaterial>()
    private val poleMaterials = mutableMapOf<Int, PhysicallyBasedMaterial>()
    private val landingHalos = mutableMapOf<Int, Entity>()
    private val landingStyles = mutableMapOf<Int, DropFeedback?>()
    private val soundSources = mutableMapOf<Int, Entity>()
    private val soundControllers = mutableMapOf<Int, AudioPlayerController>()
    private var landingSound: AudioResource? = null
    private var previousHistory: List<Move>? = null
    private var starCoach: Entity? = null
    private var starCoachCheer: Entity? = null
    private var cloudIsland: Entity? = null
    private val closed get() = resources.closed
    fun ensureOpen() = resources.ensureOpen()
    private data class DiskVisual(val enabled: Boolean, val x: Float, val y: Float, val z: Float, val emphasis: Int)
    private val diskVisuals = mutableMapOf<Int, DiskVisual>()
    private val padStyles = mutableMapOf<Int, Int>()
    private data class Cloud(val entity: Entity, val side: Float, val offset: Float, val y: Float)
    private val clouds = mutableListOf<Cloud>()
    private var previousSoundEnabled = true
    private val palette = listOf(
        Color4(0.949f, 0.420f, 0.357f, 1f), Color4(0.28f, 0.58f, 0.91f, 1f),
        Color4(0.949f, 0.757f, 0.306f, 1f), Color4(0.310f, 0.780f, 0.643f, 1f),
        Color4(0.514f, 0.404f, 0.780f, 1f), Color4(0.35f, 0.62f, 0.88f, 1f),
        Color4(0.95f, 0.55f, 0.35f, 1f),
    )
    private suspend fun material(color: Color4): PhysicallyBasedMaterial = withContext(Dispatchers.IO) {
        PhysicallyBasedMaterial.create().also {
            resources.own(it)
            it.setBaseColor(color)
            it.setMetallic(0.02f)
            it.setRoughness(0.32f)
        }
    }
    private suspend fun mesh(factory: () -> MeshResource): MeshResource = withContext(Dispatchers.IO) {
        resources.own(factory())
    }
    private fun model(mesh: MeshResource, material: Material, position: Vector3): Entity {
        ensureOpen()
        return ModelEntity(mesh, material).also {
            resources.ownEntity { runCatching { it.removeFromParent() }; if (it.valid) it.destroy() }
            it.components.get<TransformComponent>()?.setPosition(position)
            content.addEntity(it)
        }
    }
    suspend fun initialize(onStage: (String) -> Unit) {
        var stageStart = android.os.SystemClock.elapsedRealtime()
        var stageName = "操作台"
        fun nextStage(label: String) {
            ensureOpen()
            Log.i("SpatialMath", "Scene $stageName ready (${android.os.SystemClock.elapsedRealtime() - stageStart} ms)")
            stageStart = android.os.SystemClock.elapsedRealtime()
            stageName = label
            onStage(label)
        }
        onStage("搭建操作台")
        try {
            val island = Entity.loadSuspend("asset://models/cloud_island.glb")
            resources.ownEntity { runCatching { island.removeFromParent() }; if (island.valid) island.destroy() }
            island.components.get<TransformComponent>()?.apply {
                setPosition(Vector3(0f, scaled(-0.045f), 0f))
                setScaleVector(Vector3(scaled(0.88f), scaled(0.52f), scaled(0.88f)))
            }
            content.addEntity(island)
            cloudIsland = island
        } catch (e: Exception) {
            Log.w("SpatialMath", "Falling back to procedural base", e)
            val baseColor = Color4(0.96f, 0.88f, 0.73f, 1f)
            model(mesh { MeshResource.createBox(Vector3(scaled(0.76f), scaled(0.024f), scaled(0.29f)), scaled(0.012f)) },
                material(Color4(0.514f, 0.404f, 0.780f, 1f)), Vector3(0f, scaled(-0.022f), 0f))
            model(mesh { MeshResource.createBox(Vector3(scaled(0.74f), scaled(0.02f), scaled(0.27f)), scaled(0.01f)) },
                material(baseColor), Vector3(0f, 0f, 0f))
        }
        try {
            val coach = Entity.loadSuspend("asset://models/star_coach.glb")
            resources.ownEntity { runCatching { coach.removeFromParent() }; if (coach.valid) coach.destroy() }
            coach.components.get<TransformComponent>()?.apply {
                setPosition(Vector3(scaled(-0.42f), scaled(0.26f), scaled(-0.02f)))
                setScaleVector(Vector3(scaled(0.18f), scaled(0.18f), scaled(0.18f)))
            }
            content.addEntity(coach)
            starCoach = coach

            val cheer = Entity.loadSuspend("asset://models/star_coach_cheer.glb")
            resources.ownEntity { runCatching { cheer.removeFromParent() }; if (cheer.valid) cheer.destroy() }
            cheer.components.get<TransformComponent>()?.apply {
                setPosition(Vector3(scaled(-0.42f), scaled(0.26f), scaled(-0.02f)))
                setScaleVector(Vector3(scaled(0.18f), scaled(0.18f), scaled(0.18f)))
            }
            cheer.enabled = false
            content.addEntity(cheer)
            starCoachCheer = cheer
        } catch (e: Exception) {
            Log.w("SpatialMath", "3D StarCoach fallback", e)
        }
        val padMesh = mesh { MeshResource.createCylinder(scaled(0.004f), scaled(0.104f)) }
        val poleMesh = mesh { MeshResource.createCylinder(scaled(0.235f), scaled(0.007f)) }
        val capMesh = mesh { MeshResource.createSphere(scaled(0.01f)) }
        val haloMesh = mesh { MeshResource.createTorus(scaled(0.116f), scaled(0.106f)) }
        for (column in 0..2) {
            val poleMaterial = material(Color4(0.545f, 0.384f, 0.278f, 1f))
            poleMaterials[column] = poleMaterial
            val pad = material(Color4(0.14f, 0.24f, 0.23f, 1f))
            pads[column] = pad
            model(padMesh, pad, Vector3(BoardLayout.x(column), scaled(0.012f), 0f))
            model(poleMesh, poleMaterial, Vector3(BoardLayout.x(column), scaled(0.13f), 0f))
            model(capMesh, poleMaterial, Vector3(BoardLayout.x(column), scaled(0.252f), 0f))
            // A visible rim remains outside the stacked rings; it has no interaction collider.
            landingHalos[column] = model(haloMesh, poleMaterial, Vector3(BoardLayout.x(column), scaled(0.018f), 0f))
                .apply { enabled = false }
            val source = Entity()
            resources.ownEntity { runCatching { source.removeFromParent() }; if (source.valid) source.destroy() }
            source.components.set(TransformComponent().setPosition(Vector3(BoardLayout.x(column), scaled(0.07f), 0f)))
            source.components.set(ObjectAudioComponent().apply { volume = 0.6f })
            content.addEntity(source)
            soundSources[column] = source
        }
        // Small, quiet cloud ornaments belong to the app; the user's MR room remains visible.
        val cloudMesh = mesh { MeshResource.createSphere(scaled(0.023f)) }
        val cloudPaint = material(Color4(0.96f, 0.95f, 1f, 1f))
        for (side in listOf(-1f, 1f)) {
            for (offset in listOf(scaled(-0.018f), 0f, scaled(0.018f))) {
                val y = if (offset == 0f) scaled(0.068f) else scaled(0.056f)
                val entity = model(cloudMesh, cloudPaint, Vector3(side * scaled(0.395f) + offset, y, scaled(-0.09f)))
                clouds += Cloud(entity, side, offset, y)
            }
        }
        nextStage("摆好小圆环")
        val physics = resources.own(PhysicsMaterialResource())
        for (disk in 1..7) {
            val paint = material(palette[disk - 1])
            val radius = BoardLayout.radius(disk)
            val scaleY = BoardLayout.diskHeight / (radius - BoardLayout.diskHoleRadius)
            val entity = model(mesh { MeshResource.createTorus(radius, BoardLayout.diskHoleRadius) }, paint, Vector3(0f, 0f, 0f))
            entity.components.get<TransformComponent>()?.setScaleVector(Vector3(1f, scaleY, 1f))
            val shape = ShapeResource.createBox(Vector3(radius * 2, BoardLayout.diskCollisionHeight / scaleY, radius * 2))
            resources.own(shape)
            entity.components.set(InteractableComponent())
            entity.components.set(CollisionComponent(collisionShape = listOf(shape), physicsMaterial = physics))
            disks[disk] = entity
            diskMaterials[disk] = paint
        }
        nextStage("准备声音")
        val light = Entity()
        resources.ownEntity { runCatching { light.removeFromParent() }; if (light.valid) light.destroy() }
        light.components.set(DirectionalLightComponent(Color4(1f, 0.97f, 0.9f, 1f), 1800f))
        content.addEntity(light)
        try {
            landingSound = withContext(Dispatchers.IO) {
                AudioResource.load("landing", "asset://sounds/landing.wav", LoadType.FROM_ASSETS).also { resources.own(it) }
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Log.w("SpatialMath", "Spatial audio unavailable; board remains playable", error)
        }
    }
    fun bounds(size: IntSize, depthPx: Float): DragBounds? {
        if (closed) return null
        val metres = runCatching { content.convertSize(Vector3(size.width.toFloat(), size.height.toFloat(), depthPx),
            ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace) }.getOrNull() ?: return null
        Log.i("SpatialMath", "Measured volume ${metres.x} x ${metres.y} x ${metres.z} m")
        val bounds = DragBounds.fromVolume(metres.x, metres.y, metres.z) ?: return null
        val cloudBase = minOf(scaled(.395f), metres.x / 2 - scaled(.023f) - scaled(.018f) - scaled(.01f))
        clouds.forEach { it.entity.components.get<TransformComponent>()?.setPosition(
            Vector3(it.side * cloudBase + it.offset, it.y, scaled(-.09f))) }
        return bounds
    }
    fun diskFor(entity: Entity): Int? = disks.entries.firstOrNull { it.value == entity }?.key
    fun localDelta(x: Float, y: Float, z: Float): Vector3 {
        if (closed) return Vector3(0f, 0f, 0f)
        val origin = content.convertPosition(Vector3(0f, 0f, 0f), ViewCoordinateSpace.Global, content.localSpatialCoordinateSpace)
        val point = content.convertPosition(Vector3(x, y, z), ViewCoordinateSpace.Global, content.localSpatialCoordinateSpace)
        return Vector3(point.x - origin.x, point.y - origin.y, point.z - origin.z)
    }
    fun sync(board: Board, drag: Drag?, hint: Move?, selected: Int?, highlightTops: Boolean,
        history: List<Move>, soundEnabled: Boolean, replaying: Boolean, invalidColumn: Int?, interactionEnabled: Boolean,
        active: Boolean, completed: Boolean = false) {
        if (closed) return
        val coach = starCoach
        val cheer = starCoachCheer
        if (coach != null && cheer != null) {
            if (coach.enabled != !completed) coach.enabled = !completed
            if (cheer.enabled != completed) cheer.enabled = completed
            val floatOffset = kotlin.math.sin(android.os.SystemClock.uptimeMillis() / 420.0).toFloat() * scaled(0.012f)
            val coachPos = Vector3(scaled(-0.42f), scaled(0.26f) + floatOffset, scaled(-0.02f))
            val activeCoach = if (completed) cheer else coach
            activeCoach.components.get<TransformComponent>()?.setPosition(coachPos)
        }
        ringMotion.observeBoard(board, history)
        for ((disk, entity) in disks) {
            val enabled = disk <= board.diskCount
            entity.setDiskHover(enabled && interactionEnabled && board.top(board.positions[disk - 1]) == disk)
            val previousVisual = diskVisuals[disk]
            if (previousVisual?.enabled != enabled) entity.enabled = enabled
            if (!enabled) {
                ringMotion.forget(disk)
                diskVisuals[disk] = DiskVisual(false, 0f, 0f, 0f, 0)
                continue
            }
            val targetPose = if (drag?.disk == disk) RingPose(drag.x, drag.y.coerceAtLeast(BoardLayout.restHeight), drag.z)
                else RingPose(BoardLayout.x(board.positions[disk - 1]), BoardLayout.y(board, disk), 0f)
            val pose = ringMotion.sample(disk, targetPose, drag?.disk == disk, !replaying && active, android.os.SystemClock.uptimeMillis())
            val position = Vector3(pose.x, pose.y, pose.z)
            val emphasis = when {
                drag?.disk == disk || hint?.disk == disk || selected == disk -> 2
                highlightTops && board.top(board.positions[disk - 1]) == disk -> 1
                else -> 0
            }
            val visual = DiskVisual(true, position.x, position.y, position.z, emphasis)
            if (previousVisual == null || !previousVisual.enabled ||
                previousVisual.x != visual.x || previousVisual.y != visual.y || previousVisual.z != visual.z) {
                entity.components.get<TransformComponent>()?.setPosition(position)
            }
            if (previousVisual == null || !previousVisual.enabled || previousVisual.emphasis != emphasis) {
                diskMaterials[disk]?.setEmissiveColor(when (emphasis) {
                    2 -> Color4(0.4f, 0.32f, 0.16f, 1f)
                    1 -> Color4(0.1f, 0.08f, 0.035f, 1f)
                    else -> Color4(0f, 0f, 0f, 1f)
                })
            }
            diskVisuals[disk] = visual
        }
        val focusDisk = drag?.disk ?: selected
        val target = drag?.let { DropTarget.preview(board, it) }
        for ((column, paint) in poleMaterials) {
            val feedback = target?.takeIf { it.column == column }?.feedback
            if (!landingStyles.containsKey(column) || landingStyles[column] != feedback) {
                val color = when (feedback) {
                    DropFeedback.CanPlace -> Color4(0.459f, 0.902f, 0.643f, 1f)
                    DropFeedback.Blocked -> Color4(1f, 0.28f, 0.24f, 1f)
                    DropFeedback.ReturnToSource -> Color4(1f, 0.78f, 0.28f, 1f)
                    null -> Color4(0.545f, 0.384f, 0.278f, 1f)
                }
                paint.setBaseColor(color)
                paint.setEmissiveColor(if (feedback == null) Color4(0f, 0f, 0f, 1f)
                    else color)
                landingHalos[column]?.enabled = feedback != null
                landingStyles[column] = feedback
            }
        }
        for ((column, paint) in pads) {
            val available = focusDisk?.let { board.canMove(it, column) } ?: false
            val style = when {
                invalidColumn == column -> 5
                hint?.to == column -> 3
                available -> 4
                else -> column
            }
            if (padStyles[column] != style) {
                paint.setBaseColor(when (style) {
                    5 -> Color4(0.949f, 0.420f, 0.357f, 1f)
                    3 -> Color4(0.949f, 0.757f, 0.306f, 1f)
                    4 -> Color4(0.310f, 0.780f, 0.643f, 1f)
                    2 -> Color4(0.38f, 0.72f, 0.47f, 1f)
                    0 -> Color4(0.5f, 0.71f, 0.94f, 1f)
                    else -> Color4(0.69f, 0.54f, 0.86f, 1f)
                })
                padStyles[column] = style
            }
        }
        val previous = previousHistory
        if (soundEnabled && !replaying && previous != null && history.size == previous.size + 1 && history.dropLast(1) == previous) {
            val column = history.last().to
            landingSound?.let { audio ->
                runCatching {
                    soundControllers.remove(column)?.close()
                    soundSources[column]?.playAudio(audio)?.let { soundControllers[column] = it }
                }.onFailure { Log.w("SpatialMath", "Unable to play landing sound", it) }
            }
        }
        if (!soundEnabled && previousSoundEnabled) soundSources.values.forEach { it.stopAllAudio() }
        previousSoundEnabled = soundEnabled
        previousHistory = history
    }
    override fun close() {
        if (closed) return
        soundControllers.values.forEach { runCatching { it.close() } }
        soundControllers.clear()
        resources.close()
        disks.clear(); diskMaterials.clear(); pads.clear(); soundSources.clear()
        poleMaterials.clear(); landingHalos.clear(); landingStyles.clear()
        diskVisuals.clear(); padStyles.clear(); clouds.clear()
        starCoach = null; starCoachCheer = null; cloudIsland = null
        ringMotion.clear()

    }
}
