package com.alfirqah.majuwalah.factions

import com.badlogic.gdx.graphics.Color

/**
 * Regular Forces (القوات النظامية):
 * Balanced firepower, heavy tanks, long-range artillery, anti-air, air support, and strong fortifications.
 */
class RegularForces : Faction(
    id = FactionId.REGULAR_FORCES,
    nameKey = "hud_faction_regular",
    summaryKey = "faction_desc_regular",
    primaryColor = Color(0.24f, 0.36f, 0.25f, 1f),
    accentColor = Color(0.84f, 0.67f, 0.28f, 1f),
    startingUnitIds = listOf(
        "regular_mbt",
        "regular_rifleman",
        "regular_rifleman",
        "regular_heavy_infantry",
        "regular_anti_tank"
    )
)
