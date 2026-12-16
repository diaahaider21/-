package com.alfirqah.majuwalah.units

import com.alfirqah.majuwalah.buildings.BuildingManager
import com.alfirqah.majuwalah.buildings.MilitaryBuilding
import com.alfirqah.majuwalah.combat.CombatManager
import com.alfirqah.majuwalah.factions.Faction
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.factions.FactionRegistry
import com.alfirqah.majuwalah.navigation.AStarPathfinder
import com.alfirqah.majuwalah.navigation.FormationManager
import com.alfirqah.majuwalah.navigation.FormationType
import com.alfirqah.majuwalah.navigation.NavGrid
import com.alfirqah.majuwalah.save.SavedUnitState
import com.alfirqah.majuwalah.world.TerrainManager
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Intersector
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.Ray
import com.badlogic.gdx.utils.Disposable
import kotlin.math.hypot

/**
 * Spawns and manages player and hostile 3D units (Infantry, Vehicles, Artillery, AA, Aircraft)
 * across all 3 factions with A* pathfinding, formation movement, predictive collision avoidance,
 * and combat execution.
 */
class UnitManager(
    private val terrain: TerrainManager,
    private val playerFaction: Faction,
    private val buildingManager: BuildingManager,
    private val combatManager: CombatManager,
    private val enemyFaction: Faction = FactionRegistry.create(FactionId.DRAGON_FORCES),
    private val trainingMode: Boolean = false
) : Disposable {

    private val modelCache = mutableMapOf<String, Model>()
    val units = mutableListOf<MilitaryUnit>()
    private var nextUnitId = 1
    private var lastDestroyedBuildingCount = 0
    private val pickProbe = Vector3()
    private val rectProbe = Vector3()

    val navGrid: NavGrid = NavGrid(
        cols = 70,
        rows = 70,
        worldWidth = terrain.map.width,
        worldDepth = terrain.map.depth
    )

    init {
        UnitCatalog.load()
        buildAllUnitModels()
        rebuildNavigationGrid()
        spawnInitialForces()
    }

    fun rebuildNavigationGrid() {
        for (cz in 0 until navGrid.rows) {
            for (cx in 0 until navGrid.cols) {
                val p = navGrid.cellToWorld(cx, cz)
                val passable = terrain.isPassable(p.x, p.y)
                navGrid.setBlocked(cx, cz, !passable)
                navGrid.setCost(cx, cz, if (terrain.isRoadAt(p.x, p.y)) 0.82f else 1.0f)
            }
        }
        for (b in buildingManager.buildings) {
            if (b.isDestroyed) continue
            navGrid.markBlockedCircle(b.position.x, b.position.z, b.type.footprintRadius + 0.8f)
        }
    }

    private fun buildAllUnitModels() {
        val builder = ModelBuilder()
        val attrs = (Usage.Position or Usage.Normal).toLong()
        val gunMetal = Material(ColorAttribute.createDiffuse(Color(0.24f, 0.25f, 0.27f, 1f)))
        val darkTrack = Material(ColorAttribute.createDiffuse(Color(0.14f, 0.14f, 0.15f, 1f)))
        val skinTone = Material(ColorAttribute.createDiffuse(Color(0.76f, 0.60f, 0.47f, 1f)))

        val hullColors = mapOf(
            FactionId.REGULAR_FORCES to Color(0.68f, 0.59f, 0.41f, 1f),
            FactionId.DRAGON_FORCES to Color(0.27f, 0.22f, 0.21f, 1f),
            FactionId.RESISTANCE_FORCES to Color(0.62f, 0.53f, 0.36f, 1f)
        )

        for (spec in UnitCatalog.all()) {
            val factionObj = FactionRegistry.create(spec.faction)
            val primaryMat = Material(ColorAttribute.createDiffuse(factionObj.primaryColor))
            val accentMat = Material(ColorAttribute.createDiffuse(factionObj.accentColor))
            val hullMat = Material(ColorAttribute.createDiffuse(hullColors[spec.faction]!!))

            val model = when (spec.category) {
                UnitCategory.INFANTRY -> {
                    val heavy = spec.damageType != DamageType.SMALL_ARMS
                    buildInfantryModel(builder, attrs, hullMat, primaryMat, skinTone, gunMetal, heavy, spec.damageType == DamageType.ANTI_AIR)
                }
                UnitCategory.VEHICLE -> when {
                    spec.damageType == DamageType.EXPLOSIVE ->
                        buildArtilleryModel(builder, attrs, hullMat, primaryMat, accentMat, darkTrack, gunMetal)
                    spec.damageType == DamageType.ANTI_AIR ->
                        buildAAVehicleModel(builder, attrs, hullMat, primaryMat, accentMat, darkTrack, gunMetal)
                    spec.armor >= 11 ->
                        buildTankModel(builder, attrs, hullMat, primaryMat, accentMat, darkTrack, gunMetal, scale = if (spec.maxHp >= 650) 1.22f else 1.0f)
                    else ->
                        buildReconModel(builder, attrs, hullMat, primaryMat, accentMat, darkTrack, gunMetal)
                }
                UnitCategory.AIRCRAFT ->
                    buildAircraftModel(builder, attrs, primaryMat, accentMat, darkTrack, gunMetal, isDrone = spec.faction == FactionId.RESISTANCE_FORCES)
            }
            modelCache[spec.id] = model
        }
    }

    private fun buildReconModel(
        builder: ModelBuilder,
        attrs: Long,
        chassisMat: Material,
        armorMat: Material,
        accentMat: Material,
        wheelMat: Material,
        gunMat: Material
    ): Model {
        builder.begin()
        val wheelCoords = listOf(-0.78f to 0.95f, 0.78f to 0.95f, -0.78f to -0.95f, 0.78f to -0.95f)
        wheelCoords.forEachIndexed { idx, (wx, wz) ->
            builder.node().apply { translation.set(wx, 0.34f, wz) }
            builder.part("wheel_$idx", GL20.GL_TRIANGLES, attrs, wheelMat).box(0.34f, 0.68f, 0.68f)
        }
        builder.node().apply { translation.set(0f, 0.62f, 0f) }
        builder.part("body", GL20.GL_TRIANGLES, attrs, chassisMat).box(1.38f, 0.62f, 2.55f)
        builder.node().apply { translation.set(0f, 1.02f, -0.15f) }
        builder.part("cab", GL20.GL_TRIANGLES, attrs, armorMat).box(1.12f, 0.44f, 1.3f)

        val turretPivot = builder.node().apply {
            id = "turret_pivot"
            translation.set(0f, 1.32f, -0.15f)
        }
        builder.part("gun_mount", GL20.GL_TRIANGLES, attrs, accentMat).box(0.55f, 0.25f, 0.55f)
        val barrelNode = builder.node().apply {
            id = "cannon_barrel"
            translation.set(0f, 0.05f, 0.65f)
        }
        turretPivot.addChild(barrelNode)
        builder.part("autocannon", GL20.GL_TRIANGLES, attrs, gunMat).box(0.12f, 0.12f, 1.15f)

        val model = builder.end()
        model.nodes.removeValue(barrelNode, true)
        return model
    }

    private fun buildAAVehicleModel(
        builder: ModelBuilder,
        attrs: Long,
        chassisMat: Material,
        turretMat: Material,
        accentMat: Material,
        trackMat: Material,
        gunMat: Material
    ): Model {
        builder.begin()
        builder.node().apply { translation.set(-0.88f, 0.32f, 0f) }
        builder.part("track_l", GL20.GL_TRIANGLES, attrs, trackMat).box(0.42f, 0.62f, 2.9f)
        builder.node().apply { translation.set(0.88f, 0.32f, 0f) }
        builder.part("track_r", GL20.GL_TRIANGLES, attrs, trackMat).box(0.42f, 0.62f, 2.9f)
        builder.node().apply { translation.set(0f, 0.62f, 0f) }
        builder.part("chassis", GL20.GL_TRIANGLES, attrs, chassisMat).box(1.55f, 0.65f, 2.75f)

        val turretPivot = builder.node().apply {
            id = "turret_pivot"
            translation.set(0f, 1.15f, 0f)
        }
        builder.part("aa_turret", GL20.GL_TRIANGLES, attrs, turretMat).box(1.1f, 0.52f, 1.15f)

        val barrelL = builder.node().apply {
            id = "aa_barrel_l"
            translation.set(-0.28f, 0.32f, 0.65f)
            rotation.set(Vector3.X, -32f)
        }
        turretPivot.addChild(barrelL)
        builder.part("gun_l", GL20.GL_TRIANGLES, attrs, gunMat).box(0.14f, 0.14f, 1.65f)

        val barrelR = builder.node().apply {
            id = "aa_barrel_r"
            translation.set(0.28f, 0.32f, 0.65f)
            rotation.set(Vector3.X, -32f)
        }
        turretPivot.addChild(barrelR)
        builder.part("gun_r", GL20.GL_TRIANGLES, attrs, gunMat).box(0.14f, 0.14f, 1.65f)

        val radarBox = builder.node().apply {
            id = "aa_radar"
            translation.set(0f, 0.42f, -0.35f)
        }
        turretPivot.addChild(radarBox)
        builder.part("radar", GL20.GL_TRIANGLES, attrs, accentMat).box(0.62f, 0.25f, 0.22f)

        val model = builder.end()
        model.nodes.removeValue(barrelL, true)
        model.nodes.removeValue(barrelR, true)
        model.nodes.removeValue(radarBox, true)
        return model
    }

    private fun buildArtilleryModel(
        builder: ModelBuilder,
        attrs: Long,
        chassisMat: Material,
        turretMat: Material,
        accentMat: Material,
        trackMat: Material,
        gunMat: Material
    ): Model {
        builder.begin()
        builder.node().apply { translation.set(-0.92f, 0.34f, 0f) }
        builder.part("track_l", GL20.GL_TRIANGLES, attrs, trackMat).box(0.46f, 0.66f, 3.2f)
        builder.node().apply { translation.set(0.92f, 0.34f, 0f) }
        builder.part("track_r", GL20.GL_TRIANGLES, attrs, trackMat).box(0.46f, 0.66f, 3.2f)
        builder.node().apply { translation.set(0f, 0.64f, 0f) }
        builder.part("chassis", GL20.GL_TRIANGLES, attrs, chassisMat).box(1.65f, 0.68f, 3.05f)

        val turretPivot = builder.node().apply {
            id = "turret_pivot"
            translation.set(0f, 1.2f, -0.25f)
        }
        builder.part("housing", GL20.GL_TRIANGLES, attrs, turretMat).box(1.35f, 0.65f, 1.45f)

        val tubeNode = builder.node().apply {
            id = "howitzer_tube"
            translation.set(0f, 0.45f, 1.1f)
            rotation.set(Vector3.X, -24f)
        }
        turretPivot.addChild(tubeNode)
        builder.part("tube", GL20.GL_TRIANGLES, attrs, gunMat).box(0.32f, 0.32f, 2.35f)

        val badge = builder.node().apply {
            id = "artillery_badge"
            translation.set(0f, 0.38f, -0.3f)
        }
        turretPivot.addChild(badge)
        builder.part("badge", GL20.GL_TRIANGLES, attrs, accentMat).box(0.6f, 0.14f, 0.5f)

        val model = builder.end()
        model.nodes.removeValue(tubeNode, true)
        model.nodes.removeValue(badge, true)
        return model
    }

    private fun buildTankModel(
        builder: ModelBuilder,
        attrs: Long,
        chassisMat: Material,
        turretMat: Material,
        accentMat: Material,
        trackMat: Material,
        gunMat: Material,
        scale: Float = 1.0f
    ): Model {
        builder.begin()
        builder.node().apply {
            id = "track_left"
            translation.set(-0.98f * scale, 0.35f * scale, 0f)
        }
        builder.part("track_l", GL20.GL_TRIANGLES, attrs, trackMat).box(0.52f * scale, 0.68f * scale, 3.3f * scale)

        builder.node().apply {
            id = "track_right"
            translation.set(0.98f * scale, 0.35f * scale, 0f)
        }
        builder.part("track_r", GL20.GL_TRIANGLES, attrs, trackMat).box(0.52f * scale, 0.68f * scale, 3.3f * scale)

        builder.node().apply {
            id = "chassis"
            translation.set(0f, 0.62f * scale, 0f)
        }
        builder.part("chassis", GL20.GL_TRIANGLES, attrs, chassisMat).box(1.75f * scale, 0.72f * scale, 3.1f * scale)

        builder.node().apply {
            id = "armor_skirt"
            translation.set(0f, 0.75f * scale, -0.9f * scale)
        }
        builder.part("engine_deck", GL20.GL_TRIANGLES, attrs, turretMat).box(1.55f * scale, 0.28f * scale, 1.0f * scale)

        val turretPivot = builder.node().apply {
            id = "turret_pivot"
            translation.set(0f, 1.15f * scale, 0.1f * scale)
        }
        builder.part("turret_hull", GL20.GL_TRIANGLES, attrs, turretMat).box(1.38f * scale, 0.58f * scale, 1.75f * scale)

        val barrelNode = builder.node().apply {
            id = "cannon_barrel"
            translation.set(0f, 0.06f * scale, 1.65f * scale)
        }
        turretPivot.addChild(barrelNode)
        builder.part("barrel", GL20.GL_TRIANGLES, attrs, gunMat).box(0.18f * scale, 0.18f * scale, 2.2f * scale)

        val emblemNode = builder.node().apply {
            id = "turret_emblem"
            translation.set(0f, 0.34f * scale, -0.25f * scale)
        }
        turretPivot.addChild(emblemNode)
        builder.part("emblem", GL20.GL_TRIANGLES, attrs, accentMat).box(0.45f * scale, 0.12f * scale, 0.45f * scale)

        val tankModel = builder.end()
        tankModel.nodes.removeValue(barrelNode, true)
        tankModel.nodes.removeValue(emblemNode, true)
        return tankModel
    }

    private fun buildInfantryModel(
        builder: ModelBuilder,
        attrs: Long,
        bodyMat: Material,
        helmetMat: Material,
        skinMat: Material,
        weaponMat: Material,
        isHeavy: Boolean,
        isAntiAir: Boolean
    ): Model {
        val scale = if (isHeavy) 1.15f else 1.0f
        builder.begin()
        builder.node().apply { translation.set(-0.14f * scale, 0.36f, 0f) }
        builder.part("leg_l", GL20.GL_TRIANGLES, attrs, bodyMat).box(0.18f * scale, 0.72f, 0.18f)

        builder.node().apply { translation.set(0.14f * scale, 0.36f, 0f) }
        builder.part("leg_r", GL20.GL_TRIANGLES, attrs, bodyMat).box(0.18f * scale, 0.72f, 0.18f)

        builder.node().apply { translation.set(0f, 0.98f, 0f) }
        builder.part("torso", GL20.GL_TRIANGLES, attrs, bodyMat).box(0.48f * scale, 0.62f, 0.28f * scale)

        builder.node().apply { translation.set(0f, 1.44f, 0f) }
        builder.part("head", GL20.GL_TRIANGLES, attrs, skinMat).box(0.26f, 0.26f, 0.26f)

        builder.node().apply { translation.set(0f, 1.56f, 0f) }
        builder.part("helmet", GL20.GL_TRIANGLES, attrs, helmetMat).box(0.32f, 0.18f, 0.32f)

        builder.node().apply {
            translation.set(0.28f * scale, if (isAntiAir) 1.24f else 0.98f, 0.35f)
            if (isAntiAir) rotation.set(Vector3.X, -22f)
        }
        builder.part("rifle", GL20.GL_TRIANGLES, attrs, weaponMat)
            .box(if (isAntiAir) 0.16f else 0.10f, if (isAntiAir) 0.16f else 0.12f, if (isHeavy) 1.05f else 0.72f)

        return builder.end()
    }

    private fun buildAircraftModel(
        builder: ModelBuilder,
        attrs: Long,
        primaryMat: Material,
        accentMat: Material,
        darkMat: Material,
        gunMat: Material,
        isDrone: Boolean
    ): Model {
        val s = if (isDrone) 0.85f else 1.05f
        builder.begin()
        builder.node().apply { translation.set(0f, 0f, 0.1f * s) }
        builder.part("fuselage", GL20.GL_TRIANGLES, attrs, primaryMat).box(0.85f * s, 0.72f * s, 2.8f * s)
        builder.node().apply { translation.set(0f, 0.18f * s, 1.35f * s) }
        builder.part("cockpit", GL20.GL_TRIANGLES, attrs, darkMat).box(0.65f * s, 0.45f * s, 0.85f * s)
        builder.node().apply { translation.set(0f, 0.05f * s, -1.7f * s) }
        builder.part("tail_boom", GL20.GL_TRIANGLES, attrs, accentMat).box(0.24f * s, 0.28f * s, 1.85f * s)
        builder.node().apply { translation.set(0f, 0.0f, 0.2f * s) }
        builder.part("stub_wings", GL20.GL_TRIANGLES, attrs, gunMat).box(2.55f * s, 0.14f * s, 0.55f * s)

        val rotorPivot = builder.node().apply {
            id = "rotor_pivot"
            translation.set(0f, 0.52f * s, 0.1f * s)
        }
        builder.part("rotor_hub", GL20.GL_TRIANGLES, attrs, darkMat).cylinder(0.28f, 0.22f, 0.28f, 8)
        val blade1 = builder.node().apply { id = "blade_a" }
        rotorPivot.addChild(blade1)
        builder.part("blade_1", GL20.GL_TRIANGLES, attrs, darkMat).box(3.8f * s, 0.06f, 0.22f)

        val blade2 = builder.node().apply { id = "blade_b" }
        rotorPivot.addChild(blade2)
        builder.part("blade_2", GL20.GL_TRIANGLES, attrs, darkMat).box(0.22f, 0.06f, 3.8f * s)

        val model = builder.end()
        model.nodes.removeValue(blade1, true)
        model.nodes.removeValue(blade2, true)
        return model
    }

    private fun spawnInitialForces() {
        val base = terrain.map.basePlateau
        val playerOffsets = listOf(
            15.5f to -4.5f,
            12.0f to 11.0f,
            14.5f to 10.0f,
            13.5f to 13.0f,
            16.5f to 11.5f
        )
        playerFaction.startingUnitIds.forEachIndexed { idx, specId ->
            val (ox, oz) = playerOffsets[idx % playerOffsets.size]
            spawnUnit(specId, terrain.clampWorldX(base.centerX + ox), terrain.clampWorldZ(base.centerZ + oz), 135f)
        }

        if (trainingMode) {
            // Training mode places a stationary target patrol along the highway for live combat practice
            val enemySpecs = enemyFaction.startingUnitIds
            spawnUnit(enemySpecs[2], 6.0f, -4.5f, -45f)
            spawnUnit(enemySpecs[3], 9.0f, -6.5f, -45f)
            return
        }

        // Standard Campaign / Skirmish enemy vanguard + outpost guards
        val enemySpecs = enemyFaction.startingUnitIds
        spawnUnit(enemySpecs[2], 6.0f, -4.5f, -45f)
        spawnUnit(enemySpecs[3], 9.0f, -6.5f, -45f)
        spawnUnit(enemySpecs[4], 7.5f, -9.0f, -45f)

        val enemy = terrain.map.enemyOutpostPlateau
        val enemyOffsets = listOf(-9.0f to 7.5f, -6.0f to 12.0f, -11.5f to 4.0f)
        listOf(enemySpecs[0], enemySpecs[1], enemySpecs[2]).forEachIndexed { idx, specId ->
            val (ox, oz) = enemyOffsets[idx]
            spawnUnit(specId, terrain.clampWorldX(enemy.centerX + ox), terrain.clampWorldZ(enemy.centerZ + oz), -45f)
        }
    }

    fun spawnUnit(specId: String, worldX: Float, worldZ: Float, initialYaw: Float = 0f): MilitaryUnit {
        val spec = UnitCatalog.get(specId)
        val model = modelCache[specId] ?: error("No model for $specId")
        val y = terrain.getHeightAt(worldX, worldZ)
        val instance = ModelInstance(model)
        val pos = Vector3(worldX, y, worldZ)

        val unit = when (spec.category) {
            UnitCategory.VEHICLE -> VehicleUnit(nextUnitId++, spec, spec.faction, pos, instance)
            UnitCategory.AIRCRAFT -> AircraftUnit(nextUnitId++, spec, spec.faction, pos, instance)
            UnitCategory.INFANTRY -> InfantryUnit(nextUnitId++, spec, spec.faction, pos, instance)
        }
        unit.yawDegrees = initialYaw
        unit.update(0f) { x, z -> terrain.getHeightAt(x, z) }
        units.add(unit)
        return unit
    }

    fun spawnProducedUnit(building: MilitaryBuilding, specId: String): MilitaryUnit {
        val rawExitX = building.position.x + building.type.footprintRadius + 2.2f
        val rawExitZ = building.position.z + 1.5f
        val safeExit = navGrid.findNearestWalkableWorld(
            terrain.clampWorldX(rawExitX),
            terrain.clampWorldZ(rawExitZ)
        )
        val unit = spawnUnit(specId, safeExit.x, safeExit.y, 90f)
        val rally = navGrid.findNearestWalkableWorld(
            terrain.clampWorldX(building.rallyPoint.x),
            terrain.clampWorldZ(building.rallyPoint.y)
        )
        if (unit.spec.category == UnitCategory.AIRCRAFT) {
            unit.issuePathOrder(listOf(rally), UnitOrderType.MOVE)
        } else {
            val path = AStarPathfinder.findPath(navGrid, unit.position.x, unit.position.z, rally.x, rally.y)
            if (path.isNotEmpty()) {
                unit.issuePathOrder(path, UnitOrderType.MOVE)
            }
        }
        return unit
    }

    fun update(deltaTime: Float) {
        val destroyedCount = buildingManager.buildings.count { it.isDestroyed }
        if (destroyedCount != lastDestroyedBuildingCount) {
            lastDestroyedBuildingCount = destroyedCount
            rebuildNavigationGrid()
        }

        for (unit in units) {
            if (unit.isDestroyed) {
                unit.isSelected = false
                continue
            }
            updateUnitTacticsAndCombat(unit)
            unit.update(deltaTime) { x, z -> terrain.getHeightAt(x, z) }
        }
        resolveUnitSeparationAndCollisionAvoidance(deltaTime)
    }

    private fun updateUnitTacticsAndCombat(unit: MilitaryUnit) {
        // 1. Handle patrol turnaround
        if (unit.currentOrder == UnitOrderType.PATROL && unit.waypoints.isEmpty()) {
            val origin = unit.patrolOrigin
            val dest = unit.finalDestination
            if (origin != null && dest != null) {
                unit.patrolHeadingForward = !unit.patrolHeadingForward
                val nextTarget = if (unit.patrolHeadingForward) dest else origin
                val path = findUnitPath(unit, nextTarget.x, nextTarget.y)
                unit.waypoints.addAll(path)
            }
        }

        // 2. Recalculate path if obstructed or chasing a moving hostile unit
        if (unit.repathTimer <= 0f) {
            if (unit.currentOrder == UnitOrderType.ATTACK_UNIT) {
                val tu = unit.targetUnit
                if (tu == null || tu.isDestroyed) {
                    unit.issueStopOrder()
                } else {
                    val dist = hypot(tu.position.x - unit.position.x, tu.position.z - unit.position.z)
                    if (dist > unit.spec.weaponRange * 0.92f) {
                        val path = findUnitPath(unit, tu.position.x, tu.position.z)
                        if (path.isNotEmpty()) {
                            unit.waypoints.clear()
                            unit.waypoints.addAll(path)
                        }
                    }
                    unit.repathTimer = 0.65f
                }
            } else if (unit.spec.category != UnitCategory.AIRCRAFT &&
                unit.waypoints.isNotEmpty() &&
                AStarPathfinder.isPathBlocked(navGrid, unit.position.x, unit.position.z, unit.waypoints)
            ) {
                val dest = unit.finalDestination
                if (dest != null) {
                    val newPath = AStarPathfinder.findPath(navGrid, unit.position.x, unit.position.z, dest.x, dest.y)
                    unit.waypoints.clear()
                    unit.waypoints.addAll(newPath)
                }
                unit.repathTimer = 0.55f
            }
        }

        // 3. Auto-acquire enemy unit or building when IDLE, ATTACK_MOVE, or PATROL
        if (unit.currentOrder == UnitOrderType.IDLE ||
            unit.currentOrder == UnitOrderType.ATTACK_MOVE ||
            unit.currentOrder == UnitOrderType.PATROL
        ) {
            val scanRange = if (unit.currentOrder == UnitOrderType.ATTACK_MOVE) unit.spec.visionRange else unit.spec.weaponRange * 1.1f
            val enemy = findNearestHostileUnit(unit, scanRange)
            if (enemy != null) {
                val dist = hypot(enemy.position.x - unit.position.x, enemy.position.z - unit.position.z)
                if (dist <= unit.spec.weaponRange && unit.fireCooldown <= 0f) {
                    combatManager.fireAtUnit(unit, enemy)
                    unit.fireCooldown = unit.spec.fireRateSeconds
                }
                return
            }

            if (unit.currentOrder == UnitOrderType.ATTACK_MOVE || unit.currentOrder == UnitOrderType.IDLE) {
                val enemyBuilding = findNearestHostileBuilding(unit, scanRange + 3f)
                if (enemyBuilding != null) {
                    val dist = hypot(enemyBuilding.position.x - unit.position.x, enemyBuilding.position.z - unit.position.z)
                    if (dist <= unit.spec.weaponRange + enemyBuilding.type.footprintRadius * 0.75f && unit.fireCooldown <= 0f) {
                        combatManager.fireAtBuilding(unit, enemyBuilding)
                        unit.fireCooldown = unit.spec.fireRateSeconds
                    }
                    return
                }
            }
        }

        // 4. Explicit ATTACK_UNIT firing
        if (unit.currentOrder == UnitOrderType.ATTACK_UNIT) {
            val tu = unit.targetUnit
            if (tu != null && !tu.isDestroyed) {
                val dist = hypot(tu.position.x - unit.position.x, tu.position.z - unit.position.z)
                if (dist <= unit.spec.weaponRange && unit.fireCooldown <= 0f) {
                    combatManager.fireAtUnit(unit, tu)
                    unit.fireCooldown = unit.spec.fireRateSeconds
                }
            } else {
                unit.issueStopOrder()
            }
        }

        // 5. Explicit ATTACK_BUILDING firing
        if (unit.currentOrder == UnitOrderType.ATTACK_BUILDING) {
            val tb = unit.targetBuilding
            if (tb != null && !tb.isDestroyed) {
                val dist = hypot(tb.position.x - unit.position.x, tb.position.z - unit.position.z)
                if (dist <= unit.spec.weaponRange + tb.type.footprintRadius * 0.75f && unit.fireCooldown <= 0f) {
                    combatManager.fireAtBuilding(unit, tb)
                    unit.fireCooldown = unit.spec.fireRateSeconds
                }
            } else {
                unit.issueStopOrder()
            }
        }
    }

    private fun findUnitPath(unit: MilitaryUnit, targetX: Float, targetZ: Float): List<Vector2> {
        return if (unit.spec.category == UnitCategory.AIRCRAFT) {
            listOf(Vector2(terrain.clampWorldX(targetX), terrain.clampWorldZ(targetZ)))
        } else {
            AStarPathfinder.findPath(navGrid, unit.position.x, unit.position.z, targetX, targetZ)
        }
    }

    private fun findNearestHostileUnit(observer: MilitaryUnit, maxRange: Float): MilitaryUnit? {
        var best: MilitaryUnit? = null
        var bestDist = maxRange
        for (other in units) {
            if (other.isDestroyed || !observer.isHostileTo(other.faction)) continue
            if (observer.spec.damageType == DamageType.EXPLOSIVE && other.spec.category == UnitCategory.AIRCRAFT) continue
            val d = hypot(other.position.x - observer.position.x, other.position.z - observer.position.z)
            if (d <= bestDist) {
                bestDist = d
                best = other
            }
        }
        return best
    }

    private fun findNearestHostileBuilding(observer: MilitaryUnit, maxRange: Float): MilitaryBuilding? {
        var best: MilitaryBuilding? = null
        var bestDist = maxRange
        for (b in buildingManager.buildings) {
            if (b.isDestroyed || !observer.isHostileTo(b.faction)) continue
            val d = hypot(b.position.x - observer.position.x, b.position.z - observer.position.z)
            if (d <= bestDist + b.type.footprintRadius) {
                bestDist = d
                best = b
            }
        }
        return best
    }

    private fun resolveUnitSeparationAndCollisionAvoidance(deltaTime: Float) {
        for (i in units.indices) {
            val a = units[i]
            if (a.isDestroyed) continue
            val aAir = a.spec.category == UnitCategory.AIRCRAFT

            for (j in i + 1 until units.size) {
                val b = units[j]
                if (b.isDestroyed) continue
                val bAir = b.spec.category == UnitCategory.AIRCRAFT
                if (aAir != bAir) continue

                val dx = b.position.x - a.position.x
                val dz = b.position.z - a.position.z
                val minDist = a.spec.radius + b.spec.radius + 0.35f
                val dist = hypot(dx, dz)

                if (dist < minDist) {
                    val nx = if (dist > 0.001f) dx / dist else 1f
                    val nz = if (dist > 0.001f) dz / dist else 0f
                    val push = (minDist - dist) * 0.5f
                    a.position.x -= nx * push
                    a.position.z -= nz * push
                    b.position.x += nx * push
                    b.position.z += nz * push
                } else if (dist < minDist * 1.9f && (a.waypoints.isNotEmpty() || b.waypoints.isNotEmpty())) {
                    val nx = -dz / dist
                    val nz = dx / dist
                    val steer = 1.4f * deltaTime
                    if (a.waypoints.isNotEmpty()) {
                        a.position.x += nx * steer
                        a.position.z += nz * steer
                    }
                    if (b.waypoints.isNotEmpty()) {
                        b.position.x -= nx * steer
                        b.position.z -= nz * steer
                    }
                }
            }

            if (!aAir) {
                for (building in buildingManager.buildings) {
                    if (building.isDestroyed) continue
                    val dx = a.position.x - building.position.x
                    val dz = a.position.z - building.position.z
                    val minDist = a.spec.radius + building.type.footprintRadius + 0.45f
                    val dist = hypot(dx, dz)
                    if (dist < minDist) {
                        val nx = if (dist > 0.001f) dx / dist else 1f
                        val nz = if (dist > 0.001f) dz / dist else 0f
                        a.position.x = building.position.x + nx * minDist
                        a.position.z = building.position.z + nz * minDist
                    }
                }
            }

            a.position.x = terrain.clampWorldX(a.position.x)
            a.position.z = terrain.clampWorldZ(a.position.z)
            if (!aAir && !terrain.isPassable(a.position.x, a.position.z)) {
                val safe = navGrid.findNearestWalkableWorld(a.position.x, a.position.z)
                a.position.x = safe.x
                a.position.z = safe.y
            }
            if (!aAir) {
                a.position.y = terrain.getHeightAt(a.position.x, a.position.z)
            }
        }
    }

    fun replaceAllFromSaved(savedUnits: List<SavedUnitState>) {
        units.clear()
        nextUnitId = 1
        lastDestroyedBuildingCount = buildingManager.buildings.count { it.isDestroyed }
        rebuildNavigationGrid()
        for (su in savedUnits) {
            val spawned = spawnUnit(su.specId, su.x, su.z, su.yaw)
            spawned.hp = su.hp.coerceIn(1, spawned.spec.maxHp)
        }
    }

    fun pickUnit(ray: Ray, isVisibleToPlayer: ((MilitaryUnit) -> Boolean)? = null): MilitaryUnit? {
        var closest: MilitaryUnit? = null
        var bestDist2 = Float.MAX_VALUE
        for (unit in units) {
            if (unit.isDestroyed) continue
            if (isVisibleToPlayer != null && !isVisibleToPlayer(unit)) continue
            pickProbe.set(unit.position).add(0f, if (unit.spec.category == UnitCategory.AIRCRAFT) 0.3f else 0.9f, 0f)
            val pickRadius = unit.spec.radius + 0.65f
            if (Intersector.intersectRaySphere(ray, pickProbe, pickRadius, null)) {
                val d2 = ray.origin.dst2(pickProbe)
                if (d2 < bestDist2) {
                    bestDist2 = d2
                    closest = unit
                }
            }
        }
        return closest
    }

    fun clearSelection() {
        units.forEach { it.isSelected = false }
    }

    fun getSelectedUnits(): List<MilitaryUnit> = units.filter { it.isSelected && !it.isDestroyed }

    fun getSelectedFriendlyUnits(): List<MilitaryUnit> =
        units.filter { it.isSelected && !it.isDestroyed && it.faction == playerFaction.id }

    fun selectAllFriendlyOfType(specId: String) {
        clearSelection()
        units.filter { !it.isDestroyed && it.faction == playerFaction.id && it.spec.id == specId }
            .forEach { it.isSelected = true }
    }

    fun issueFormationMove(
        destX: Float,
        destZ: Float,
        formation: FormationType = FormationType.TACTICAL_BOX
    ) {
        val selected = getSelectedFriendlyUnits()
        if (selected.isEmpty()) return

        val clampedX = terrain.clampWorldX(destX)
        val clampedZ = terrain.clampWorldZ(destZ)
        val slots = FormationManager.computeFormationSlots(selected, clampedX, clampedZ, navGrid, formation)

        selected.forEachIndexed { index, unit ->
            val slot = slots[index]
            val path = findUnitPath(unit, slot.x, slot.y)
            unit.issuePathOrder(if (path.isNotEmpty()) path else listOf(slot), UnitOrderType.MOVE)
        }
    }

    fun issueAttackMoveOrder(destX: Float, destZ: Float) {
        val selected = getSelectedFriendlyUnits()
        if (selected.isEmpty()) return
        val clampedX = terrain.clampWorldX(destX)
        val clampedZ = terrain.clampWorldZ(destZ)
        val slots = FormationManager.computeFormationSlots(selected, clampedX, clampedZ, navGrid, FormationType.WEDGE)
        selected.forEachIndexed { index, unit ->
            val slot = slots[index]
            val path = findUnitPath(unit, slot.x, slot.y)
            unit.issueAttackMoveOrder(if (path.isNotEmpty()) path else listOf(slot), slot)
        }
    }

    fun issuePatrolOrder(destX: Float, destZ: Float) {
        val selected = getSelectedFriendlyUnits()
        if (selected.isEmpty()) return
        val clampedX = terrain.clampWorldX(destX)
        val clampedZ = terrain.clampWorldZ(destZ)
        val slots = FormationManager.computeFormationSlots(selected, clampedX, clampedZ, navGrid, FormationType.LINE)
        selected.forEachIndexed { index, unit ->
            val origin = Vector2(unit.position.x, unit.position.z)
            val slot = slots[index]
            val path = findUnitPath(unit, slot.x, slot.y)
            unit.issuePatrolOrder(origin, slot, if (path.isNotEmpty()) path else listOf(slot))
        }
    }

    fun issueAttackUnitOrder(target: MilitaryUnit) {
        val selected = getSelectedFriendlyUnits()
        if (selected.isEmpty()) return
        for (unit in selected) {
            val path = findUnitPath(unit, target.position.x, target.position.z)
            unit.issueAttackUnitOrder(target, path)
        }
    }

    fun issueAttackBuildingOrder(target: MilitaryBuilding) {
        val selected = getSelectedFriendlyUnits()
        if (selected.isEmpty()) return
        for (unit in selected) {
            val path = findUnitPath(unit, target.position.x, target.position.z)
            unit.issueAttackBuildingOrder(target, path)
        }
    }

    fun stopSelectedUnits() {
        getSelectedFriendlyUnits().forEach { it.issueStopOrder() }
    }

    fun selectInScreenRect(
        minScreenX: Float,
        minScreenY: Float,
        maxScreenX: Float,
        maxScreenY: Float,
        projectFn: (Vector3) -> Vector2?
    ) {
        clearSelection()
        for (unit in units) {
            if (unit.isDestroyed || unit.faction != playerFaction.id) continue
            rectProbe.set(unit.position).add(0f, if (unit.spec.category == UnitCategory.AIRCRAFT) 0.3f else 0.8f, 0f)
            val screenPos = projectFn(rectProbe) ?: continue
            if (screenPos.x in minScreenX..maxScreenX && screenPos.y in minScreenY..maxScreenY) {
                unit.isSelected = true
            }
        }
    }

    override fun dispose() {
        modelCache.values.forEach { it.dispose() }
    }
}
