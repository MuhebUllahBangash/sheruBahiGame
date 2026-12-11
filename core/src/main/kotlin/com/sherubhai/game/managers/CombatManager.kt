package com.sherubhai.game.managers

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.controllers.InputController
import com.sherubhai.game.controllers.PlayerController
import com.sherubhai.game.data.DamageIndicator
import com.sherubhai.game.data.WeaponType
import com.sherubhai.game.world.ProceduralModels

class Projectile(models: ProceduralModels) {
    var active = false
    val pos = Vector3()
    val vel = Vector3()
    var life = 0f
    var damage = 25f
    val inst = ModelInstance(models.bulletModel)
}

class SparkParticle(models: ProceduralModels) {
    var active = false
    val pos = Vector3()
    val vel = Vector3()
    var life = 0f
    val inst = ModelInstance(models.particleBoxModel)
}

class CombatManager(
    private val models: ProceduralModels,
    private val inventory: InventoryManager,
    private val npcManager: NPCManager,
    private val audio: AudioManager,
    private val policeManager: PoliceManager
) {
    private val bullets = Array(24) { Projectile(models) }
    private val particles = Array(32) { SparkParticle(models) }
    val damageIndicators = Array(14) { DamageIndicator() }

    private var fireCooldown = 0f
    private val fwd = Vector3()

    fun update(delta: Float, input: InputController, player: PlayerController, camYaw: Float) {
        if (fireCooldown > 0f) fireCooldown -= delta

        if (input.weaponCyclePressed) {
            inventory.cycleWeapon()
            audio.playClick()
        }

        if (!player.isDriving) {
            if (input.punchPressed && fireCooldown <= 0f) {
                player.triggerPunch()
                performMelee(player, WeaponType.FISTS.damage, WeaponType.FISTS.range)
                fireCooldown = WeaponType.FISTS.fireRate
            } else if (input.kickPressed && fireCooldown <= 0f) {
                player.triggerKick()
                performMelee(player, 32f, 3.0f)
                fireCooldown = 0.42f
            } else if ((input.shootPressed || input.shootHeld) && fireCooldown <= 0f) {
                val wep = inventory.currentWeapon
                if (wep.isRanged) {
                    if (inventory.consumeAmmo(wep)) {
                        spawnBullet(player, wep, if (input.aimToggled) camYaw + 180f else player.rotationYaw)
                        fireCooldown = wep.fireRate
                        audio.playShoot()
                    } else {
                        fireCooldown = 0.35f
                    }
                } else {
                    player.triggerPunch()
                    performMelee(player, wep.damage, wep.range)
                    fireCooldown = wep.fireRate
                }
            }
        }

        // Update bullets
        for (b in bullets) {
            if (!b.active) continue
            b.life -= delta
            b.pos.mulAdd(b.vel, delta)
            b.inst.transform.setToTranslation(b.pos)
            if (b.life <= 0f) {
                b.active = false
                continue
            }
            for (n in npcManager.npcs) {
                if (n.health <= 0f || n.role == NpcRole.FRIEND) continue
                val dx = n.pos.x - b.pos.x
                val dz = n.pos.z - b.pos.z
                if (dx * dx + dz * dz < 1.1f * 1.1f) {
                    applyHitToNpc(n, b.damage)
                    b.active = false
                    break
                }
            }
        }

        // Update spark particles
        for (p in particles) {
            if (!p.active) continue
            p.life -= delta
            p.vel.y -= 14f * delta
            p.pos.mulAdd(p.vel, delta)
            p.inst.transform.setToTranslation(p.pos)
            val s = (p.life * 2.5f).coerceIn(0.1f, 1f)
            p.inst.transform.scale(s, s, s)
            if (p.life <= 0f) p.active = false
        }

        // Update floating damage text timers
        for (d in damageIndicators) {
            if (!d.active) continue
            d.timer -= delta
            d.worldPos.y += 1.5f * delta
            if (d.timer <= 0f) d.active = false
        }
    }

    private fun performMelee(player: PlayerController, dmg: Float, range: Float) {
        audio.playPunch()
        player.getForwardDirection(fwd)
        var hitAny = false
        for (n in npcManager.npcs) {
            if (n.health <= 0f || n.role == NpcRole.FRIEND) continue
            val dx = n.pos.x - player.position.x
            val dz = n.pos.z - player.position.z
            val d2 = dx * dx + dz * dz
            if (d2 <= range * range) {
                applyHitToNpc(n, dmg)
                n.pos.x += fwd.x * 0.9f
                n.pos.z += fwd.z * 0.9f
                hitAny = true
            }
        }
        if (hitAny) {
            spawnSparks(player.position.x + fwd.x * 1.2f, 1.3f, player.position.z + fwd.z * 1.2f)
        }
    }

    private fun spawnBullet(player: PlayerController, wep: WeaponType, yawDeg: Float) {
        val b = bullets.firstOrNull { !it.active } ?: return
        val rad = yawDeg * MathUtils.degreesToRadians
        val dirX = kotlin.math.sin(rad)
        val dirZ = kotlin.math.cos(rad)
        b.active = true
        b.pos.set(player.position.x + dirX * 0.9f, 1.35f, player.position.z + dirZ * 0.9f)
        b.vel.set(dirX * 52f, 0f, dirZ * 52f)
        b.life = wep.range / 52f
        b.damage = wep.damage
        b.inst.transform.setToTranslation(b.pos)
    }

    private fun applyHitToNpc(n: NpcEntity, dmg: Float) {
        n.health -= dmg
        spawnSparks(n.pos.x, 1.25f, n.pos.z)
        spawnDamageText("-${dmg.toInt()}", n.pos.x, 2.2f, n.pos.z, Color.GOLD)

        if (n.role == NpcRole.CIVILIAN || n.role == NpcRole.POLICE) {
            policeManager.addCrimeHeat(1)
        }
        if (n.health <= 0f) {
            n.health = 0f
            val bonus = when (n.role) {
                NpcRole.BOSS -> 250
                NpcRole.GANG -> 45
                NpcRole.POLICE -> 35
                else -> 15
            }
            inventory.addCash(bonus)
            spawnDamageText("+$bonus$", n.pos.x, 2.7f, n.pos.z, Color.GREEN)
        }
    }

    fun spawnDamageText(txt: String, x: Float, y: Float, z: Float, color: Color) {
        val ind = damageIndicators.firstOrNull { !it.active } ?: return
        ind.active = true
        ind.text = txt
        ind.worldPos.set(x, y, z)
        ind.timer = 0.85f
        ind.color.set(color)
    }

    private fun spawnSparks(x: Float, y: Float, z: Float) {
        var count = 0
        for (p in particles) {
            if (!p.active) {
                p.active = true
                p.pos.set(x, y, z)
                p.vel.set(MathUtils.random(-4f, 4f), MathUtils.random(2f, 6f), MathUtils.random(-4f, 4f))
                p.life = 0.35f
                count++
                if (count >= 5) break
            }
        }
    }

    fun render(batch: ModelBatch) {
        for (b in bullets) if (b.active) batch.render(b.inst)
        for (p in particles) if (p.active) batch.render(p.inst)
    }
}