package com.alfirqah.majuwalah.modes

import com.alfirqah.majuwalah.ai.AIDifficulty
import com.alfirqah.majuwalah.factions.FactionId

enum class GameModeType {
    CAMPAIGN,
    SKIRMISH,
    TRAINING
}

data class MatchConfig(
    val mode: GameModeType = GameModeType.SKIRMISH,
    val mapId: String = "desert_conflict",
    val playerFaction: FactionId = FactionId.REGULAR_FORCES,
    val enemyFaction: FactionId = FactionId.DRAGON_FORCES,
    val difficulty: AIDifficulty = AIDifficulty.NORMAL,
    val startingMoney: Int = 3500,
    val startingSupply: Int = 800,
    val campaignMissionId: Int? = null
)

data class CampaignMission(
    val id: Int,
    val titleKey: String,
    val briefingKey: String,
    val mapId: String,
    val playerFaction: FactionId,
    val enemyFaction: FactionId,
    val difficulty: AIDifficulty,
    val startingMoney: Int,
    val startingSupply: Int
) {
    fun toMatchConfig(): MatchConfig = MatchConfig(
        mode = GameModeType.CAMPAIGN,
        mapId = mapId,
        playerFaction = playerFaction,
        enemyFaction = enemyFaction,
        difficulty = difficulty,
        startingMoney = startingMoney,
        startingSupply = startingSupply,
        campaignMissionId = id
    )
}

object CampaignCatalog {
    val missions: List<CampaignMission> = listOf(
        CampaignMission(
            id = 1,
            titleKey = "camp_m1_title",
            briefingKey = "camp_m1_brief",
            mapId = "desert_conflict",
            playerFaction = FactionId.REGULAR_FORCES,
            enemyFaction = FactionId.DRAGON_FORCES,
            difficulty = AIDifficulty.EASY,
            startingMoney = 4000,
            startingSupply = 900
        ),
        CampaignMission(
            id = 2,
            titleKey = "camp_m2_title",
            briefingKey = "camp_m2_brief",
            mapId = "coastal_port",
            playerFaction = FactionId.REGULAR_FORCES,
            enemyFaction = FactionId.RESISTANCE_FORCES,
            difficulty = AIDifficulty.NORMAL,
            startingMoney = 3600,
            startingSupply = 850
        ),
        CampaignMission(
            id = 3,
            titleKey = "camp_m3_title",
            briefingKey = "camp_m3_brief",
            mapId = "mountain_pass",
            playerFaction = FactionId.DRAGON_FORCES,
            enemyFaction = FactionId.REGULAR_FORCES,
            difficulty = AIDifficulty.NORMAL,
            startingMoney = 3600,
            startingSupply = 850
        ),
        CampaignMission(
            id = 4,
            titleKey = "camp_m4_title",
            briefingKey = "camp_m4_brief",
            mapId = "river_crossing",
            playerFaction = FactionId.RESISTANCE_FORCES,
            enemyFaction = FactionId.DRAGON_FORCES,
            difficulty = AIDifficulty.NORMAL,
            startingMoney = 3500,
            startingSupply = 800
        ),
        CampaignMission(
            id = 5,
            titleKey = "camp_m5_title",
            briefingKey = "camp_m5_brief",
            mapId = "oil_refinery",
            playerFaction = FactionId.RESISTANCE_FORCES,
            enemyFaction = FactionId.REGULAR_FORCES,
            difficulty = AIDifficulty.HARD,
            startingMoney = 3800,
            startingSupply = 900
        ),
        CampaignMission(
            id = 6,
            titleKey = "camp_m6_title",
            briefingKey = "camp_m6_brief",
            mapId = "frozen_frontier",
            playerFaction = FactionId.REGULAR_FORCES,
            enemyFaction = FactionId.DRAGON_FORCES,
            difficulty = AIDifficulty.HARD,
            startingMoney = 4200,
            startingSupply = 1000
        )
    )

    fun createTrainingConfig(): MatchConfig = MatchConfig(
        mode = GameModeType.TRAINING,
        mapId = "desert_conflict",
        playerFaction = FactionId.REGULAR_FORCES,
        enemyFaction = FactionId.DRAGON_FORCES,
        difficulty = AIDifficulty.EASY,
        startingMoney = 4500,
        startingSupply = 1000,
        campaignMissionId = null
    )
}

enum class TrainingStep(val promptKey: String) {
    SELECT_UNITS("train_step_1"),
    ISSUE_MOVE("train_step_2"),
    PLACE_BUILDING("train_step_3"),
    PRODUCE_UNIT("train_step_4"),
    ELIMINATE_TARGETS("train_step_5"),
    COMPLETE("train_step_done")
}

class TrainingTracker {
    var currentStep: TrainingStep = TrainingStep.SELECT_UNITS
        private set

    fun evaluate(
        hasSelectedUnit: Boolean,
        hasIssuedMove: Boolean,
        playerBuildingCount: Int,
        totalQueuedOrProducedCount: Int,
        hostileRemainingCount: Int
    ) {
        currentStep = when {
            hostileRemainingCount == 0 -> TrainingStep.COMPLETE
            currentStep == TrainingStep.SELECT_UNITS && hasSelectedUnit -> TrainingStep.ISSUE_MOVE
            currentStep == TrainingStep.ISSUE_MOVE && hasIssuedMove -> TrainingStep.PLACE_BUILDING
            currentStep == TrainingStep.PLACE_BUILDING && playerBuildingCount >= 6 -> TrainingStep.PRODUCE_UNIT
            currentStep == TrainingStep.PRODUCE_UNIT && totalQueuedOrProducedCount >= 1 -> TrainingStep.ELIMINATE_TARGETS
            else -> currentStep
        }
    }
}
