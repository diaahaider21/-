package com.alfirqah.majuwalah.game

import com.alfirqah.majuwalah.audio.SoundEffect
import com.alfirqah.majuwalah.buildings.PlacementStatus
import com.alfirqah.majuwalah.localization.LocalizationManager
import com.alfirqah.majuwalah.modes.MatchConfig
import com.alfirqah.majuwalah.save.SavedMatchState
import com.alfirqah.majuwalah.ui.ArmedCommand
import com.alfirqah.majuwalah.ui.GameHUD
import com.alfirqah.majuwalah.world.GameWorld
import com.alfirqah.majuwalah.world.MatchOutcome
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Primary playable 3D RTS screen supporting all 8 maps, 3 factions, Campaign, Skirmish, and Training Mode.
 */
class GameScreen(
    private val game: AlFirqahGame,
    val matchConfig: MatchConfig = MatchConfig(),
    savedSnapshot: SavedMatchState? = null
) : ScreenAdapter() {

    private val world = GameWorld(
        viewportWidth = Gdx.graphics.width.toFloat(),
        viewportHeight = Gdx.graphics.height.toFloat(),
        graphicsQuality = game.saveManager.currentSettings.graphicsQuality,
        matchConfig = matchConfig,
        onCampaignVictory = { nextMission -> game.saveManager.unlockCampaignMission(nextMission) },
        onSoundEvent = { sfx -> game.audioManager.play(sfx) }
    )

    val hud = GameHUD(
        world = world,
        theme = game.theme,
        onOpenSettings = { game.openSettings(returnToGame = true) },
        onPlayAgain = { game.launchMatch(matchConfig) },
        onBackToMenu = { game.exitGameToMenu() },
        onSaveMatch = {
            game.saveManager.saveMatch(world.exportSnapshot())
            game.audioManager.play(SoundEffect.UI_CLICK)
        }
    )

    private val inputMultiplexer = InputMultiplexer()
    private val scratchHit = Vector3()
    private val scratchProj = Vector3()

    // Drag-selection & mouse state
    private var isPrimaryDragging = false
    private var isRightPanning = false
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var lastPointerX = 0f
    private var lastPointerY = 0f

    // Two-finger gesture state
    private var lastPinchDist = 0f
    private var lastTwoFingerMidX = 0f
    private var lastTwoFingerMidY = 0f
    private var lastTwoFingerAngle = 0f
    private var twoFingerActive = false

    init {
        if (savedSnapshot != null) {
            world.restoreFromSnapshot(savedSnapshot)
        }
        applySettings()
        setupInput()
    }

    fun applySettings() {
        val s = game.saveManager.currentSettings
        world.rtsCamera.speedMultiplier = s.cameraPanSpeed
        world.configureLighting(s.graphicsQuality)
        game.audioManager.setMasterVolume(s.masterVolume)
        hud.rebuildLayout()
    }

    private fun setupInput() {
        val gestureDetector = GestureDetector(object : GestureDetector.GestureAdapter() {
            override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
                if (hud.isPaused || world.matchOutcome != MatchOutcome.ONGOING) return false
                hud.hideLongPressMenu()

                if (world.pendingPlacementType != null) {
                    if (button == Input.Buttons.RIGHT) {
                        world.cancelBuildingPlacement()
                        return true
                    }
                    attemptPlaceBuildingAtScreen(x, y)
                    return true
                }

                if (button == Input.Buttons.RIGHT) {
                    handleRightClickOrAttack(x, y)
                    return true
                }
                handlePrimaryTap(x, y, tapCount = count)
                return true
            }

            override fun longPress(x: Float, y: Float): Boolean {
                if (hud.isPaused || world.pendingPlacementType != null) return false
                val ray = world.rtsCamera.getPickRay(x, y)
                val hit = Vector3()
                if (world.terrainManager.raycastTerrain(ray, hit)) {
                    isPrimaryDragging = false
                    hud.setSelectionDragBox(false)
                    hud.showLongPressMenu(x, y, hit.x, hit.z)
                    return true
                }
                return false
            }
        })

        val tacticalInput = object : InputAdapter() {
            override fun mouseMoved(screenX: Int, screenY: Int): Boolean {
                if (world.pendingPlacementType != null && !hud.isPaused) {
                    updatePlacementPreviewFromScreen(screenX.toFloat(), screenY.toFloat())
                }
                return false
            }

            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (hud.isPaused) return false

                if (button == Input.Buttons.RIGHT) {
                    if (world.pendingPlacementType != null) {
                        world.cancelBuildingPlacement()
                        return true
                    }
                    isRightPanning = true
                    lastPointerX = screenX.toFloat()
                    lastPointerY = screenY.toFloat()
                    return true
                }

                if (Gdx.input.isTouched(0) && Gdx.input.isTouched(1)) {
                    twoFingerActive = true
                    isPrimaryDragging = false
                    hud.setSelectionDragBox(false)
                    captureTwoFingerBaseline()
                    return true
                }

                if (world.pendingPlacementType != null) {
                    updatePlacementPreviewFromScreen(screenX.toFloat(), screenY.toFloat())
                    return false
                }

                if (button == Input.Buttons.LEFT || pointer == 0) {
                    dragStartX = screenX.toFloat()
                    dragStartY = screenY.toFloat()
                    lastPointerX = screenX.toFloat()
                    lastPointerY = screenY.toFloat()
                    isPrimaryDragging = true
                }
                return false
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                if (hud.isPaused) return false

                if (isRightPanning) {
                    val dx = screenX - lastPointerX
                    val dy = screenY - lastPointerY
                    world.rtsCamera.panByScreenDelta(dx, dy)
                    lastPointerX = screenX.toFloat()
                    lastPointerY = screenY.toFloat()
                    return true
                }

                if (Gdx.input.isTouched(0) && Gdx.input.isTouched(1)) {
                    handleTwoFingerCameraGesture()
                    return true
                }

                if (world.pendingPlacementType != null) {
                    updatePlacementPreviewFromScreen(screenX.toFloat(), screenY.toFloat())
                    return true
                }

                if (isPrimaryDragging && !twoFingerActive) {
                    if (hud.isCameraPanDragMode) {
                        val dx = screenX - lastPointerX
                        val dy = screenY - lastPointerY
                        world.rtsCamera.panByScreenDelta(dx, dy)
                        lastPointerX = screenX.toFloat()
                        lastPointerY = screenY.toFloat()
                        return true
                    }

                    val dist = hypot(screenX - dragStartX, screenY - dragStartY)
                    if (dist > 18f) {
                        val h = Gdx.graphics.height.toFloat()
                        hud.setSelectionDragBox(
                            active = true,
                            x1 = dragStartX,
                            y1 = h - dragStartY,
                            x2 = screenX.toFloat(),
                            y2 = h - screenY.toFloat()
                        )
                    }
                }
                return false
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (button == Input.Buttons.RIGHT) {
                    val moved = hypot(screenX - lastPointerX, screenY - lastPointerY)
                    isRightPanning = false
                    if (moved < 6f) {
                        handleRightClickOrAttack(screenX.toFloat(), screenY.toFloat())
                    }
                    return true
                }

                if (twoFingerActive && (!Gdx.input.isTouched(0) || !Gdx.input.isTouched(1))) {
                    twoFingerActive = false
                    return true
                }

                if (isPrimaryDragging) {
                    isPrimaryDragging = false
                    val dist = hypot(screenX - dragStartX, screenY - dragStartY)
                    hud.setSelectionDragBox(false)
                    if (!hud.isCameraPanDragMode && world.pendingPlacementType == null && dist > 18f) {
                        selectUnitsInDragRect(dragStartX, dragStartY, screenX.toFloat(), screenY.toFloat())
                        return true
                    }
                }
                return false
            }

            override fun scrolled(amountX: Float, amountY: Float): Boolean {
                world.rtsCamera.zoomBy(amountY * 4.5f)
                return true
            }

            override fun keyDown(keycode: Int): Boolean {
                if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
                    if (world.pendingPlacementType != null) {
                        world.cancelBuildingPlacement()
                    } else {
                        hud.togglePause()
                    }
                    return true
                }
                return false
            }
        }

        inputMultiplexer.clear()
        inputMultiplexer.addProcessor(hud.stage)
        inputMultiplexer.addProcessor(gestureDetector)
        inputMultiplexer.addProcessor(tacticalInput)
    }

    private fun updatePlacementPreviewFromScreen(screenX: Float, screenY: Float) {
        val ray = world.rtsCamera.getPickRay(screenX, screenY)
        if (world.terrainManager.raycastTerrain(ray, scratchHit)) {
            world.updatePlacementPreviewAt(scratchHit.x, scratchHit.z)
        }
    }

    private fun attemptPlaceBuildingAtScreen(screenX: Float, screenY: Float) {
        val ray = world.rtsCamera.getPickRay(screenX, screenY)
        if (!world.terrainManager.raycastTerrain(ray, scratchHit)) return

        val (status, building) = world.confirmBuildingPlacementAt(scratchHit.x, scratchHit.z)
        when (status) {
            PlacementStatus.VALID -> {
                game.audioManager.play(SoundEffect.UI_CLICK)
                hud.showToast(LocalizationManager.t("msg_building_placed"))
                if (building != null) {
                    world.unitManager.clearSelection()
                    world.buildingManager.clearSelection()
                    building.isSelected = true
                }
            }
            PlacementStatus.INSUFFICIENT_RESOURCES -> hud.showToast(LocalizationManager.t("err_insufficient_resources"), isError = true)
            PlacementStatus.MISSING_PREREQUISITE -> hud.showToast(LocalizationManager.t("err_missing_prereq"), isError = true)
            PlacementStatus.BLOCKED_TERRAIN -> hud.showToast(LocalizationManager.t("err_blocked_terrain"), isError = true)
            PlacementStatus.OVERLAPS_BUILDING,
            PlacementStatus.OVERLAPS_UNIT -> hud.showToast(LocalizationManager.t("err_overlaps"), isError = true)
        }
    }

    private fun captureTwoFingerBaseline() {
        val x0 = Gdx.input.getX(0).toFloat()
        val y0 = Gdx.input.getY(0).toFloat()
        val x1 = Gdx.input.getX(1).toFloat()
        val y1 = Gdx.input.getY(1).toFloat()
        lastPinchDist = hypot(x1 - x0, y1 - y0)
        lastTwoFingerMidX = (x0 + x1) * 0.5f
        lastTwoFingerMidY = (y0 + y1) * 0.5f
        lastTwoFingerAngle = atan2(y1 - y0, x1 - x0)
    }

    private fun handleTwoFingerCameraGesture() {
        val x0 = Gdx.input.getX(0).toFloat()
        val y0 = Gdx.input.getY(0).toFloat()
        val x1 = Gdx.input.getX(1).toFloat()
        val y1 = Gdx.input.getY(1).toFloat()

        if (!twoFingerActive) {
            twoFingerActive = true
            captureTwoFingerBaseline()
            return
        }

        val midX = (x0 + x1) * 0.5f
        val midY = (y0 + y1) * 0.5f
        val dist = hypot(x1 - x0, y1 - y0)
        val angle = atan2(y1 - y0, x1 - x0)

        world.rtsCamera.panByScreenDelta(midX - lastTwoFingerMidX, midY - lastTwoFingerMidY)
        world.rtsCamera.zoomBy((lastPinchDist - dist) * 0.09f)

        var angleDelta = angle - lastTwoFingerAngle
        while (angleDelta > Math.PI) angleDelta -= (2.0 * Math.PI).toFloat()
        while (angleDelta < -Math.PI) angleDelta += (2.0 * Math.PI).toFloat()
        if (abs(angleDelta) > 0.01f) {
            world.rtsCamera.rotateBy(angleDelta * MathUtils.radiansToDegrees * 0.7f)
        }

        lastPinchDist = dist
        lastTwoFingerMidX = midX
        lastTwoFingerMidY = midY
        lastTwoFingerAngle = angle
    }

    private fun handlePrimaryTap(screenX: Float, screenY: Float, tapCount: Int) {
        val ray = world.rtsCamera.getPickRay(screenX, screenY)
        val armed = hud.consumeArmedCommand()

        if (armed != ArmedCommand.NONE) {
            when (armed) {
                ArmedCommand.MOVE -> issueMoveAtScreen(screenX, screenY)
                ArmedCommand.ATTACK -> handleAttackOrderAtScreen(screenX, screenY)
                ArmedCommand.PATROL -> issuePatrolAtScreen(screenX, screenY)
                ArmedCommand.NONE -> Unit
            }
            return
        }

        val pickedUnit = world.unitManager.pickUnit(ray) { u ->
            world.fogOfWarManager.isUnitVisibleToPlayer(u, world.faction.id)
        }
        if (pickedUnit != null) {
            if (pickedUnit.faction != world.faction.id && world.unitManager.getSelectedFriendlyUnits().isNotEmpty()) {
                world.unitManager.issueAttackUnitOrder(pickedUnit)
                world.showAttackOrderBeacon(pickedUnit.position.x, pickedUnit.position.z)
                game.audioManager.play(SoundEffect.ORDER_ACK)
            } else {
                world.buildingManager.clearSelection()
                if (tapCount >= 2 && pickedUnit.faction == world.faction.id) {
                    world.unitManager.selectAllFriendlyOfType(pickedUnit.spec.id)
                } else {
                    world.unitManager.clearSelection()
                    pickedUnit.isSelected = true
                }
                if (pickedUnit.faction == world.faction.id) {
                    game.audioManager.play(SoundEffect.UNIT_SELECT)
                }
            }
            return
        }

        val pickedBuilding = world.buildingManager.pickBuilding(ray) { b ->
            world.fogOfWarManager.isBuildingVisibleToPlayer(b, world.faction.id)
        }
        if (pickedBuilding != null) {
            if (pickedBuilding.faction != world.faction.id && world.unitManager.getSelectedFriendlyUnits().isNotEmpty()) {
                world.unitManager.issueAttackBuildingOrder(pickedBuilding)
                world.showAttackOrderBeacon(pickedBuilding.position.x, pickedBuilding.position.z)
                game.audioManager.play(SoundEffect.ORDER_ACK)
            } else {
                world.unitManager.clearSelection()
                world.buildingManager.clearSelection()
                pickedBuilding.isSelected = true
                game.audioManager.play(SoundEffect.UI_CLICK)
            }
            return
        }

        // If a friendly Barracks or War Factory is selected, tapping terrain sets its Rally Point
        val selectedBuilding = world.buildingManager.getSelectedBuilding()
        if (selectedBuilding != null &&
            selectedBuilding.faction == world.faction.id &&
            selectedBuilding.type.canProduceUnits()
        ) {
            if (world.terrainManager.raycastTerrain(ray, scratchHit)) {
                selectedBuilding.setRallyPoint(scratchHit.x, scratchHit.z)
                hud.showToast(LocalizationManager.t("msg_rally_updated"))
                game.audioManager.play(SoundEffect.ORDER_ACK)
                return
            }
        }

        // Tapping ground while friendly units are selected issues formation A* move
        if (world.unitManager.getSelectedFriendlyUnits().isNotEmpty()) {
            issueMoveAtScreen(screenX, screenY)
        } else {
            world.buildingManager.clearSelection()
            world.unitManager.clearSelection()
        }
    }

    private fun handleRightClickOrAttack(screenX: Float, screenY: Float) {
        val selectedBuilding = world.buildingManager.getSelectedBuilding()
        if (selectedBuilding != null &&
            selectedBuilding.faction == world.faction.id &&
            selectedBuilding.type.canProduceUnits()
        ) {
            val ray = world.rtsCamera.getPickRay(screenX, screenY)
            if (world.terrainManager.raycastTerrain(ray, scratchHit)) {
                selectedBuilding.setRallyPoint(scratchHit.x, scratchHit.z)
                hud.showToast(LocalizationManager.t("msg_rally_updated"))
                game.audioManager.play(SoundEffect.ORDER_ACK)
                return
            }
        }

        if (world.unitManager.getSelectedFriendlyUnits().isEmpty()) return
        handleAttackOrderAtScreen(screenX, screenY, moveIfTerrain = true)
    }

    private fun handleAttackOrderAtScreen(screenX: Float, screenY: Float, moveIfTerrain: Boolean = false) {
        val ray = world.rtsCamera.getPickRay(screenX, screenY)
        val pickedUnit = world.unitManager.pickUnit(ray) { u ->
            world.fogOfWarManager.isUnitVisibleToPlayer(u, world.faction.id)
        }
        if (pickedUnit != null && pickedUnit.faction != world.faction.id) {
            world.unitManager.issueAttackUnitOrder(pickedUnit)
            world.showAttackOrderBeacon(pickedUnit.position.x, pickedUnit.position.z)
            game.audioManager.play(SoundEffect.ORDER_ACK)
            return
        }

        val pickedBuilding = world.buildingManager.pickBuilding(ray) { b ->
            world.fogOfWarManager.isBuildingVisibleToPlayer(b, world.faction.id)
        }
        if (pickedBuilding != null && pickedBuilding.faction != world.faction.id) {
            world.unitManager.issueAttackBuildingOrder(pickedBuilding)
            world.showAttackOrderBeacon(pickedBuilding.position.x, pickedBuilding.position.z)
            game.audioManager.play(SoundEffect.ORDER_ACK)
            return
        }

        if (world.terrainManager.raycastTerrain(ray, scratchHit)) {
            if (moveIfTerrain) {
                world.unitManager.issueFormationMove(scratchHit.x, scratchHit.z)
                world.showMoveOrderBeacon(scratchHit.x, scratchHit.z)
            } else {
                world.unitManager.issueAttackMoveOrder(scratchHit.x, scratchHit.z)
                world.showAttackOrderBeacon(scratchHit.x, scratchHit.z)
            }
            game.audioManager.play(SoundEffect.ORDER_ACK)
        }
    }

    private fun issueMoveAtScreen(screenX: Float, screenY: Float) {
        val ray = world.rtsCamera.getPickRay(screenX, screenY)
        if (world.terrainManager.raycastTerrain(ray, scratchHit)) {
            world.unitManager.issueFormationMove(scratchHit.x, scratchHit.z)
            world.showMoveOrderBeacon(scratchHit.x, scratchHit.z)
            game.audioManager.play(SoundEffect.ORDER_ACK)
        }
    }

    private fun issuePatrolAtScreen(screenX: Float, screenY: Float) {
        val ray = world.rtsCamera.getPickRay(screenX, screenY)
        if (world.terrainManager.raycastTerrain(ray, scratchHit)) {
            world.unitManager.issuePatrolOrder(scratchHit.x, scratchHit.z)
            world.showMoveOrderBeacon(scratchHit.x, scratchHit.z)
            game.audioManager.play(SoundEffect.ORDER_ACK)
        }
    }

    private fun selectUnitsInDragRect(x1: Float, y1: Float, x2: Float, y2: Float) {
        val minX = minOf(x1, x2)
        val maxX = maxOf(x1, x2)
        val minY = minOf(y1, y2)
        val maxY = maxOf(y1, y2)
        val screenHeight = Gdx.graphics.height.toFloat()

        world.buildingManager.clearSelection()
        world.unitManager.selectInScreenRect(minX, minY, maxX, maxY) { worldPos ->
            scratchProj.set(worldPos)
            world.rtsCamera.camera.project(scratchProj)
            if (scratchProj.z < 0f || scratchProj.z > 1f) null
            else Vector2(scratchProj.x, screenHeight - scratchProj.y)
        }
        if (world.unitManager.getSelectedFriendlyUnits().isNotEmpty()) {
            game.audioManager.play(SoundEffect.UNIT_SELECT)
        }
    }

    override fun show() {
        Gdx.input.inputProcessor = inputMultiplexer
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
    }

    override fun render(delta: Float) {
        val dt = delta.coerceAtMost(0.05f)
        world.update(dt, hud.isPaused)
        hud.update(dt)

        Gdx.gl.glViewport(0, 0, Gdx.graphics.width, Gdx.graphics.height)
        Gdx.gl.glClearColor(0.84f, 0.76f, 0.61f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)

        world.render()
        hud.render()
    }

    override fun resize(width: Int, height: Int) {
        world.resize(width, height)
        hud.resize(width, height)
    }

    override fun dispose() {
        hud.dispose()
        world.dispose()
    }
}
