package com.alfirqah.majuwalah.economy

import com.alfirqah.majuwalah.buildings.BuildingManager
import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.world.MapDefinition
import kotlin.math.hypot

/**
 * Computes active base economy rates (Money/Supply harvesting with resource-zone proximity bonuses)
 * and updates ResourceManager continuously.
 */
class EconomyManager(
    val resources: ResourceManager,
    private val mapDefinition: MapDefinition,
    private val playerFaction: FactionId
) {
    var currentMoneyPerSec: Float = 0f
        private set
    var currentSupplyPerSec: Float = 0f
        private set

    fun update(deltaTime: Float, buildingManager: BuildingManager) {
        var moneyRate = 0f
        var supplyRate = 0f

        for (b in buildingManager.buildings) {
            if (b.isDestroyed || !b.isConstructed || b.faction != playerFaction) continue
            if (b.type == BuildingType.COMMAND_CENTER) {
                // Command Center generates baseline command stipends
                moneyRate += 5f
                supplyRate += 3f
            } else if (b.type == BuildingType.SUPPLY_DEPOT) {
                // Bonus extraction rate if placed near a Desert Conflict resource zone
                val nearResourceZone = mapDefinition.resourceZones.any { zone ->
                    hypot(zone.x - b.position.x, zone.z - b.position.z) <= 18.0f
                }
                val bonus = if (nearResourceZone) 1.5f else 1.0f
                val powerFactor = if (resources.isLowPower) 0.65f else 1.0f
                moneyRate += 14f * bonus * powerFactor
                supplyRate += 9f * bonus * powerFactor
            }
        }

        currentMoneyPerSec = moneyRate
        currentSupplyPerSec = supplyRate
        resources.update(deltaTime, moneyRate, supplyRate)
    }
}
