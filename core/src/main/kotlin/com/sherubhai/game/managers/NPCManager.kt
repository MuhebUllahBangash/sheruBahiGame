package com.sherubhai.game.managers

import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.world.ProceduralModels
import kotlin.math.atan2
import kotlin.math.sin

enum class NpcRole { CIVILIAN, GANG, POLICE, BOSS, FRIEND }

class NpcEntity(
    val role: NpcRole,
    val inst: ModelInstance,
    val shadowInst: ModelInstance
) {
    var active = true
    val pos = Vector3()
    var yaw = 0f
    var health = 60f
    var maxHealth = 60f
    var attackCooldown = 0f
    var walkTime = 0f
    var wanderAngle = 0f
    var wanderTimer = 0f
    var defeatedTimer = 0f
}

class NPCManager(
    private val models: ProceduralModels,
    private val world: WorldManager,
    private val settings: SettingsManager
) {
    val npcs = ArrayList<NpcEntity>()

    init {
        spawnAmbientCivilians()
    }

    fun spawnAmbientCivilians() {
        npcs.removeAll { it.role == NpcRole.CIVILIAN }
        val spots = arrayOf(
            -12f to -12f, 12f to 12f, -30f to 10f, 30f to -10f,
            -70f to -30f, 70f to 30f, -40f to 88f, 40f to 60f,
            -12f to 65f, 12f to -65f, 65f to -12f, -65f to 12f,
            25f to 90f, -25f to -90f
        )
        for ((i, s) in spots.withIndex()) {
            val e = createNpc(NpcRole.CIVILIAN, s.first, s.second, 50f)
            e.wanderAngle = (i * 55f) % 360f
        }
    }

    fun createNpc(role: NpcRole, x: Float, z: Float, maxHp: Float): NpcEntity {
        val m = when (role) {
            NpcRole.CIVILIAN -> models.npcCivModel
            NpcRole.GANG -> models.npcGangModel
            NpcRole.POLICE -> models.npcPoliceModel
            NpcRole.BOSS -> models.npcBossModel
            NpcRole.FRIEND -> models.npcFriendModel
        }
        val npc = NpcEntity(role, ModelInstance(m), ModelInstance(models.shadowDiscModel))
        npc.pos.set(x, 0f, z)
        npc.health = maxHp
        npc.maxHealth = maxHp
        npcs.add(npc)
        return npc
    }

    fun clearRole(role: NpcRole) {
        npcs.removeAll { it.role == role }
    }

    fun update(delta: Float, playerPos: Vector3, playerCarDamage: (Float) -> Unit, onPlayerHit: (Float) -> Unit, isPlayerDriving: Boolean, carSpeed: Float) {
        val maxPeds = settings.graphicsQuality.maxPeds
        var civDrawn = 0

        val it = npcs.iterator()
        while (it.hasNext()) {
            val n = it.next()
            if (!n.active) continue

            // Defeat fall-down animation
            if (n.health <= 0f) {
                n.defeatedTimer += delta
                n.inst.transform.setToTranslation(n.pos.x, 0.25f, n.pos.z)
                n.inst.transform.rotate(Vector3.Y, n.yaw)
                n.inst.transform.rotate(Vector3.X, 90f)
                if (n.defeatedTimer > 2.2f) {
                    if (n.role == NpcRole.CIVILIAN) {
                        // Pool reuse: respawn civilian elsewhere
                        n.health = n.maxHealth
                        n.defeatedTimer = 0f
                        n.pos.set(MathUtils.random(-90f, 90f), 0f, MathUtils.random(-90f, 90f))
                    } else {
                        it.remove()
                    }
                }
                continue
            }

            if (n.role == NpcRole.CIVILIAN) {
                civDrawn++
                if (civDrawn > maxPeds) continue
            }

            if (n.attackCooldown > 0f) n.attackCooldown -= delta

            // Vehicle knock-down check
            if (isPlayerDriving && carSpeed > 6f && n.role != NpcRole.FRIEND) {
                if (n.pos.dst2(playerPos) < 2.3f * 2.3f) {
                    n.health = 0f
                    playerCarDamage(1f)
                    continue
                }
            }

            when (n.role) {
                NpcRole.CIVILIAN -> updateWander(n, delta, 2.4f)
                NpcRole.FRIEND -> {
                    // Stay still or follow closely if close
                    n.inst.transform.setToTranslation(n.pos)
                    n.inst.transform.rotate(Vector3.Y, n.yaw)
                }
                NpcRole.GANG, NpcRole.POLICE, NpcRole.BOSS -> {
                    val dist2 = n.pos.dst2(playerPos)
                    val aggroDist = if (n.role == NpcRole.POLICE) 55f else 36f
                    if (dist2 < aggroDist * aggroDist) {
                        val dx = playerPos.x - n.pos.x
                        val dz = playerPos.z - n.pos.z
                        n.yaw = atan2(dx, dz) * MathUtils.radiansToDegrees
                        val stopRange = if (n.role == NpcRole.BOSS) 2.5f else 1.9f
                        if (dist2 > stopRange * stopRange) {
                            val spd = when (n.role) {
                                NpcRole.BOSS -> 5.6f
                                NpcRole.POLICE -> 6.0f
                                else -> 4.9f
                            }
                            val len = kotlin.math.sqrt(dist2)
                            n.pos.x += (dx / len) * spd * delta
                            n.pos.z += (dz / len) * spd * delta
                            animateWalk(n, delta, 8f)
                        } else if (n.attackCooldown <= 0f) {
                            val dmg = when (n.role) {
                                NpcRole.BOSS -> 15f
                                NpcRole.POLICE -> 9f
                                else -> 7f
                            }
                            onPlayerHit(dmg)
                            n.attackCooldown = 1.05f
                        }
                    } else {
                        updateWander(n, delta, 2.2f)
                    }
                }
            }

            world.resolveCircleCollision(n.pos, 0.55f)
            n.inst.calculateTransforms()
            n.inst.transform.setToTranslation(n.pos)
            n.inst.transform.rotate(Vector3.Y, n.yaw)
            n.shadowInst.transform.setToTranslation(n.pos.x, 0.05f, n.pos.z)
        }
    }

    private fun updateWander(n: NpcEntity, delta: Float, speed: Float) {
        n.wanderTimer -= delta
        if (n.wanderTimer <= 0f) {
            n.wanderTimer = MathUtils.random(2.5f, 5.5f)
            n.wanderAngle += MathUtils.random(-95f, 95f)
        }
        val rad = n.wanderAngle * MathUtils.degreesToRadians
        n.pos.x += sin(rad) * speed * delta
        n.pos.z += kotlin.math.cos(rad) * speed * delta
        n.yaw = n.wanderAngle
        animateWalk(n, delta, 5.5f)
    }

    private fun animateWalk(n: NpcEntity, delta: Float, freq: Float) {
        n.walkTime += delta
        val swing = sin(n.walkTime * freq) * 28f
        n.inst.getNode("leftLeg")?.rotation?.setEulerAngles(0f, swing, 0f)
        n.inst.getNode("rightLeg")?.rotation?.setEulerAngles(0f, -swing, 0f)
        n.inst.getNode("leftArm")?.rotation?.setEulerAngles(0f, -swing * 0.6f, 0f)
        n.inst.getNode("rightArm")?.rotation?.setEulerAngles(0f, swing * 0.6f, 0f)
    }

    fun render(batch: ModelBatch, cam: PerspectiveCamera) {
        val maxD2 = settings.graphicsQuality.drawDistance * settings.graphicsQuality.drawDistance
        for (n in npcs) {
            if (n.pos.dst2(cam.position) <= maxD2 && cam.frustum.sphereInFrustum(n.pos, 2f)) {
                batch.render(n.shadowInst)
                batch.render(n.inst, world.environment)
            }
        }
    }
}