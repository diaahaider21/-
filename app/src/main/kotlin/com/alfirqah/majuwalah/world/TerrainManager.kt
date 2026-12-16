package com.alfirqah.majuwalah.world

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.Ray
import com.badlogic.gdx.utils.Disposable
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates and manages the 3D Desert Conflict terrain mesh, elevation queries,
 * tactical highway, rocky ridges, and terrain raycasting.
 */
class TerrainManager(val map: MapDefinition) : Disposable {

    private val cols = map.gridResolution
    private val rows = map.gridResolution
    private val halfW = map.width * 0.5f
    private val halfD = map.depth * 0.5f
    private val stepX = map.width / cols
    private val stepZ = map.depth / rows

    private val heights = Array(rows + 1) { FloatArray(cols + 1) }
    private val roadFactor = Array(rows + 1) { FloatArray(cols + 1) }

    val terrainModel: Model
    val terrainInstance: ModelInstance
    private val propModels = mutableListOf<Model>()
    val propInstances = mutableListOf<ModelInstance>()

    init {
        generateHeightField()
        terrainModel = buildTerrainModel()
        terrainInstance = ModelInstance(terrainModel)
        buildDesertProps()
    }

    private fun generateHeightField() {
        for (rz in 0..rows) {
            val worldZ = -halfD + rz * stepZ
            for (cx in 0..cols) {
                val worldX = -halfW + cx * stepX

                // Rolling desert dunes via multi-frequency harmonic waves
                var h = 0.75f * sin(worldX * 0.08f + worldZ * 0.04f) +
                    0.45f * cos(worldZ * 0.11f - worldX * 0.05f) +
                    0.25f * sin((worldX + worldZ) * 0.17f)

                // Rocky ridges & choke points
                for (ridge in map.ridges) {
                    val dx = (worldX - ridge.x) / ridge.radiusX
                    val dz = (worldZ - ridge.z) / ridge.radiusZ
                    val d2 = dx * dx + dz * dz
                    if (d2 < 3.5f) {
                        h += ridge.height * exp(-d2 * 1.4f)
                    }
                }

                // Flatten player and enemy base plateaus smoothly
                h = blendPlateau(h, worldX, worldZ, map.basePlateau)
                h = blendPlateau(h, worldX, worldZ, map.enemyOutpostPlateau)

                // River Crossing central river depression (bridges along roads remain elevated)
                val roadMask = computeRoadMask(worldX, worldZ)
                roadFactor[rz][cx] = roadMask
                if (map.biome == MapBiome.RIVER && roadMask < 0.25f) {
                    val riverDist = kotlin.math.abs(worldX + worldZ * 0.45f)
                    if (riverDist < 7.5f) {
                        val depthFactor = (1f - riverDist / 7.5f).coerceIn(0f, 1f)
                        h = MathUtils.lerp(h, -1.1f, depthFactor)
                    }
                }

                // Flatten central supply highway corridor
                if (roadMask > 0.01f) {
                    h = MathUtils.lerp(h, 0.35f, roadMask)
                }

                heights[rz][cx] = h
            }
        }
    }

    private fun blendPlateau(currentH: Float, x: Float, z: Float, plateau: MapPlateau): Float {
        val dist = hypot(x - plateau.centerX, z - plateau.centerZ)
        if (dist <= plateau.radius * 0.75f) {
            return plateau.elevation
        }
        if (dist < plateau.radius) {
            val t = (dist - plateau.radius * 0.75f) / (plateau.radius * 0.25f)
            return MathUtils.lerp(plateau.elevation, currentH, t)
        }
        return currentH
    }

    private fun computeRoadMask(x: Float, z: Float): Float {
        var best = 0f
        for (road in map.roads) {
            for (i in 0 until road.points.size - 1) {
                val a = road.points[i]
                val b = road.points[i + 1]
                val d = distancePointToSegment(x, z, a, b)
                val halfWidth = road.width * 0.5f
                if (d < halfWidth + 1.5f) {
                    val factor = (1f - ((d - halfWidth).coerceAtLeast(0f) / 1.5f)).coerceIn(0f, 1f)
                    if (factor > best) best = factor
                }
            }
        }
        return best
    }

    private fun distancePointToSegment(px: Float, pz: Float, a: Vector2, b: Vector2): Float {
        val vx = b.x - a.x
        val vz = b.y - a.y
        val wx = px - a.x
        val wz = pz - a.y
        val len2 = vx * vx + vz * vz
        if (len2 <= 0.0001f) return hypot(wx, wz)
        val t = ((wx * vx + wz * vz) / len2).coerceIn(0f, 1f)
        val projX = a.x + t * vx
        val projZ = a.y + t * vz
        return hypot(px - projX, pz - projZ)
    }

    private fun computeNormal(cx: Int, rz: Int): Vector3 {
        val cLeft = (cx - 1).coerceAtLeast(0)
        val cRight = (cx + 1).coerceAtMost(cols)
        val rUp = (rz - 1).coerceAtLeast(0)
        val rDown = (rz + 1).coerceAtMost(rows)

        val hL = heights[rz][cLeft]
        val hR = heights[rz][cRight]
        val hU = heights[rUp][cx]
        val hD = heights[rDown][cx]

        return Vector3(hL - hR, 2f * stepX, hU - hD).nor()
    }

    private fun vertexColor(cx: Int, rz: Int, height: Float): Color {
        val road = roadFactor[rz][cx]
        val (groundLight, groundShadow, rockColor) = when (map.biome) {
            MapBiome.DESERT -> Triple(
                Color(0.84f, 0.72f, 0.49f, 1f),
                Color(0.70f, 0.57f, 0.36f, 1f),
                Color(0.45f, 0.38f, 0.30f, 1f)
            )
            MapBiome.COASTAL -> Triple(
                Color(0.83f, 0.77f, 0.58f, 1f),
                Color(0.55f, 0.65f, 0.56f, 1f),
                Color(0.42f, 0.43f, 0.40f, 1f)
            )
            MapBiome.MOUNTAIN -> Triple(
                Color(0.67f, 0.58f, 0.44f, 1f),
                Color(0.48f, 0.42f, 0.33f, 1f),
                Color(0.36f, 0.33f, 0.30f, 1f)
            )
            MapBiome.RIVER -> Triple(
                Color(0.62f, 0.66f, 0.44f, 1f),
                Color(0.44f, 0.51f, 0.34f, 1f),
                Color(0.40f, 0.38f, 0.33f, 1f)
            )
            MapBiome.URBAN -> Triple(
                Color(0.64f, 0.62f, 0.54f, 1f),
                Color(0.48f, 0.47f, 0.42f, 1f),
                Color(0.35f, 0.34f, 0.34f, 1f)
            )
            MapBiome.ARCTIC -> Triple(
                Color(0.90f, 0.93f, 0.96f, 1f),
                Color(0.74f, 0.80f, 0.86f, 1f),
                Color(0.46f, 0.51f, 0.58f, 1f)
            )
        }
        val roadAsphalt = Color(0.28f, 0.29f, 0.31f, 1f)

        val base = Color(groundShadow).lerp(groundLight, ((height + 0.5f) / 2.2f).coerceIn(0f, 1f))
        if (map.biome == MapBiome.RIVER && height < -0.15f) {
            base.lerp(Color(0.18f, 0.44f, 0.58f, 1f), ((-height) / 1.1f).coerceIn(0.3f, 0.95f))
        } else if (height > 1.8f) {
            val rockBlend = ((height - 1.8f) / 2.8f).coerceIn(0f, 1f)
            base.lerp(rockColor, rockBlend)
        }
        if (road > 0.05f) {
            base.lerp(roadAsphalt, road * 0.85f)
        }
        return base
    }

    private fun buildTerrainModel(): Model {
        val modelBuilder = ModelBuilder()
        modelBuilder.begin()
        val material = Material(
            ColorAttribute.createDiffuse(Color.WHITE),
            ColorAttribute.createSpecular(0.08f, 0.08f, 0.08f, 1f)
        )
        val part: MeshPartBuilder = modelBuilder.part(
            "desert_terrain",
            GL20.GL_TRIANGLES,
            (Usage.Position or Usage.Normal or Usage.ColorUnpacked).toLong(),
            material
        )

        val vertexIndices = Array(rows + 1) { ShortArray(cols + 1) }

        for (rz in 0..rows) {
            val z = -halfD + rz * stepZ
            for (cx in 0..cols) {
                val x = -halfW + cx * stepX
                val y = heights[rz][cx]
                val normal = computeNormal(cx, rz)
                val color = vertexColor(cx, rz, y)
                vertexIndices[rz][cx] = part.vertex(
                    Vector3(x, y, z),
                    normal,
                    color,
                    null
                )
            }
        }

        for (rz in 0 until rows) {
            for (cx in 0 until cols) {
                val i00 = vertexIndices[rz][cx]
                val i10 = vertexIndices[rz][cx + 1]
                val i01 = vertexIndices[rz + 1][cx]
                val i11 = vertexIndices[rz + 1][cx + 1]
                part.triangle(i00, i01, i11)
                part.triangle(i00, i11, i10)
            }
        }

        return modelBuilder.end()
    }

    private fun buildDesertProps() {
        val builder = ModelBuilder()

        // Low-poly rock formations around ridges
        val rockModel = builder.createBox(
            2.4f, 1.8f, 2.1f,
            Material(ColorAttribute.createDiffuse(Color(0.46f, 0.39f, 0.31f, 1f))),
            (Usage.Position or Usage.Normal).toLong()
        )
        propModels.add(rockModel)

        for (ridge in map.ridges) {
            val offsets = listOf(
                -2.2f to 1.4f,
                2.5f to -1.1f,
                0.6f to 2.2f
            )
            offsets.forEachIndexed { idx, (ox, oz) ->
                val wx = ridge.x + ox
                val wz = ridge.z + oz
                val wy = getHeightAt(wx, wz)
                val inst = ModelInstance(rockModel)
                inst.transform.setToTranslation(wx, wy + 0.55f, wz)
                inst.transform.rotate(Vector3.Y, idx * 37f)
                inst.transform.scale(1.1f + idx * 0.25f, 0.9f + idx * 0.2f, 1f)
                propInstances.add(inst)
            }
        }

        // Resource supply crate clusters in resource zones
        val supplyModel = builder.createBox(
            2.2f, 1.1f, 2.2f,
            Material(ColorAttribute.createDiffuse(Color(0.82f, 0.65f, 0.22f, 1f))),
            (Usage.Position or Usage.Normal).toLong()
        )
        propModels.add(supplyModel)

        for (zone in map.resourceZones) {
            val wy = getHeightAt(zone.x, zone.z)
            for (k in 0..2) {
                val angle = k * 2.1f
                val px = zone.x + cos(angle) * 2.2f
                val pz = zone.z + sin(angle) * 2.2f
                val inst = ModelInstance(supplyModel)
                inst.transform.setToTranslation(px, wy + 0.55f, pz)
                inst.transform.rotate(Vector3.Y, k * 28f)
                propInstances.add(inst)
            }
        }
    }

    fun getHeightAt(worldX: Float, worldZ: Float): Float {
        val fx = ((worldX + halfW) / stepX).coerceIn(0f, cols.toFloat())
        val fz = ((worldZ + halfD) / stepZ).coerceIn(0f, rows.toFloat())

        val cx = floor(fx).toInt().coerceIn(0, cols - 1)
        val rz = floor(fz).toInt().coerceIn(0, rows - 1)
        val tx = fx - cx
        val tz = fz - rz

        val h00 = heights[rz][cx]
        val h10 = heights[rz][cx + 1]
        val h01 = heights[rz + 1][cx]
        val h11 = heights[rz + 1][cx + 1]

        val h0 = MathUtils.lerp(h00, h10, tx)
        val h1 = MathUtils.lerp(h01, h11, tx)
        return MathUtils.lerp(h0, h1, tz)
    }

    fun isPassable(worldX: Float, worldZ: Float): Boolean {
        if (worldX < -halfW + 3f || worldX > halfW - 3f || worldZ < -halfD + 3f || worldZ > halfD - 3f) {
            return false
        }
        val h = getHeightAt(worldX, worldZ)
        if (map.biome == MapBiome.RIVER && h < -0.35f && !isRoadAt(worldX, worldZ)) {
            return false
        }
        return h < 3.4f
    }

    fun isRoadAt(worldX: Float, worldZ: Float): Boolean {
        val fx = ((worldX + halfW) / stepX).coerceIn(0f, cols.toFloat())
        val fz = ((worldZ + halfD) / stepZ).coerceIn(0f, rows.toFloat())
        val cx = floor(fx).toInt().coerceIn(0, cols)
        val rz = floor(fz).toInt().coerceIn(0, rows)
        return roadFactor[rz][cx] > 0.35f
    }

    /**
     * Marches along pick ray to find accurate intersection with heightmap terrain.
     */
    fun raycastTerrain(ray: Ray, outHit: Vector3): Boolean {
        var t = 1f
        val maxT = 240f
        val step = 0.8f
        val probe = Vector3()
        while (t <= maxT) {
            probe.set(ray.direction).scl(t).add(ray.origin)
            if (probe.x in -halfW..halfW && probe.z in -halfD..halfD) {
                val terrainY = getHeightAt(probe.x, probe.z)
                if (probe.y <= terrainY) {
                    // Binary refine for crisp click accuracy
                    var lo = (t - step).coerceAtLeast(0f)
                    var hi = t
                    repeat(5) {
                        val mid = (lo + hi) * 0.5f
                        probe.set(ray.direction).scl(mid).add(ray.origin)
                        if (probe.y <= getHeightAt(probe.x, probe.z)) hi = mid else lo = mid
                    }
                    val finalT = (lo + hi) * 0.5f
                    outHit.set(ray.direction).scl(finalT).add(ray.origin)
                    outHit.y = getHeightAt(outHit.x, outHit.z)
                    return true
                }
            }
            t += step
        }
        return false
    }

    fun getNormalizedPosition(worldX: Float, worldZ: Float): Vector2 {
        return Vector2(
            ((worldX + halfW) / map.width).coerceIn(0f, 1f),
            ((worldZ + halfD) / map.depth).coerceIn(0f, 1f)
        )
    }

    fun clampWorldX(x: Float): Float = x.coerceIn(-halfW + 3f, halfW - 3f)
    fun clampWorldZ(z: Float): Float = z.coerceIn(-halfD + 3f, halfD - 3f)

    override fun dispose() {
        terrainModel.dispose()
        propModels.forEach { it.dispose() }
    }
}
