package com.alfirqah.majuwalah.economy

/**
 * Tracks player Money, Energy (produced vs consumed), and Supply stockpiles.
 * Low power reduces production and construction speeds by 50% and disables power-dependent defenses.
 */
class ResourceManager(
    initialMoney: Int = 3500,
    initialSupply: Int = 800
) {
    var money: Int = initialMoney
        private set

    var supply: Int = initialSupply
        private set

    var energyProduced: Int = 0
        private set

    var energyConsumed: Int = 0
        private set

    val netEnergy: Int
        get() = energyProduced - energyConsumed

    val isLowPower: Boolean
        get() = energyConsumed > energyProduced

    val productionSpeedMultiplier: Float
        get() = if (isLowPower) 0.5f else 1.0f

    private var passiveIncomeAccumulator = 0f

    fun update(deltaTime: Float, incomeRateMoneyPerSec: Float, incomeRateSupplyPerSec: Float) {
        if (incomeRateMoneyPerSec <= 0f && incomeRateSupplyPerSec <= 0f) return
        passiveIncomeAccumulator += deltaTime
        if (passiveIncomeAccumulator >= 1.0f) {
            val ticks = passiveIncomeAccumulator.toInt()
            passiveIncomeAccumulator -= ticks.toFloat()
            money += (incomeRateMoneyPerSec * ticks).toInt()
            supply += (incomeRateSupplyPerSec * ticks).toInt()
        }
    }

    /**
     * Legacy helper kept for compatibility with Phase 1 callers.
     */
    fun update(deltaTime: Float, activeSupplyDepots: Int) {
        update(
            deltaTime = deltaTime,
            incomeRateMoneyPerSec = activeSupplyDepots * 14f,
            incomeRateSupplyPerSec = activeSupplyDepots * 8f
        )
    }

    fun recalculateEnergy(produced: Int, consumed: Int) {
        energyProduced = produced
        energyConsumed = consumed
    }

    fun canAfford(moneyCost: Int, supplyCost: Int = 0): Boolean {
        return money >= moneyCost && supply >= supplyCost
    }

    fun spend(moneyCost: Int, supplyCost: Int = 0): Boolean {
        if (!canAfford(moneyCost, supplyCost)) return false
        money -= moneyCost
        supply -= supplyCost
        return true
    }

    fun refund(moneyAmount: Int, supplyAmount: Int = 0) {
        money += moneyAmount.coerceAtLeast(0)
        supply += supplyAmount.coerceAtLeast(0)
    }

    fun setStockpiles(newMoney: Int, newSupply: Int) {
        money = newMoney.coerceAtLeast(0)
        supply = newSupply.coerceAtLeast(0)
    }
}
