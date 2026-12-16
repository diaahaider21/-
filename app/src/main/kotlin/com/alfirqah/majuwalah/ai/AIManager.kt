package com.alfirqah.majuwalah.ai

import com.alfirqah.majuwalah.buildings.BuildingManager
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.units.UnitManager
import com.alfirqah.majuwalah.world.TerrainManager

/**
 * Coordinates AIController instances for hostile RTS factions across Campaign, Skirmish, and Training modes.
 */
class AIManager(
    val difficulty: AIDifficulty,
    enemyFactionId: FactionId,
    terrain: TerrainManager,
    buildingManager: BuildingManager,
    unitManager: UnitManager,
    private val passiveTrainingMode: Boolean = false
) {
    private val controllers = listOf(
        AIController(
            factionId = enemyFactionId,
            difficulty = difficulty,
            terrain = terrain,
            buildingManager = buildingManager,
            unitManager = unitManager
        )
    )

    fun update(deltaTime: Float) {
        if (passiveTrainingMode) return
        for (controller in controllers) {
            controller.update(deltaTime)
        }
    }

    fun getPrimaryController(): AIController = controllers.first()
}
