package com.alfirqah.majuwalah.ai

import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.world.FogState
import com.alfirqah.majuwalah.world.MatchOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FogOfWarAndAITest {

    @Test
    fun aiDifficultyScalesDecisionSpeedWaveSizeAndIncomeMonotonically() {
        assertTrue(AIDifficulty.HARD.decisionInterval < AIDifficulty.NORMAL.decisionInterval)
        assertTrue(AIDifficulty.NORMAL.decisionInterval < AIDifficulty.EASY.decisionInterval)

        assertTrue(AIDifficulty.HARD.waveCooldownSeconds < AIDifficulty.NORMAL.waveCooldownSeconds)
        assertTrue(AIDifficulty.NORMAL.waveCooldownSeconds < AIDifficulty.EASY.waveCooldownSeconds)

        assertTrue(AIDifficulty.HARD.incomeMultiplier > AIDifficulty.NORMAL.incomeMultiplier)
        assertTrue(AIDifficulty.NORMAL.incomeMultiplier > AIDifficulty.EASY.incomeMultiplier)

        assertTrue(AIDifficulty.HARD.targetWaveSize > AIDifficulty.NORMAL.targetWaveSize)
        assertTrue(AIDifficulty.NORMAL.targetWaveSize > AIDifficulty.EASY.targetWaveSize)

        assertFalse(AIDifficulty.EASY.rebuildDestroyedBuildings)
        assertTrue(AIDifficulty.NORMAL.rebuildDestroyedBuildings)
        assertTrue(AIDifficulty.HARD.rebuildDestroyedBuildings)
    }

    @Test
    fun radarAndRepairFacilityHaveExpectedTechPrerequisites() {
        assertTrue(BuildingType.RADAR_STATION.requiredPrerequisites().contains(BuildingType.POWER_PLANT))
        assertTrue(BuildingType.REPAIR_FACILITY.requiredPrerequisites().contains(BuildingType.WAR_FACTORY))
    }

    @Test
    fun fogStateAndMatchOutcomeEnumsAreWellOrdered() {
        assertTrue(FogState.UNEXPLORED.level < FogState.EXPLORED.level)
        assertTrue(FogState.EXPLORED.level < FogState.VISIBLE.level)
        assertEquals(3, MatchOutcome.values().size)
    }
}
