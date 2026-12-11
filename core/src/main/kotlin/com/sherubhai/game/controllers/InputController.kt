package com.sherubhai.game.controllers

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import kotlin.math.sqrt

class InputController : InputAdapter() {
    var moveX = 0f
    var moveY = 0f
    var camDeltaX = 0f
    var camDeltaY = 0f

    var jumpPressed = false
    var punchPressed = false
    var kickPressed = false
    var shootHeld = false
    var shootPressed = false
    var aimToggled = false
    var interactPressed = false
    var vehiclePressed = false
    var pausePressed = false
    var weaponCyclePressed = false

    var modalTapX = -1f
    var modalTapY = -1f
    var isModalOpen = false

    val joyCenter = Vector2()
    var joyRadius = 90f
    val joyKnob = Vector2()

    val btnJump = Circle()
    val btnPunch = Circle()
    val btnKick = Circle()
    val btnAim = Circle()
    val btnShoot = Circle()
    val btnInteract = Circle()
    val btnVehicle = Circle()
    val btnPause = Rectangle()
    val btnWeapon = Rectangle()

    private val pointerRoles = IntArray(10) { ROLE_NONE } // 0=none, 1=joy, 2=cam, 3=shoot
    private val lastCamPos = Array(10) { Vector2() }

    companion object {
        private const val ROLE_NONE = 0
        private const val ROLE_JOY = 1
        private const val ROLE_CAM = 2
        private const val ROLE_SHOOT = 3
    }

    fun layout(w: Float, h: Float) {
        val unit = (h / 720f).coerceIn(0.75f, 2.2f)
        joyRadius = 86f * unit
        joyCenter.set(145f * unit, 145f * unit)
        if (pointerRoles.none { it == ROLE_JOY }) joyKnob.set(joyCenter)

        val rSmall = 42f * unit
        val rBig = 52f * unit

        btnShoot.set(w - 110f * unit, 130f * unit, rBig)
        btnPunch.set(w - 230f * unit, 115f * unit, rSmall)
        btnKick.set(w - 220f * unit, 225f * unit, rSmall)
        btnJump.set(w - 105f * unit, 255f * unit, rSmall)
        btnAim.set(w - 335f * unit, 135f * unit, rSmall * 0.9f)
        btnInteract.set(w - 330f * unit, 240f * unit, rSmall * 0.9f)
        btnVehicle.set(w - 220f * unit, 335f * unit, rSmall * 0.92f)

        btnPause.set(w - 76f * unit, h - 76f * unit, 60f * unit, 60f * unit)
        btnWeapon.set(w - 265f * unit, h - 86f * unit, 175f * unit, 68f * unit)
    }

    private fun toUiY(screenY: Int): Float = Gdx.graphics.height - screenY.toFloat()

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer !in 0..9) return false
        val x = screenX.toFloat()
        val y = toUiY(screenY)

        if (isModalOpen) {
            modalTapX = x
            modalTapY = y
            return true
        }

        if (btnPause.contains(x, y)) { pausePressed = true; return true }
        if (btnWeapon.contains(x, y)) { weaponCyclePressed = true; return true }
        if (btnJump.contains(x, y)) { jumpPressed = true; return true }
        if (btnPunch.contains(x, y)) { punchPressed = true; return true }
        if (btnKick.contains(x, y)) { kickPressed = true; return true }
        if (btnAim.contains(x, y)) { aimToggled = !aimToggled; return true }
        if (btnInteract.contains(x, y)) { interactPressed = true; return true }
        if (btnVehicle.contains(x, y)) { vehiclePressed = true; return true }
        if (btnShoot.contains(x, y)) {
            shootPressed = true
            shootHeld = true
            pointerRoles[pointer] = ROLE_SHOOT
            return true
        }

        if (x < Gdx.graphics.width * 0.45f && y < Gdx.graphics.height * 0.62f) {
            pointerRoles[pointer] = ROLE_JOY
            updateJoystick(x, y)
            return true
        }

        pointerRoles[pointer] = ROLE_CAM
        lastCamPos[pointer].set(x, y)
        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (pointer !in 0..9 || isModalOpen) return false
        val x = screenX.toFloat()
        val y = toUiY(screenY)
        when (pointerRoles[pointer]) {
            ROLE_JOY -> updateJoystick(x, y)
            ROLE_CAM -> {
                camDeltaX += x - lastCamPos[pointer].x
                camDeltaY += y - lastCamPos[pointer].y
                lastCamPos[pointer].set(x, y)
            }
        }
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer !in 0..9) return false
        when (pointerRoles[pointer]) {
            ROLE_JOY -> {
                moveX = 0f
                moveY = 0f
                joyKnob.set(joyCenter)
            }
            ROLE_SHOOT -> shootHeld = false
        }
        pointerRoles[pointer] = ROLE_NONE
        return true
    }

    private fun updateJoystick(x: Float, y: Float) {
        val dx = x - joyCenter.x
        val dy = y - joyCenter.y
        val dist = sqrt(dx * dx + dy * dy)
        val clamped = dist.coerceAtMost(joyRadius)
        if (dist > 0.001f) {
            val nx = dx / dist
            val ny = dy / dist
            joyKnob.set(joyCenter.x + nx * clamped, joyCenter.y + ny * clamped)
            moveX = (nx * (clamped / joyRadius)).coerceIn(-1f, 1f)
            moveY = (ny * (clamped / joyRadius)).coerceIn(-1f, 1f)
        }
    }

    fun pollKeyboard() {
        if (isModalOpen) return
        var kx = 0f
        var ky = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) kx -= 1f
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) kx += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP)) ky += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) ky -= 1f
        if (kx != 0f || ky != 0f) {
            moveX = kx
            moveY = ky
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) jumpPressed = true
        if (Gdx.input.isKeyJustPressed(Input.Keys.J)) punchPressed = true
        if (Gdx.input.isKeyJustPressed(Input.Keys.K)) kickPressed = true
        if (Gdx.input.isKeyJustPressed(Input.Keys.E)) vehiclePressed = true
        if (Gdx.input.isKeyJustPressed(Input.Keys.R)) interactPressed = true
        if (Gdx.input.isKeyJustPressed(Input.Keys.Q)) aimToggled = !aimToggled
        if (Gdx.input.isKeyJustPressed(Input.Keys.TAB)) weaponCyclePressed = true
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) pausePressed = true
        if (Gdx.input.isKeyPressed(Input.Keys.F)) {
            if (!shootHeld) shootPressed = true
            shootHeld = true
        }
    }

    fun consumeFrameEvents() {
        jumpPressed = false
        punchPressed = false
        kickPressed = false
        shootPressed = false
        interactPressed = false
        vehiclePressed = false
        pausePressed = false
        weaponCyclePressed = false
        camDeltaX = 0f
        camDeltaY = 0f
        modalTapX = -1f
        modalTapY = -1f
    }
}