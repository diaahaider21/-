package com.alfirqah.majuwalah.units

import com.alfirqah.majuwalah.factions.FactionId
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.Vector3
import kotlin.math.sin

/**
 * Airborne helicopter/drone gunship hovering above ground terrain with spinning main rotor.
 */
class AircraftUnit(
    id: Int,
    spec: UnitSpec,
    faction: FactionId,
    position: Vector3,
    modelInstance: ModelInstance
) : MilitaryUnit(id, spec, faction, position, modelInstance) {

    private var rotorAngle: Float = (id * 45f) % 360f
    private var hoverTime: Float = id * 0.7f

    override fun update(deltaTime: Float, getGroundHeight: (Float, Float) -> Float) {
        hoverTime += deltaTime
        rotorAngle = (rotorAngle + deltaTime * 920f) % 360f
        super.update(deltaTime) { x, z ->
            getGroundHeight(x, z) + 5.1f + sin(hoverTime * 2.4f) * 0.22f
        }
    }

    override fun syncModelTransform() {
        super.syncModelTransform()
        val rotorNode = modelInstance.getNode("rotor_pivot")
        if (rotorNode != null) {
            rotorNode.rotation.set(Vector3.Y, rotorAngle)
            modelInstance.calculateTransforms()
        }
    }
}
