package com.alfirqah.majuwalah.world

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.JsonReader

enum class MapBiome {
    DESERT, COASTAL, MOUNTAIN, RIVER, URBAN, ARCTIC
}

data class MapSummary(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val biome: MapBiome
)

object MapCatalog {
    val allMaps: List<MapSummary> = listOf(
        MapSummary("desert_conflict", "Desert Conflict", "صراع الصحراء", MapBiome.DESERT),
        MapSummary("coastal_port", "Coastal Port", "الميناء الساحلي", MapBiome.COASTAL),
        MapSummary("mountain_pass", "Mountain Pass", "الممر الجبلي", MapBiome.MOUNTAIN),
        MapSummary("river_crossing", "River Crossing", "عبور النهر", MapBiome.RIVER),
        MapSummary("urban_outskirts", "Urban Outskirts", "أطراف المدينة", MapBiome.URBAN),
        MapSummary("airbase_plateau", "Airbase Plateau", "هضبة القاعدة الجوية", MapBiome.DESERT),
        MapSummary("oil_refinery", "Oil Refinery", "مصفاة النفط", MapBiome.DESERT),
        MapSummary("frozen_frontier", "Frozen Frontier", "الحدود المتجمدة", MapBiome.ARCTIC)
    )

    fun find(id: String): MapSummary = allMaps.firstOrNull { it.id == id } ?: allMaps.first()
}

data class MapPlateau(
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    val elevation: Float
)

data class MapRidge(
    val x: Float,
    val z: Float,
    val radiusX: Float,
    val radiusZ: Float,
    val height: Float
)

data class MapRoad(
    val name: String,
    val points: List<Vector2>,
    val width: Float
)

data class ResourceZone(
    val x: Float,
    val z: Float,
    val supplyAmount: Int
)

data class MapDefinition(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val biome: MapBiome,
    val width: Float,
    val depth: Float,
    val gridResolution: Int,
    val basePlateau: MapPlateau,
    val enemyOutpostPlateau: MapPlateau,
    val roads: List<MapRoad>,
    val ridges: List<MapRidge>,
    val resourceZones: List<ResourceZone>,
    val playerSpawn: Vector2
)

class MapManager {

    fun loadDesertConflict(): MapDefinition = loadMap("desert_conflict")

    fun loadMap(mapId: String): MapDefinition {
        val safeId = MapCatalog.find(mapId).id
        val file = Gdx.files.internal("maps/$safeId.json")
        val root = JsonReader().parse(file)

        val baseJson = root.get("basePlateau")
        val basePlateau = MapPlateau(
            centerX = baseJson.getFloat("centerX"),
            centerZ = baseJson.getFloat("centerZ"),
            radius = baseJson.getFloat("radius"),
            elevation = baseJson.getFloat("elevation")
        )

        val enemyJson = root.get("enemyOutpostPlateau")
        val enemyPlateau = MapPlateau(
            centerX = enemyJson.getFloat("centerX"),
            centerZ = enemyJson.getFloat("centerZ"),
            radius = enemyJson.getFloat("radius"),
            elevation = enemyJson.getFloat("elevation")
        )

        val roads = mutableListOf<MapRoad>()
        root.get("roads")?.forEach { roadJson ->
            val pts = mutableListOf<Vector2>()
            roadJson.get("points")?.forEach { pt ->
                pts.add(Vector2(pt.getFloat("x"), pt.getFloat("z")))
            }
            roads.add(
                MapRoad(
                    name = roadJson.getString("name"),
                    points = pts,
                    width = roadJson.getFloat("width")
                )
            )
        }

        val ridges = mutableListOf<MapRidge>()
        root.get("ridges")?.forEach { r ->
            ridges.add(
                MapRidge(
                    x = r.getFloat("x"),
                    z = r.getFloat("z"),
                    radiusX = r.getFloat("radiusX"),
                    radiusZ = r.getFloat("radiusZ"),
                    height = r.getFloat("height")
                )
            )
        }

        val resources = mutableListOf<ResourceZone>()
        root.get("resourceZones")?.forEach { z ->
            resources.add(
                ResourceZone(
                    x = z.getFloat("x"),
                    z = z.getFloat("z"),
                    supplyAmount = z.getInt("supplyAmount")
                )
            )
        }

        val spawnJson = root.get("playerSpawn")
        val spawn = Vector2(spawnJson.getFloat("x"), spawnJson.getFloat("z"))
        val biomeStr = if (root.has("biome")) root.getString("biome") else "DESERT"
        val biome = MapBiome.values().firstOrNull { it.name == biomeStr } ?: MapBiome.DESERT

        return MapDefinition(
            id = root.getString("id"),
            nameEn = root.getString("nameEn"),
            nameAr = root.getString("nameAr"),
            biome = biome,
            width = root.getFloat("width"),
            depth = root.getFloat("depth"),
            gridResolution = root.getInt("gridResolution"),
            basePlateau = basePlateau,
            enemyOutpostPlateau = enemyPlateau,
            roads = roads,
            ridges = ridges,
            resourceZones = resources,
            playerSpawn = spawn
        )
    }
}
