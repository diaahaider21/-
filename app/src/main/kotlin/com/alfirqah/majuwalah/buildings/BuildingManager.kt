package com.alfirqah.majuwalah.buildings

import com.alfirqah.majuwalah.economy.ResourceManager
import com.alfirqah.majuwalah.factions.Faction
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.factions.FactionRegistry
import com.alfirqah.majuwalah.save.SavedBuildingState
import com.alfirqah.majuwalah.units.MilitaryUnit
import com.alfirqah.majuwalah.units.UnitCatalog
import com.alfirqah.majuwalah.units.UnitCategory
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
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.Ray
import com.badlogic.gdx.utils.Disposable
import kotlin.math.abs
import kotlin.math.hypot

enum class PlacementStatus {
    VALID,
    INSUFFICIENT_RESOURCES,
    MISSING_PREREQUISITE,
    BLOCKED_TERRAIN,
    OVERLAPS_BUILDING,
    OVERLAPS_UNIT
}

enum class QueueResult {
    QUEUED,
    QUEUE_FULL,
    INSUFFICIENT_RESOURCES,
    INVALID_BUILDING
}

/**
 * Manages base structures for Regular, Dragon, and Resistance Forces, placement validation,
 * construction timers, faction-aware production queues, Repair Facility auto-repair, and Defense Towers.
 */
class BuildingManager(
    private val terrain: TerrainManager,
    private val faction: Faction,
    private val resources: ResourceManager,
    private val enemyFaction: Faction = FactionRegistry.create(FactionId.DRAGON_FORCES),
    private val trainingMode: Boolean = false
) : Disposable {

    private val modelCache = mutableMapOf<Pair<FactionId, BuildingType>, Model>()
    val buildings = mutableListOf<MilitaryBuilding>()
    private var nextId = 1
    private val pickTmp = Vector3()

    companion object {
        const val MAX_QUEUE_SIZE = 5
    }

    init {
        for (f in FactionRegistry.all()) {
            buildBaseModelsForFaction(f)
        }
        spawnInitialMilitaryBase()
        spawnHostileOutpost()
    }

    private fun buildBaseModelsForFaction(targetFaction: Faction) {
        val builder = ModelBuilder()
        val attrs = (Usage.Position or Usage.Normal).toLong()

        val concreteColor = when (targetFaction.id) {
            FactionId.REGULAR_FORCES -> Color(0.47f, 0.46f, 0.42f, 1f)
            FactionId.DRAGON_FORCES -> Color(0.32f, 0.30f, 0.30f, 1f)
            FactionId.RESISTANCE_FORCES -> Color(0.56f, 0.48f, 0.35f, 1f)
        }
        val concrete = Material(ColorAttribute.createDiffuse(concreteColor))
        val darkSteel = Material(ColorAttribute.createDiffuse(Color(0.22f, 0.24f, 0.25f, 1f)))
        val primary = Material(ColorAttribute.createDiffuse(targetFaction.primaryColor))
        val accent = Material(ColorAttribute.createDiffuse(targetFaction.accentColor))
        val tanTrim = Material(ColorAttribute.createDiffuse(Color(0.62f, 0.54f, 0.39f, 1f)))

        // 1. Command Center
        builder.begin()
        builder.node().apply { translation.set(0f, 0.3f, 0f) }
        builder.part("slab", GL20.GL_TRIANGLES, attrs, concrete).box(7.6f, 0.6f, 6.8f)
        builder.node().apply { translation.set(-0.4f, 1.55f, 0f) }
        builder.part("hull", GL20.GL_TRIANGLES, attrs, primary).box(5.2f, 1.9f, 5.2f)
        builder.node().apply { translation.set(2.2f, 0.72f, 0f) }
        builder.part("pad", GL20.GL_TRIANGLES, attrs, darkSteel).box(2.5f, 0.25f, 3.8f)
        builder.node().apply { translation.set(-1.3f, 3.1f, -1.0f) }
        builder.part("tower", GL20.GL_TRIANGLES, attrs, tanTrim).box(1.8f, 1.4f, 1.8f)
        builder.node().apply { translation.set(-1.3f, 4.15f, -1.0f) }
        builder.part("radar", GL20.GL_TRIANGLES, attrs, accent).cylinder(1.5f, 0.35f, 1.5f, 10)
        modelCache[targetFaction.id to BuildingType.COMMAND_CENTER] = builder.end()

        // 2. Power Plant
        builder.begin()
        builder.node().apply { translation.set(0f, 0.25f, 0f) }
        builder.part("pad", GL20.GL_TRIANGLES, attrs, concrete).box(4.8f, 0.5f, 4.4f)
        builder.node().apply { translation.set(0f, 1.2f, 0.6f) }
        builder.part("hall", GL20.GL_TRIANGLES, attrs, darkSteel).box(4.0f, 1.4f, 2.4f)
        builder.node().apply { translation.set(-1.0f, 2.2f, -0.9f) }
        builder.part("stack1", GL20.GL_TRIANGLES, attrs, tanTrim).cylinder(1.3f, 3.2f, 1.3f, 10)
        builder.node().apply { translation.set(1.0f, 2.2f, -0.9f) }
        builder.part("stack2", GL20.GL_TRIANGLES, attrs, tanTrim).cylinder(1.3f, 3.2f, 1.3f, 10)
        builder.node().apply { translation.set(0f, 1.95f, 0.6f) }
        builder.part("cap", GL20.GL_TRIANGLES, attrs, accent).box(2.4f, 0.2f, 1.2f)
        modelCache[targetFaction.id to BuildingType.POWER_PLANT] = builder.end()

        // 3. Barracks
        builder.begin()
        builder.node().apply { translation.set(0f, 0.22f, 0f) }
        builder.part("base", GL20.GL_TRIANGLES, attrs, concrete).box(5.2f, 0.44f, 4.4f)
        builder.node().apply { translation.set(0f, 1.15f, 0f) }
        builder.part("building", GL20.GL_TRIANGLES, attrs, primary).box(4.4f, 1.45f, 3.4f)
        builder.node().apply { translation.set(0f, 1.95f, 0f) }
        builder.part("roof", GL20.GL_TRIANGLES, attrs, darkSteel).box(4.6f, 0.25f, 3.6f)
        builder.node().apply { translation.set(0f, 0.95f, 1.85f) }
        builder.part("awning", GL20.GL_TRIANGLES, attrs, accent).box(2.0f, 0.25f, 0.6f)
        modelCache[targetFaction.id to BuildingType.BARRACKS] = builder.end()

        // 4. War Factory
        builder.begin()
        builder.node().apply { translation.set(0f, 0.28f, 0f) }
        builder.part("floor", GL20.GL_TRIANGLES, attrs, concrete).box(6.8f, 0.56f, 5.6f)
        builder.node().apply { translation.set(-1.1f, 1.65f, 0f) }
        builder.part("hangar", GL20.GL_TRIANGLES, attrs, primary).box(3.8f, 2.2f, 4.6f)
        builder.node().apply { translation.set(1.8f, 1.6f, -1.8f) }
        builder.part("pillar1", GL20.GL_TRIANGLES, attrs, darkSteel).box(0.55f, 2.2f, 0.55f)
        builder.node().apply { translation.set(1.8f, 1.6f, 1.8f) }
        builder.part("pillar2", GL20.GL_TRIANGLES, attrs, darkSteel).box(0.55f, 2.2f, 0.55f)
        builder.node().apply { translation.set(1.6f, 2.7f, 0f) }
        builder.part("gantry", GL20.GL_TRIANGLES, attrs, accent).box(1.1f, 0.35f, 4.4f)
        modelCache[targetFaction.id to BuildingType.WAR_FACTORY] = builder.end()

        // 5. Airfield (Runway + Helipad + ATC Tower)
        builder.begin()
        builder.node().apply { translation.set(0f, 0.16f, 0f) }
        builder.part("apron", GL20.GL_TRIANGLES, attrs, darkSteel).box(7.4f, 0.32f, 6.0f)
        builder.node().apply { translation.set(0.4f, 0.36f, 0f) }
        builder.part("helipad_ring", GL20.GL_TRIANGLES, attrs, accent).cylinder(3.4f, 0.08f, 3.4f, 14)
        builder.node().apply { translation.set(-2.4f, 1.25f, -1.5f) }
        builder.part("hangar", GL20.GL_TRIANGLES, attrs, primary).box(2.1f, 1.9f, 2.5f)
        builder.node().apply { translation.set(-2.5f, 2.7f, 1.8f) }
        builder.part("atc", GL20.GL_TRIANGLES, attrs, concrete).box(1.2f, 3.1f, 1.2f)
        modelCache[targetFaction.id to BuildingType.AIRFIELD] = builder.end()

        // 6. Supply Depot
        builder.begin()
        builder.node().apply { translation.set(0f, 0.22f, 0f) }
        builder.part("pad", GL20.GL_TRIANGLES, attrs, concrete).box(5.4f, 0.44f, 4.4f)
        builder.node().apply { translation.set(-1.2f, 1.15f, -0.7f) }
        builder.part("silo1", GL20.GL_TRIANGLES, attrs, tanTrim).cylinder(1.5f, 1.6f, 1.5f, 12)
        builder.node().apply { translation.set(-1.2f, 1.15f, 0.9f) }
        builder.part("silo2", GL20.GL_TRIANGLES, attrs, tanTrim).cylinder(1.5f, 1.6f, 1.5f, 12)
        builder.node().apply { translation.set(1.3f, 0.95f, 0f) }
        builder.part("office", GL20.GL_TRIANGLES, attrs, primary).box(1.8f, 1.2f, 3.0f)
        modelCache[targetFaction.id to BuildingType.SUPPLY_DEPOT] = builder.end()

        // 7. Radar Station
        builder.begin()
        builder.node().apply { translation.set(0f, 0.22f, 0f) }
        builder.part("pad", GL20.GL_TRIANGLES, attrs, concrete).box(4.6f, 0.44f, 4.6f)
        builder.node().apply { translation.set(0f, 1.15f, 0f) }
        builder.part("bunker", GL20.GL_TRIANGLES, attrs, primary).box(3.0f, 1.4f, 3.0f)
        builder.node().apply { translation.set(0f, 2.7f, 0f) }
        builder.part("mast", GL20.GL_TRIANGLES, attrs, darkSteel).cylinder(0.65f, 1.8f, 0.65f, 8)
        builder.node().apply {
            translation.set(0f, 3.85f, 0.2f)
            rotation.set(Vector3.X, 32f)
        }
        builder.part("dish", GL20.GL_TRIANGLES, attrs, accent).cylinder(2.2f, 0.35f, 2.2f, 12)
        modelCache[targetFaction.id to BuildingType.RADAR_STATION] = builder.end()

        // 8. Repair Facility
        builder.begin()
        builder.node().apply { translation.set(0f, 0.18f, 0f) }
        builder.part("bay", GL20.GL_TRIANGLES, attrs, concrete).box(5.6f, 0.36f, 5.2f)
        builder.node().apply { translation.set(-1.9f, 1.2f, 0f) }
        builder.part("workshop", GL20.GL_TRIANGLES, attrs, primary).box(1.4f, 1.7f, 4.2f)
        builder.node().apply { translation.set(0.7f, 2.15f, -1.6f) }
        builder.part("arm1", GL20.GL_TRIANGLES, attrs, accent).box(2.8f, 0.32f, 0.42f)
        builder.node().apply { translation.set(0.7f, 2.15f, 1.6f) }
        builder.part("arm2", GL20.GL_TRIANGLES, attrs, accent).box(2.8f, 0.32f, 0.42f)
        modelCache[targetFaction.id to BuildingType.REPAIR_FACILITY] = builder.end()

        // 9. Defense Tower
        builder.begin()
        builder.node().apply { translation.set(0f, 0.9f, 0f) }
        builder.part("pedestal", GL20.GL_TRIANGLES, attrs, concrete).cylinder(2.2f, 1.8f, 2.2f, 8)
        builder.node().apply { translation.set(0f, 2.1f, 0f) }
        builder.part("turret", GL20.GL_TRIANGLES, attrs, primary).box(1.5f, 0.9f, 1.7f)
        builder.node().apply { translation.set(0f, 2.15f, 1.35f) }
        builder.part("gun", GL20.GL_TRIANGLES, attrs, darkSteel).box(0.28f, 0.28f, 1.6f)
        modelCache[targetFaction.id to BuildingType.DEFENSE_TOWER] = builder.end()
    }

    private fun spawnInitialMilitaryBase() {
        val cx = terrain.map.basePlateau.centerX
        val cz = terrain.map.basePlateau.centerZ

        addBuilding(BuildingType.COMMAND_CENTER, faction.id, cx, cz, 15f, true)
        addBuilding(BuildingType.POWER_PLANT, faction.id, cx - 10.5f, cz + 6.5f, 0f, true)
        addBuilding(BuildingType.BARRACKS, faction.id, cx + 10.5f, cz + 4.0f, -20f, true)
        addBuilding(BuildingType.WAR_FACTORY, faction.id, cx + 9.0f, cz - 9.5f, -35f, true)
        addBuilding(BuildingType.SUPPLY_DEPOT, faction.id, cx - 9.5f, cz - 8.5f, 25f, true)
        if (!trainingMode) {
            addBuilding(BuildingType.DEFENSE_TOWER, faction.id, cx + 16.0f, cz - 14.0f, -45f, true)
        }

        recalculatePowerGrid()
    }

    private fun spawnHostileOutpost() {
        if (trainingMode) {
            // Training outpost is a compact target compound without aggressive production buildings
            val ex = terrain.map.enemyOutpostPlateau.centerX
            val ez = terrain.map.enemyOutpostPlateau.centerZ
            addBuilding(BuildingType.SUPPLY_DEPOT, enemyFaction.id, ex, ez, 180f, true)
            return
        }

        val ex = terrain.map.enemyOutpostPlateau.centerX
        val ez = terrain.map.enemyOutpostPlateau.centerZ
        val hf = enemyFaction.id

        addBuilding(BuildingType.COMMAND_CENTER, hf, ex, ez, -145f, true)
        addBuilding(BuildingType.POWER_PLANT, hf, ex + 9.5f, ez - 7.5f, 0f, true)
        addBuilding(BuildingType.BARRACKS, hf, ex - 8.5f, ez - 6.5f, 145f, true)
        addBuilding(BuildingType.WAR_FACTORY, hf, ex + 2.0f, ez + 11.5f, 160f, true)
        addBuilding(BuildingType.SUPPLY_DEPOT, hf, ex + 9.5f, ez + 5.5f, 180f, true)
        addBuilding(BuildingType.DEFENSE_TOWER, hf, ex - 13.5f, ez + 10.0f, 135f, true)
    }

    fun addBuildingForFaction(
        type: BuildingType,
        ownerFaction: FactionId,
        worldX: Float,
        worldZ: Float,
        rotY: Float = 0f,
        constructed: Boolean = false
    ): MilitaryBuilding {
        return addBuilding(type, ownerFaction, worldX, worldZ, rotY, constructed)
    }

    private fun addBuilding(
        type: BuildingType,
        ownerFaction: FactionId,
        worldX: Float,
        worldZ: Float,
        rotY: Float,
        constructed: Boolean
    ): MilitaryBuilding {
        val model = modelCache[ownerFaction to type]!!
        val y = terrain.getHeightAt(worldX, worldZ)
        val instance = ModelInstance(model)
        val building = MilitaryBuilding(
            id = nextId++,
            type = type,
            faction = ownerFaction,
            position = Vector3(worldX, y, worldZ),
            rotationY = rotY,
            modelInstance = instance,
            initiallyConstructed = constructed
        )
        building.syncTransform()
        buildings.add(building)
        return building
    }

    fun getPlayerModelForPreview(type: BuildingType): Model? = modelCache[faction.id to type]

    fun hasPrerequisites(type: BuildingType): Boolean {
        val reqs = type.requiredPrerequisites()
        return reqs.all { req ->
            buildings.any { !it.isDestroyed && it.isConstructed && it.faction == faction.id && it.type == req }
        }
    }

    fun validatePlacement(
        type: BuildingType,
        worldX: Float,
        worldZ: Float,
        units: List<MilitaryUnit>
    ): PlacementStatus {
        if (!hasPrerequisites(type)) {
            return PlacementStatus.MISSING_PREREQUISITE
        }
        if (!resources.canAfford(type.cost, type.supplyCost)) {
            return PlacementStatus.INSUFFICIENT_RESOURCES
        }
        return validateGeometryOnly(type, worldX, worldZ, units)
    }

    fun validateGeometryOnly(
        type: BuildingType,
        worldX: Float,
        worldZ: Float,
        units: List<MilitaryUnit>
    ): PlacementStatus {
        val r = type.footprintRadius
        val centerH = terrain.getHeightAt(worldX, worldZ)
        val sampleOffsets = listOf(0f to 0f, r to 0f, -r to 0f, 0f to r, 0f to -r)
        for ((ox, oz) in sampleOffsets) {
            val sx = worldX + ox
            val sz = worldZ + oz
            if (!terrain.isPassable(sx, sz)) return PlacementStatus.BLOCKED_TERRAIN
            if (abs(terrain.getHeightAt(sx, sz) - centerH) > 1.35f) return PlacementStatus.BLOCKED_TERRAIN
        }

        for (b in buildings) {
            if (b.isDestroyed) continue
            val minDist = b.type.footprintRadius + r + 1.1f
            if (hypot(b.position.x - worldX, b.position.z - worldZ) < minDist) {
                return PlacementStatus.OVERLAPS_BUILDING
            }
        }

        for (u in units) {
            if (u.isDestroyed || u.spec.category == UnitCategory.AIRCRAFT) continue
            val minDist = u.spec.radius + r + 0.6f
            if (hypot(u.position.x - worldX, u.position.z - worldZ) < minDist) {
                return PlacementStatus.OVERLAPS_UNIT
            }
        }

        return PlacementStatus.VALID
    }

    fun placeNewBuilding(
        type: BuildingType,
        worldX: Float,
        worldZ: Float,
        units: List<MilitaryUnit>
    ): Pair<PlacementStatus, MilitaryBuilding?> {
        val status = validatePlacement(type, worldX, worldZ, units)
        if (status != PlacementStatus.VALID) {
            return status to null
        }
        if (!resources.spend(type.cost, type.supplyCost)) {
            return PlacementStatus.INSUFFICIENT_RESOURCES to null
        }
        val building = addBuilding(type, faction.id, worldX, worldZ, 0f, constructed = false)
        return PlacementStatus.VALID to building
    }

    fun queueUnitProduction(building: MilitaryBuilding, specId: String): QueueResult {
        if (building.isDestroyed || !building.isConstructed || building.faction != faction.id) {
            return QueueResult.INVALID_BUILDING
        }
        if (!building.type.producibleUnitsFor(building.faction).contains(specId)) {
            return QueueResult.INVALID_BUILDING
        }
        if (building.productionQueue.size >= MAX_QUEUE_SIZE) {
            return QueueResult.QUEUE_FULL
        }
        val spec = UnitCatalog.get(specId)
        if (!resources.spend(spec.cost, spec.supplyCost)) {
            return QueueResult.INSUFFICIENT_RESOURCES
        }
        building.productionQueue.add(
            ProductionOrder(
                specId = specId,
                totalTime = spec.productionTime,
                remainingTime = spec.productionTime,
                moneyCost = spec.cost,
                supplyCost = spec.supplyCost
            )
        )
        return QueueResult.QUEUED
    }

    fun cancelLastQueuedUnit(building: MilitaryBuilding): Boolean {
        if (building.productionQueue.isEmpty()) return false
        val removed = building.productionQueue.removeAt(building.productionQueue.lastIndex)
        resources.refund(removed.moneyCost, removed.supplyCost)
        return true
    }

    fun repairBuilding(building: MilitaryBuilding): Boolean {
        if (building.isDestroyed || building.faction != faction.id || building.hp >= building.type.maxHp) {
            return false
        }
        val repairCost = 100
        if (!resources.spend(repairCost, 0)) return false
        val healAmount = (building.type.maxHp * 0.25f).toInt().coerceAtLeast(120)
        building.hp = (building.hp + healAmount).coerceAtMost(building.type.maxHp)
        return true
    }

    fun update(
        deltaTime: Float,
        units: List<MilitaryUnit>,
        onUnitProduced: (MilitaryBuilding, String) -> Unit,
        onBuildingConstructed: (MilitaryBuilding) -> Unit,
        onDefenseTowerFire: (MilitaryBuilding, MilitaryUnit) -> Unit
    ) {
        val playerSpeedMult = resources.productionSpeedMultiplier
        var gridNeedsRefresh = false

        for (b in buildings) {
            if (b.isDestroyed) continue
            val speedMult = if (b.faction == faction.id) playerSpeedMult else 1.0f

            // 1. Construction timer
            if (!b.isConstructed) {
                val progressStep = (deltaTime * speedMult) / b.type.buildTimeSeconds.coerceAtLeast(1f)
                b.buildProgress = (b.buildProgress + progressStep).coerceIn(0f, 1f)
                val targetHp = (b.type.maxHp * (0.2f + 0.8f * b.buildProgress)).toInt()
                if (targetHp > b.hp) b.hp = targetHp
                b.syncTransform()

                if (b.buildProgress >= 1.0f) {
                    b.isConstructed = true
                    b.hp = b.type.maxHp
                    b.syncTransform()
                    gridNeedsRefresh = true
                    onBuildingConstructed(b)
                }
                continue
            }

            // 2. Unit production queue
            if (b.productionQueue.isNotEmpty()) {
                val currentOrder = b.productionQueue[0]
                currentOrder.remainingTime -= deltaTime * speedMult
                if (currentOrder.remainingTime <= 0f) {
                    b.productionQueue.removeAt(0)
                    onUnitProduced(b, currentOrder.specId)
                }
            }

            // 3. Repair Facility: repairs nearby damaged friendly vehicles
            if (b.type == BuildingType.REPAIR_FACILITY) {
                val powered = b.faction != faction.id || !resources.isLowPower
                if (powered) {
                    b.repairPulseTimer += deltaTime
                    if (b.repairPulseTimer >= 0.6f) {
                        b.repairPulseTimer -= 0.6f
                        for (u in units) {
                            if (u.isDestroyed || u.faction != b.faction || u.spec.category != UnitCategory.VEHICLE) continue
                            if (u.hp < u.spec.maxHp &&
                                hypot(u.position.x - b.position.x, u.position.z - b.position.z) <= 13.5f
                            ) {
                                u.hp = (u.hp + 18).coerceAtMost(u.spec.maxHp)
                            }
                        }
                    }
                }
            }

            // 4. Defense Tower automated defense (disabled when player is Low Power)
            if (b.type == BuildingType.DEFENSE_TOWER) {
                if (b.defenseCooldown > 0f) {
                    b.defenseCooldown = (b.defenseCooldown - deltaTime).coerceAtLeast(0f)
                }
                val powered = b.faction != faction.id || !resources.isLowPower
                if (powered && b.defenseCooldown <= 0f) {
                    val target = units.firstOrNull { u ->
                        !u.isDestroyed && u.faction != b.faction &&
                            hypot(u.position.x - b.position.x, u.position.z - b.position.z) <= 19.5f
                    }
                    if (target != null) {
                        onDefenseTowerFire(b, target)
                        b.defenseCooldown = 1.65f
                    }
                }
            }
        }

        if (gridNeedsRefresh) {
            recalculatePowerGrid()
        }
    }

    fun recalculatePowerGrid() {
        var produced = 0
        var consumed = 0
        for (b in buildings) {
            if (b.isDestroyed || !b.isConstructed || b.faction != faction.id) continue
            if (b.type.energyDelta >= 0) {
                produced += b.type.energyDelta
            } else {
                consumed += -b.type.energyDelta
            }
        }
        resources.recalculateEnergy(produced, consumed)
    }

    fun countActiveSupplyDepots(): Int {
        return buildings.count { !it.isDestroyed && it.isConstructed && it.faction == faction.id && it.type == BuildingType.SUPPLY_DEPOT }
    }

    fun replaceAllFromSaved(savedBuildings: List<SavedBuildingState>) {
        buildings.clear()
        nextId = 1
        for (sb in savedBuildings) {
            val b = addBuilding(
                type = sb.type,
                ownerFaction = sb.faction,
                worldX = sb.x,
                worldZ = sb.z,
                rotY = sb.rotY,
                constructed = sb.isConstructed
            )
            b.hp = sb.hp.coerceIn(1, sb.type.maxHp)
            b.isConstructed = sb.isConstructed
            b.buildProgress = if (sb.isConstructed) 1.0f else sb.buildProgress.coerceIn(0f, 0.99f)
            b.setRallyPoint(sb.rallyX, sb.rallyZ)
            b.syncTransform()
        }
        recalculatePowerGrid()
    }

    fun pickBuilding(ray: Ray, isVisibleToPlayer: ((MilitaryBuilding) -> Boolean)? = null): MilitaryBuilding? {
        var closest: MilitaryBuilding? = null
        var bestDist2 = Float.MAX_VALUE
        for (b in buildings) {
            if (b.isDestroyed) continue
            if (isVisibleToPlayer != null && !isVisibleToPlayer(b)) continue
            pickTmp.set(b.position).add(0f, 1.5f, 0f)
            if (Intersector.intersectRaySphere(ray, pickTmp, b.type.footprintRadius, null)) {
                val dist2 = ray.origin.dst2(pickTmp)
                if (dist2 < bestDist2) {
                    bestDist2 = dist2
                    closest = b
                }
            }
        }
        return closest
    }

    fun clearSelection() {
        buildings.forEach { it.isSelected = false }
    }

    fun getSelectedBuilding(): MilitaryBuilding? = buildings.firstOrNull { it.isSelected && !it.isDestroyed }

    fun getHostileBuildings(playerFaction: FactionId): List<MilitaryBuilding> {
        return buildings.filter { !it.isDestroyed && it.faction != playerFaction }
    }

    override fun dispose() {
        modelCache.values.forEach { it.dispose() }
    }
}
