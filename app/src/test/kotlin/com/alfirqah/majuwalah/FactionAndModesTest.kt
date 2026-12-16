package com.alfirqah.majuwalah.modes

import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.combat.DamageSystem
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.factions.FactionRegistry
import com.alfirqah.majuwalah.units.DamageType
import com.alfirqah.majuwalah.units.UnitCategory
import com.alfirqah.majuwalah.world.MapCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FactionAndModesTest {

    @Test
    fun allThreeFactionsHaveDistinctBarracksWarFactoryAndAirfieldRosters() {
        val regular = BuildingType.BARRACKS.producibleUnitsFor(FactionId.REGULAR_FORCES) +
            BuildingType.WAR_FACTORY.producibleUnitsFor(FactionId.REGULAR_FORCES) +
            BuildingType.AIRFIELD.producibleUnitsFor(FactionId.REGULAR_FORCES)
        val dragon = BuildingType.BARRACKS.producibleUnitsFor(FactionId.DRAGON_FORCES) +
            BuildingType.WAR_FACTORY.producibleUnitsFor(FactionId.DRAGON_FORCES) +
            BuildingType.AIRFIELD.producibleUnitsFor(FactionId.DRAGON_FORCES)
        val resistance = BuildingType.BARRACKS.producibleUnitsFor(FactionId.RESISTANCE_FORCES) +
            BuildingType.WAR_FACTORY.producibleUnitsFor(FactionId.RESISTANCE_FORCES) +
            BuildingType.AIRFIELD.producibleUnitsFor(FactionId.RESISTANCE_FORCES)

        assertTrue(regular.size >= 9)
        assertTrue(dragon.size >= 9)
        assertTrue(resistance.size >= 9)
        assertTrue(regular.intersect(dragon.toSet()).isEmpty())
        assertTrue(regular.intersect(resistance.toSet()).isEmpty())
        assertTrue(dragon.intersect(resistance.toSet()).isEmpty())
        assertEquals(3, FactionRegistry.all().size)
    }

    @Test
    fun allEightMapsExistInCatalogAndAssets() {
        assertEquals(8, MapCatalog.allMaps.size)
        for (entry in MapCatalog.allMaps) {
            val pathA = File("app/src/main/assets/maps/${entry.id}.json")
            val pathB = File("src/main/assets/maps/${entry.id}.json")
            assertTrue("Missing map file for ${entry.id}", pathA.exists() || pathB.exists())
        }
    }

    @Test
    fun campaignMissionsAndTrainingTrackerProgressProperly() {
        assertEquals(6, CampaignCatalog.missions.size)
        val representedFactions = CampaignCatalog.missions.map { it.playerFaction }.toSet()
        assertEquals(3, representedFactions.size)

        val tracker = TrainingTracker()
        assertEquals(TrainingStep.SELECT_UNITS, tracker.currentStep)
        tracker.evaluate(hasSelectedUnit = true, hasIssuedMove = false, playerBuildingCount = 5, totalQueuedOrProducedCount = 0, hostileRemainingCount = 3)
        assertEquals(TrainingStep.ISSUE_MOVE, tracker.currentStep)
        tracker.evaluate(hasSelectedUnit = true, hasIssuedMove = true, playerBuildingCount = 5, totalQueuedOrProducedCount = 0, hostileRemainingCount = 3)
        assertEquals(TrainingStep.PLACE_BUILDING, tracker.currentStep)
        tracker.evaluate(hasSelectedUnit = true, hasIssuedMove = true, playerBuildingCount = 6, totalQueuedOrProducedCount = 0, hostileRemainingCount = 3)
        assertEquals(TrainingStep.PRODUCE_UNIT, tracker.currentStep)
        tracker.evaluate(hasSelectedUnit = true, hasIssuedMove = true, playerBuildingCount = 6, totalQueuedOrProducedCount = 1, hostileRemainingCount = 3)
        assertEquals(TrainingStep.ELIMINATE_TARGETS, tracker.currentStep)
        tracker.evaluate(hasSelectedUnit = true, hasIssuedMove = true, playerBuildingCount = 6, totalQueuedOrProducedCount = 1, hostileRemainingCount = 0)
        assertEquals(TrainingStep.COMPLETE, tracker.currentStep)
    }

    @Test
    fun antiAirDealsHighDamageToAircraftWhileArtilleryIsWeakVsAir() {
        val aaVsAir = DamageSystem.computeUnitDamage(35, DamageType.ANTI_AIR, UnitCategory.AIRCRAFT, targetArmor = 5)
        val artyVsAir = DamageSystem.computeUnitDamage(80, DamageType.EXPLOSIVE, UnitCategory.AIRCRAFT, targetArmor = 5)
        assertTrue(aaVsAir > artyVsAir * 2)
    }
}
