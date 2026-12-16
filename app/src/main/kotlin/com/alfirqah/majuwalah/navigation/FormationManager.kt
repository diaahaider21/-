package com.alfirqah.majuwalah.navigation

import com.alfirqah.majuwalah.units.MilitaryUnit
import com.alfirqah.majuwalah.units.UnitCategory
import com.badlogic.gdx.math.Vector2
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sqrt

enum class FormationType {
    TACTICAL_BOX,
    LINE,
    WEDGE
}

/**
 * Computes direction-aligned tactical formation slots for unit groups, placing armored vehicles
 * at the spearhead and infantry in cohesive ranks while clamping slots to walkable terrain.
 */
object FormationManager {

    fun computeFormationSlots(
        units: List<MilitaryUnit>,
        destX: Float,
        destZ: Float,
        navGrid: NavGrid,
        formation: FormationType = FormationType.TACTICAL_BOX
    ): List<Vector2> {
        if (units.isEmpty()) return emptyList()
        if (units.size == 1) {
            return listOf(navGrid.findNearestWalkableWorld(destX, destZ))
        }

        // Sort so armored vehicles take front rank, heavy/anti-tank support next, riflemen rear/flank
        val ordered = units.sortedBy {
            when {
                it.spec.category == UnitCategory.VEHICLE -> 0
                it.spec.id.contains("heavy") || it.spec.id.contains("anti_tank") -> 1
                else -> 2
            }
        }

        // Compute group centroid for movement direction orientation
        var sumX = 0f
        var sumZ = 0f
        for (u in ordered) {
            sumX += u.position.x
            sumZ += u.position.z
        }
        val centroidX = sumX / ordered.size
        val centroidZ = sumZ / ordered.size

        var dirX = destX - centroidX
        var dirZ = destZ - centroidZ
        val dirLen = hypot(dirX, dirZ)
        if (dirLen > 0.1f) {
            dirX /= dirLen
            dirZ /= dirLen
        } else {
            dirX = 0f
            dirZ = 1f
        }

        // Right perpendicular vector
        val rightX = -dirZ
        val rightZ = dirX

        val rawSlots = Array<Vector2?>(units.size) { null }
        val spacing = 3.2f

        when (formation) {
            FormationType.TACTICAL_BOX -> {
                val cols = ceil(sqrt(ordered.size.toDouble())).toInt().coerceAtLeast(1)
                ordered.forEachIndexed { idx, unit ->
                    val row = idx / cols
                    val col = idx % cols
                    val lateral = (col - (cols - 1) * 0.5f) * spacing
                    val depth = -row * spacing
                    val wx = destX + rightX * lateral + dirX * depth
                    val wz = destZ + rightZ * lateral + dirZ * depth
                    val originalIdx = units.indexOf(unit)
                    rawSlots[originalIdx] = navGrid.findNearestWalkableWorld(wx, wz)
                }
            }
            FormationType.LINE -> {
                ordered.forEachIndexed { idx, unit ->
                    val lateral = (idx - (ordered.size - 1) * 0.5f) * spacing
                    val wx = destX + rightX * lateral
                    val wz = destZ + rightZ * lateral
                    val originalIdx = units.indexOf(unit)
                    rawSlots[originalIdx] = navGrid.findNearestWalkableWorld(wx, wz)
                }
            }
            FormationType.WEDGE -> {
                ordered.forEachIndexed { idx, unit ->
                    if (idx == 0) {
                        rawSlots[units.indexOf(unit)] = navGrid.findNearestWalkableWorld(destX, destZ)
                    } else {
                        val rank = (idx + 1) / 2
                        val side = if (idx % 2 == 1) -1f else 1f
                        val lateral = side * rank * spacing * 0.9f
                        val depth = -rank * spacing * 0.85f
                        val wx = destX + rightX * lateral + dirX * depth
                        val wz = destZ + rightZ * lateral + dirZ * depth
                        rawSlots[units.indexOf(unit)] = navGrid.findNearestWalkableWorld(wx, wz)
                    }
                }
            }
        }

        return rawSlots.map { it ?: navGrid.findNearestWalkableWorld(destX, destZ) }
    }
}
