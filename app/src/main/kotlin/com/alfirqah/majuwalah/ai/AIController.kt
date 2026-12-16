package com.alfirqah.majuwalah.ai

import com.alfirqah.majuwalah.buildings.BuildingManager
import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.buildings.PlacementStatus
import com.alfirqah.majuwalah.buildings.ProductionOrder
import com.alfirqah.majuwalah.economy.ResourceManager
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.navigation.AStarPathfinder
import com.alfirqah.majuwalah.navigation.FormationManager
import com.alfirqah.majuwalah.navigation.FormationType
import com.alfirqah.majuwalah.units.UnitCatalog
import com.alfirqah.majuwalah.units.UnitCategory
import com.alfirqah.majuwalah.units.UnitManager
import com.alfirqah.majuwalah.units.UnitOrderType
import com.alfirqah.majuwalah.world.TerrainManager
import com.badlogic.gdx.math.Vector2
import kotlin.math.hypot

enum class AIDifficulty(
    val nameKey: String,
    val decisionInterval: Float,
    val waveCooldownSeconds: Float,
    val startingMoney: Int,
    val startingSupply: Int,
    val incomeMultiplier: Float,
    val targetWaveSize: Int,
    val maxActiveArmy: Int,
    val rebuildDestroyedBuildings: Boolean,
    val repairDamagedBuildings: Boolean
) {
    EASY(
        nameKey = "ai_easy",
        decisionInterval = 3.2f,
        waveCooldownSeconds = 28f,
        startingMoney = 1800,
        startingSupply = 600,
        incomeMultiplier = 0.72f,
        targetWaveSize = 2,
        maxActiveArmy = 6,
        rebuildDestroyedBuildings = false,
        repairDamagedBuildings = false
    ),
    NORMAL(
        nameKey = "ai_normal",
        decisionInterval = 2.0f,
        waveCooldownSeconds = 18f,
        startingMoney = 2600,
        startingSupply = 800,
        incomeMultiplier = 1.0f,
        targetWaveSize = 4,
        maxActiveArmy = 10,
        rebuildDestroyedBuildings = true,
        repairDamagedBuildings = true
    ),
    HARD(
        nameKey = "ai_hard",
        decisionInterval = 1.25f,
        waveCooldownSeconds = 13f,
        startingMoney = 3600,
        startingSupply = 1100,
        incomeMultiplier = 1.35f,
        targetWaveSize = 6,
        maxActiveArmy = 15,
        rebuildDestroyedBuildings = true,
        repairDamagedBuildings = true
    )
}

/**
 * Independent RTS tactical AI brain supporting Regular Forces, Dragon Forces, and Resistance Forces.
 * Manages economy, base construction/rebuilding, faction-specific unit & aircraft queues,
 * base defense response, and difficulty-scaled attack waves without UI dependencies.
 */
class AIController(
    val factionId: FactionId,
    val difficulty: AIDifficulty,
    private val terrain: TerrainManager,
    private val buildingManager: BuildingManager,
    private val unitManager: UnitManager
) {
    val resources = ResourceManager(
        initialMoney = difficulty.startingMoney,
        initialSupply = difficulty.startingSupply
    )

    private var decisionTimer = 1.5f
    private var attackWaveTimer = difficulty.waveCooldownSeconds * 0.75f
    private var waveCounter = 0
    private var productionCycle = 0

    fun update(deltaTime: Float) {
        updateEconomy(deltaTime)

        decisionTimer -= deltaTime
        attackWaveTimer -= deltaTime

        if (decisionTimer <= 0f) {
            decisionTimer = difficulty.decisionInterval
            evaluateBaseDefense()
            manageBaseInfrastructure()
            manageUnitProduction()
        }

        if (attackWaveTimer <= 0f) {
            attackWaveTimer = difficulty.waveCooldownSeconds
            launchAttackWaveIfReady()
        }
    }

    private fun updateEconomy(deltaTime: Float) {
        var moneyRate = 0f
        var supplyRate = 0f
        for (b in buildingManager.buildings) {
            if (b.isDestroyed || !b.isConstructed || b.faction != factionId) continue
            when (b.type) {
                BuildingType.COMMAND_CENTER -> {
                    moneyRate += 5f
                    supplyRate += 3f
                }
                BuildingType.SUPPLY_DEPOT -> {
                    moneyRate += 13f
                    supplyRate += 8f
                }
                else -> Unit
            }
        }
        resources.update(
            deltaTime = deltaTime,
            incomeRateMoneyPerSec = moneyRate * difficulty.incomeMultiplier,
            incomeRateSupplyPerSec = supplyRate * difficulty.incomeMultiplier
        )
    }

    private fun evaluateBaseDefense() {
        val aiBuildings = buildingManager.buildings.filter { !it.isDestroyed && it.faction == factionId }
        if (aiBuildings.isEmpty()) return

        val threats = unitManager.units.filter { u ->
            !u.isDestroyed && u.faction != factionId && aiBuildings.any { b ->
                hypot(u.position.x - b.position.x, u.position.z - b.position.z) <= 23.0f
            }
        }
        if (threats.isEmpty()) return

        val primaryThreat = threats.first()
        val defenders = unitManager.units.filter {
            !it.isDestroyed && it.faction == factionId && it.currentOrder == UnitOrderType.IDLE
        }
        if (defenders.isEmpty()) return

        val slots = FormationManager.computeFormationSlots(
            defenders,
            primaryThreat.position.x,
            primaryThreat.position.z,
            unitManager.navGrid,
            FormationType.WEDGE
        )
        defenders.forEachIndexed { idx, unit ->
            val slot = slots[idx]
            val path = if (unit.spec.category == UnitCategory.AIRCRAFT) {
                listOf(slot)
            } else {
                AStarPathfinder.findPath(unitManager.navGrid, unit.position.x, unit.position.z, slot.x, slot.y)
            }
            unit.issueAttackMoveOrder(if (path.isNotEmpty()) path else listOf(slot), slot)
        }
    }

    private fun manageBaseInfrastructure() {
        val aiBuildings = buildingManager.buildings.filter { !it.isDestroyed && it.faction == factionId }
        val commandCenter = aiBuildings.firstOrNull { it.type == BuildingType.COMMAND_CENTER && it.isConstructed }
            ?: return

        if (difficulty.repairDamagedBuildings) {
            val damaged = aiBuildings.firstOrNull { it.isConstructed && it.hp < (it.type.maxHp * 0.65f).toInt() }
            if (damaged != null && resources.spend(100, 0)) {
                val heal = (damaged.type.maxHp * 0.25f).toInt().coerceAtLeast(120)
                damaged.hp = (damaged.hp + heal).coerceAtMost(damaged.type.maxHp)
            }
        }

        if (!difficulty.rebuildDestroyedBuildings) return

        val desiredOrder = mutableListOf(
            BuildingType.POWER_PLANT,
            BuildingType.SUPPLY_DEPOT,
            BuildingType.BARRACKS,
            BuildingType.WAR_FACTORY,
            BuildingType.DEFENSE_TOWER
        )
        if (difficulty != AIDifficulty.EASY) {
            desiredOrder.add(BuildingType.AIRFIELD)
        }

        for (neededType in desiredOrder) {
            val exists = aiBuildings.any { it.type == neededType }
            if (!exists && resources.canAfford(neededType.cost, neededType.supplyCost)) {
                val placement = findBuildSpotNear(commandCenter.position.x, commandCenter.position.z, neededType)
                if (placement != null && resources.spend(neededType.cost, neededType.supplyCost)) {
                    buildingManager.addBuildingForFaction(
                        type = neededType,
                        ownerFaction = factionId,
                        worldX = placement.x,
                        worldZ = placement.y,
                        rotY = 145f,
                        constructed = false
                    )
                    unitManager.rebuildNavigationGrid()
                    break
                }
            }
        }
    }

    private fun findBuildSpotNear(anchorX: Float, anchorZ: Float, type: BuildingType): Vector2? {
        val candidateOffsets = listOf(
            -11f to 0f, 11f to 0f, 0f to -11f, 0f to 11f,
            -10f to -10f, 10f to 10f, -12f to 9f, 12f to -9f,
            -14f to 2f, 14f to -2f
        )
        for ((ox, oz) in candidateOffsets) {
            val wx = terrain.clampWorldX(anchorX + ox)
            val wz = terrain.clampWorldZ(anchorZ + oz)
            val status = buildingManager.validateGeometryOnly(type, wx, wz, unitManager.units)
            if (status == PlacementStatus.VALID) {
                return Vector2(wx, wz)
            }
        }
        return null
    }

    private fun manageUnitProduction() {
        val activeArmyCount = unitManager.units.count { !it.isDestroyed && it.faction == factionId }
        if (activeArmyCount >= difficulty.maxActiveArmy) return

        productionCycle++

        val airfield = buildingManager.buildings.firstOrNull {
            !it.isDestroyed && it.isConstructed && it.faction == factionId && it.type == BuildingType.AIRFIELD
        }
        if (airfield != null && airfield.productionQueue.size < 2 && difficulty != AIDifficulty.EASY) {
            val airRoster = BuildingType.AIRFIELD.producibleUnitsFor(factionId)
            val specId = airRoster.firstOrNull()
            if (specId != null) {
                val airSpec = UnitCatalog.get(specId)
                if (resources.spend(airSpec.cost, airSpec.supplyCost)) {
                    airfield.productionQueue.add(
                        ProductionOrder(
                            specId = airSpec.id,
                            totalTime = airSpec.productionTime,
                            remainingTime = airSpec.productionTime,
                            moneyCost = airSpec.cost,
                            supplyCost = airSpec.supplyCost
                        )
                    )
                }
            }
        }

        val warFactory = buildingManager.buildings.firstOrNull {
            !it.isDestroyed && it.isConstructed && it.faction == factionId && it.type == BuildingType.WAR_FACTORY
        }
        if (warFactory != null && warFactory.productionQueue.size < 2) {
            val vehicleRoster = BuildingType.WAR_FACTORY.producibleUnitsFor(factionId)
            if (vehicleRoster.isNotEmpty()) {
                val chosenId = if (difficulty == AIDifficulty.EASY) {
                    vehicleRoster.first()
                } else {
                    vehicleRoster[productionCycle % vehicleRoster.size]
                }
                val spec = UnitCatalog.get(chosenId)
                if (resources.spend(spec.cost, spec.supplyCost)) {
                    warFactory.productionQueue.add(
                        ProductionOrder(
                            specId = spec.id,
                            totalTime = spec.productionTime,
                            remainingTime = spec.productionTime,
                            moneyCost = spec.cost,
                            supplyCost = spec.supplyCost
                        )
                    )
                }
            }
        }

        val barracks = buildingManager.buildings.firstOrNull {
            !it.isDestroyed && it.isConstructed && it.faction == factionId && it.type == BuildingType.BARRACKS
        }
        if (barracks != null && barracks.productionQueue.size < 3) {
            val infRoster = BuildingType.BARRACKS.producibleUnitsFor(factionId)
            if (infRoster.isNotEmpty()) {
                val chosenId = infRoster[productionCycle % infRoster.size]
                val spec = UnitCatalog.get(chosenId)
                if (resources.spend(spec.cost, spec.supplyCost)) {
                    barracks.productionQueue.add(
                        ProductionOrder(
                            specId = spec.id,
                            totalTime = spec.productionTime,
                            remainingTime = spec.productionTime,
                            moneyCost = spec.cost,
                            supplyCost = spec.supplyCost
                        )
                    )
                }
            }
        }
    }

    private fun launchAttackWaveIfReady() {
        val availableForces = unitManager.units.filter { u ->
            !u.isDestroyed && u.faction == factionId &&
                (u.currentOrder == UnitOrderType.IDLE || u.currentOrder == UnitOrderType.PATROL)
        }
        if (availableForces.size < difficulty.targetWaveSize) return

        val targetPos = selectAttackTarget() ?: return
        waveCounter++

        val waveSize = availableForces.size.coerceAtMost(difficulty.targetWaveSize + 2)
        val strikeGroup = availableForces.take(waveSize)
        val formation = if (strikeGroup.any { it.spec.category == UnitCategory.VEHICLE }) {
            FormationType.WEDGE
        } else {
            FormationType.LINE
        }

        val slots = FormationManager.computeFormationSlots(
            strikeGroup,
            targetPos.x,
            targetPos.y,
            unitManager.navGrid,
            formation
        )
        strikeGroup.forEachIndexed { idx, unit ->
            val slot = slots[idx]
            val path = if (unit.spec.category == UnitCategory.AIRCRAFT) {
                listOf(slot)
            } else {
                AStarPathfinder.findPath(unitManager.navGrid, unit.position.x, unit.position.z, slot.x, slot.y)
            }
            unit.issueAttackMoveOrder(if (path.isNotEmpty()) path else listOf(slot), slot)
        }
    }

    private fun selectAttackTarget(): Vector2? {
        val enemyBuildings = buildingManager.buildings.filter { !it.isDestroyed && it.faction != factionId }
        val enemyUnits = unitManager.units.filter { !it.isDestroyed && it.faction != factionId }

        if (difficulty == AIDifficulty.HARD && enemyBuildings.isNotEmpty()) {
            val priority = enemyBuildings.firstOrNull {
                it.type == BuildingType.SUPPLY_DEPOT || it.type == BuildingType.POWER_PLANT || it.type == BuildingType.RADAR_STATION
            } ?: enemyBuildings.minByOrNull { it.hp }
            if (priority != null) {
                return Vector2(priority.position.x, priority.position.z)
            }
        }

        if (enemyBuildings.isNotEmpty()) {
            val ccOrAny = enemyBuildings.firstOrNull { it.type == BuildingType.COMMAND_CENTER } ?: enemyBuildings.first()
            return Vector2(ccOrAny.position.x, ccOrAny.position.z)
        }

        val unitTarget = enemyUnits.firstOrNull()
        return unitTarget?.let { Vector2(it.position.x, it.position.z) }
    }
}
