package com.alfirqah.majuwalah.ui

import com.alfirqah.majuwalah.game.AlFirqahGame
import com.alfirqah.majuwalah.localization.Language
import com.alfirqah.majuwalah.localization.LocalizationManager
import com.alfirqah.majuwalah.modes.CampaignCatalog
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.viewport.ExtendViewport

/**
 * Military main menu screen providing direct navigation to Campaign, Skirmish,
 * Training Mode, Settings, and Arabic RTL / English LTR language toggle.
 */
class MainMenu(private val game: AlFirqahGame) : ScreenAdapter() {

    private val stage = Stage(ExtendViewport(1280f, 720f))

    init {
        buildUi()
    }

    override fun show() {
        Gdx.input.inputProcessor = stage
    }

    fun rebuildUi() {
        stage.clear()
        buildUi()
    }

    private fun buildUi() {
        val skin = game.theme.skin
        val root = Table()
        root.setFillParent(true)
        root.pad(32f)
        stage.addActor(root)

        val header = Table()
        val titleLabel = Label(LocalizationManager.t("app_title"), skin, "title")
        val subtitleLabel = Label(LocalizationManager.t("app_subtitle"), skin, "gold")
        val phaseBadge = Label(LocalizationManager.t("menu_phase_badge"), skin, "small")

        titleLabel.setAlignment(Align.center)
        subtitleLabel.setAlignment(Align.center)
        phaseBadge.setAlignment(Align.center)

        header.add(titleLabel).padBottom(6f).row()
        header.add(subtitleLabel).padBottom(6f).row()
        header.add(phaseBadge)

        val menuCard = Table()
        menuCard.background = skin.getDrawable("panelBg")
        menuCard.pad(24f, 32f, 24f, 32f)

        val campaignBtn = TextButton(LocalizationManager.t("menu_campaign"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.openCampaign()
                }
            })
        }

        val skirmishBtn = TextButton(LocalizationManager.t("menu_skirmish"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.openSkirmishSetup()
                }
            })
        }

        val trainingBtn = TextButton(LocalizationManager.t("menu_training"), skin).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.launchMatch(CampaignCatalog.createTrainingConfig())
                }
            })
        }

        val settingsBtn = TextButton(LocalizationManager.t("menu_settings"), skin).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.openSettings(returnToGame = false)
                }
            })
        }

        val langToggleBtn = TextButton(LocalizationManager.t("menu_language_toggle"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    val nextLang = if (LocalizationManager.currentLanguage == Language.AR) Language.EN else Language.AR
                    game.applyLanguage(nextLang)
                    rebuildUi()
                }
            })
        }

        val hasSavedMatch = game.saveManager.hasSavedMatch()
        if (hasSavedMatch) {
            val loadBtn = TextButton(LocalizationManager.t("menu_load_saved"), skin, "accent").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        game.loadSavedMatch()
                    }
                })
            }
            menuCard.add(loadBtn).size(420f, 52f).padBottom(10f).row()
        }

        menuCard.add(campaignBtn).size(420f, 52f).padBottom(10f).row()
        menuCard.add(skirmishBtn).size(420f, 52f).padBottom(10f).row()
        menuCard.add(trainingBtn).size(420f, 46f).padBottom(10f).row()
        menuCard.add(settingsBtn).size(420f, 46f).padBottom(12f).row()
        menuCard.add(langToggleBtn).size(420f, 42f)

        val backendLabel = Label(game.saveManager.backendSummary(), skin, "small")

        root.add(header).padBottom(24f).row()
        root.add(menuCard).row()
        root.add(backendLabel).padTop(16f)
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.09f, 0.11f, 0.08f, 1f)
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
