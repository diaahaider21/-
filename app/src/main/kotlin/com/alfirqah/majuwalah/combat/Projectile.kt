package com.alfirqah.majuwalah.combat

import com.alfirqah.majuwalah.buildings.MilitaryBuilding
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.units.DamageType
import com.alfirqah.majuwalah.units.MilitaryUnit
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.Vector3

/**
 * Active 3D ballistic projectile traveling toward a target unit or building.
 */
class Projectile(
    val ownerFaction: FactionId,
    val damage: Int,
    val damageType: DamageType,
    val speed: Float,
    val position: Vector3,
    val targetUnit: MilitaryUnit?,
    val targetBuilding: MilitaryBuilding?,
    val lastKnownTargetPos: Vector3,
    val modelInstance: ModelInstance
) {
    var alive: Boolean = true
    var age: Float = 0f
}

/**
 * Expanding low-poly 3D impact/explosion sphere burst.
 */
class ExplosionEffect(
    val position: Vector3,
    val maxScale: Float,
    val duration: Float,
    val modelInstance: ModelInstance
) {
    var elapsed: Float = 0f
    val isFinished: Boolean
        get() = elapsed >= duration
}
