package com.alfirqah.majuwalah.save

import com.alfirqah.majuwalah.ai.AIDifficulty
import com.alfirqah.majuwalah.buildings.BuildingType
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.modes.GameModeType
import com.alfirqah.majuwalah.modes.MatchConfig
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonWriter
import java.io.StringWriter

data class SavedBuildingState(
    val type: BuildingType,
    val faction: FactionId,
    val x: Float,
    val z: Float,
    val rotY: Float,
    val hp: Int,
    val isConstructed: Boolean,
    val buildProgress: Float,
    val rallyX: Float,
    val rallyZ: Float
)

data class SavedUnitState(
    val specId: String,
    val faction: FactionId,
    val x: Float,
    val z: Float,
    val yaw: Float,
    val hp: Int
)

data class SavedMatchState(
    val matchConfig: MatchConfig,
    val money: Int,
    val supply: Int,
    val elapsedSeconds: Float,
    val cameraX: Float,
    val cameraZ: Float,
    val buildings: List<SavedBuildingState>,
    val units: List<SavedUnitState>,
    val savedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Deterministic LibGDX-backed JSON codec for full RTS match persistence (Campaign, Skirmish, Training).
 */
object SavedMatchCodec {

    fun toJson(state: SavedMatchState): String {
        val sw = StringWriter()
        val jw = JsonWriter(sw)
        jw.setOutputType(JsonWriter.OutputType.json)

        jw.`object`()
        jw.name("version").value(1)
        jw.name("savedAtEpochMs").value(state.savedAtEpochMs)
        jw.name("money").value(state.money)
        jw.name("supply").value(state.supply)
        jw.name("elapsedSeconds").value(state.elapsedSeconds)
        jw.name("cameraX").value(state.cameraX)
        jw.name("cameraZ").value(state.cameraZ)

        jw.name("matchConfig").`object`()
        jw.name("mode").value(state.matchConfig.mode.name)
        jw.name("mapId").value(state.matchConfig.mapId)
        jw.name("playerFaction").value(state.matchConfig.playerFaction.name)
        jw.name("enemyFaction").value(state.matchConfig.enemyFaction.name)
        jw.name("difficulty").value(state.matchConfig.difficulty.name)
        jw.name("startingMoney").value(state.matchConfig.startingMoney)
        jw.name("startingSupply").value(state.matchConfig.startingSupply)
        if (state.matchConfig.campaignMissionId != null) {
            jw.name("campaignMissionId").value(state.matchConfig.campaignMissionId)
        }
        jw.pop()

        jw.name("buildings").array()
        for (b in state.buildings) {
            jw.`object`()
            jw.name("type").value(b.type.name)
            jw.name("faction").value(b.faction.name)
            jw.name("x").value(b.x)
            jw.name("z").value(b.z)
            jw.name("rotY").value(b.rotY)
            jw.name("hp").value(b.hp)
            jw.name("isConstructed").value(b.isConstructed)
            jw.name("buildProgress").value(b.buildProgress)
            jw.name("rallyX").value(b.rallyX)
            jw.name("rallyZ").value(b.rallyZ)
            jw.pop()
        }
        jw.pop()

        jw.name("units").array()
        for (u in state.units) {
            jw.`object`()
            jw.name("specId").value(u.specId)
            jw.name("faction").value(u.faction.name)
            jw.name("x").value(u.x)
            jw.name("z").value(u.z)
            jw.name("yaw").value(u.yaw)
            jw.name("hp").value(u.hp)
            jw.pop()
        }
        jw.pop()

        jw.pop()
        jw.flush()
        return sw.toString()
    }

    fun fromJson(json: String?): SavedMatchState? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JsonReader().parse(json) ?: return null
            val cfgNode = root.get("matchConfig") ?: return null
            val cfg = MatchConfig(
                mode = GameModeType.valueOf(cfgNode.getString("mode")),
                mapId = cfgNode.getString("mapId"),
                playerFaction = FactionId.valueOf(cfgNode.getString("playerFaction")),
                enemyFaction = FactionId.valueOf(cfgNode.getString("enemyFaction")),
                difficulty = AIDifficulty.valueOf(cfgNode.getString("difficulty")),
                startingMoney = cfgNode.getInt("startingMoney"),
                startingSupply = cfgNode.getInt("startingSupply"),
                campaignMissionId = if (cfgNode.has("campaignMissionId")) cfgNode.getInt("campaignMissionId") else null
            )

            val buildings = mutableListOf<SavedBuildingState>()
            root.get("buildings")?.let { arr ->
                for (b in arr) {
                    buildings.add(
                        SavedBuildingState(
                            type = BuildingType.valueOf(b.getString("type")),
                            faction = FactionId.valueOf(b.getString("faction")),
                            x = b.getFloat("x"),
                            z = b.getFloat("z"),
                            rotY = b.getFloat("rotY"),
                            hp = b.getInt("hp"),
                            isConstructed = b.getBoolean("isConstructed"),
                            buildProgress = b.getFloat("buildProgress"),
                            rallyX = b.getFloat("rallyX"),
                            rallyZ = b.getFloat("rallyZ")
                        )
                    )
                }
            }

            val units = mutableListOf<SavedUnitState>()
            root.get("units")?.let { arr ->
                for (u in arr) {
                    units.add(
                        SavedUnitState(
                            specId = u.getString("specId"),
                            faction = FactionId.valueOf(u.getString("faction")),
                            x = u.getFloat("x"),
                            z = u.getFloat("z"),
                            yaw = u.getFloat("yaw"),
                            hp = u.getInt("hp")
                        )
                    )
                }
            }

            SavedMatchState(
                matchConfig = cfg,
                money = root.getInt("money"),
                supply = root.getInt("supply"),
                elapsedSeconds = root.getFloat("elapsedSeconds", 0f),
                cameraX = root.getFloat("cameraX", 0f),
                cameraZ = root.getFloat("cameraZ", 0f),
                buildings = buildings,
                units = units,
                savedAtEpochMs = root.getLong("savedAtEpochMs", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }
}
