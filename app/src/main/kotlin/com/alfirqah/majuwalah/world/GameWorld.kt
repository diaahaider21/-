package com.alfirqah.majuwalah.world

import com.alfirqah.majuwalah.ai.AIManager
import com.alfirqah.majuwalah.audio.SoundEffect
import com.alfirqah.majuwalah.buildings.BuildingManager
import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.buildings.MilitaryBuilding
import com.alfirqah.majuwalah.buildings.PlacementStatus
import com.alfirqah.majuwalah.buildings.QueueResult
import com.alfirqah.majuwalah.camera.RtsCamera
import com.alfirqah.majuwalah.combat.CombatManager
import com.alfirqah.majuwalah.economy.EconomyManager
import com.alfirqah.majuwalah.economy.ResourceManager
import com.alfirqah.majuwalah.factions.FactionRegistry
import com.alfirqah.majuwalah.modes.GameModeType
import com.alfirqah.majuwalah.modes.MatchConfig
import com.alfirqah.majuwalah.modes.TrainingTracker
import com.alfirqah.majuwalah.perf.PerformanceProfiler
import com.alfirqah.majuwalah.perf.PerformanceSnapshot
import com.alfirqah.majuwalah.save.GraphicsQuality
import com.alfirqah.majuwalah.save.SavedBuildingState
import com.alfirqah.majuwalah.save.SavedMatchState
import com.alfirqah.majuwalah.save.SavedUnitState
import com.alfirqah.majuwalah.units.UnitManager
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.environment.DirectionalShadowLight
import com.badlogic.gdx.graphics.g3d.utils.DepthShaderProvider
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable

enum class MatchOutcome {
    ONGOING, VICTORY, DEFEAT
}

/**
 * Orchestrates the 3D RTS world across all 8 maps, 3 factions, Campaign/Skirmish/Training modes,
 * economy, building placement/production, Fog of War, 3-level AI, combat, and match outcome.
 */
@Suppress("DEPRECATION")
class GameWorld(
    viewportWidth: Float,
    viewportHeight: Float,
    private var graphicsQuality: GraphicsQuality,
    val matchConfig: MatchConfig = MatchConfig(),
    private val onCampaignVictory: ((Int) -> Unit)? = null,
    private val onSoundEvent: ((SoundEffect) -> Unit)? = null
) : Disposable {

    val faction = FactionRegistry.create(matchConfig.playerFaction)
    val enemyFaction = FactionRegistry.create(matchConfig.enemyFaction)
    val isTrainingMode: Boolean = matchConfig.mode == GameModeType.TRAINING

    val mapManager = MapManager()
    val mapDefinition = mapManager.loadMap(matchConfig.mapId)
    val terrainManager = TerrainManager(mapDefinition)
    val resourceManager = ResourceManager(
        initialMoney = matchConfig.startingMoney,
        initialSupply = matchConfig.startingSupply
    )
    val economyManager = EconomyManager(resourceManager, mapDefinition, faction.id)
    val combatManager = CombatManager(onSoundEvent = onSoundEvent)
    val profiler = PerformanceProfiler()
    var elapsedMatchSeconds: Float = 0f
        private set
    private var wasLowPower = false
    val buildingManager = BuildingManager(
        terrain = terrainManager,
        faction = faction,
        resources = resourceManager,
        enemyFaction = enemyFaction,
        trainingMode = isTrainingMode
    )
    val unitManager = UnitManager(
        terrain = terrainManager,
        playerFaction = faction,
        buildingManager = buildingManager,
        combatManager = combatManager,
        enemyFaction = enemyFaction,
        trainingMode = isTrainingMode
    )
    val fogOfWarManager = FogOfWarManager(terrainManager)
    val aiManager = AIManager(
        difficulty = matchConfig.difficulty,
        enemyFactionId = enemyFaction.id,
        terrain = terrainManager,
        buildingManager = buildingManager,
        unitManager = unitManager,
        passiveTrainingMode = isTrainingMode
    )

    val trainingTracker: TrainingTracker? = if (isTrainingMode) TrainingTracker() else null
    private var trainingMoveIssued = false
    private var trainingProducedCount = 0

    var matchOutcome: MatchOutcome = MatchOutcome.ONGOING
        private set

    val rtsCamera = RtsCamera(
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        minX = -mapDefinition.width * 0.48f,
        maxX = mapDefinition.width * 0.48f,
        minZ = -mapDefinition.depth * 0.48f,
        maxZ = mapDefinition.depth * 0.48f
    )

    private val environment = Environment()
    private var shadowLight: DirectionalShadowLight? = null
    private var shadowBatch: ModelBatch? = null
    private val modelBatch = ModelBatch()

    private val selectionRingModel: Model
    private val hostileRingModel: Model
    private val rallyRingModel: Model
    private val moveBeaconModel: Model
    private val attackBeaconModel: Model

    private val selectionRingInstance: ModelInstance
    private val hostileRingInstance: ModelInstance
    private val rallyRingInstance: ModelInstance
    private val moveBeaconInstance: ModelInstance
    private val attackBeaconInstance: ModelInstance

    private var orderBeaconTimer = 0f
    private var orderBeaconIsAttack = false
    private val orderBeaconPos = Vector3()

    var pendingPlacementType: BuildingType? = null
        private set
    private var previewInstance: ModelInstance? = null
    private val previewPosition = Vector3()
    private var previewStatus: PlacementStatus = PlacementStatus.VALID
    private var hasPreviewLocation = false

    init {
        val spawn = mapDefinition.playerSpawn
        rtsCamera.snapTo(spawn.x + 5f, spawn.z + 2f)

        configureLighting(graphicsQuality)
        fogOfWarManager.recomputeVisibility(
            playerFaction = faction.id,
            units = unitManager.units,
            buildings = buildingManager.buildings,
            isLowPower = resourceManager.isLowPower
        )

        val builder = ModelBuilder()
        selectionRingModel = builder.createCylinder(
            2.6f, 0.08f, 2.6f, 18,
            Material(ColorAttribute.createDiffuse(Color(0.25f, 0.92f, 0.35f, 1f))),
            (Usage.Position or Usage.Normal).toLong()
        )
        selectionRingInstance = ModelInstance(selectionRingModel)

        hostileRingModel = builder.createCylinder(
            2.6f, 0.08f, 2.6f, 18,
            Material(ColorAttribute.createDiffuse(Color(0.95f, 0.24f, 0.20f, 1f))),
            (Usage.Position or Usage.Normal).toLong()
        )
        hostileRingInstance = ModelInstance(hostileRingModel)

        rallyRingModel = builder.createCylinder(
            1.6f, 0.08f, 1.6f, 12,
            Material(ColorAttribute.createDiffuse(Color(0.24f, 0.72f, 0.96f, 1f))),
            (Usage.Position or Usage.Normal).toLong()
        )
        rallyRingInstance = ModelInstance(rallyRingModel)

        moveBeaconModel = builder.createCone(
            0.9f, 1.8f, 0.9f, 8,
            Material(ColorAttribute.createDiffuse(Color(0.95f, 0.78f, 0.22f, 1f))),
            (Usage.Position or Usage.Normal).toLong()
        )
        moveBeaconInstance = ModelInstance(moveBeaconModel)

        attackBeaconModel = builder.createCone(
            1.0f, 2.0f, 1.0f, 8,
            Material(ColorAttribute.createDiffuse(Color(0.96f, 0.22f, 0.18f, 1f))),
            (Usage.Position or Usage.Normal).toLong()
        )
        attackBeaconInstance = ModelInstance(attackBeaconModel)
    }

    fun configureLighting(quality: GraphicsQuality) {
        graphicsQuality = quality
        environment.clear()
        val fogColor = when (mapDefinition.biome) {
            MapBiome.ARCTIC -> Color(0.80f, 0.86f, 0.92f, 1f)
            MapBiome.COASTAL -> Color(0.80f, 0.82f, 0.76f, 1f)
            else -> Color(0.85f, 0.77f, 0.62f, 1f)
        }
        environment.set(ColorAttribute(ColorAttribute.AmbientLight, 0.46f, 0.44f, 0.40f, 1f))
        environment.set(ColorAttribute(ColorAttribute.Fog, fogColor))

        shadowLight?.dispose()
        shadowBatch?.dispose()
        shadowLight = null
        shadowBatch = null

        if (quality != GraphicsQuality.LOW) {
            val shadowSize = if (quality == GraphicsQuality.HIGH) 2048 else 1024
            val sl = DirectionalShadowLight(shadowSize, shadowSize, 95f, 95f, 1f, 180f)
            sl.set(0.95f, 0.89f, 0.76f, -0.55f, -0.78f, -0.32f)
            environment.add(sl)
            environment.shadowMap = sl
            shadowLight = sl
            shadowBatch = ModelBatch(DepthShaderProvider())
        } else {
            val sun = DirectionalLight().set(0.95f, 0.89f, 0.76f, -0.55f, -0.78f, -0.32f)
            environment.add(sun)
        }

        combatManager.configureQuality(quality)
        fogOfWarManager.setRefreshInterval(PerformanceProfiler.fogRefreshIntervalFor(quality))
    }

    fun beginBuildingPlacement(type: BuildingType) {
        pendingPlacementType = type
        val model = buildingManager.getPlayerModelForPreview(type)
        previewInstance = if (model != null) ModelInstance(model) else null
        updatePlacementPreviewAt(rtsCamera.focusTarget.x, rtsCamera.focusTarget.z)
    }

    fun cancelBuildingPlacement() {
        pendingPlacementType = null
        previewInstance = null
        hasPreviewLocation = false
    }

    fun updatePlacementPreviewAt(worldX: Float, worldZ: Float) {
        val type = pendingPlacementType ?: return
        val cx = terrainManager.clampWorldX(worldX)
        val cz = terrainManager.clampWorldZ(worldZ)
        val y = terrainManager.getHeightAt(cx, cz)
        previewPosition.set(cx, y, cz)
        previewStatus = buildingManager.validatePlacement(type, cx, cz, unitManager.units)
        previewInstance?.transform?.setToTranslation(previewPosition)
        hasPreviewLocation = true
    }

    fun confirmBuildingPlacementAt(worldX: Float, worldZ: Float): Pair<PlacementStatus, MilitaryBuilding?> {
        val type = pendingPlacementType ?: return PlacementStatus.BLOCKED_TERRAIN to null
        val cx = terrainManager.clampWorldX(worldX)
        val cz = terrainManager.clampWorldZ(worldZ)
        val result = buildingManager.placeNewBuilding(type, cx, cz, unitManager.units)
        if (result.first == PlacementStatus.VALID) {
            unitManager.rebuildNavigationGrid()
            cancelBuildingPlacement()
        } else {
            updatePlacementPreviewAt(cx, cz)
        }
        return result
    }

    fun queueUnitForSelectedBuilding(specId: String): QueueResult {
        val selected = buildingManager.getSelectedBuilding() ?: return QueueResult.INVALID_BUILDING
        val res = buildingManager.queueUnitProduction(selected, specId)
        if (res == QueueResult.QUEUED) {
            trainingProducedCount++
        }
        return res
    }

    fun showMoveOrderBeacon(x: Float, z: Float) {
        val y = terrainManager.getHeightAt(x, z)
        orderBeaconPos.set(x, y + 1.0f, z)
        orderBeaconIsAttack = false
        orderBeaconTimer = 1.4f
        trainingMoveIssued = true
    }

    fun showAttackOrderBeacon(x: Float, z: Float) {
        val y = terrainManager.getHeightAt(x, z)
        orderBeaconPos.set(x, y + 1.1f, z)
        orderBeaconIsAttack = true
        orderBeaconTimer = 1.6f
    }

    fun update(deltaTime: Float, isPaused: Boolean) {
        profiler.recordFrame(deltaTime)
        rtsCamera.update(deltaTime)
        if (!isPaused && matchOutcome == MatchOutcome.ONGOING) {
            elapsedMatchSeconds += deltaTime
            buildingManager.update(
                deltaTime = deltaTime,
                units = unitManager.units,
                onUnitProduced = { building, specId ->
                    unitManager.spawnProducedUnit(building, specId)
                    if (building.faction == faction.id) {
                        onSoundEvent?.invoke(SoundEffect.UNIT_SELECT)
                    }
                },
                onBuildingConstructed = { building ->
                    unitManager.rebuildNavigationGrid()
                    if (building.faction == faction.id) {
                        onSoundEvent?.invoke(SoundEffect.BUILD_COMPLETE)
                    }
                },
                onDefenseTowerFire = { tower, target ->
                    combatManager.fireFromDefenseTower(tower, target)
                }
            )
            aiManager.update(deltaTime)
            unitManager.update(deltaTime)
            combatManager.update(deltaTime)
            economyManager.update(deltaTime, buildingManager)
            fogOfWarManager.update(
                deltaTime = deltaTime,
                playerFaction = faction.id,
                units = unitManager.units,
                buildings = buildingManager.buildings,
                isLowPower = resourceManager.isLowPower
            )

            if (resourceManager.isLowPower && !wasLowPower) {
                onSoundEvent?.invoke(SoundEffect.ALERT_LOW_POWER)
            }
            wasLowPower = resourceManager.isLowPower

            updateTrainingTracker()
            evaluateMatchOutcome()

            if (orderBeaconTimer > 0f) {
                orderBeaconTimer = (orderBeaconTimer - deltaTime).coerceAtLeast(0f)
            }
        }
    }

    fun getPerformanceSnapshot(): PerformanceSnapshot {
        return profiler.snapshot(
            activeUnits = unitManager.units.count { !it.isDestroyed },
            activeBuildings = buildingManager.buildings.count { !it.isDestroyed },
            activeProjectiles = combatManager.projectiles.size,
            activeExplosions = combatManager.explosions.size
        )
    }

    fun exportSnapshot(): SavedMatchState {
        val savedBuildings = buildingManager.buildings
            .filter { !it.isDestroyed }
            .map { b ->
                SavedBuildingState(
                    type = b.type,
                    faction = b.faction,
                    x = b.position.x,
                    z = b.position.z,
                    rotY = b.rotationY,
                    hp = b.hp,
                    isConstructed = b.isConstructed,
                    buildProgress = b.buildProgress,
                    rallyX = b.rallyPoint.x,
                    rallyZ = b.rallyPoint.y
                )
            }
        val savedUnits = unitManager.units
            .filter { !it.isDestroyed }
            .map { u ->
                SavedUnitState(
                    specId = u.spec.id,
                    faction = u.faction,
                    x = u.position.x,
                    z = u.position.z,
                    yaw = u.yawDegrees,
                    hp = u.hp
                )
            }
        return SavedMatchState(
            matchConfig = matchConfig,
            money = resourceManager.money,
            supply = resourceManager.supply,
            elapsedSeconds = elapsedMatchSeconds,
            cameraX = rtsCamera.focusTarget.x,
            cameraZ = rtsCamera.focusTarget.z,
            buildings = savedBuildings,
            units = savedUnits
        )
    }

    fun restoreFromSnapshot(snapshot: SavedMatchState) {
        elapsedMatchSeconds = snapshot.elapsedSeconds
        combatManager.clear()
        resourceManager.setStockpiles(snapshot.money, snapshot.supply)
        buildingManager.replaceAllFromSaved(snapshot.buildings)
        unitManager.replaceAllFromSaved(snapshot.units)
        wasLowPower = resourceManager.isLowPower
        matchOutcome = MatchOutcome.ONGOING
        rtsCamera.snapTo(snapshot.cameraX, snapshot.cameraZ)
        fogOfWarManager.recomputeVisibility(
            playerFaction = faction.id,
            units = unitManager.units,
            buildings = buildingManager.buildings,
            isLowPower = resourceManager.isLowPower
        )
    }

    private fun updateTrainingTracker() {
        val tracker = trainingTracker ?: return
        val hasSel = unitManager.getSelectedFriendlyUnits().isNotEmpty()
        val playerBuildings = buildingManager.buildings.count { !it.isDestroyed && it.faction == faction.id }
        val hostileCount = unitManager.units.count { !it.isDestroyed && it.faction != faction.id } +
            buildingManager.buildings.count { !it.isDestroyed && it.faction != faction.id }
        tracker.evaluate(
            hasSelectedUnit = hasSel,
            hasIssuedMove = trainingMoveIssued,
            playerBuildingCount = playerBuildings,
            totalQueuedOrProducedCount = trainingProducedCount,
            hostileRemainingCount = hostileCount
        )
    }

    private fun evaluateMatchOutcome() {
        val playerAliveBuildings = buildingManager.buildings.any { !it.isDestroyed && it.faction == faction.id }
        val playerAliveUnits = unitManager.units.any { !it.isDestroyed && it.faction == faction.id }
        val enemyAliveBuildings = buildingManager.buildings.any { !it.isDestroyed && it.faction != faction.id }
        val enemyAliveUnits = unitManager.units.any { !it.isDestroyed && it.faction != faction.id }

        if (!enemyAliveBuildings && !enemyAliveUnits) {
            matchOutcome = MatchOutcome.VICTORY
            onSoundEvent?.invoke(SoundEffect.VICTORY)
            val missionId = matchConfig.campaignMissionId
            if (missionId != null) {
                onCampaignVictory?.invoke(missionId + 1)
            }
        } else if (!playerAliveBuildings && !playerAliveUnits) {
            matchOutcome = MatchOutcome.DEFEAT
            onSoundEvent?.invoke(SoundEffect.DEFEAT)
        }
    }

    fun render() {
        val sl = shadowLight
        val sb = shadowBatch
        if (sl != null && sb != null) {
            sl.begin(rtsCamera.focusTarget, rtsCamera.camera.direction)
            sb.begin(sl.camera)
            sb.render(terrainManager.terrainInstance)
            for (prop in terrainManager.propInstances) sb.render(prop)
            for (b in buildingManager.buildings) {
                if (!b.isDestroyed && fogOfWarManager.isBuildingVisibleToPlayer(b, faction.id)) {
                    sb.render(b.modelInstance)
                }
            }
            for (u in unitManager.units) {
                if (!u.isDestroyed && fogOfWarManager.isUnitVisibleToPlayer(u, faction.id)) {
                    sb.render(u.modelInstance)
                }
            }
            sb.end()
            sl.end()
        }

        modelBatch.begin(rtsCamera.camera)
        modelBatch.render(terrainManager.terrainInstance, environment)
        for (prop in terrainManager.propInstances) {
            modelBatch.render(prop, environment)
        }

        for (b in buildingManager.buildings) {
            if (b.isDestroyed) {
                b.isSelected = false
                continue
            }
            if (!fogOfWarManager.isBuildingVisibleToPlayer(b, faction.id)) {
                b.isSelected = false
                continue
            }
            modelBatch.render(b.modelInstance, environment)
            if (b.isSelected) {
                val ring = if (b.faction == faction.id) selectionRingInstance else hostileRingInstance
                val s = b.type.footprintRadius * 0.85f
                ring.transform.setToTranslation(b.position.x, b.position.y + 0.14f, b.position.z)
                ring.transform.scale(s, 1f, s)
                modelBatch.render(ring, environment)

                if (b.faction == faction.id && b.type.canProduceUnits()) {
                    val ry = terrainManager.getHeightAt(b.rallyPoint.x, b.rallyPoint.y)
                    rallyRingInstance.transform.setToTranslation(b.rallyPoint.x, ry + 0.14f, b.rallyPoint.y)
                    modelBatch.render(rallyRingInstance, environment)
                }
            }
        }

        for (u in unitManager.units) {
            if (u.isDestroyed) {
                u.isSelected = false
                continue
            }
            if (!fogOfWarManager.isUnitVisibleToPlayer(u, faction.id)) {
                u.isSelected = false
                continue
            }
            modelBatch.render(u.modelInstance, environment)
            if (u.isSelected) {
                val ring = if (u.faction == faction.id) selectionRingInstance else hostileRingInstance
                val s = u.spec.radius * 0.85f
                ring.transform.setToTranslation(u.position.x, u.position.y + 0.12f, u.position.z)
                ring.transform.scale(s, 1f, s)
                modelBatch.render(ring, environment)
            }
        }

        val pType = pendingPlacementType
        val pInst = previewInstance
        if (pType != null && pInst != null && hasPreviewLocation) {
            modelBatch.render(pInst, environment)
            val ring = if (previewStatus == PlacementStatus.VALID) selectionRingInstance else hostileRingInstance
            val s = pType.footprintRadius * 0.9f
            ring.transform.setToTranslation(previewPosition.x, previewPosition.y + 0.18f, previewPosition.z)
            ring.transform.scale(s, 1f, s)
            modelBatch.render(ring, environment)
        }

        combatManager.render(modelBatch, environment)

        if (orderBeaconTimer > 0f) {
            val beacon = if (orderBeaconIsAttack) attackBeaconInstance else moveBeaconInstance
            beacon.transform.setToTranslation(
                orderBeaconPos.x,
                orderBeaconPos.y + (1.5f - orderBeaconTimer) * 0.35f,
                orderBeaconPos.z
            )
            beacon.transform.rotate(Vector3.X, 180f)
            beacon.transform.rotate(Vector3.Y, orderBeaconTimer * 210f)
            modelBatch.render(beacon, environment)
        }

        fogOfWarManager.render(modelBatch)
        modelBatch.end()
    }

    fun resize(width: Int, height: Int) {
        rtsCamera.resize(width, height)
    }

    override fun dispose() {
        shadowLight?.dispose()
        shadowBatch?.dispose()
        modelBatch.dispose()
        selectionRingModel.dispose()
        hostileRingModel.dispose()
        rallyRingModel.dispose()
        moveBeaconModel.dispose()
        attackBeaconModel.dispose()
        fogOfWarManager.dispose()
        combatManager.dispose()
        unitManager.dispose()
        buildingManager.dispose()
        terrainManager.dispose()
    }
}
