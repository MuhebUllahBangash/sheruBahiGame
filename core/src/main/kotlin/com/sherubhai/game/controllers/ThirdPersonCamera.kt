package com.sherubhai.game.controllers

import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.managers.SettingsManager
import kotlin.math.cos
import kotlin.math.sin

class ThirdPersonCamera(
    val camera: PerspectiveCamera,
    private val settings: SettingsManager
) {
    var yaw = 180f
    var pitch = 20f
    private var currentDist = 7.5f
    private val targetLook = Vector3()
    private val desiredCamPos = Vector3()

    fun update(delta: Float, targetPos: Vector3, input: InputController, isDriving: Boolean, isAiming: Boolean, vehicleYaw: Float) {
        val sens = 0.24f * settings.cameraSensitivity
        yaw -= input.camDeltaX * sens
        pitch = (pitch - input.camDeltaY * sens * 0.7f).coerceIn(8f, 56f)

        if (isDriving && kotlin.math.abs(input.camDeltaX) < 0.5f) {
            val targetYaw = vehicleYaw + 180f
            yaw = MathUtils.lerpAngleDeg(yaw, targetYaw, (delta * 2.5f).coerceAtMost(1f))
        }

        val targetDist = when {
            isAiming -> 4.2f
            isDriving -> 10.2f
            else -> 7.4f
        }
        currentDist = MathUtils.lerp(currentDist, targetDist, (delta * 7f).coerceAtMost(1f))

        val radYaw = MathUtils.degreesToRadians * yaw
        val radPitch = MathUtils.degreesToRadians * pitch
        val horiz = currentDist * cos(radPitch)
        val vert = currentDist * sin(radPitch)

        val sideOffset = if (isAiming) 0.85f else 0f
        val rightX = cos(radYaw) * sideOffset
        val rightZ = -sin(radYaw) * sideOffset

        targetLook.set(targetPos.x + rightX, targetPos.y + (if (isDriving) 1.6f else 1.75f), targetPos.z + rightZ)
        desiredCamPos.set(
            targetLook.x + horiz * sin(radYaw),
            (targetLook.y + vert).coerceAtLeast(1.1f),
            targetLook.z + horiz * cos(radYaw)
        )

        val smooth = (delta * 12f).coerceAtMost(1f)
        camera.position.lerp(desiredCamPos, smooth)
        camera.lookAt(targetLook)
        camera.up.set(Vector3.Y)
        camera.update()
    }
}