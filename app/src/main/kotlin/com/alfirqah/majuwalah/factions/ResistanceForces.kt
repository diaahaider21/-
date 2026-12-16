package com.alfirqah.majuwalah.factions

import com.badlogic.gdx.graphics.Color

/**
 * Resistance Forces (قوات المقاومة):
 * Agile ambush infantry, anti-armor RPG teams, snipers, high-speed technicals, and tactical drones.
 */
class ResistanceForces : Faction(
    id = FactionId.RESISTANCE_FORCES,
    nameKey = "hud_faction_resistance",
    summaryKey = "faction_desc_resistance",
    primaryColor = Color(0.47f, 0.41f, 0.30f, 1f),
    accentColor = Color(0.24f, 0.72f, 0.46f, 1f),
    startingUnitIds = listOf(
        "resistance_apc",
        "resistance_technical",
        "resistance_fighter",
        "resistance_fighter",
        "resistance_rpg"
    )
)
