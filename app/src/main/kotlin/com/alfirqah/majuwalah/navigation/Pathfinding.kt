package com.alfirqah.majuwalah.navigation

import com.badlogic.gdx.math.Vector2
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 2D navigation grid representing walkable terrain, road cost weights, and dynamic building obstacles.
 */
class NavGrid(
    val cols: Int,
    val rows: Int,
    val worldWidth: Float,
    val worldDepth: Float
) {
    val cellSizeX: Float = worldWidth / cols
    val cellSizeZ: Float = worldDepth / rows
    private val halfW: Float = worldWidth * 0.5f
    private val halfD: Float = worldDepth * 0.5f

    private val blocked = BooleanArray(cols * rows)
    private val costs = FloatArray(cols * rows) { 1.0f }

    fun index(cx: Int, cz: Int): Int = cz * cols + cx

    fun inBounds(cx: Int, cz: Int): Boolean = cx in 0 until cols && cz in 0 until rows

    fun isWalkable(cx: Int, cz: Int): Boolean {
        if (!inBounds(cx, cz)) return false
        return !blocked[index(cx, cz)]
    }

    fun isWorldWalkable(worldX: Float, worldZ: Float): Boolean {
        val cell = worldToCell(worldX, worldZ)
        return isWalkable(cell.first, cell.second)
    }

    fun setBlocked(cx: Int, cz: Int, isBlocked: Boolean) {
        if (!inBounds(cx, cz)) return
        blocked[index(cx, cz)] = isBlocked
    }

    fun setCost(cx: Int, cz: Int, cost: Float) {
        if (!inBounds(cx, cz)) return
        costs[index(cx, cz)] = cost.coerceAtLeast(0.5f)
    }

    fun getCost(cx: Int, cz: Int): Float {
        if (!inBounds(cx, cz)) return 10f
        return costs[index(cx, cz)]
    }

    fun worldToCell(worldX: Float, worldZ: Float): Pair<Int, Int> {
        val cx = floor((worldX + halfW) / cellSizeX).toInt().coerceIn(0, cols - 1)
        val cz = floor((worldZ + halfD) / cellSizeZ).toInt().coerceIn(0, rows - 1)
        return cx to cz
    }

    fun cellToWorld(cx: Int, cz: Int): Vector2 {
        val wx = -halfW + (cx + 0.5f) * cellSizeX
        val wz = -halfD + (cz + 0.5f) * cellSizeZ
        return Vector2(wx, wz)
    }

    fun markBlockedCircle(centerX: Float, centerZ: Float, radius: Float) {
        val r2 = radius * radius
        val minCell = worldToCell(centerX - radius, centerZ - radius)
        val maxCell = worldToCell(centerX + radius, centerZ + radius)
        for (cz in minCell.second..maxCell.second) {
            for (cx in minCell.first..maxCell.first) {
                val p = cellToWorld(cx, cz)
                val dx = p.x - centerX
                val dz = p.y - centerZ
                if (dx * dx + dz * dz <= r2) {
                    setBlocked(cx, cz, true)
                }
            }
        }
    }

    fun findNearestWalkableCell(startCx: Int, startCz: Int, maxRadius: Int = 10): Pair<Int, Int>? {
        if (isWalkable(startCx, startCz)) return startCx to startCz
        for (r in 1..maxRadius) {
            var best: Pair<Int, Int>? = null
            var bestDist2 = Float.MAX_VALUE
            for (dz in -r..r) {
                for (dx in -r..r) {
                    if (abs(dx) != r && abs(dz) != r) continue
                    val nx = startCx + dx
                    val nz = startCz + dz
                    if (isWalkable(nx, nz)) {
                        val d2 = (dx * dx + dz * dz).toFloat()
                        if (d2 < bestDist2) {
                            bestDist2 = d2
                            best = nx to nz
                        }
                    }
                }
            }
            if (best != null) return best
        }
        return null
    }

    fun findNearestWalkableWorld(worldX: Float, worldZ: Float): Vector2 {
        val (cx, cz) = worldToCell(worldX, worldZ)
        if (isWalkable(cx, cz)) return Vector2(worldX, worldZ)
        val nearest = findNearestWalkableCell(cx, cz) ?: return Vector2(worldX, worldZ)
        return cellToWorld(nearest.first, nearest.second)
    }

    fun hasLineOfSight(x0: Int, z0: Int, x1: Int, z1: Int): Boolean {
        var cx = x0
        var cz = z0
        val dx = abs(x1 - x0)
        val dz = abs(z1 - z0)
        val sx = if (x0 < x1) 1 else -1
        val sz = if (z0 < z1) 1 else -1
        var err = dx - dz

        while (true) {
            if (!isWalkable(cx, cz)) return false
            if (cx == x1 && cz == z1) return true
            val e2 = 2 * err
            val moveX = e2 > -dz
            val moveZ = e2 < dx
            if (moveX && moveZ) {
                // Prevent diagonal corner grazing across blocked cells
                if (!isWalkable(cx + sx, cz) || !isWalkable(cx, cz + sz)) return false
            }
            if (moveX) {
                err -= dz
                cx += sx
            }
            if (moveZ) {
                err += dx
                cz += sz
            }
        }
    }
}

/**
 * A* grid pathfinder with diagonal corner protection and line-of-sight string-pull smoothing.
 */
object AStarPathfinder {

    private data class SearchNode(
        val idx: Int,
        val fScore: Float
    ) : Comparable<SearchNode> {
        override fun compareTo(other: SearchNode): Int = fScore.compareTo(other.fScore)
    }

    private val neighborOffsets = arrayOf(
        intArrayOf(1, 0),
        intArrayOf(-1, 0),
        intArrayOf(0, 1),
        intArrayOf(0, -1),
        intArrayOf(1, 1),
        intArrayOf(1, -1),
        intArrayOf(-1, 1),
        intArrayOf(-1, -1)
    )

    private val diagCost = sqrt(2f)

    fun findPath(
        grid: NavGrid,
        startX: Float,
        startZ: Float,
        goalX: Float,
        goalZ: Float
    ): List<Vector2> {
        val rawStart = grid.worldToCell(startX, startZ)
        val rawGoal = grid.worldToCell(goalX, goalZ)

        val startCell = grid.findNearestWalkableCell(rawStart.first, rawStart.second) ?: return emptyList()
        val goalCell = grid.findNearestWalkableCell(rawGoal.first, rawGoal.second) ?: return emptyList()

        if (startCell == goalCell) {
            val clampedGoal = grid.findNearestWalkableWorld(goalX, goalZ)
            return listOf(clampedGoal)
        }

        val total = grid.cols * grid.rows
        val gScore = FloatArray(total) { Float.POSITIVE_INFINITY }
        val parent = IntArray(total) { -1 }
        val closed = BooleanArray(total)

        val startIdx = grid.index(startCell.first, startCell.second)
        val goalIdx = grid.index(goalCell.first, goalCell.second)

        gScore[startIdx] = 0f
        val open = PriorityQueue<SearchNode>()
        open.add(SearchNode(startIdx, heuristic(startCell.first, startCell.second, goalCell.first, goalCell.second)))

        var found = false
        while (open.isNotEmpty()) {
            val current = open.poll() ?: break
            val cIdx = current.idx
            if (closed[cIdx]) continue
            if (cIdx == goalIdx) {
                found = true
                break
            }
            closed[cIdx] = true

            val cx = cIdx % grid.cols
            val cz = cIdx / grid.cols

            for (offset in neighborOffsets) {
                val dx = offset[0]
                val dz = offset[1]
                val nx = cx + dx
                val nz = cz + dz

                if (!grid.isWalkable(nx, nz)) continue

                // Do not cut corners diagonally next to blocked cells
                if (dx != 0 && dz != 0) {
                    if (!grid.isWalkable(cx + dx, cz) || !grid.isWalkable(cx, cz + dz)) continue
                }

                val nIdx = grid.index(nx, nz)
                if (closed[nIdx]) continue

                val stepBase = if (dx != 0 && dz != 0) diagCost else 1f
                val tentativeG = gScore[cIdx] + stepBase * grid.getCost(nx, nz)

                if (tentativeG < gScore[nIdx]) {
                    parent[nIdx] = cIdx
                    gScore[nIdx] = tentativeG
                    val h = heuristic(nx, nz, goalCell.first, goalCell.second)
                    open.add(SearchNode(nIdx, tentativeG + h))
                }
            }
        }

        if (!found) {
            return emptyList()
        }

        val cellPath = mutableListOf<Pair<Int, Int>>()
        var trace = goalIdx
        while (trace != -1) {
            cellPath.add((trace % grid.cols) to (trace / grid.cols))
            if (trace == startIdx) break
            trace = parent[trace]
        }
        cellPath.reverse()

        val smoothedCells = smoothCellPath(grid, cellPath)
        val waypoints = mutableListOf<Vector2>()
        // Skip index 0 (current starting cell) to avoid backtracking
        for (i in 1 until smoothedCells.size) {
            val cell = smoothedCells[i]
            if (i == smoothedCells.lastIndex && grid.isWorldWalkable(goalX, goalZ)) {
                waypoints.add(Vector2(goalX, goalZ))
            } else {
                waypoints.add(grid.cellToWorld(cell.first, cell.second))
            }
        }
        if (waypoints.isEmpty()) {
            waypoints.add(grid.cellToWorld(goalCell.first, goalCell.second))
        }
        return waypoints
    }

    private fun smoothCellPath(grid: NavGrid, cells: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        if (cells.size <= 2) return cells
        val result = mutableListOf<Pair<Int, Int>>()
        var anchorIdx = 0
        result.add(cells[0])

        while (anchorIdx < cells.lastIndex) {
            var farthest = anchorIdx + 1
            for (candidate in cells.lastIndex downTo anchorIdx + 2) {
                val a = cells[anchorIdx]
                val b = cells[candidate]
                if (grid.hasLineOfSight(a.first, a.second, b.first, b.second)) {
                    farthest = candidate
                    break
                }
            }
            result.add(cells[farthest])
            anchorIdx = farthest
        }
        return result
    }

    private fun heuristic(x0: Int, z0: Int, x1: Int, z1: Int): Float {
        val dx = abs(x1 - x0).toFloat()
        val dz = abs(z1 - z0).toFloat()
        val minD = min(dx, dz)
        val maxD = max(dx, dz)
        return (diagCost - 1f) * minD + maxD
    }

    /**
     * Checks if any remaining path waypoint or segment has become obstructed.
     */
    fun isPathBlocked(grid: NavGrid, currentX: Float, currentZ: Float, waypoints: List<Vector2>): Boolean {
        if (waypoints.isEmpty()) return false
        val first = waypoints[0]
        val startCell = grid.worldToCell(currentX, currentZ)
        val nextCell = grid.worldToCell(first.x, first.y)
        if (!grid.isWalkable(nextCell.first, nextCell.second)) return true
        // If direct next segment is now blocked, recalculate
        if (!grid.hasLineOfSight(startCell.first, startCell.second, nextCell.first, nextCell.second)) {
            return true
        }
        for (i in 1 until waypoints.size) {
            val wp = waypoints[i]
            val c = grid.worldToCell(wp.x, wp.y)
            if (!grid.isWalkable(c.first, c.second)) return true
        }
        return false
    }
}
