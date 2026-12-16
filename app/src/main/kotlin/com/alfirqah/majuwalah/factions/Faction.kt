package com.alfirqah.majuwalah.factions

import com.badlogic.gdx.graphics.Color

enum class FactionId {
    REGULAR_FORCES,
    DRAGON_FORCES,
    RESISTANCE_FORCES
}

abstract class Faction(
    val id: FactionId,
    val nameKey: String,
    val summaryKey: String,
    val primaryColor: Color,
    val accentColor: Color,
    val startingUnitIds: List<String>
)

object FactionRegistry {
    fun create(id: FactionId): Faction = when (id) {
        FactionId.REGULAR_FORCES -> RegularForces()
        FactionId.DRAGON_FORCES -> DragonForces()
        FactionId.RESISTANCE_FORCES -> ResistanceForces()
    }

    fun all(): List<Faction> = FactionId.values().map { create(it) }
}
