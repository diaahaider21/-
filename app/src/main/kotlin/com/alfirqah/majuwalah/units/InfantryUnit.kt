package com.alfirqah.majuwalah.units

import com.alfirqah.majuwalah.factions.FactionId
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.Vector3
import kotlin.math.abs
import kotlin.math.sin

/**
 * Ground infantry soldier with march bobbing animation when moving.
 */
class InfantryUnit(
    id: Int,
    spec: UnitSpec,
    faction: FactionId,
    position: Vector3,
    modelInstance: ModelInstance
) : MilitaryUnit(id, spec, faction, position, modelInstance) {

    override fun syncModelTransform() {
        val marchBob = if (moveTarget != null) abs(sin(animTime * 11f)) * 0.14f else 0f
        modelInstance.transform.setToTranslation(position.x, position.y + marchBob, position.z)
        modelInstance.transform.rotate(Vector3.Y, yawDegrees)
    }
}
