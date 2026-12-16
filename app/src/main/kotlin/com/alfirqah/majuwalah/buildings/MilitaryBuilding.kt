package com.alfirqah.majuwalah.buildings

import com.alfirqah.majuwalah.factions.FactionId
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3

data class ProductionOrder(
    val specId: String,
    val totalTime: Float,
    var remainingTime: Float,
    val moneyCost: Int,
    val supplyCost: Int
) {
    val progress: Float
        get() = (1f - (remainingTime / totalTime.coerceAtLeast(0.1f))).coerceIn(0f, 1f)
}

enum class BuildingType(
    val nameKey: String,
    val maxHp: Int,
    val footprintRadius: Float,
    val energyDelta: Int,
    val cost: Int,
    val supplyCost: Int,
    val buildTimeSeconds: Float,
    val producibleUnitIds: List<String> = emptyList()
) {
    COMMAND_CENTER(
        nameKey = "building_command_center",
        maxHp = 1800,
        footprintRadius = 4.4f,
        energyDelta = 4,
        cost = 2000,
        supplyCost = 250,
        buildTimeSeconds = 15f
    ),
    POWER_PLANT(
        nameKey = "building_power_plant",
        maxHp = 750,
        footprintRadius = 2.8f,
        energyDelta = 10,
        cost = 500,
        supplyCost = 60,
        buildTimeSeconds = 6f
    ),
    BARRACKS(
        nameKey = "building_barracks",
        maxHp = 900,
        footprintRadius = 3.0f,
        energyDelta = -3,
        cost = 600,
        supplyCost = 80,
        buildTimeSeconds = 8f,
        producibleUnitIds = listOf("regular_rifleman", "regular_heavy_infantry", "regular_anti_tank", "regular_anti_air")
    ),
    WAR_FACTORY(
        nameKey = "building_war_factory",
        maxHp = 1200,
        footprintRadius = 3.8f,
        energyDelta = -5,
        cost = 1100,
        supplyCost = 140,
        buildTimeSeconds = 11f,
        producibleUnitIds = listOf("regular_recon", "regular_mbt", "regular_heavy_tank", "regular_artillery", "regular_aa_vehicle")
    ),
    AIRFIELD(
        nameKey = "building_airfield",
        maxHp = 1100,
        footprintRadius = 4.1f,
        energyDelta = -5,
        cost = 1200,
        supplyCost = 150,
        buildTimeSeconds = 11f,
        producibleUnitIds = listOf("regular_heli")
    ),
    SUPPLY_DEPOT(
        nameKey = "building_supply_depot",
        maxHp = 850,
        footprintRadius = 3.0f,
        energyDelta = -2,
        cost = 700,
        supplyCost = 50,
        buildTimeSeconds = 7.5f
    ),
    RADAR_STATION(
        nameKey = "building_radar_station",
        maxHp = 800,
        footprintRadius = 2.6f,
        energyDelta = -4,
        cost = 900,
        supplyCost = 100,
        buildTimeSeconds = 9f
    ),
    REPAIR_FACILITY(
        nameKey = "building_repair_facility",
        maxHp = 900,
        footprintRadius = 3.2f,
        energyDelta = -3,
        cost = 750,
        supplyCost = 80,
        buildTimeSeconds = 8.5f
    ),
    DEFENSE_TOWER(
        nameKey = "building_defense_tower",
        maxHp = 650,
        footprintRadius = 1.8f,
        energyDelta = -2,
        cost = 450,
        supplyCost = 60,
        buildTimeSeconds = 6f
    );

    fun producibleUnitsFor(faction: FactionId): List<String> {
        return when (this) {
            BARRACKS -> when (faction) {
                FactionId.REGULAR_FORCES -> listOf("regular_rifleman", "regular_heavy_infantry", "regular_anti_tank", "regular_anti_air")
                FactionId.DRAGON_FORCES -> listOf("dragon_rifleman", "dragon_grenadier", "dragon_anti_tank", "dragon_anti_air")
                FactionId.RESISTANCE_FORCES -> listOf("resistance_fighter", "resistance_rpg", "resistance_sniper", "resistance_stinger")
            }
            WAR_FACTORY -> when (faction) {
                FactionId.REGULAR_FORCES -> listOf("regular_recon", "regular_mbt", "regular_heavy_tank", "regular_artillery", "regular_aa_vehicle")
                FactionId.DRAGON_FORCES -> listOf("dragon_scout", "dragon_mbt", "dragon_rocket_artillery", "dragon_aa_vehicle")
                FactionId.RESISTANCE_FORCES -> listOf("resistance_technical", "resistance_apc", "resistance_scorpion", "resistance_mortar_truck")
            }
            AIRFIELD -> when (faction) {
                FactionId.REGULAR_FORCES -> listOf("regular_heli")
                FactionId.DRAGON_FORCES -> listOf("dragon_strike_heli")
                FactionId.RESISTANCE_FORCES -> listOf("resistance_drone")
            }
            else -> emptyList()
        }
    }

    fun canProduceUnits(): Boolean =
        this == BARRACKS || this == WAR_FACTORY || this == AIRFIELD

    fun requiredPrerequisites(): List<BuildingType> {
        return when (this) {
            POWER_PLANT -> listOf(COMMAND_CENTER)
            BARRACKS -> listOf(COMMAND_CENTER)
            SUPPLY_DEPOT -> listOf(COMMAND_CENTER)
            RADAR_STATION -> listOf(POWER_PLANT)
            DEFENSE_TOWER -> listOf(BARRACKS)
            WAR_FACTORY -> listOf(BARRACKS, POWER_PLANT)
            AIRFIELD -> listOf(WAR_FACTORY, POWER_PLANT)
            REPAIR_FACILITY -> listOf(WAR_FACTORY)
            COMMAND_CENTER -> emptyList()
        }
    }
}

class MilitaryBuilding(
    val id: Int,
    val type: BuildingType,
    val faction: FactionId,
    val position: Vector3,
    val rotationY: Float,
    val modelInstance: ModelInstance,
    initiallyConstructed: Boolean = true
) {
    var hp: Int = if (initiallyConstructed) type.maxHp else (type.maxHp * 0.2f).toInt().coerceAtLeast(50)
    var isSelected: Boolean = false

    var isConstructed: Boolean = initiallyConstructed
    var buildProgress: Float = if (initiallyConstructed) 1.0f else 0.0f

    val productionQueue: MutableList<ProductionOrder> = mutableListOf()
    val rallyPoint: Vector2 = Vector2(position.x + type.footprintRadius + 3.5f, position.z)
    var defenseCooldown: Float = 0f
    var repairPulseTimer: Float = 0f

    val isDestroyed: Boolean
        get() = hp <= 0

    fun setRallyPoint(worldX: Float, worldZ: Float) {
        rallyPoint.set(worldX, worldZ)
    }

    fun syncTransform() {
        modelInstance.transform.setToTranslation(position)
        modelInstance.transform.rotate(Vector3.Y, rotationY)
        if (!isConstructed) {
            val scaleY = (0.22f + 0.78f * buildProgress).coerceIn(0.22f, 1.0f)
            modelInstance.transform.scale(1f, scaleY, 1f)
        }
    }
}
