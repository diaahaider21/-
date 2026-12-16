package com.alfirqah.majuwalah.combat

import com.alfirqah.majuwalah.audio.SoundEffect
import com.alfirqah.majuwalah.buildings.MilitaryBuilding
import com.alfirqah.majuwalah.factions.FactionId
import com.alfirqah.majuwalah.perf.PerformanceProfiler
import com.alfirqah.majuwalah.save.GraphicsQuality
import com.alfirqah.majuwalah.units.DamageType
import com.alfirqah.majuwalah.units.MilitaryUnit
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.atan2

/**
 * Manages active 3D projectiles, armor-adjusted impacts, and visual explosion bursts.
 */
class CombatManager(
    private val onSoundEvent: ((SoundEffect) -> Unit)? = null
) : Disposable {

    private val shellModel: Model
    private val tracerModel: Model
    private val explosionModel: Model

    val projectiles = mutableListOf<Projectile>()
    val explosions = mutableListOf<ExplosionEffect>()

    private var maxProjectiles = PerformanceProfiler.maxProjectilesFor(GraphicsQuality.MEDIUM)
    private var maxExplosions = PerformanceProfiler.maxExplosionsFor(GraphicsQuality.MEDIUM)
    private val scratchDir = Vector3()

    init {
        val builder = ModelBuilder()
        val attrs = (Usage.Position or Usage.Normal).toLong()

        shellModel = builder.createBox(
            0.22f, 0.22f, 0.72f,
            Material(ColorAttribute.createDiffuse(Color(1.0f, 0.75f, 0.18f, 1f))),
            attrs
        )
        tracerModel = builder.createBox(
            0.10f, 0.10f, 0.45f,
            Material(ColorAttribute.createDiffuse(Color(1.0f, 0.92f, 0.45f, 1f))),
            attrs
        )
        explosionModel = builder.createSphere(
            1.0f, 1.0f, 1.0f, 8, 8,
            Material(ColorAttribute.createDiffuse(Color(0.98f, 0.46f, 0.12f, 1f))),
            attrs
        )
    }

    fun fireAtUnit(attacker: MilitaryUnit, target: MilitaryUnit) {
        val isHeavy = attacker.spec.damageType == DamageType.ARMOR_PIERCING ||
            attacker.spec.damageType == DamageType.ANTI_ARMOR ||
            attacker.spec.damageType == DamageType.EXPLOSIVE
        val attackerOffset = if (attacker.spec.category == com.alfirqah.majuwalah.units.UnitCategory.AIRCRAFT) 0.4f else if (isHeavy) 1.25f else 1.0f
        val targetOffset = if (target.spec.category == com.alfirqah.majuwalah.units.UnitCategory.AIRCRAFT) 0.35f else 0.85f
        val spawnPos = Vector3(attacker.position.x, attacker.position.y + attackerOffset, attacker.position.z)
        val targetPos = Vector3(target.position.x, target.position.y + targetOffset, target.position.z)
        val model = if (isHeavy) shellModel else tracerModel

        if (projectiles.size >= maxProjectiles) {
            projectiles.removeAt(0)
        }
        projectiles.add(
            Projectile(
                ownerFaction = attacker.faction,
                damage = attacker.spec.attackDamage,
                damageType = attacker.spec.damageType,
                speed = if (attacker.spec.damageType == DamageType.ANTI_AIR) 48f else if (isHeavy) 32f else 44f,
                position = spawnPos,
                targetUnit = target,
                targetBuilding = null,
                lastKnownTargetPos = targetPos,
                modelInstance = ModelInstance(model)
            )
        )
        onSoundEvent?.invoke(if (isHeavy) SoundEffect.CANNON_FIRE else SoundEffect.RIFLE_FIRE)
    }

    fun fireAtBuilding(attacker: MilitaryUnit, target: MilitaryBuilding) {
        val isHeavy = attacker.spec.damageType == DamageType.ARMOR_PIERCING ||
            attacker.spec.damageType == DamageType.ANTI_ARMOR ||
            attacker.spec.damageType == DamageType.EXPLOSIVE
        val spawnPos = Vector3(attacker.position.x, attacker.position.y + if (isHeavy) 1.25f else 1.0f, attacker.position.z)
        val targetPos = Vector3(target.position.x, target.position.y + 1.4f, target.position.z)
        val model = if (isHeavy) shellModel else tracerModel

        if (projectiles.size >= maxProjectiles) {
            projectiles.removeAt(0)
        }
        projectiles.add(
            Projectile(
                ownerFaction = attacker.faction,
                damage = attacker.spec.attackDamage,
                damageType = attacker.spec.damageType,
                speed = if (isHeavy) 32f else 44f,
                position = spawnPos,
                targetUnit = null,
                targetBuilding = target,
                lastKnownTargetPos = targetPos,
                modelInstance = ModelInstance(model)
            )
        )
        onSoundEvent?.invoke(if (isHeavy) SoundEffect.CANNON_FIRE else SoundEffect.RIFLE_FIRE)
    }

    fun fireFromDefenseTower(tower: MilitaryBuilding, target: MilitaryUnit) {
        val spawnPos = Vector3(tower.position.x, tower.position.y + 2.25f, tower.position.z)
        val targetPos = Vector3(target.position.x, target.position.y + 0.85f, target.position.z)
        if (projectiles.size >= maxProjectiles) {
            projectiles.removeAt(0)
        }
        projectiles.add(
            Projectile(
                ownerFaction = tower.faction,
                damage = 38,
                damageType = DamageType.HEAVY_BALLISTIC,
                speed = 38f,
                position = spawnPos,
                targetUnit = target,
                targetBuilding = null,
                lastKnownTargetPos = targetPos,
                modelInstance = ModelInstance(shellModel)
            )
        )
        onSoundEvent?.invoke(SoundEffect.CANNON_FIRE)
    }

    fun configureQuality(quality: GraphicsQuality) {
        maxProjectiles = PerformanceProfiler.maxProjectilesFor(quality)
        maxExplosions = PerformanceProfiler.maxExplosionsFor(quality)
        while (projectiles.size > maxProjectiles) projectiles.removeAt(0)
        while (explosions.size > maxExplosions) explosions.removeAt(0)
    }

    fun clear() {
        projectiles.clear()
        explosions.clear()
    }

    fun spawnExplosion(pos: Vector3, scale: Float) {
        if (explosions.size >= maxExplosions) {
            explosions.removeAt(0)
        }
        explosions.add(
            ExplosionEffect(
                position = Vector3(pos),
                maxScale = scale,
                duration = 0.35f,
                modelInstance = ModelInstance(explosionModel)
            )
        )
        if (scale >= 2.2f) {
            onSoundEvent?.invoke(SoundEffect.EXPLOSION)
        }
    }

    fun update(deltaTime: Float) {
        val projIter = projectiles.iterator()
        while (projIter.hasNext()) {
            val p = projIter.next()
            p.age += deltaTime
            if (!p.alive || p.age > 4.0f) {
                projIter.remove()
                continue
            }

            if (p.targetUnit != null && !p.targetUnit.isDestroyed) {
                p.lastKnownTargetPos.set(p.targetUnit.position.x, p.targetUnit.position.y + 0.85f, p.targetUnit.position.z)
            } else if (p.targetBuilding != null && !p.targetBuilding.isDestroyed) {
                p.lastKnownTargetPos.set(p.targetBuilding.position.x, p.targetBuilding.position.y + 1.4f, p.targetBuilding.position.z)
            }

            scratchDir.set(p.lastKnownTargetPos).sub(p.position)
            val dist = scratchDir.len()
            val step = p.speed * deltaTime

            if (dist <= step + 0.45f) {
                applyImpact(p)
                projIter.remove()
            } else {
                scratchDir.scl(1f / dist)
                p.position.mulAdd(scratchDir, step)
                val yaw = atan2(scratchDir.x, scratchDir.z) * MathUtils.radiansToDegrees
                p.modelInstance.transform.setToTranslation(p.position)
                p.modelInstance.transform.rotate(Vector3.Y, yaw)
            }
        }

        val expIter = explosions.iterator()
        while (expIter.hasNext()) {
            val e = expIter.next()
            e.elapsed += deltaTime
            if (e.isFinished) {
                expIter.remove()
                continue
            }
            val progress = (e.elapsed / e.duration).coerceIn(0f, 1f)
            val s = e.maxScale * (0.4f + progress * 0.9f)
            e.modelInstance.transform.setToTranslation(e.position)
            e.modelInstance.transform.scale(s, s, s)
        }
    }

    private fun applyImpact(p: Projectile) {
        val heavy = p.damageType == DamageType.ARMOR_PIERCING || p.damageType == DamageType.ANTI_ARMOR
        spawnExplosion(p.lastKnownTargetPos, if (heavy) 1.55f else 0.55f)

        val tu = p.targetUnit
        if (tu != null && !tu.isDestroyed && tu.faction != p.ownerFaction) {
            val dmg = DamageSystem.computeUnitDamage(p.damage, p.damageType, tu.spec.category, tu.spec.armor)
            tu.hp = (tu.hp - dmg).coerceAtLeast(0)
            if (tu.isDestroyed) {
                spawnExplosion(Vector3(tu.position.x, tu.position.y + 1.0f, tu.position.z), 2.8f)
            }
            return
        }

        val tb = p.targetBuilding
        if (tb != null && !tb.isDestroyed && tb.faction != p.ownerFaction) {
            val dmg = DamageSystem.computeBuildingDamage(p.damage, p.damageType)
            tb.hp = (tb.hp - dmg).coerceAtLeast(0)
            if (tb.isDestroyed) {
                spawnExplosion(Vector3(tb.position.x, tb.position.y + 1.8f, tb.position.z), 4.2f)
            }
        }
    }

    fun render(modelBatch: ModelBatch, environment: Environment) {
        for (p in projectiles) {
            modelBatch.render(p.modelInstance, environment)
        }
        for (e in explosions) {
            modelBatch.render(e.modelInstance, environment)
        }
    }

    override fun dispose() {
        shellModel.dispose()
        tracerModel.dispose()
        explosionModel.dispose()
    }
}
