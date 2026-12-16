package com.alfirqah.majuwalah

import com.alfirqah.majuwalah.ai.AIDifficulty
import com.alfirqah.majuwalah.audio.AudioManager
import com.alfirqah.majuwalah.audio.SoundEffect
import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.economy.ResourceManager
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.localization.Language
import com.alfirqah.majuwalah.modes.GameModeType
import com.alfirqah.majuwalah.modes.MatchConfig
import com.alfirqah.majuwalah.perf.PerformanceProfiler
import com.alfirqah.majuwalah.save.GameSettings
import com.alfirqah.majuwalah.save.GraphicsQuality
import com.alfirqah.majuwalah.save.PlatformSettingsStorage
import com.alfirqah.majuwalah.save.SaveManager
import com.alfirqah.majuwalah.save.SavedBuildingState
import com.alfirqah.majuwalah.save.SavedMatchCodec
import com.alfirqah.majuwalah.save.SavedMatchState
import com.alfirqah.majuwalah.save.SavedUnitState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6And8VerificationTest {

    private class InMemoryPlatformStorage : PlatformSettingsStorage {
        var storedSettings = GameSettings()
        var storedMatchJson: String? = null

        override fun loadSettings(): GameSettings = storedSettings

        override fun saveSettings(settings: GameSettings) {
            storedSettings = settings
        }

        override fun getGraphicsBackendSummary(): String = "OpenGL ES 3.0"

        override fun loadMatchJson(): String? = storedMatchJson

        override fun saveMatchJson(json: String?) {
            storedMatchJson = json
        }
    }

    @Test
    fun saveManagerRoundTripsMatchStateAndSettings() {
        val storage = InMemoryPlatformStorage()
        val saveManager = SaveManager(storage)
        assertFalse(saveManager.hasSavedMatch())

        saveManager.updateLanguage(Language.EN)
        saveManager.updateGraphicsQuality(GraphicsQuality.HIGH)
        saveManager.updateCameraSpeed(1.6f)
        saveManager.updateMasterVolume(0.55f)
        saveManager.unlockCampaignMission(4)

        val reloadedSettings = saveManager.reload()
        assertEquals(Language.EN, reloadedSettings.language)
        assertEquals(GraphicsQuality.HIGH, reloadedSettings.graphicsQuality)
        assertEquals(1.6f, reloadedSettings.cameraPanSpeed, 0.001f)
        assertEquals(0.55f, reloadedSettings.masterVolume, 0.001f)
        assertEquals(4, reloadedSettings.unlockedCampaignMission)

        val snapshot = SavedMatchState(
            matchConfig = MatchConfig(
                mode = GameModeType.CAMPAIGN,
                mapId = "oil_refinery",
                playerFaction = FactionId.RESISTANCE_FORCES,
                enemyFaction = FactionId.REGULAR_FORCES,
                difficulty = AIDifficulty.HARD,
                startingMoney = 3800,
                startingSupply = 900,
                campaignMissionId = 5
            ),
            money = 4120,
            supply = 765,
            elapsedSeconds = 184.5f,
            cameraX = -12.5f,
            cameraZ = 22.0f,
            buildings = listOf(
                SavedBuildingState(
                    type = BuildingType.COMMAND_CENTER,
                    faction = FactionId.RESISTANCE_FORCES,
                    x = -34f,
                    z = 30f,
                    rotY = 15f,
                    hp = 1620,
                    isConstructed = true,
                    buildProgress = 1f,
                    rallyX = -26f,
                    rallyZ = 30f
                ),
                SavedBuildingState(
                    type = BuildingType.BARRACKS,
                    faction = FactionId.RESISTANCE_FORCES,
                    x = -24f,
                    z = 34f,
                    rotY = 0f,
                    hp = 480,
                    isConstructed = false,
                    buildProgress = 0.55f,
                    rallyX = -18f,
                    rallyZ = 34f
                )
            ),
            units = listOf(
                SavedUnitState(
                    specId = "resistance_scorpion",
                    faction = FactionId.RESISTANCE_FORCES,
                    x = -14f,
                    z = 16f,
                    yaw = 120f,
                    hp = 310
                )
            )
        )

        saveManager.saveMatch(snapshot)
        assertTrue(saveManager.hasSavedMatch())

        val loaded = saveManager.loadSavedMatch()
        assertNotNull(loaded)
        loaded!!
        assertEquals(GameModeType.CAMPAIGN, loaded.matchConfig.mode)
        assertEquals("oil_refinery", loaded.matchConfig.mapId)
        assertEquals(5, loaded.matchConfig.campaignMissionId)
        assertEquals(4120, loaded.money)
        assertEquals(765, loaded.supply)
        assertEquals(2, loaded.buildings.size)
        assertFalse(loaded.buildings[1].isConstructed)
        assertEquals(0.55f, loaded.buildings[1].buildProgress, 0.01f)
        assertEquals(1, loaded.units.size)
        assertEquals("resistance_scorpion", loaded.units[0].specId)

        saveManager.clearSavedMatch()
        assertFalse(saveManager.hasSavedMatch())
        assertNull(SavedMatchCodec.fromJson("{broken"))
    }

    @Test
    fun performanceProfilerTracksFpsAndQualityBudgets() {
        val profiler = PerformanceProfiler(sampleWindowSize = 10)
        repeat(10) {
            profiler.recordFrame(1f / 60f)
        }
        val snap = profiler.snapshot(activeUnits = 18, activeBuildings = 12, activeProjectiles = 6, activeExplosions = 2)
        assertEquals(60, snap.fps)
        assertTrue(snap.avgFrameTimeMs in 15.5f..17.5f)
        assertTrue(snap.maxHeapMb >= snap.usedHeapMb)
        assertEquals(18, snap.activeUnits)

        assertTrue(PerformanceProfiler.maxProjectilesFor(GraphicsQuality.LOW) < PerformanceProfiler.maxProjectilesFor(GraphicsQuality.HIGH))
        assertTrue(PerformanceProfiler.maxExplosionsFor(GraphicsQuality.LOW) < PerformanceProfiler.maxExplosionsFor(GraphicsQuality.HIGH))
        assertTrue(PerformanceProfiler.fogRefreshIntervalFor(GraphicsQuality.LOW) > PerformanceProfiler.fogRefreshIntervalFor(GraphicsQuality.HIGH))
    }

    @Test
    fun audioManagerEnforcesVolumeAndCooldownThrottling() {
        var fakeClock = 1000L
        val audio = AudioManager(initialVolume = 0.8f, clockMs = { fakeClock })

        assertTrue(audio.shouldAllowPlayback(SoundEffect.RIFLE_FIRE))
        fakeClock += 20L
        assertFalse(audio.shouldAllowPlayback(SoundEffect.RIFLE_FIRE))
        fakeClock += 80L
        assertTrue(audio.shouldAllowPlayback(SoundEffect.RIFLE_FIRE))

        audio.setMasterVolume(0f)
        assertFalse(audio.shouldAllowPlayback(SoundEffect.EXPLOSION))

        audio.setMasterVolume(1.5f)
        assertEquals(1.0f, audio.masterVolume, 0.001f)
        audio.dispose()
    }

    @Test
    fun resourceManagerRestoresSavedStockpiles() {
        val rm = ResourceManager(initialMoney = 100, initialSupply = 50)
        rm.setStockpiles(5400, 1250)
        assertEquals(5400, rm.money)
        assertEquals(1250, rm.supply)
    }
}
