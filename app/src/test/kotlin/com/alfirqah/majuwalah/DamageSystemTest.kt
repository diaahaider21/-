package com.alfirqah.majuwalah.combat

import com.alfirqah.majuwalah.units.DamageType
import com.alfirqah.majuwalah.units.UnitCategory
import org.junit.Assert.assertTrue
import org.junit.Test

class DamageSystemTest {

    @Test
    fun antiArmorDealsMoreDamageToVehiclesThanSmallArms() {
        val antiArmor = DamageSystem.computeUnitDamage(50, DamageType.ANTI_ARMOR, UnitCategory.VEHICLE, targetArmor = 10)
        val smallArms = DamageSystem.computeUnitDamage(50, DamageType.SMALL_ARMS, UnitCategory.VEHICLE, targetArmor = 10)
        assertTrue(antiArmor > smallArms)
    }

    @Test
    fun armorPiercingDealsSubstantialBuildingDamage() {
        val ap = DamageSystem.computeBuildingDamage(65, DamageType.ARMOR_PIERCING)
        val rifle = DamageSystem.computeBuildingDamage(65, DamageType.SMALL_ARMS)
        assertTrue(ap > rifle)
    }
}
