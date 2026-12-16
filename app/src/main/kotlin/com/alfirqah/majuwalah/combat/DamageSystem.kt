package com.alfirqah.majuwalah.combat

import com.alfirqah.majuwalah.units.DamageType
import com.alfirqah.majuwalah.units.UnitCategory
import kotlin.math.roundToInt

/**
 * Computes armor-mitigated and weapon-type-scaled combat damage against infantry, vehicles, aircraft, and structures.
 */
object DamageSystem {

    fun computeUnitDamage(
        baseDamage: Int,
        damageType: DamageType,
        targetCategory: UnitCategory,
        targetArmor: Int
    ): Int {
        val multiplier = when (damageType) {
            DamageType.SMALL_ARMS -> when (targetCategory) {
                UnitCategory.INFANTRY -> 1.0f
                UnitCategory.VEHICLE -> 0.35f
                UnitCategory.AIRCRAFT -> 0.55f
            }
            DamageType.HEAVY_BALLISTIC -> when (targetCategory) {
                UnitCategory.INFANTRY -> 1.15f
                UnitCategory.VEHICLE -> 0.65f
                UnitCategory.AIRCRAFT -> 0.85f
            }
            DamageType.ANTI_ARMOR -> when (targetCategory) {
                UnitCategory.VEHICLE -> 1.35f
                UnitCategory.INFANTRY -> 0.45f
                UnitCategory.AIRCRAFT -> 0.30f
            }
            DamageType.ARMOR_PIERCING -> when (targetCategory) {
                UnitCategory.VEHICLE -> 1.25f
                UnitCategory.INFANTRY -> 0.70f
                UnitCategory.AIRCRAFT -> 0.25f
            }
            DamageType.EXPLOSIVE -> when (targetCategory) {
                UnitCategory.AIRCRAFT -> 0.30f
                else -> 1.1f
            }
            DamageType.ANTI_AIR -> when (targetCategory) {
                UnitCategory.AIRCRAFT -> 1.85f
                UnitCategory.INFANTRY -> 0.65f
                UnitCategory.VEHICLE -> 0.45f
            }
        }
        val raw = baseDamage * multiplier
        val mitigated = (raw - targetArmor * 0.6f).roundToInt()
        return mitigated.coerceAtLeast(3)
    }

    fun computeBuildingDamage(baseDamage: Int, damageType: DamageType): Int {
        val multiplier = when (damageType) {
            DamageType.SMALL_ARMS -> 0.45f
            DamageType.HEAVY_BALLISTIC -> 0.75f
            DamageType.ANTI_ARMOR -> 1.15f
            DamageType.ARMOR_PIERCING -> 1.25f
            DamageType.EXPLOSIVE -> 1.4f
            DamageType.ANTI_AIR -> 0.40f
        }
        return (baseDamage * multiplier).roundToInt().coerceAtLeast(4)
    }
}
