package com.alfirqah.majuwalah.economy

import com.alfirqah.majuwalah.buildings.BuildingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyAndQueueTest {

    @Test
    fun resourceValidationBlocksOverspendingAndSupportsRefunds() {
        val rm = ResourceManager(initialMoney = 500, initialSupply = 100)
        assertFalse(rm.spend(600, 50))
        assertEquals(500, rm.money)

        assertFalse(rm.spend(300, 120))
        assertEquals(100, rm.supply)

        assertTrue(rm.spend(400, 80))
        assertEquals(100, rm.money)
        assertEquals(20, rm.supply)

        rm.refund(400, 80)
        assertEquals(500, rm.money)
        assertEquals(100, rm.supply)
    }

    @Test
    fun lowPowerHalvesProductionSpeedMultiplier() {
        val rm = ResourceManager()
        rm.recalculateEnergy(produced = 14, consumed = 10)
        assertFalse(rm.isLowPower)
        assertEquals(1.0f, rm.productionSpeedMultiplier)

        rm.recalculateEnergy(produced = 10, consumed = 15)
        assertTrue(rm.isLowPower)
        assertEquals(0.5f, rm.productionSpeedMultiplier)
    }

    @Test
    fun warFactoryRequiresBarracksAndPowerPlant() {
        val reqs = BuildingType.WAR_FACTORY.requiredPrerequisites()
        assertTrue(reqs.contains(BuildingType.BARRACKS))
        assertTrue(reqs.contains(BuildingType.POWER_PLANT))
    }
}
