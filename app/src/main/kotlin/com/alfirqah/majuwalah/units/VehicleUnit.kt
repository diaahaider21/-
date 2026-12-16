package com.alfirqah.majuwalah.units

import com.alfirqah.majuwalah.factions.FactionId
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import kotlin.math.atan2
import kotlin.math.sin

/**
 * Heavy/Armored ground vehicle with an articulated turret node that aims at hostile targets
 * or sweeps on guard when idle.
 */
class VehicleUnit(
    id: Int,
    spec: UnitSpec,
    faction: FactionId,
    position: Vector3,
    modelInstance: ModelInstance
) : MilitaryUnit(id, spec, faction, position, modelInstance) {

    var turretYawOffset: Float = 0f

    override fun update(deltaTime: Float, getGroundHeight: (Float, Float) -> Float) {
        val aimTargetX: Float?
        val aimTargetZ: Float?

        val tu = targetUnit
        val tb = targetBuilding
        if (tu != null && !tu.isDestroyed) {
            aimTargetX = tu.position.x
            aimTargetZ = tu.position.z
        } else if (tb != null && !tb.isDestroyed) {
            aimTargetX = tb.position.x
            aimTargetZ = tb.position.z
        } else {
            aimTargetX = null
            aimTargetZ = null
        }

        if (aimTargetX != null && aimTargetZ != null) {
            val worldTargetYaw = atan2(aimTargetX - position.x, aimTargetZ - position.z) * MathUtils.radiansToDegrees
            val desiredLocalOffset = shortestAngleDiff(yawDegrees, worldTargetYaw)
            turretYawOffset = MathUtils.lerpAngleDeg(turretYawOffset, desiredLocalOffset, (deltaTime * 8f).coerceIn(0f, 1f))
        } else if (currentOrder == UnitOrderType.IDLE) {
            turretYawOffset = sin(animTime * 0.65f + id) * 14f
            animTime += deltaTime * 0.5f
        } else {
            turretYawOffset = MathUtils.lerp(turretYawOffset, 0f, (deltaTime * 4f).coerceIn(0f, 1f))
        }

        super.update(deltaTime, getGroundHeight)
    }

    override fun syncModelTransform() {
        super.syncModelTransform()
        val turretNode = modelInstance.getNode("turret_pivot")
        if (turretNode != null) {
            turretNode.rotation.set(Vector3.Y, turretYawOffset)
            modelInstance.calculateTransforms()
        }
    }
}
