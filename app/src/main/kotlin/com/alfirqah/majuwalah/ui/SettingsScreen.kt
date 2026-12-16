package com.alfirqah.majuwalah.ui

import com.alfirqah.majuwalah.audio.SoundEffect
import com.alfirqah.majuwalah.game.AlFirqahGame
import com.alfirqah.majuwalah.localization.Language
import com.alfirqah.majuwalah.localization.LocalizationManager
import com.alfirqah.majuwalah.save.GraphicsQuality
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Slider
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.viewport.ExtendViewport

/**
 * Interactive persistent Settings screen backed by Android DataStore via SaveManager.
 */
class SettingsScreen(
    private val game: AlFirqahGame,
    private val returnToGame: Boolean
) : ScreenAdapter() {

    private val stage = Stage(ExtendViewport(1280f, 720f))

    init {
        buildUi()
    }

    override fun show() {
        Gdx.input.inputProcessor = stage
    }

    private fun rebuild() {
        stage.clear()
        buildUi()
    }

    private fun buildUi() {
        val skin = game.theme.skin
        val settings = game.saveManager.currentSettings

        val root = Table()
        root.setFillParent(true)
        root.pad(28f)
        stage.addActor(root)

        val panel = Table()
        panel.background = skin.getDrawable("panelBg")
        panel.pad(24f, 36f, 24f, 36f)

        val title = Label(LocalizationManager.t("settings_title"), skin, "title")
        panel.add(title).colspan(2).padBottom(20f).row()

        // Language Selection
        val langLabel = Label(LocalizationManager.t("settings_language"), skin, "default")
        val langButtons = Table()
        val arBtn = TextButton(
            LocalizationManager.shapeDynamic("العربية (RTL)"),
            skin,
            if (settings.language == Language.AR) "accent" else "small"
        ).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.audioManager.play(SoundEffect.UI_CLICK)
                    game.applyLanguage(Language.AR)
                    rebuild()
                }
            })
        }
        val enBtn = TextButton(
            "English (LTR)",
            skin,
            if (settings.language == Language.EN) "accent" else "small"
        ).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.audioManager.play(SoundEffect.UI_CLICK)
                    game.applyLanguage(Language.EN)
                    rebuild()
                }
            })
        }
        langButtons.add(arBtn).size(160f, 44f).padRight(8f)
        langButtons.add(enBtn).size(160f, 44f)

        panel.add(langLabel).left().padRight(24f).padBottom(14f)
        panel.add(langButtons).right().padBottom(14f).row()

        // Graphics Quality
        val gfxLabel = Label(LocalizationManager.t("settings_graphics"), skin, "default")
        val gfxButtons = Table()
        for (quality in GraphicsQuality.entries) {
            val key = when (quality) {
                GraphicsQuality.LOW -> "settings_quality_low"
                GraphicsQuality.MEDIUM -> "settings_quality_medium"
                GraphicsQuality.HIGH -> "settings_quality_high"
            }
            val btn = TextButton(
                LocalizationManager.t(key),
                skin,
                if (settings.graphicsQuality == quality) "accent" else "small"
            ).apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        game.audioManager.play(SoundEffect.UI_CLICK)
                        game.saveManager.updateGraphicsQuality(quality)
                        game.activeGameScreen?.applySettings()
                        rebuild()
                    }
                })
            }
            gfxButtons.add(btn).size(104f, 44f).padRight(6f)
        }

        panel.add(gfxLabel).left().padRight(24f).padBottom(14f)
        panel.add(gfxButtons).right().padBottom(14f).row()

        // Camera Speed Slider
        val camLabel = Label(LocalizationManager.t("settings_camera_speed"), skin, "default")
        val camSlider = Slider(0.5f, 2.0f, 0.1f, false, skin).apply {
            value = settings.cameraPanSpeed
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    game.saveManager.updateCameraSpeed(value)
                    game.activeGameScreen?.applySettings()
                }
            })
        }
        panel.add(camLabel).left().padRight(24f).padBottom(14f)
        panel.add(camSlider).width(320f).padBottom(14f).row()

        // Master Audio Slider
        val audioLabel = Label(LocalizationManager.t("settings_sound"), skin, "default")
        val audioSlider = Slider(0f, 1f, 0.05f, false, skin).apply {
            value = settings.masterVolume
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    game.saveManager.updateMasterVolume(value)
                    game.audioManager.setMasterVolume(value)
                }
            })
        }
        panel.add(audioLabel).left().padRight(24f).padBottom(20f)
        panel.add(audioSlider).width(320f).padBottom(20f).row()

        val backendInfo = Label(game.saveManager.backendSummary(), skin, "small")
        panel.add(backendInfo).colspan(2).padBottom(16f).row()

        val backBtn = TextButton(LocalizationManager.t("settings_back"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.audioManager.play(SoundEffect.UI_CLICK)
                    if (returnToGame && game.activeGameScreen != null) {
                        game.returnToActiveGame()
                    } else {
                        game.openMainMenu()
                    }
                }
            })
        }
        panel.add(backBtn).colspan(2).size(260f, 50f)

        root.add(panel)
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.08f, 0.10f, 0.08f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        stage.act(delta)
        stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
    }

    override fun dispose() {
        stage.dispose()
    }
}
