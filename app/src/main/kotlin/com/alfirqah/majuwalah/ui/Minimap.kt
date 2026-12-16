package com.alfirqah.majuwalah.ui

import com.alfirqah.majuwalah.world.FogState
import com.alfirqah.majuwalah.world.GameWorld
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.utils.Disposable
import kotlin.math.abs

/**
 * Interactive tactical Minimap & Radar widget displaying Fog of War shroud,
 * visible terrain & resource zones, detected units/buildings, Radar Sweep animation,
 * and camera focus jump.
 */
class Minimap(private val world: GameWorld) : Actor(), Disposable {

    private val pixelTex: Texture
    private var radarSweepNorm = 0f

    init {
        val pm = Pixmap(1, 1, Pixmap.Format.RGBA8888)
        pm.setColor(Color.WHITE)
        pm.fill()
        pixelTex = Texture(pm)
        pm.dispose()

        addListener(object : InputListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                jumpCamera(x, y)
                return true
            }

            override fun touchDragged(event: InputEvent?, x: Float, y: Float, pointer: Int) {
                jumpCamera(x, y)
            }
        })
    }

    override fun act(delta: Float) {
        super.act(delta)
        if (world.fogOfWarManager.isRadarOnline) {
            radarSweepNorm = (radarSweepNorm + delta * 0.42f) % 1f
        }
    }

    private fun jumpCamera(localX: Float, localY: Float) {
        if (width <= 0f || height <= 0f) return
        val nx = (localX / width).coerceIn(0f, 1f)
        val nz = 1f - (localY / height).coerceIn(0f, 1f)
        val worldX = (nx - 0.5f) * world.mapDefinition.width
        val worldZ = (nz - 0.5f) * world.mapDefinition.depth
        world.rtsCamera.focusOn(worldX, worldZ)
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val fog = world.fogOfWarManager
        val radarOn = fog.isRadarOnline

        // Sand tactical backdrop
        batch.setColor(0.28f, 0.24f, 0.16f, 0.96f * parentAlpha)
        batch.draw(pixelTex, x, y, width, height)

        // Resource zones (shown once area explored or radar active)
        batch.setColor(0.88f, 0.72f, 0.24f, 0.85f * parentAlpha)
        for (zone in world.mapDefinition.resourceZones) {
            if (!radarOn && !fog.isWorldExplored(zone.x, zone.z)) continue
            val norm = world.terrainManager.getNormalizedPosition(zone.x, zone.z)
            val px = x + norm.x * width
            val py = y + (1f - norm.y) * height
            batch.draw(pixelTex, px - 3f, py - 3f, 6f, 6f)
        }

        // Military Base & Detected Hostile Buildings
        for (b in world.buildingManager.buildings) {
            if (b.isDestroyed) continue
            if (!fog.isBuildingVisibleToPlayer(b, world.faction.id)) continue
            val norm = world.terrainManager.getNormalizedPosition(b.position.x, b.position.z)
            val px = x + norm.x * width
            val py = y + (1f - norm.y) * height
            if (b.faction == world.faction.id) {
                batch.setColor(0.32f, 0.82f, 0.36f, 0.98f * parentAlpha)
            } else {
                batch.setColor(0.94f, 0.25f, 0.22f, 0.98f * parentAlpha)
            }
            batch.draw(pixelTex, px - 3f, py - 3f, 6f, 6f)
        }

        // Friendly & Detected Hostile Units (Radar detects units near sweep line or visible fog)
        for (u in world.unitManager.units) {
            if (u.isDestroyed) continue
            val norm = world.terrainManager.getNormalizedPosition(u.position.x, u.position.z)
            val inRadarSweep = radarOn && abs(norm.x - radarSweepNorm) < 0.08f
            val visible = fog.isUnitVisibleToPlayer(u, world.faction.id) || inRadarSweep
            if (!visible) continue

            val px = x + norm.x * width
            val py = y + (1f - norm.y) * height
            when {
                u.faction != world.faction.id -> batch.setColor(0.98f, 0.28f, 0.22f, 0.98f * parentAlpha)
                u.isSelected -> batch.setColor(0.96f, 0.96f, 0.35f, 1f * parentAlpha)
                else -> batch.setColor(0.45f, 0.96f, 0.50f, 0.96f * parentAlpha)
            }
            val size = if (u.spec.radius > 1.2f) 5f else 3.5f
            batch.draw(pixelTex, px - size * 0.5f, py - size * 0.5f, size, size)
        }

        // Fog of War overlay cells (35x35 downsampled view matching terrain orientation)
        val step = 2
        val cellsX = fog.cols / step
        val cellsZ = fog.rows / step
        val cw = width / cellsX
        val ch = height / cellsZ
        for (rzStep in 0 until cellsZ) {
            val rz = rzStep * step
            val py = y + height - (rzStep + 1) * ch
            for (cxStep in 0 until cellsX) {
                val cx = cxStep * step
                val state = fog.getStateAtCell(cx, rz)
                if (state == FogState.VISIBLE) continue
                val alpha = if (state == FogState.UNEXPLORED) 0.85f else 0.42f
                batch.setColor(0.04f, 0.05f, 0.06f, alpha * parentAlpha)
                batch.draw(pixelTex, x + cxStep * cw, py, cw + 0.4f, ch + 0.4f)
            }
        }

        // Animated Radar Sweep bar when Radar Station is constructed and powered
        if (radarOn) {
            val sweepX = x + radarSweepNorm * width
            batch.setColor(0.24f, 0.92f, 0.45f, 0.48f * parentAlpha)
            batch.draw(pixelTex, (sweepX - 5f).coerceAtLeast(x), y, 5f, height)
            batch.setColor(0.45f, 1f, 0.62f, 0.88f * parentAlpha)
            batch.draw(pixelTex, sweepX, y, 1.5f, height)
        }

        // Border frame
        val borderColor = if (radarOn) Color(0.32f, 0.88f, 0.45f, 0.95f * parentAlpha) else Color(0.75f, 0.61f, 0.28f, 0.95f * parentAlpha)
        batch.setColor(borderColor)
        batch.draw(pixelTex, x, y, width, 2f)
        batch.draw(pixelTex, x, y + height - 2f, width, 2f)
        batch.draw(pixelTex, x, y, 2f, height)
        batch.draw(pixelTex, x + width - 2f, y, 2f, height)

        // Camera Focus Indicator
        val camNorm = world.terrainManager.getNormalizedPosition(
            world.rtsCamera.focusTarget.x,
            world.rtsCamera.focusTarget.z
        )
        val cx = x + camNorm.x * width
        val cy = y + (1f - camNorm.y) * height
        batch.setColor(1f, 1f, 1f, 0.88f * parentAlpha)
        batch.draw(pixelTex, cx - 12f, cy - 9f, 24f, 1.5f)
        batch.draw(pixelTex, cx - 12f, cy + 9f, 24f, 1.5f)
        batch.draw(pixelTex, cx - 12f, cy - 9f, 1.5f, 18f)
        batch.draw(pixelTex, cx + 12f, cy - 9f, 1.5f, 18f)
        batch.setColor(Color.WHITE)
    }

    override fun dispose() {
        pixelTex.dispose()
    }
}
