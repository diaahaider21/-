package com.alfirqah.majuwalah.save

import com.alfirqah.majuwalah.localization.Language

enum class GraphicsQuality {
    LOW, MEDIUM, HIGH
}

data class GameSettings(
    val language: Language = Language.AR,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val cameraPanSpeed: Float = 1.0f,
    val masterVolume: Float = 0.8f,
    val unlockedCampaignMission: Int = 1
)
