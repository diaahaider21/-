package com.alfirqah.majuwalah.ui

import com.alfirqah.majuwalah.ai.AIDifficulty
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.factions.FactionRegistry
import com.alfirqah.majuwalah.game.AlFirqahGame
import com.alfirqah.majuwalah.localization.LocalizationManager
import com.alfirqah.majuwalah.modes.GameModeType
import com.alfirqah.majuwalah.modes.MatchConfig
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
 * Interactive Skirmish configuration screen allowing players to choose any of the 3 factions,
 * any enemy AI faction, any of the 8 maps, AI difficulty, and starting funds.
 */
class SkirmishSetupScreen(private val game: AlFirqahGame) : ScreenAdapter() {

    private val stage = Stage(ExtendViewport(1280f, 720f))

    private var playerFaction: FactionId = FactionId.REGULAR_FORCES
    private var enemyFaction: FactionId = FactionId.DRAGON_FORCES
    private var selectedMapId: String = MapCatalog.allMaps.first().id
    private var difficulty: AIDifficulty = AIDifficulty.NORMAL
    private var startingMoney: Int = 3500

    init {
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
        val rtl = LocalizationManager.isRtl()

        val root = Table()
        root.setFillParent(true)
        root.pad(20f)
        stage.addActor(root)

        val title = Label(LocalizationManager.t("menu_skirmish"), skin, "title")
        root.add(title).padBottom(12f).row()

        val card = Table()
        card.background = skin.getDrawable("panelBg")
        card.pad(18f, 24f, 18f, 24f)

        // 1. Player Faction
        card.add(Label(LocalizationManager.t("skirmish_player_faction"), skin, "gold")).padBottom(4f).row()
        val playerRow = Table()
        for (f in FactionRegistry.all()) {
            val btn = TextButton(LocalizationManager.t(f.nameKey), skin, if (f.id == playerFaction) "accent" else "small").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        playerFaction = f.id
                        rebuildUi()
                    }
                })
            }
            playerRow.add(btn).size(210f, 40f).pad(2f, 4f, 2f, 4f)
        }
        card.add(playerRow).padBottom(4f).row()

        val playerDesc = Label(LocalizationManager.t(FactionRegistry.create(playerFaction).summaryKey), skin, "small").apply {
            setAlignment(Align.center)
        }
        card.add(playerDesc).padBottom(10f).row()

        // 2. Enemy AI Faction
        card.add(Label(LocalizationManager.t("skirmish_enemy_faction"), skin, "gold")).padBottom(4f).row()
        val enemyRow = Table()
        for (f in FactionRegistry.all()) {
            val btn = TextButton(LocalizationManager.t(f.nameKey), skin, if (f.id == enemyFaction) "accent" else "small").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        enemyFaction = f.id
                        rebuildUi()
                    }
                })
            }
            enemyRow.add(btn).size(210f, 40f).pad(2f, 4f, 2f, 4f)
        }
        card.add(enemyRow).padBottom(10f).row()

        // 3. All 8 Maps grid (2 rows x 4)
        card.add(Label(LocalizationManager.t("skirmish_map"), skin, "gold")).padBottom(4f).row()
        val mapGrid = Table()
        MapCatalog.allMaps.forEachIndexed { idx, mapSummary ->
            val mapLabel = LocalizationManager.shapeDynamic(if (rtl) mapSummary.nameAr else mapSummary.nameEn)
            val btn = TextButton(mapLabel, skin, if (mapSummary.id == selectedMapId) "accent" else "small").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        selectedMapId = mapSummary.id
                        rebuildUi()
                    }
                })
            }
            mapGrid.add(btn).size(195f, 38f).pad(3f)
            if ((idx + 1) % 4 == 0) mapGrid.row()
        }
        card.add(mapGrid).padBottom(10f).row()

        // 4. Difficulty + Starting Funds
        val optsRow = Table()
        val diffTable = Table()
        diffTable.add(Label(LocalizationManager.t("menu_difficulty"), skin, "gold")).padBottom(4f).row()
        val diffBtns = Table()
        for (d in AIDifficulty.values()) {
            val btn = TextButton(LocalizationManager.t(d.nameKey), skin, if (d == difficulty) "accent" else "small").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        difficulty = d
                        rebuildUi()
                    }
                })
            }
            diffBtns.add(btn).size(110f, 38f).pad(2f)
        }
        diffTable.add(diffBtns)

        val fundsTable = Table()
        fundsTable.add(Label(LocalizationManager.t("skirmish_funds"), skin, "gold")).padBottom(4f).row()
        val fundsBtns = Table()
        for (amt in listOf(2000, 3500, 6000)) {
            val btn = TextButton("$$amt", skin, if (amt == startingMoney) "accent" else "small").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        startingMoney = amt
                        rebuildUi()
                    }
                })
            }
            fundsBtns.add(btn).size(105f, 38f).pad(2f)
        }
        fundsTable.add(fundsBtns)

        optsRow.add(diffTable).padRight(28f)
        optsRow.add(fundsTable)
        card.add(optsRow).padBottom(16f).row()

        // Launch / Back
        val actionsRow = Table()
        val launchBtn = TextButton(LocalizationManager.t("skirmish_launch"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    val supply = when (startingMoney) {
                        2000 -> 550
                        6000 -> 1400
                        else -> 800
                    }
                    game.launchMatch(
                        MatchConfig(
                            mode = GameModeType.SKIRMISH,
                            mapId = selectedMapId,
                            playerFaction = playerFaction,
                            enemyFaction = enemyFaction,
                            difficulty = difficulty,
                            startingMoney = startingMoney,
                            startingSupply = supply
                        )
                    )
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
        actionsRow.add(launchBtn).size(260f, 50f).padRight(14f)
        actionsRow.add(backBtn).size(220f, 50f)
        card.add(actionsRow)

        root.add(card)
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
