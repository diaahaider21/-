package com.alfirqah.majuwalah.units

import com.alfirqah.majuwalah.buildings.MilitaryBuilding
import com.alfirqah.majuwalah.factions.FactionId
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

enum class UnitOrderType {
    IDLE,
    MOVE,
    ATTACK_UNIT,
    ATTACK_BUILDING,
    ATTACK_MOVE,
    PATROL
}

abstract class MilitaryUnit(
    val id: Int,
    val spec: UnitSpec,
    val faction: FactionId,
    val position: Vector3,
    val modelInstance: ModelInstance
) {
    var hp: Int = spec.maxHp
    var yawDegrees: Float = 0f
    var isSelected: Boolean = false
    var currentOrder: UnitOrderType = UnitOrderType.IDLE

    val waypoints: MutableList<Vector2> = mutableListOf()
    var targetUnit: MilitaryUnit? = null
    var targetBuilding: MilitaryBuilding? = null
    var finalDestination: Vector2? = null
    var patrolOrigin: Vector2? = null
    var patrolHeadingForward: Boolean = true

    var fireCooldown: Float = 0f
    var repathTimer: Float = 0f
    protected var animTime: Float = 0f

    val isDestroyed: Boolean
        get() = hp <= 0

    val moveTarget: Vector2?
        get() = waypoints.firstOrNull()

    fun isHostileTo(otherFaction: FactionId): Boolean = faction != otherFaction

    fun issueMoveOrder(targetX: Float, targetZ: Float) {
        issuePathOrder(listOf(Vector2(targetX, targetZ)), UnitOrderType.MOVE)
    }

    fun issuePathOrder(path: List<Vector2>, orderType: UnitOrderType = UnitOrderType.MOVE) {
        targetUnit = null
        targetBuilding = null
        currentOrder = orderType
        waypoints.clear()
        waypoints.addAll(path)
        finalDestination = path.lastOrNull()?.cpy()
    }

    fun issueAttackUnitOrder(target: MilitaryUnit, pathToTarget: List<Vector2>) {
        targetBuilding = null
        targetUnit = target
        currentOrder = UnitOrderType.ATTACK_UNIT
        waypoints.clear()
        waypoints.addAll(pathToTarget)
        finalDestination = Vector2(target.position.x, target.position.z)
    }

    fun issueAttackBuildingOrder(target: MilitaryBuilding, pathToTarget: List<Vector2>) {
        targetUnit = null
        targetBuilding = target
        currentOrder = UnitOrderType.ATTACK_BUILDING
        waypoints.clear()
        waypoints.addAll(pathToTarget)
        finalDestination = Vector2(target.position.x, target.position.z)
    }

    fun issueAttackMoveOrder(path: List<Vector2>, dest: Vector2) {
        targetUnit = null
        targetBuilding = null
        currentOrder = UnitOrderType.ATTACK_MOVE
        waypoints.clear()
        waypoints.addAll(path)
        finalDestination = dest.cpy()
    }

    fun issuePatrolOrder(origin: Vector2, dest: Vector2, initialPath: List<Vector2>) {
        targetUnit = null
        targetBuilding = null
        currentOrder = UnitOrderType.PATROL
        patrolOrigin = origin.cpy()
        finalDestination = dest.cpy()
        patrolHeadingForward = true
        waypoints.clear()
        waypoints.addAll(initialPath)
    }

    fun issueStopOrder() {
        currentOrder = UnitOrderType.IDLE
        waypoints.clear()
        targetUnit = null
        targetBuilding = null
        finalDestination = null
    }

    open fun update(deltaTime: Float, getGroundHeight: (Float, Float) -> Float) {
        if (fireCooldown > 0f) {
            fireCooldown = (fireCooldown - deltaTime).coerceAtLeast(0f)
        }
        if (repathTimer > 0f) {
            repathTimer = (repathTimer - deltaTime).coerceAtLeast(0f)
        }

        // Advance along A* waypoints unless paused in weapon range for attack orders
        val shouldMoveAlongPath = when (currentOrder) {
            UnitOrderType.IDLE -> false
            UnitOrderType.ATTACK_UNIT -> {
                val tu = targetUnit
                if (tu == null || tu.isDestroyed) {
                    false
                } else {
                    val d = hypot(tu.position.x - position.x, tu.position.z - position.z)
                    d > spec.weaponRange * 0.92f
                }
            }
            UnitOrderType.ATTACK_BUILDING -> {
                val tb = targetBuilding
                if (tb == null || tb.isDestroyed) {
                    false
                } else {
                    val d = hypot(tb.position.x - position.x, tb.position.z - position.z)
                    d > spec.weaponRange + tb.type.footprintRadius * 0.75f
                }
            }
            else -> true
        }

        if (shouldMoveAlongPath && waypoints.isNotEmpty()) {
            advanceAlongWaypoints(deltaTime)
        } else if (currentOrder == UnitOrderType.ATTACK_UNIT && targetUnit != null && !targetUnit!!.isDestroyed) {
            faceWorldPoint(targetUnit!!.position.x, targetUnit!!.position.z, deltaTime)
        } else if (currentOrder == UnitOrderType.ATTACK_BUILDING && targetBuilding != null && !targetBuilding!!.isDestroyed) {
            faceWorldPoint(targetBuilding!!.position.x, targetBuilding!!.position.z, deltaTime)
        }

        position.y = getGroundHeight(position.x, position.z)
        syncModelTransform()
    }

    private fun advanceAlongWaypoints(deltaTime: Float) {
        while (waypoints.isNotEmpty()) {
            val wp = waypoints[0]
            val dx = wp.x - position.x
            val dz = wp.y - position.z
            val dist = hypot(dx, dz)
            val reachThreshold = if (waypoints.size == 1) 0.45f else 0.95f
            if (dist <= reachThreshold) {
                waypoints.removeAt(0)
            } else {
                val desiredYaw = atan2(dx, dz) * MathUtils.radiansToDegrees
                val turnSpeed = if (spec.category == UnitCategory.VEHICLE) 5.2f else 12.5f
                yawDegrees = MathUtils.lerpAngleDeg(yawDegrees, desiredYaw, (deltaTime * turnSpeed).coerceIn(0f, 1f))

                // Tanks slow slightly during sharp hull turns; infantry accelerate immediately
                val yawError = abs(shortestAngleDiff(yawDegrees, desiredYaw))
                val turnFactor = if (spec.category == UnitCategory.VEHICLE) {
                    (1f - (yawError / 135f) * 0.6f).coerceIn(0.35f, 1f)
                } else {
                    1f
                }

                val step = (spec.speed * turnFactor * deltaTime).coerceAtMost(dist)
                position.x += (dx / dist) * step
                position.z += (dz / dist) * step
                animTime += deltaTime
                break
            }
        }

        if (waypoints.isEmpty() && (currentOrder == UnitOrderType.MOVE || currentOrder == UnitOrderType.ATTACK_MOVE)) {
            currentOrder = UnitOrderType.IDLE
            finalDestination = null
        }
    }

    private fun faceWorldPoint(wx: Float, wz: Float, deltaTime: Float) {
        val dx = wx - position.x
        val dz = wz - position.z
        if (hypot(dx, dz) < 0.05f) return
        val desiredYaw = atan2(dx, dz) * MathUtils.radiansToDegrees
        val turnSpeed = if (spec.category == UnitCategory.VEHICLE) 4.0f else 11f
        yawDegrees = MathUtils.lerpAngleDeg(yawDegrees, desiredYaw, (deltaTime * turnSpeed).coerceIn(0f, 1f))
    }

    protected fun shortestAngleDiff(fromDeg: Float, toDeg: Float): Float {
        var diff = (toDeg - fromDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    protected open fun syncModelTransform() {
        modelInstance.transform.setToTranslation(position)
        modelInstance.transform.rotate(Vector3.Y, yawDegrees)
    }
}
