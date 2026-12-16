package com.alfirqah.majuwalah.game

import com.alfirqah.majuwalah.ai.AIDifficulty
import com.alfirqah.majuwalah.audio.AudioManager
import com.alfirqah.majuwalah.audio.SoundEffect
import com.alfirqah.majuwalah.localization.Language
import com.alfirqah.majuwalah.localization.LocalizationManager
import com.alfirqah.majuwalah.modes.MatchConfig
import com.alfirqah.majuwalah.save.PlatformSettingsStorage
import com.alfirqah.majuwalah.save.SaveManager
import com.alfirqah.majuwalah.save.SavedMatchState
import com.alfirqah.majuwalah.ui.CampaignScreen
import com.alfirqah.majuwalah.ui.MainMenu
import com.alfirqah.majuwalah.ui.SettingsScreen
import com.alfirqah.majuwalah.ui.SkirmishSetupScreen
import com.alfirqah.majuwalah.ui.UiThemeFactory
import com.badlogic.gdx.Game

/**
 * Root LibGDX Game coordinator for AL-FIRQAH AL-MUJAWWALAH (الفرقة المجوقلة).
 */
class AlFirqahGame(private val platformStorage: PlatformSettingsStorage) : Game() {

    lateinit var saveManager: SaveManager
        private set
    lateinit var theme: UiThemeFactory
        private set
    lateinit var audioManager: AudioManager
        private set

    var activeGameScreen: GameScreen? = null
        private set

    override fun create() {
        saveManager = SaveManager(platformStorage)
        LocalizationManager.setLanguage(saveManager.currentSettings.language)
        theme = UiThemeFactory()
        audioManager = AudioManager(saveManager.currentSettings.masterVolume).apply {
            initializeIfReady()
        }
        openMainMenu()
    }

    fun applyLanguage(language: Language) {
        saveManager.updateLanguage(language)
        LocalizationManager.setLanguage(language)
        theme.rebuildForLanguage(language)
        activeGameScreen?.applySettings()
    }

    fun openMainMenu() {
        audioManager.stopBattleAmbient()
        val prev = screen
        val menu = MainMenu(this)
        setScreen(menu)
        if (prev != null && prev !== activeGameScreen) {
            prev.dispose()
        }
    }

    fun openCampaign() {
        audioManager.play(SoundEffect.UI_CLICK)
        val prev = screen
        val camp = CampaignScreen(this)
        setScreen(camp)
        if (prev != null && prev !== activeGameScreen) {
            prev.dispose()
        }
    }

    fun openSkirmishSetup() {
        audioManager.play(SoundEffect.UI_CLICK)
        val prev = screen
        val skirmish = SkirmishSetupScreen(this)
        setScreen(skirmish)
        if (prev != null && prev !== activeGameScreen) {
            prev.dispose()
        }
    }

    fun launchDesertConflict(aiDifficulty: AIDifficulty = AIDifficulty.NORMAL) {
        launchMatch(MatchConfig(difficulty = aiDifficulty))
    }

    fun launchMatch(matchConfig: MatchConfig, savedSnapshot: SavedMatchState? = null) {
        audioManager.play(SoundEffect.UI_CLICK)
        activeGameScreen?.dispose()
        val gameScreen = GameScreen(this, matchConfig, savedSnapshot)
        activeGameScreen = gameScreen
        val prev = screen
        setScreen(gameScreen)
        if (prev != null && prev !== gameScreen) {
            prev.dispose()
        }
        audioManager.startBattleAmbient()
    }

    fun loadSavedMatch(): Boolean {
        val saved = saveManager.loadSavedMatch() ?: return false
        launchMatch(saved.matchConfig, saved)
        return true
    }

    fun openSettings(returnToGame: Boolean) {
        audioManager.play(SoundEffect.UI_CLICK)
        val prev = screen
        val settings = SettingsScreen(this, returnToGame)
        setScreen(settings)
        if (prev != null && prev !== activeGameScreen) {
            prev.dispose()
        }
    }

    fun returnToActiveGame() {
        val gs = activeGameScreen ?: return openMainMenu()
        val prev = screen
        gs.applySettings()
        gs.hud.setPaused(false)
        setScreen(gs)
        audioManager.resumeBattleAmbient()
        if (prev != null && prev !== gs) {
            prev.dispose()
        }
    }

    fun exitGameToMenu() {
        audioManager.stopBattleAmbient()
        val gs = activeGameScreen
        activeGameScreen = null
        openMainMenu()
        gs?.dispose()
    }

    override fun pause() {
        super.pause()
        if (::audioManager.isInitialized) {
            audioManager.pauseAll()
        }
    }

    override fun resume() {
        super.resume()
        if (::audioManager.isInitialized && screen === activeGameScreen) {
            audioManager.resumeBattleAmbient()
        }
    }

    override fun dispose() {
        screen?.dispose()
        activeGameScreen?.dispose()
        if (::audioManager.isInitialized) audioManager.dispose()
        if (::theme.isInitialized) theme.dispose()
    }
}
