package com.alfirqah.majuwalah.world

import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.buildings.MilitaryBuilding
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.units.MilitaryUnit
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.floor

enum class FogState(val level: Int) {
    UNEXPLORED(0),
    EXPLORED(1),
    VISIBLE(2)
}

/**
 * Grid-based Fog of War and Radar detection manager.
 * Maintains Unexplored/Explored/Visible state per cell, renders a smooth terrain-hugging 3D shroud,
 * and controls enemy visibility across both the 3D scene and Minimap.
 */
class FogOfWarManager(
    private val terrain: TerrainManager,
    val cols: Int = 70,
    val rows: Int = 70
) : Disposable {

    private val width = terrain.map.width
    private val depth = terrain.map.depth
    private val halfW = width * 0.5f
    private val halfD = depth * 0.5f
    private val cellSizeX = width / cols
    private val cellSizeZ = depth / rows

    private val states = Array(rows) { Array(cols) { FogState.UNEXPLORED } }

    var isRadarOnline: Boolean = false
        private set

    private val fogPixmap = Pixmap(cols, rows, Pixmap.Format.RGBA8888)
    private val fogTexture = Texture(fogPixmap).apply {
        setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge)
    }

    private val fogModel: Model
    private val fogInstance: ModelInstance
    private var updateTimer = 0f
    private var refreshIntervalSeconds = 0.16f

    init {
        fogModel = buildTerrainHuggingFogModel()
        fogInstance = ModelInstance(fogModel)
        syncFogTexture()
    }

    private fun buildTerrainHuggingFogModel(): Model {
        val meshCols = 35
        val meshRows = 35
        val stepX = width / meshCols
        val stepZ = depth / meshRows

        val builder = ModelBuilder()
        builder.begin()
        val material = Material(
            TextureAttribute.createDiffuse(fogTexture),
            BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA),
            DepthTestAttribute(GL20.GL_LEQUAL, false)
        )
        val part = builder.part(
            "fog_shroud",
            GL20.GL_TRIANGLES,
            (Usage.Position or Usage.TextureCoordinates).toLong(),
            material
        )

        val indices = Array(meshRows + 1) { ShortArray(meshCols + 1) }
        for (rz in 0..meshRows) {
            val z = -halfD + rz * stepZ
            val v = rz.toFloat() / meshRows
            for (cx in 0..meshCols) {
                val x = -halfW + cx * stepX
                val u = cx.toFloat() / meshCols
                val y = terrain.getHeightAt(x, z) + 0.16f
                indices[rz][cx] = part.vertex(Vector3(x, y, z), null, null, Vector2(u, v))
            }
        }

        for (rz in 0 until meshRows) {
            for (cx in 0 until meshCols) {
                val i00 = indices[rz][cx]
                val i10 = indices[rz][cx + 1]
                val i01 = indices[rz + 1][cx]
                val i11 = indices[rz + 1][cx + 1]
                part.triangle(i00, i01, i11)
                part.triangle(i00, i11, i10)
            }
        }

        return builder.end()
    }

    fun setRefreshInterval(seconds: Float) {
        refreshIntervalSeconds = seconds.coerceIn(0.08f, 0.5f)
    }

    fun update(
        deltaTime: Float,
        playerFaction: FactionId,
        units: List<MilitaryUnit>,
        buildings: List<MilitaryBuilding>,
        isLowPower: Boolean
    ) {
        updateTimer -= deltaTime
        if (updateTimer > 0f) return
        updateTimer = refreshIntervalSeconds
        recomputeVisibility(playerFaction, units, buildings, isLowPower)
    }

    fun recomputeVisibility(
        playerFaction: FactionId,
        units: List<MilitaryUnit>,
        buildings: List<MilitaryBuilding>,
        isLowPower: Boolean
    ) {
        // Demote previously VISIBLE cells to EXPLORED
        for (rz in 0 until rows) {
            for (cx in 0 until cols) {
                if (states[rz][cx] == FogState.VISIBLE) {
                    states[rz][cx] = FogState.EXPLORED
                }
            }
        }

        isRadarOnline = !isLowPower && buildings.any {
            !it.isDestroyed && it.isConstructed && it.faction == playerFaction && it.type == BuildingType.RADAR_STATION
        }

        for (u in units) {
            if (u.isDestroyed || u.faction != playerFaction) continue
            revealCircle(u.position.x, u.position.z, u.spec.visionRange)
        }

        for (b in buildings) {
            if (b.isDestroyed || b.faction != playerFaction) continue
            val radius = when {
                b.type == BuildingType.RADAR_STATION && b.isConstructed && !isLowPower -> 44f
                b.type == BuildingType.COMMAND_CENTER -> 24f
                else -> 18f
            }
            revealCircle(b.position.x, b.position.z, radius)
        }

        syncFogTexture()
    }

    private fun revealCircle(worldX: Float, worldZ: Float, radius: Float) {
        val r2 = radius * radius
        val minCx = floor((worldX - radius + halfW) / cellSizeX).toInt().coerceIn(0, cols - 1)
        val maxCx = floor((worldX + radius + halfW) / cellSizeX).toInt().coerceIn(0, cols - 1)
        val minRz = floor((worldZ - radius + halfD) / cellSizeZ).toInt().coerceIn(0, rows - 1)
        val maxRz = floor((worldZ + radius + halfD) / cellSizeZ).toInt().coerceIn(0, rows - 1)

        for (rz in minRz..maxRz) {
            val wz = -halfD + (rz + 0.5f) * cellSizeZ
            val dz = wz - worldZ
            for (cx in minCx..maxCx) {
                val wx = -halfW + (cx + 0.5f) * cellSizeX
                val dx = wx - worldX
                if (dx * dx + dz * dz <= r2) {
                    states[rz][cx] = FogState.VISIBLE
                }
            }
        }
    }

    private fun syncFogTexture() {
        fogPixmap.setColor(0f, 0f, 0f, 0f)
        fogPixmap.fill()
        for (rz in 0 until rows) {
            for (cx in 0 until cols) {
                val alpha = when (states[rz][cx]) {
                    FogState.UNEXPLORED -> 0.84f
                    FogState.EXPLORED -> 0.44f
                    FogState.VISIBLE -> 0.0f
                }
                if (alpha > 0f) {
                    fogPixmap.setColor(0.05f, 0.05f, 0.07f, alpha)
                    fogPixmap.drawPixel(cx, rz)
                }
            }
        }
        fogTexture.draw(fogPixmap, 0, 0)
    }

    fun getStateAt(worldX: Float, worldZ: Float): FogState {
        val cx = floor((worldX + halfW) / cellSizeX).toInt().coerceIn(0, cols - 1)
        val rz = floor((worldZ + halfD) / cellSizeZ).toInt().coerceIn(0, rows - 1)
        return states[rz][cx]
    }

    fun getStateAtCell(cx: Int, rz: Int): FogState {
        if (cx !in 0 until cols || rz !in 0 until rows) return FogState.UNEXPLORED
        return states[rz][cx]
    }

    fun isWorldVisible(worldX: Float, worldZ: Float): Boolean {
        return getStateAt(worldX, worldZ) == FogState.VISIBLE
    }

    fun isWorldExplored(worldX: Float, worldZ: Float): Boolean {
        return getStateAt(worldX, worldZ) != FogState.UNEXPLORED
    }

    fun isUnitVisibleToPlayer(unit: MilitaryUnit, playerFaction: FactionId): Boolean {
        if (unit.faction == playerFaction) return true
        return isWorldVisible(unit.position.x, unit.position.z)
    }

    fun isBuildingVisibleToPlayer(building: MilitaryBuilding, playerFaction: FactionId): Boolean {
        if (building.faction == playerFaction) return true
        return isWorldExplored(building.position.x, building.position.z)
    }

    fun render(modelBatch: ModelBatch) {
        modelBatch.render(fogInstance)
    }

    override fun dispose() {
        fogModel.dispose()
        fogTexture.dispose()
        fogPixmap.dispose()
    }
}
