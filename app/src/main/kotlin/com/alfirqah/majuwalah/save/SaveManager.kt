package com.alfirqah.majuwalah.save

import com.alfirqah.majuwalah.localization.Language

interface PlatformSettingsStorage {
    fun loadSettings(): GameSettings
    fun saveSettings(settings: GameSettings)
    fun getGraphicsBackendSummary(): String
    fun loadMatchJson(): String? = null
    fun saveMatchJson(json: String?) {}
}

/**
 * Coordinates local settings and match state persistence through the Android DataStore-backed PlatformSettingsStorage.
 */
class SaveManager(private val storage: PlatformSettingsStorage) {
    var currentSettings: GameSettings = storage.loadSettings()
        private set

    fun updateLanguage(language: Language) {
        currentSettings = currentSettings.copy(language = language)
        storage.saveSettings(currentSettings)
    }

    fun updateGraphicsQuality(quality: GraphicsQuality) {
        currentSettings = currentSettings.copy(graphicsQuality = quality)
        storage.saveSettings(currentSettings)
    }

    fun updateCameraSpeed(speed: Float) {
        currentSettings = currentSettings.copy(cameraPanSpeed = speed.coerceIn(0.5f, 2.0f))
        storage.saveSettings(currentSettings)
    }

    fun updateMasterVolume(volume: Float) {
        currentSettings = currentSettings.copy(masterVolume = volume.coerceIn(0f, 1f))
        storage.saveSettings(currentSettings)
    }

    fun unlockCampaignMission(missionNumber: Int) {
        val next = missionNumber.coerceAtLeast(currentSettings.unlockedCampaignMission).coerceIn(1, 6)
        if (next != currentSettings.unlockedCampaignMission) {
            currentSettings = currentSettings.copy(unlockedCampaignMission = next)
            storage.saveSettings(currentSettings)
        }
    }

    fun saveMatch(state: SavedMatchState) {
        val json = SavedMatchCodec.toJson(state)
        storage.saveMatchJson(json)
    }

    fun loadSavedMatch(): SavedMatchState? {
        return SavedMatchCodec.fromJson(storage.loadMatchJson())
    }

    fun hasSavedMatch(): Boolean = loadSavedMatch() != null

    fun clearSavedMatch() {
        storage.saveMatchJson(null)
    }

    fun reload(): GameSettings {
        currentSettings = storage.loadSettings()
        return currentSettings
    }

    fun backendSummary(): String = storage.getGraphicsBackendSummary()
}
