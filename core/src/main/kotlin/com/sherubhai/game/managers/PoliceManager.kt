package com.sherubhai.game.managers

import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.data.VehicleType
import kotlin.math.atan2

class PoliceManager(
    private val npcManager: NPCManager,
    private val vehicleManager: VehicleManager,
    private val audio: AudioManager
) {
    var wantedStars = 0
        private set
    private var heatPoints = 0
    private var decayTimer = 0f
    private var spawnCooldown = 0f

    fun addCrimeHeat(points: Int) {
        heatPoints = (heatPoints + points).coerceAtMost(12)
        val newStars = when {
            heatPoints >= 9 -> 3
            heatPoints >= 4 -> 2
            heatPoints >= 1 -> 1
            else -> 0
        }
        if (newStars > wantedStars) wantedStars = newStars
        decayTimer = 14f
    }

    fun setWanted(stars: Int) {
        wantedStars = stars.coerceIn(0, 3)
        heatPoints = wantedStars * 4
        decayTimer = 16f
    }

    fun clearWanted() {
        wantedStars = 0
        heatPoints = 0
        decayTimer = 0f
        npcManager.clearRole(NpcRole.POLICE)
        vehicleManager.vehicles.removeAll { it.isPoliceAi && !it.occupied }
        audio.updateSiren(0)
    }

    fun update(delta: Float, playerPos: Vector3) {
        audio.updateSiren(wantedStars)
        if (wantedStars <= 0) return

        // Check distance from police units to allow escaping
        var nearestPoliceDist2 = Float.MAX_VALUE
        for (n in npcManager.npcs) {
            if (n.role == NpcRole.POLICE && n.health > 0f) {
                nearestPoliceDist2 = minOf(nearestPoliceDist2, n.pos.dst2(playerPos))
            }
        }
        for (v in vehicleManager.vehicles) {
            if (v.isPoliceAi && !v.occupied) {
                nearestPoliceDist2 = minOf(nearestPoliceDist2, v.pos.dst2(playerPos))
                chaseWithPoliceCar(v, delta, playerPos)
            }
        }

        if (nearestPoliceDist2 > 42f * 42f) {
            decayTimer -= delta
        } else {
            decayTimer = (decayTimer - delta * 0.25f).coerceAtLeast(4f)
        }

        if (decayTimer <= 0f) {
            wantedStars--
            heatPoints = wantedStars * 3
            decayTimer = 11f
            if (wantedStars <= 0) clearWanted()
            return
        }

        spawnCooldown -= delta
        if (spawnCooldown <= 0f) {
            spawnCooldown = 6f
            val activeOfficers = npcManager.npcs.count { it.role == NpcRole.POLICE && it.health > 0f }
            if (activeOfficers < wantedStars * 2) {
                val ang = MathUtils.random(0f, 360f) * MathUtils.degreesToRadians
                val sx = (playerPos.x + kotlin.math.sin(ang) * 28f).coerceIn(-140f, 140f)
                val sz = (playerPos.z + kotlin.math.cos(ang) * 28f).coerceIn(-140f, 140f)
                npcManager.createNpc(NpcRole.POLICE, sx, sz, 75f)
            }
            val activeCars = vehicleManager.vehicles.count { it.isPoliceAi && !it.occupied }
            if (wantedStars >= 2 && activeCars < 1) {
                val sx = (playerPos.x + 38f).coerceIn(-135f, 135f)
                val sz = (playerPos.z + 38f).coerceIn(-135f, 135f)
                vehicleManager.spawnVehicle(VehicleType.POLICE_CAR, sx, sz, 0f, isTraffic = false, isPolice = true)
            }
        }
    }

    private fun chaseWithPoliceCar(car: VehicleEntity, delta: Float, target: Vector3) {
        val dx = target.x - car.pos.x
        val dz = target.z - car.pos.z
        val dist2 = dx * dx + dz * dz
        val targetYaw = atan2(dx, dz) * MathUtils.radiansToDegrees
        car.yaw = MathUtils.lerpAngleDeg(car.yaw, targetYaw, (delta * 3.5f).coerceAtMost(1f))
        car.speed = if (dist2 > 10f * 10f) 21f else 6f
        vehicleManager.moveVehicle(car, delta)
    }
}