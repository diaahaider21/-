package com.alfirqah.majuwalah.ui

import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.buildings.MilitaryBuilding
import com.alfirqah.majuwalah.buildings.QueueResult
import com.alfirqah.majuwalah.localization.LocalizationManager
import com.alfirqah.majuwalah.units.UnitCatalog
import com.alfirqah.majuwalah.world.GameWorld
import com.alfirqah.majuwalah.world.MatchOutcome
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.viewport.ExtendViewport

enum class ArmedCommand {
    NONE, MOVE, ATTACK, PATROL
}

/**
 * Modern non-intrusive military HUD supporting Arabic RTL & English LTR layouts,
 * economy status (Money/Energy/Supply + Low Power warning), building placement menu,
 * Barracks & War Factory unit production queues, and tactical unit controls.
 */
class GameHUD(
    private val world: GameWorld,
    private val theme: UiThemeFactory,
    private val onOpenSettings: () -> Unit,
    private val onPlayAgain: () -> Unit,
    private val onBackToMenu: () -> Unit,
    private val onSaveMatch: (() -> Unit)? = null
) : Disposable {

    val stage = Stage(ExtendViewport(1280f, 720f))
    private val skin = theme.skin
    val minimap = Minimap(world)
    private val shapeRenderer = ShapeRenderer()
    private val barProj = Vector3()

    private lateinit var moneyLabel: Label
    private lateinit var energyLabel: Label
    private lateinit var supplyLabel: Label
    private lateinit var lowPowerLabel: Label
    private lateinit var radarStatusLabel: Label
    private lateinit var toastLabel: Label
    private lateinit var selectionTitleLabel: Label
    private lateinit var selectionStatsLabel: Label
    private lateinit var actionPanel: Table
    private lateinit var pauseOverlay: Table
    private lateinit var pausePerfLabel: Label
    private lateinit var outcomeOverlay: Table
    private lateinit var outcomeTitleLabel: Label
    private lateinit var outcomeBodyLabel: Label
    private lateinit var longPressPopup: Table
    private lateinit var panModeBtn: TextButton

    private var toastTimer: Float = 0f
    private var lastContextKey: String = ""

    var isPaused: Boolean = false
        private set

    var armedCommand: ArmedCommand = ArmedCommand.NONE
        private set

    var isCameraPanDragMode: Boolean = false
        private set

    private var pendingLongPressWorldX: Float = 0f
    private var pendingLongPressWorldZ: Float = 0f

    private val dragBox = Rectangle()
    private var showDragBox = false

    init {
        buildLayout()
    }

    fun rebuildLayout() {
        stage.clear()
        lastContextKey = ""
        buildLayout()
    }

    private fun buildLayout() {
        val rtl = LocalizationManager.isRtl()
        val root = Table()
        root.setFillParent(true)
        stage.addActor(root)

        // TOP RESOURCE BAR + CAMERA QUICK CONTROLS
        val topBar = Table()
        topBar.background = skin.getDrawable("panelBg")
        topBar.pad(8f, 16f, 8f, 16f)

        moneyLabel = Label("", skin, "gold")
        energyLabel = Label("", skin, "default")
        supplyLabel = Label("", skin, "default")
        lowPowerLabel = Label(LocalizationManager.t("hud_low_power"), skin, "small").apply {
            color = Color(0.98f, 0.28f, 0.22f, 1f)
            isVisible = false
        }
        val mapTitle = LocalizationManager.shapeDynamic(
            if (LocalizationManager.isRtl()) world.mapDefinition.nameAr else world.mapDefinition.nameEn
        )
        val mapBadge = Label(mapTitle, skin, "small")

        val quickBuildBtn = TextButton(LocalizationManager.t("hud_build_base"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    val cc = world.buildingManager.buildings.firstOrNull {
                        !it.isDestroyed && it.faction == world.faction.id && it.type == BuildingType.COMMAND_CENTER
                    }
                    if (cc != null) {
                        world.unitManager.clearSelection()
                        world.buildingManager.clearSelection()
                        cc.isSelected = true
                        world.rtsCamera.focusOn(cc.position.x, cc.position.z)
                    }
                }
            })
        }

        panModeBtn = TextButton(
            LocalizationManager.t(if (isCameraPanDragMode) "hud_pan_mode" else "hud_select_mode"),
            skin,
            if (isCameraPanDragMode) "accent" else "small"
        ).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    isCameraPanDragMode = !isCameraPanDragMode
                    setText(LocalizationManager.t(if (isCameraPanDragMode) "hud_pan_mode" else "hud_select_mode"))
                    style = skin.get(if (isCameraPanDragMode) "accent" else "small", TextButton.TextButtonStyle::class.java)
                }
            })
        }

        val zoomInBtn = TextButton("+", skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    world.rtsCamera.zoomBy(-8f)
                }
            })
        }
        val zoomOutBtn = TextButton("-", skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    world.rtsCamera.zoomBy(8f)
                }
            })
        }

        val pauseBtn = TextButton(LocalizationManager.t("hud_pause"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    togglePause()
                }
            })
        }

        if (rtl) {
            topBar.add(pauseBtn).height(36f).padRight(6f)
            topBar.add(zoomOutBtn).size(34f, 36f).padRight(4f)
            topBar.add(zoomInBtn).size(34f, 36f).padRight(6f)
            topBar.add(panModeBtn).height(36f).padRight(6f)
            topBar.add(quickBuildBtn).height(36f).padRight(10f)
            topBar.add(mapBadge).padRight(10f)
            topBar.add().expandX()
            topBar.add(lowPowerLabel).padLeft(12f)
            topBar.add(supplyLabel).padLeft(18f)
            topBar.add(energyLabel).padLeft(18f)
            topBar.add(moneyLabel).padLeft(8f)
        } else {
            topBar.add(moneyLabel).padRight(18f)
            topBar.add(energyLabel).padRight(18f)
            topBar.add(supplyLabel).padRight(12f)
            topBar.add(lowPowerLabel).padRight(12f)
            topBar.add().expandX()
            topBar.add(mapBadge).padRight(10f)
            topBar.add(quickBuildBtn).height(36f).padRight(6f)
            topBar.add(panModeBtn).height(36f).padRight(6f)
            topBar.add(zoomInBtn).size(34f, 36f).padRight(4f)
            topBar.add(zoomOutBtn).size(34f, 36f).padRight(6f)
            topBar.add(pauseBtn).height(36f)
        }

        root.add(topBar).growX().top().row()

        // HINT / TOAST STRIP
        val statusStrip = Table()
        toastLabel = Label(LocalizationManager.t("hud_select_hint"), skin, "small")
        toastLabel.setAlignment(Align.center)
        statusStrip.add(toastLabel)
        root.add(statusStrip).padTop(6f).top().expandY().row()

        // BOTTOM TACTICAL BAR (Minimap + Selection Info + Context Action Panel)
        val bottomRow = Table()
        bottomRow.pad(10f)

        val minimapFrame = Table()
        minimapFrame.background = skin.getDrawable("panelBg")
        minimapFrame.pad(6f)
        radarStatusLabel = Label(LocalizationManager.t("hud_radar_offline"), skin, "small")
        radarStatusLabel.setAlignment(Align.center)
        minimapFrame.add(radarStatusLabel).padBottom(4f).row()
        minimapFrame.add(minimap).size(180f, 134f)

        val infoCard = Table()
        infoCard.background = skin.getDrawable("panelBg")
        infoCard.pad(10f, 14f, 10f, 14f)

        selectionTitleLabel = Label(LocalizationManager.t("hud_selected_none"), skin, "gold")
        selectionStatsLabel = Label(LocalizationManager.t("hud_camera_hint"), skin, "small")
        selectionStatsLabel.wrap = true

        val align = if (rtl) Align.right else Align.left
        selectionTitleLabel.setAlignment(align)
        selectionStatsLabel.setAlignment(align)

        infoCard.add(selectionTitleLabel).growX().row()
        infoCard.add(selectionStatsLabel).growX().padTop(4f).width(320f)

        actionPanel = Table()
        actionPanel.background = skin.getDrawable("panelBg")
        actionPanel.pad(8f)

        if (rtl) {
            bottomRow.add(actionPanel).bottom()
            bottomRow.add().expandX()
            bottomRow.add(infoCard).bottom().padRight(10f)
            bottomRow.add(minimapFrame).bottom()
        } else {
            bottomRow.add(minimapFrame).bottom()
            bottomRow.add(infoCard).bottom().padLeft(10f)
            bottomRow.add().expandX()
            bottomRow.add(actionPanel).bottom()
        }

        root.add(bottomRow).growX().bottom()

        buildPauseOverlay()
        buildOutcomeOverlay()
        buildLongPressPopup()
        refreshContextActionPanel(force = true)
    }

    private fun refreshContextActionPanel(force: Boolean = false) {
        val pendingType = world.pendingPlacementType
        val selectedBuilding = world.buildingManager.getSelectedBuilding()
        val selectedUnits = world.unitManager.getSelectedFriendlyUnits()

        val key = when {
            pendingType != null -> "PLACE_${pendingType.name}"
            selectedBuilding != null && selectedBuilding.faction == world.faction.id ->
                "BLD_${selectedBuilding.id}_${selectedBuilding.isConstructed}_${selectedBuilding.hp < selectedBuilding.type.maxHp}"
            selectedUnits.isNotEmpty() -> "UNITS"
            else -> "NONE"
        }

        if (!force && key == lastContextKey) return
        lastContextKey = key
        actionPanel.clearChildren()

        if (pendingType != null) {
            val cancelBtn = TextButton(LocalizationManager.t("hud_cancel_place"), skin, "accent").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        world.cancelBuildingPlacement()
                    }
                })
            }
            val hint = Label(LocalizationManager.t("hud_place_hint"), skin, "small")
            actionPanel.add(hint).padBottom(6f).row()
            actionPanel.add(cancelBtn).size(180f, 44f)
            return
        }

        if (selectedBuilding != null && selectedBuilding.faction == world.faction.id) {
            buildBuildingPanel(selectedBuilding)
            return
        }

        buildUnitCommandsPanel()
    }

    private fun buildUnitCommandsPanel() {
        val moveBtn = TextButton(LocalizationManager.t("hud_move"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    armedCommand = if (armedCommand == ArmedCommand.MOVE) ArmedCommand.NONE else ArmedCommand.MOVE
                }
            })
        }
        val attackBtn = TextButton(LocalizationManager.t("hud_attack"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    armedCommand = if (armedCommand == ArmedCommand.ATTACK) ArmedCommand.NONE else ArmedCommand.ATTACK
                }
            })
        }
        val patrolBtn = TextButton(LocalizationManager.t("hud_patrol"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    armedCommand = if (armedCommand == ArmedCommand.PATROL) ArmedCommand.NONE else ArmedCommand.PATROL
                }
            })
        }
        val stopBtn = TextButton(LocalizationManager.t("hud_stop"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    armedCommand = ArmedCommand.NONE
                    world.unitManager.stopSelectedUnits()
                }
            })
        }

        actionPanel.add(moveBtn).size(102f, 42f).pad(3f)
        actionPanel.add(attackBtn).size(102f, 42f).pad(3f).row()
        actionPanel.add(patrolBtn).size(102f, 42f).pad(3f)
        actionPanel.add(stopBtn).size(102f, 42f).pad(3f)
    }

    private fun buildBuildingPanel(building: MilitaryBuilding) {
        if (!building.isConstructed) {
            val statusLbl = Label(
                LocalizationManager.format("hud_constructing", (building.buildProgress * 100f).toInt()),
                skin,
                "gold"
            )
            actionPanel.add(statusLbl).pad(10f)
            return
        }

        var colCount = 0
        if (building.type == BuildingType.COMMAND_CENTER) {
            val buildables = listOf(
                BuildingType.POWER_PLANT,
                BuildingType.BARRACKS,
                BuildingType.WAR_FACTORY,
                BuildingType.AIRFIELD,
                BuildingType.SUPPLY_DEPOT,
                BuildingType.RADAR_STATION,
                BuildingType.REPAIR_FACILITY,
                BuildingType.DEFENSE_TOWER
            )
            for (bType in buildables) {
                val labelText = LocalizationManager.shapeDynamic(
                    "${LocalizationManager.raw(bType.nameKey)} ($${bType.cost})"
                )
                val btn = TextButton(labelText, skin, "small").apply {
                    addListener(object : ClickListener() {
                        override fun clicked(event: InputEvent?, x: Float, y: Float) {
                            if (!world.buildingManager.hasPrerequisites(bType)) {
                                showToast(LocalizationManager.t("err_missing_prereq"), isError = true)
                                return
                            }
                            if (!world.resourceManager.canAfford(bType.cost, bType.supplyCost)) {
                                showToast(LocalizationManager.t("err_insufficient_resources"), isError = true)
                                return
                            }
                            world.beginBuildingPlacement(bType)
                        }
                    })
                }
                actionPanel.add(btn).size(175f, 40f).pad(3f)
                colCount++
                if (colCount % 2 == 0) actionPanel.row()
            }
        } else if (building.type.canProduceUnits()) {
            for (specId in building.type.producibleUnitsFor(building.faction)) {
                val spec = UnitCatalog.get(specId)
                val labelText = LocalizationManager.shapeDynamic(
                    "${LocalizationManager.raw(spec.nameKey)} ($${spec.cost})"
                )
                val btn = TextButton(labelText, skin, "accent").apply {
                    addListener(object : ClickListener() {
                        override fun clicked(event: InputEvent?, x: Float, y: Float) {
                            when (world.queueUnitForSelectedBuilding(specId)) {
                                QueueResult.QUEUED -> Unit
                                QueueResult.QUEUE_FULL -> showToast(LocalizationManager.t("err_queue_full"), isError = true)
                                QueueResult.INSUFFICIENT_RESOURCES -> showToast(LocalizationManager.t("err_insufficient_resources"), isError = true)
                                QueueResult.INVALID_BUILDING -> Unit
                            }
                        }
                    })
                }
                actionPanel.add(btn).size(175f, 40f).pad(3f)
                colCount++
                if (colCount % 2 == 0) actionPanel.row()
            }

            val cancelQBtn = TextButton(LocalizationManager.t("hud_cancel_queue"), skin, "small").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        world.buildingManager.cancelLastQueuedUnit(building)
                    }
                })
            }
            actionPanel.add(cancelQBtn).size(175f, 38f).pad(3f)
            colCount++
            if (colCount % 2 == 0) actionPanel.row()
        }

        if (building.hp < building.type.maxHp) {
            val repairBtn = TextButton(LocalizationManager.t("hud_repair"), skin, "small").apply {
                addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        if (!world.buildingManager.repairBuilding(building)) {
                            showToast(LocalizationManager.t("err_insufficient_resources"), isError = true)
                        } else {
                            lastContextKey = ""
                        }
                    }
                })
            }
            actionPanel.add(repairBtn).size(175f, 38f).pad(3f)
        }
    }

    fun showToast(message: String, isError: Boolean = false) {
        toastLabel.setText(message)
        toastLabel.color = if (isError) Color(1f, 0.36f, 0.32f, 1f) else Color(0.95f, 0.88f, 0.45f, 1f)
        toastTimer = 2.6f
    }

    private fun buildPauseOverlay() {
        pauseOverlay = Table()
        pauseOverlay.setFillParent(true)
        pauseOverlay.isVisible = false

        val card = Table()
        card.background = skin.getDrawable("cardBg")
        card.pad(28f, 42f, 28f, 42f)

        val title = Label(LocalizationManager.t("hud_pause"), skin, "title")
        pausePerfLabel = Label("", skin, "small")
        val resumeBtn = TextButton(LocalizationManager.t("hud_resume"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    setPaused(false)
                }
            })
        }
        val saveBtn = TextButton(LocalizationManager.t("hud_save_match"), skin).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    onSaveMatch?.invoke()
                    showToast(LocalizationManager.t("msg_match_saved"))
                    setPaused(false)
                }
            })
        }
        val settingsBtn = TextButton(LocalizationManager.t("hud_settings"), skin).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    onOpenSettings()
                }
            })
        }
        val menuBtn = TextButton(LocalizationManager.t("hud_back_menu"), skin).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    onBackToMenu()
                }
            })
        }

        card.add(title).padBottom(8f).row()
        card.add(pausePerfLabel).padBottom(16f).row()
        card.add(resumeBtn).size(260f, 50f).padBottom(10f).row()
        card.add(saveBtn).size(260f, 48f).padBottom(10f).row()
        card.add(settingsBtn).size(260f, 48f).padBottom(10f).row()
        card.add(menuBtn).size(260f, 48f)

        pauseOverlay.add(card)
        stage.addActor(pauseOverlay)
    }

    private fun buildOutcomeOverlay() {
        outcomeOverlay = Table()
        outcomeOverlay.setFillParent(true)
        outcomeOverlay.isVisible = false

        val card = Table()
        card.background = skin.getDrawable("cardBg")
        card.pad(30f, 44f, 30f, 44f)

        outcomeTitleLabel = Label("", skin, "title")
        outcomeTitleLabel.setAlignment(Align.center)
        outcomeBodyLabel = Label("", skin, "default")
        outcomeBodyLabel.wrap = true
        outcomeBodyLabel.setAlignment(Align.center)

        val playAgainBtn = TextButton(LocalizationManager.t("hud_play_again"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    onPlayAgain()
                }
            })
        }
        val menuBtn = TextButton(LocalizationManager.t("hud_back_menu"), skin).apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    onBackToMenu()
                }
            })
        }

        card.add(outcomeTitleLabel).padBottom(12f).row()
        card.add(outcomeBodyLabel).width(420f).padBottom(22f).row()
        card.add(playAgainBtn).size(260f, 52f).padBottom(10f).row()
        card.add(menuBtn).size(260f, 48f)

        outcomeOverlay.add(card)
        stage.addActor(outcomeOverlay)
    }

    private fun buildLongPressPopup() {
        longPressPopup = Table()
        longPressPopup.background = skin.getDrawable("cardBg")
        longPressPopup.pad(10f)
        longPressPopup.isVisible = false

        val title = Label(LocalizationManager.t("hud_longpress_title"), skin, "gold")
        val moveHereBtn = TextButton(LocalizationManager.t("hud_move"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    world.unitManager.issueFormationMove(pendingLongPressWorldX, pendingLongPressWorldZ)
                    world.showMoveOrderBeacon(pendingLongPressWorldX, pendingLongPressWorldZ)
                    longPressPopup.isVisible = false
                }
            })
        }
        val attackMoveBtn = TextButton(LocalizationManager.t("hud_attack_move"), skin, "accent").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    world.unitManager.issueAttackMoveOrder(pendingLongPressWorldX, pendingLongPressWorldZ)
                    world.showAttackOrderBeacon(pendingLongPressWorldX, pendingLongPressWorldZ)
                    longPressPopup.isVisible = false
                }
            })
        }
        val patrolBtn = TextButton(LocalizationManager.t("hud_patrol"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    world.unitManager.issuePatrolOrder(pendingLongPressWorldX, pendingLongPressWorldZ)
                    world.showMoveOrderBeacon(pendingLongPressWorldX, pendingLongPressWorldZ)
                    longPressPopup.isVisible = false
                }
            })
        }
        val focusBtn = TextButton(LocalizationManager.t("hud_focus_cam"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    world.rtsCamera.focusOn(pendingLongPressWorldX, pendingLongPressWorldZ)
                    longPressPopup.isVisible = false
                }
            })
        }
        val cancelBtn = TextButton(LocalizationManager.t("hud_cancel"), skin, "small").apply {
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    longPressPopup.isVisible = false
                }
            })
        }

        longPressPopup.add(title).padBottom(6f).row()
        longPressPopup.add(moveHereBtn).size(185f, 36f).padBottom(4f).row()
        longPressPopup.add(attackMoveBtn).size(185f, 36f).padBottom(4f).row()
        longPressPopup.add(patrolBtn).size(185f, 36f).padBottom(4f).row()
        longPressPopup.add(focusBtn).size(185f, 36f).padBottom(4f).row()
        longPressPopup.add(cancelBtn).size(185f, 34f)
        longPressPopup.pack()

        stage.addActor(longPressPopup)
    }

    fun showLongPressMenu(screenX: Float, screenY: Float, worldX: Float, worldZ: Float) {
        pendingLongPressWorldX = worldX
        pendingLongPressWorldZ = worldZ
        val stageCoords = stage.screenToStageCoordinates(Vector2(screenX, screenY))
        val clampedX = stageCoords.x.coerceIn(16f, (stage.width - longPressPopup.width - 16f).coerceAtLeast(16f))
        val clampedY = stageCoords.y.coerceIn(16f, (stage.height - longPressPopup.height - 16f).coerceAtLeast(16f))
        longPressPopup.setPosition(clampedX, clampedY)
        longPressPopup.isVisible = true
    }

    fun hideLongPressMenu() {
        longPressPopup.isVisible = false
    }

    fun togglePause() {
        setPaused(!isPaused)
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused && ::pausePerfLabel.isInitialized) {
            val perf = world.getPerformanceSnapshot()
            pausePerfLabel.setText(
                "FPS: ${perf.fps}  •  Heap: ${perf.usedHeapMb}/${perf.maxHeapMb} MB  •  Units: ${perf.activeUnits}"
            )
        }
        pauseOverlay.isVisible = paused
        if (paused) longPressPopup.isVisible = false
    }

    fun consumeArmedCommand(): ArmedCommand {
        val current = armedCommand
        armedCommand = ArmedCommand.NONE
        return current
    }

    fun setSelectionDragBox(active: Boolean, x1: Float = 0f, y1: Float = 0f, x2: Float = 0f, y2: Float = 0f) {
        showDragBox = active
        if (active) {
            val minX = minOf(x1, x2)
            val minY = minOf(y1, y2)
            dragBox.set(minX, minY, kotlin.math.abs(x2 - x1), kotlin.math.abs(y2 - y1))
        }
    }

    fun update(deltaTime: Float) {
        val res = world.resourceManager
        moneyLabel.setText(LocalizationManager.shapeDynamic("${LocalizationManager.raw("hud_money")}: $${res.money}"))
        val sign = if (res.netEnergy >= 0) "+" else ""
        energyLabel.setText(
            LocalizationManager.shapeDynamic("${LocalizationManager.raw("hud_energy")}: $sign${res.netEnergy} (${res.energyProduced}/${res.energyConsumed})")
        )
        energyLabel.color = if (res.isLowPower) Color(1f, 0.35f, 0.30f, 1f) else Color.WHITE
        supplyLabel.setText(LocalizationManager.shapeDynamic("${LocalizationManager.raw("hud_supply")}: ${res.supply}"))
        lowPowerLabel.isVisible = res.isLowPower

        val radarOnline = world.fogOfWarManager.isRadarOnline
        radarStatusLabel.setText(LocalizationManager.t(if (radarOnline) "hud_radar_online" else "hud_radar_offline"))
        radarStatusLabel.color = if (radarOnline) Color(0.36f, 0.94f, 0.48f, 1f) else Color(0.95f, 0.72f, 0.28f, 1f)

        if (world.matchOutcome != MatchOutcome.ONGOING) {
            outcomeOverlay.isVisible = true
            pauseOverlay.isVisible = false
            longPressPopup.isVisible = false
            if (world.matchOutcome == MatchOutcome.VICTORY) {
                outcomeTitleLabel.setText(LocalizationManager.t("hud_victory"))
                outcomeTitleLabel.color = Color(0.35f, 0.94f, 0.45f, 1f)
                outcomeBodyLabel.setText(LocalizationManager.t("hud_victory_body"))
            } else {
                outcomeTitleLabel.setText(LocalizationManager.t("hud_defeat"))
                outcomeTitleLabel.color = Color(0.96f, 0.30f, 0.25f, 1f)
                outcomeBodyLabel.setText(LocalizationManager.t("hud_defeat_body"))
            }
        }

        if (toastTimer > 0f) {
            toastTimer = (toastTimer - deltaTime).coerceAtLeast(0f)
            if (toastTimer <= 0f) {
                val tracker = world.trainingTracker
                if (tracker != null) {
                    toastLabel.setText(LocalizationManager.t(tracker.currentStep.promptKey))
                    toastLabel.color = Color(0.45f, 0.96f, 0.56f, 1f)
                } else {
                    toastLabel.setText(LocalizationManager.t("hud_select_hint"))
                    toastLabel.color = Color.WHITE
                }
            }
        } else if (world.trainingTracker != null) {
            toastLabel.setText(LocalizationManager.t(world.trainingTracker!!.currentStep.promptKey))
            toastLabel.color = Color(0.45f, 0.96f, 0.56f, 1f)
        }

        refreshContextActionPanel()

        val selectedUnits = world.unitManager.getSelectedUnits()
        val selectedBuilding = world.buildingManager.getSelectedBuilding()

        when {
            world.pendingPlacementType != null -> {
                val pType = world.pendingPlacementType!!
                selectionTitleLabel.setText(LocalizationManager.t(pType.nameKey))
                selectionStatsLabel.setText(
                    LocalizationManager.shapeDynamic(
                        "${LocalizationManager.raw("hud_money")}: $${pType.cost}  •  " +
                            "${LocalizationManager.raw("hud_supply")}: ${pType.supplyCost}  •  " +
                            LocalizationManager.raw("hud_place_hint")
                    )
                )
            }
            selectedUnits.size == 1 -> {
                val u = selectedUnits[0]
                selectionTitleLabel.setText(LocalizationManager.t(u.spec.nameKey))
                val stats = "${LocalizationManager.raw("hud_hp")}: ${u.hp}/${u.spec.maxHp}  •  " +
                    "${LocalizationManager.raw("hud_armor")}: ${u.spec.armor}  •  " +
                    "${LocalizationManager.raw("hud_speed")}: ${u.spec.speed}"
                selectionStatsLabel.setText(LocalizationManager.shapeDynamic(stats))
            }
            selectedUnits.size > 1 -> {
                selectionTitleLabel.setText(LocalizationManager.format("hud_selected_count", selectedUnits.size))
                val avgHp = selectedUnits.sumOf { it.hp }
                val maxHp = selectedUnits.sumOf { it.spec.maxHp }
                selectionStatsLabel.setText(
                    LocalizationManager.shapeDynamic("${LocalizationManager.raw("hud_hp")}: $avgHp/$maxHp")
                )
            }
            selectedBuilding != null -> {
                selectionTitleLabel.setText(LocalizationManager.t(selectedBuilding.type.nameKey))
                val energy = selectedBuilding.type.energyDelta
                val energyStr = if (energy >= 0) "+$energy" else "$energy"
                val extra = when {
                    !selectedBuilding.isConstructed ->
                        " • " + LocalizationManager.raw("hud_constructing").format((selectedBuilding.buildProgress * 100f).toInt())
                    selectedBuilding.productionQueue.isNotEmpty() -> {
                        val pct = (selectedBuilding.productionQueue[0].progress * 100f).toInt()
                        " • " + LocalizationManager.raw("hud_queue").format(selectedBuilding.productionQueue.size, pct)
                    }
                    selectedBuilding.type.canProduceUnits() ->
                        " • " + LocalizationManager.raw("hud_rally_hint")
                    else -> ""
                }
                selectionStatsLabel.setText(
                    LocalizationManager.shapeDynamic(
                        "${LocalizationManager.raw("hud_hp")}: ${selectedBuilding.hp}/${selectedBuilding.type.maxHp}  •  " +
                            "${LocalizationManager.raw("hud_energy")}: $energyStr$extra"
                    )
                )
            }
            else -> {
                selectionTitleLabel.setText(LocalizationManager.t("hud_selected_none"))
                selectionStatsLabel.setText(LocalizationManager.t("hud_camera_hint"))
            }
        }

        stage.act(deltaTime)
    }

    fun render() {
        renderHealthAndConstructionBars()
        stage.draw()
        if (showDragBox) {
            shapeRenderer.projectionMatrix.setToOrtho2D(
                0f,
                0f,
                Gdx.graphics.width.toFloat(),
                Gdx.graphics.height.toFloat()
            )
            shapeRenderer.begin(ShapeRenderer.ShapeType.Line)
            shapeRenderer.color = Color(0.35f, 0.96f, 0.42f, 0.95f)
            shapeRenderer.rect(dragBox.x, dragBox.y, dragBox.width, dragBox.height)
            shapeRenderer.end()
        }
    }

    private fun renderHealthAndConstructionBars() {
        shapeRenderer.projectionMatrix.setToOrtho2D(
            0f,
            0f,
            Gdx.graphics.width.toFloat(),
            Gdx.graphics.height.toFloat()
        )
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)

        for (u in world.unitManager.units) {
            if (u.isDestroyed) continue
            if (!world.fogOfWarManager.isUnitVisibleToPlayer(u, world.faction.id)) continue
            if (!u.isSelected && u.hp >= u.spec.maxHp) continue
            barProj.set(u.position.x, u.position.y + 2.2f, u.position.z)
            world.rtsCamera.camera.project(barProj)
            if (barProj.z < 0f || barProj.z > 1f) continue

            val w = 38f
            val h = 5f
            val x = barProj.x - w * 0.5f
            val y = barProj.y
            val ratio = (u.hp.toFloat() / u.spec.maxHp).coerceIn(0f, 1f)

            shapeRenderer.color = Color(0.1f, 0.1f, 0.1f, 0.85f)
            shapeRenderer.rect(x - 1f, y - 1f, w + 2f, h + 2f)
            shapeRenderer.color = if (u.faction == world.faction.id) {
                Color(0.25f, 0.90f, 0.34f, 1f)
            } else {
                Color(0.95f, 0.25f, 0.20f, 1f)
            }
            shapeRenderer.rect(x, y, w * ratio, h)
        }

        for (b in world.buildingManager.buildings) {
            if (b.isDestroyed) continue
            if (!world.fogOfWarManager.isBuildingVisibleToPlayer(b, world.faction.id)) continue
            val showBar = b.isSelected || b.hp < b.type.maxHp || !b.isConstructed
            if (!showBar) continue
            barProj.set(b.position.x, b.position.y + 4.3f, b.position.z)
            world.rtsCamera.camera.project(barProj)
            if (barProj.z < 0f || barProj.z > 1f) continue

            val w = 56f
            val h = 6f
            val x = barProj.x - w * 0.5f
            val y = barProj.y
            val ratio = (b.hp.toFloat() / b.type.maxHp).coerceIn(0f, 1f)

            shapeRenderer.color = Color(0.1f, 0.1f, 0.1f, 0.85f)
            shapeRenderer.rect(x - 1f, y - 1f, w + 2f, h + 2f)
            shapeRenderer.color = if (b.faction == world.faction.id) {
                Color(0.25f, 0.90f, 0.34f, 1f)
            } else {
                Color(0.95f, 0.25f, 0.20f, 1f)
            }
            shapeRenderer.rect(x, y, w * ratio, h)

            // Construction progress bar (gold) right below HP bar
            if (!b.isConstructed) {
                shapeRenderer.color = Color(0.1f, 0.1f, 0.1f, 0.85f)
                shapeRenderer.rect(x - 1f, y - 9f, w + 2f, 6f)
                shapeRenderer.color = Color(0.96f, 0.78f, 0.24f, 1f)
                shapeRenderer.rect(x, y - 8f, w * b.buildProgress.coerceIn(0f, 1f), 4f)
            }
        }

        shapeRenderer.end()
    }

    fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
    }

    override fun dispose() {
        minimap.dispose()
        shapeRenderer.dispose()
        stage.dispose()
    }
}
