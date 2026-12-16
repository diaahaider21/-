package com.alfirqah.majuwalah.units

import com.alfirqah.majuwalah.factions.FactionId
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.utils.JsonReader

enum class UnitCategory {
    INFANTRY, VEHICLE, AIRCRAFT
}

enum class DamageType {
    SMALL_ARMS, HEAVY_BALLISTIC, ANTI_ARMOR, ARMOR_PIERCING, EXPLOSIVE, ANTI_AIR
}

data class UnitSpec(
    val id: String,
    val nameKey: String,
    val faction: FactionId,
    val category: UnitCategory,
    val cost: Int,
    val supplyCost: Int,
    val maxHp: Int,
    val speed: Float,
    val attackDamage: Int,
    val weaponRange: Float,
    val fireRateSeconds: Float,
    val damageType: DamageType,
    val visionRange: Float,
    val productionTime: Float,
    val armor: Int,
    val radius: Float
)

object UnitCatalog {
    private val specsById = linkedMapOf<String, UnitSpec>()

    fun load() {
        if (specsById.isNotEmpty()) return
        val file = Gdx.files.internal("data/units.json")
        val root = JsonReader().parse(file)
        val arr = root.get("units") ?: return
        for (entry in arr) {
            val cost = entry.getInt("cost")
            val supplyCost = if (entry.has("supplyCost")) entry.getInt("supplyCost") else (cost / 8).coerceAtLeast(15)
            val spec = UnitSpec(
                id = entry.getString("id"),
                nameKey = entry.getString("nameKey"),
                faction = FactionId.valueOf(entry.getString("faction")),
                category = UnitCategory.valueOf(entry.getString("category")),
                cost = cost,
                supplyCost = supplyCost,
                maxHp = entry.getInt("maxHp"),
                speed = entry.getFloat("speed"),
                attackDamage = entry.getInt("attackDamage"),
                weaponRange = entry.getFloat("weaponRange"),
                fireRateSeconds = entry.getFloat("fireRateSeconds"),
                damageType = DamageType.valueOf(entry.getString("damageType")),
                visionRange = entry.getFloat("visionRange"),
                productionTime = entry.getFloat("productionTime"),
                armor = entry.getInt("armor"),
                radius = entry.getFloat("radius")
            )
            specsById[spec.id] = spec
        }
    }

    fun get(id: String): UnitSpec {
        if (specsById.isEmpty()) load()
        return specsById[id] ?: error("Missing unit spec: $id")
    }

    fun all(): Collection<UnitSpec> {
        if (specsById.isEmpty()) load()
        return specsById.values
    }

    fun byFaction(factionId: FactionId): List<UnitSpec> =
        all().filter { it.faction == factionId }
}
