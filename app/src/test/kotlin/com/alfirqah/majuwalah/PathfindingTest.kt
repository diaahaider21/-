package com.alfirqah.majuwalah.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PathfindingTest {

    @Test
    fun aStarRoutesAroundObstacleWall() {
        val grid = NavGrid(cols = 20, rows = 20, worldWidth = 40f, worldDepth = 40f)
        // Build vertical obstacle wall at column 10 leaving gap at row 16..19
        for (cz in 0..15) {
            grid.setBlocked(10, cz, true)
        }

        val start = grid.cellToWorld(4, 6)
        val goal = grid.cellToWorld(16, 6)
        val path = AStarPathfinder.findPath(grid, start.x, start.y, goal.x, goal.y)

        assertTrue("Path should be found around wall", path.isNotEmpty())
        assertTrue("Final waypoint should reach goal area", path.last().dst(goal) < 2.2f)
        for (wp in path) {
            assertTrue("All waypoints must remain walkable", grid.isWorldWalkable(wp.x, wp.y))
        }
    }

    @Test
    fun blockedPathDetectionTriggersWhenObstaclePlacedOnRoute() {
        val grid = NavGrid(cols = 20, rows = 20, worldWidth = 40f, worldDepth = 40f)
        val start = grid.cellToWorld(2, 10)
        val goal = grid.cellToWorld(15, 10)
        val path = AStarPathfinder.findPath(grid, start.x, start.y, goal.x, goal.y)

        assertFalse(AStarPathfinder.isPathBlocked(grid, start.x, start.y, path))

        // Block middle of the corridor
        grid.setBlocked(9, 10, true)
        grid.setBlocked(9, 9, true)
        grid.setBlocked(9, 11, true)
        assertTrue(AStarPathfinder.isPathBlocked(grid, start.x, start.y, path))
    }
}
