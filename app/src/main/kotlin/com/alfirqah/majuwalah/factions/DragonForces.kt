package com.alfirqah.majuwalah.factions

import com.badlogic.gdx.graphics.Color

/**
 * Dragon Forces (قوات التنين):
 * Fast aggressive shock units, advanced IFVs, rocket artillery, and rapid strike gunships.
 */
class DragonForces : Faction(
    id = FactionId.DRAGON_FORCES,
    nameKey = "hud_faction_dragon",
    summaryKey = "faction_desc_dragon",
    primaryColor = Color(0.58f, 0.19f, 0.17f, 1f),
    accentColor = Color(0.92f, 0.45f, 0.18f, 1f),
    startingUnitIds = listOf(
        "dragon_mbt",
        "dragon_scout",
        "dragon_rifleman",
        "dragon_rifleman",
        "dragon_grenadier"
    )
)
