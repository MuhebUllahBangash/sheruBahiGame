package com.sherubhai.game.managers

import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.controllers.InputController
import com.sherubhai.game.controllers.PlayerController
import com.sherubhai.game.data.VehicleType
import com.sherubhai.game.world.ProceduralModels
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class VehicleEntity(
    val type: VehicleType,
    val inst: ModelInstance,
    val shadowInst: ModelInstance,
    var isTrafficAi: Boolean = false,
    var isPoliceAi: Boolean = false
) {
    val pos = Vector3()
    var yaw = 0f
    var speed = 0f
    var health = type.maxHealth
    var occupied = false
    var aiAxisZ = true
    var aiDir = 1f
    var wheelAngle = 0f
}

class VehicleManager(
    private val models: ProceduralModels,
    private val world: WorldManager,
    private val settings: SettingsManager,
    private val inventory: InventoryManager,
    private val audio: AudioManager
) {
    val vehicles = ArrayList<VehicleEntity>()
    var playerVehicle: VehicleEntity? = null
    private val tmpVec = Vector3()

    init {
        spawnInitialVehicles()
    }

    fun spawnInitialVehicles() {
        vehicles.clear()
        playerVehicle = null

        // Player's unlocked/selected vehicle near spawn + garage
        spawnVehicle(inventory.selectedVehicle, 8f, -15f, 0f, isTraffic = false)
        spawnVehicle(VehicleType.MOTORCYCLE, -36f, -32f, 90f, isTraffic = false)
        spawnVehicle(VehicleType.SPORTS_CAR, -44f, -32f, 90f, isTraffic = false)
        spawnVehicle(VehicleType.POLICE_CAR, 42f, -26f, 0f, isTraffic = false)

        // Moving City Traffic Pool
        val lanes = arrayOf(
            Triple(-77f, -110f, true),
            Triple(3f, 110f, true),
            Triple(83f, -100f, true),
            Triple(-100f, -3f, false),
            Triple(100f, 83f, false),
            Triple(-40f, -77f, false),
            Triple(40f, 3f, false)
        )
        for ((idx, lane) in lanes.withIndex()) {
            val type = if (idx % 3 == 0) VehicleType.MOTORCYCLE else VehicleType.CITY_SEDAN
            val v = spawnVehicle(type, lane.first, lane.second, if (lane.third) 0f else 90f, isTraffic = true)
            v.aiAxisZ = lane.third
            v.aiDir = if (idx % 2 == 0) 1f else -1f
            v.yaw = if (v.aiAxisZ) (if (v.aiDir > 0f) 0f else 180f) else (if (v.aiDir > 0f) 90f else -90f)
        }
    }

    fun spawnVehicle(type: VehicleType, x: Float, z: Float, yawDeg: Float, isTraffic: Boolean, isPolice: Boolean = false): VehicleEntity {
        val inst = ModelInstance(models.vehicleModels[type]!!)
        val shadow = ModelInstance(models.shadowDiscModel)
        val v = VehicleEntity(type, inst, shadow, isTraffic, isPolice)
        v.pos.set(x, 0f, z)
        v.yaw = yawDeg
        updateTransform(v, 0f)
        vehicles.add(v)
        return v
    }

    fun tryToggleEnterExit(player: PlayerController): Boolean {
        val current = playerVehicle
        if (current != null) {
            // Exit vehicle
            val rad = current.yaw * MathUtils.degreesToRadians
            val sideX = cos(rad) * 2.3f
            val sideZ = -sin(rad) * 2.3f
            player.position.set(current.pos.x + sideX, 0f, current.pos.z + sideZ)
            world.resolveCircleCollision(player.position, 0.65f)
            player.isDriving = false
            current.occupied = false
            playerVehicle = null
            audio.updateEngine(false, 0f)
            audio.playClick()
            return true
        }

        // Find nearest vehicle within 4.5m
        var nearest: VehicleEntity? = null
        var bestDist = 4.5f * 4.5f
        for (v in vehicles) {
            if (v.health <= 0f) continue
            val d2 = v.pos.dst2(player.position)
            if (d2 < bestDist) {
                bestDist = d2
                nearest = v
            }
        }
        if (nearest != null) {
            nearest.isTrafficAi = false
            nearest.isPoliceAi = false
            nearest.occupied = true
            playerVehicle = nearest
            player.isDriving = true
            audio.playClick()
            return true
        }
        return false
    }

    fun update(delta: Float, input: InputController, player: PlayerController) {
        val maxTraffic = settings.graphicsQuality.maxTraffic
        var activeTraffic = 0

        for (v in vehicles) {
            if (v == playerVehicle) {
                drivePlayerVehicle(v, delta, input, player)
            } else if (v.isTrafficAi && !v.isPoliceAi) {
                activeTraffic++
                if (activeTraffic <= maxTraffic) {
                    updateTrafficAi(v, delta, player.position)
                }
            } else {
                v.speed = MathUtils.lerp(v.speed, 0f, (delta * 3f).coerceAtMost(1f))
                moveVehicle(v, delta)
            }
        }
    }

    private fun drivePlayerVehicle(v: VehicleEntity, delta: Float, input: InputController, player: PlayerController) {
        val throttle = input.moveY
        val steer = -input.moveX

        if (abs(throttle) > 0.08f) {
            v.speed += throttle * v.type.accel * delta
        } else {
            v.speed = MathUtils.lerp(v.speed, 0f, (delta * 2.4f).coerceAtMost(1f))
        }
        v.speed = v.speed.coerceIn(-v.type.maxSpeed * 0.4f, v.type.maxSpeed)

        if (abs(v.speed) > 0.6f) {
            val dirSign = if (v.speed >= 0f) 1f else -1f
            v.yaw += steer * v.type.handling * 45f * delta * dirSign
        }

        val prevX = v.pos.x
        val prevZ = v.pos.z
        moveVehicle(v, delta)

        // Check building collision damage
        val moved = Vector3.dst(prevX, 0f, prevZ, v.pos.x, 0f, v.pos.z)
        if (abs(v.speed) > 12f && moved < abs(v.speed) * delta * 0.25f) {
            v.speed *= -0.25f
        }

        // Seat Sheru inside/on vehicle
        val rad = v.yaw * MathUtils.degreesToRadians
        val seatY = if (v.type.isBike) 0.55f else 0.35f
        tmpVec.set(v.pos.x - sin(rad) * 0.1f, seatY, v.pos.z - cos(rad) * 0.1f)
        player.updateDrivingPose(tmpVec, v.yaw)
        player.currentSpeed = abs(v.speed)
        audio.updateEngine(true, abs(v.speed) / v.type.maxSpeed)
    }

    private fun updateTrafficAi(v: VehicleEntity, delta: Float, playerPos: Vector3) {
        // Stop briefly at red lights near intersections
        var shouldStop = false
        for (tl in world.trafficLightsPos) {
            if (v.pos.dst2(tl) < 16f * 16f && v.pos.dst2(tl) > 8f * 8f) {
                val redForMe = (v.aiAxisZ && world.trafficPhase == 2) || (!v.aiAxisZ && world.trafficPhase == 0)
                if (redForMe) shouldStop = true
            }
        }
        if (v.pos.dst2(playerPos) < 7.5f * 7.5f) shouldStop = true

        v.speed = MathUtils.lerp(v.speed, if (shouldStop) 0f else 11f, (delta * 3.5f).coerceAtMost(1f))
        moveVehicle(v, delta)

        // Wrap around city road loop
        if (v.pos.x > 142f) v.pos.x = -142f
        if (v.pos.x < -142f) v.pos.x = 142f
        if (v.pos.z > 142f) v.pos.z = -142f
        if (v.pos.z < -142f) v.pos.z = 142f
    }

    fun moveVehicle(v: VehicleEntity, delta: Float) {
        val rad = v.yaw * MathUtils.degreesToRadians
        v.pos.x += sin(rad) * v.speed * delta
        v.pos.z += cos(rad) * v.speed * delta
        world.resolveCircleCollision(v.pos, if (v.type.isBike) 1.0f else 1.85f)
        v.wheelAngle += v.speed * delta * 60f
        updateTransform(v, delta)
    }

    private fun updateTransform(v: VehicleEntity, delta: Float) {
        v.inst.transform.setToTranslation(v.pos)
        v.inst.transform.rotate(Vector3.Y, v.yaw)

        val wheels = arrayOf("wheelFL", "wheelFR", "wheelRL", "wheelRR")
        for (wId in wheels) {
            v.inst.getNode(wId)?.rotation?.setEulerAngles(0f, v.wheelAngle, 0f)
        }
        v.inst.calculateTransforms()

        v.shadowInst.transform.setToTranslation(v.pos.x, 0.05f, v.pos.z)
        v.shadowInst.transform.rotate(Vector3.Y, v.yaw)
        if (v.type.isBike) v.shadowInst.transform.scale(1.1f, 1f, 2.3f)
        else v.shadowInst.transform.scale(2.5f, 1f, 4.9f)
    }

    fun isNearVehicle(playerPos: Vector3): Boolean {
        if (playerVehicle != null) return true
        for (v in vehicles) {
            if (v.pos.dst2(playerPos) < 4.5f * 4.5f) return true
        }
        return false
    }

    fun render(batch: ModelBatch, cam: PerspectiveCamera) {
        val maxD2 = settings.graphicsQuality.drawDistance * settings.graphicsQuality.drawDistance
        for (v in vehicles) {
            if (v.pos.dst2(cam.position) <= maxD2 && cam.frustum.sphereInFrustum(v.pos, 3.5f)) {
                batch.render(v.shadowInst)
                batch.render(v.inst, world.environment)
            }
        }
    }
}