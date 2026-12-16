package com.alfirqah.majuwalah.ui

import com.alfirqah.majuwalah.game.AlFirqahGame
import com.alfirqah.majuwalah.localization.LocalizationManager
import com.alfirqah.majuwalah.modes.CampaignCatalog
import com.alfirqah.majuwalah.modes.CampaignMission
import com.alfirqah.majuwalah.world.MapCatalog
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
 * Campaign mission select screen with progressive mission unlocking and briefing details.
 */
class CampaignScreen(private val game: AlFirqahGame) : ScreenAdapter() {

    private val stage = Stage(ExtendViewport(1280f, 720f))
    private var selectedMission: CampaignMission = CampaignCatalog.missions.first()

    init {
        val unlocked = game.saveManager.currentSettings.unlockedCampaignMission
        selectedMission = CampaignCatalog.missions.firstOrNull { it.id == unlocked }
            ?: CampaignCatalog.missions.first()
        buildUi()
    }

    override fun show() {
        Gdx.input.inputProcessor = stage
    }

    private fun rebuildUi() {
        stage.clear()
        buildUi()
    }

    private fun buildUi() {
        val skin = game.theme.skin
        val unlockedMax = game.saveManager.currentSettings.unlockedCampaignMission
        val rtl = LocalizationManager.isRtl()

        val root = Table()
        root.setFillParent(true)
        root.pad(26f)
        stage.addActor(root)

        val title = Label(LocalizationManager.t("menu_campaign"), skin, "title")
        root.add(title).padBottom(16f).row()

        val contentRow = Table()

        // Mission list column
        val listCard = Table()
        listCard.background = skin.getDrawable("panelBg")
        listCard.pad(16f)
        for (m in CampaignCatalog.missions) {
            val isUnlocked = m.id <= unlockedMax
            val isSelected = m.id == selectedMission.id
            val prefix = if (isUnlocked) "${m.id}. " else "[X] ${m.id}. "
            val labelText = LocalizationManager.shapeDynamic(prefix + LocalizationManager.raw(m.titleKey))
            val btn = TextButton(
                labelText,
                skin,
                when {
                    isSelected -> "accent"
                    isUnlocked -> "default"
                    else -> "small"
                }
            ).apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        if (isUnlocked) {
                            selectedMission = m
                            rebuildUi()
                        }
                    }
                })
            }
            listCard.add(btn).size(360f, 48f).padBottom(8f).row()
        }

        // Briefing card
        val detailCard = Table()
        detailCard.background = skin.getDrawable("cardBg")
        detailCard.pad(22f)

        val mapEntry = MapCatalog.find(selectedMission.mapId)
        val mapName = if (rtl) mapEntry.nameAr else mapEntry.nameEn
        val playerFactionName = LocalizationManager.raw(
            com.alfirqah.majuwalah.factions.FactionRegistry.create(selectedMission.playerFaction).nameKey
        )
        val enemyFactionName = LocalizationManager.raw(
            com.alfirqah.majuwalah.factions.FactionRegistry.create(selectedMission.enemyFaction).nameKey
        )

        val missionTitleLbl = Label(LocalizationManager.t(selectedMission.titleKey), skin, "gold")
        val briefLbl = Label(LocalizationManager.t(selectedMission.briefingKey), skin, "default").apply {
            wrap = true
            setAlignment(if (rtl) Align.right else Align.left)
        }
        val metaText = LocalizationManager.shapeDynamic(
            "$mapName  •  $playerFactionName vs $enemyFactionName  •  ${LocalizationManager.raw(selectedMission.difficulty.nameKey)}"
        )
        val metaLbl = Label(metaText, skin, "small")

        val launchBtn = TextButton(LocalizationManager.t("camp_launch"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.launchMatch(selectedMission.toMatchConfig())
                }
            })
        }
        val backBtn = TextButton(LocalizationManager.t("hud_back_menu"), skin).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.openMainMenu()
                }
            })
        }

        detailCard.add(missionTitleLbl).padBottom(10f).row()
        detailCard.add(metaLbl).padBottom(12f).row()
        detailCard.add(briefLbl).width(460f).padBottom(24f).row()
        detailCard.add(launchBtn).size(280f, 52f).padBottom(10f).row()
        detailCard.add(backBtn).size(280f, 44f)

        if (rtl) {
            contentRow.add(detailCard).padRight(18f)
            contentRow.add(listCard)
        } else {
            contentRow.add(listCard).padRight(18f)
            contentRow.add(detailCard)
        }

        root.add(contentRow)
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
