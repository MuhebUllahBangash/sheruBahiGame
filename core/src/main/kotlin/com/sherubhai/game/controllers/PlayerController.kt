package com.sherubhai.game.controllers

import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.utils.AnimationController
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.BoundingBox
import com.sherubhai.game.data.PlayerAnimState
import com.sherubhai.game.data.WeaponType
import com.sherubhai.game.managers.AudioManager
import com.sherubhai.game.managers.InventoryManager
import com.sherubhai.game.managers.WorldManager
import com.sherubhai.game.world.ProceduralModels
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

class PlayerController(
    private val models: ProceduralModels,
    private val world: WorldManager,
    private val inventory: InventoryManager,
    private val audio: AudioManager
) {
    val position = Vector3(0f, 0f, -15f)
    var rotationYaw = 0f
    var verticalVel = 0f
    var isGrounded = true

    var health = 100f
    val maxHealth = 100f
    var animState = PlayerAnimState.IDLE
    var actionTimer = 0f
    private var animTime = 0f

    private var currentOutfit = inventory.selectedOutfit
    var sheruInstance = ModelInstance(models.sheruModels[currentOutfit]!!)
    private val shadowInstance = ModelInstance(models.shadowDiscModel)

    private var animController: AnimationController? = null
    private var currentClipId: String? = null
    private var externalScale = 1f

    var isDriving = false
    var currentSpeed = 0f

    init {
        setupCharacterInstance()
    }

    private fun setupCharacterInstance() {
        if (models.hasExternalSheruModel) {
            val bounds = BoundingBox()
            sheruInstance.calculateBoundingBox(bounds)
            val h = bounds.getHeight().coerceAtLeast(0.01f)
            externalScale = if (h > 4f || h < 0.8f) 1.95f / h else 1f
        } else {
            externalScale = 1f
        }
        animController = if (sheruInstance.animations.size > 0) AnimationController(sheruInstance) else null
        currentClipId = null
    }

    fun syncOutfitIfChanged() {
        if (!models.hasExternalSheruModel && currentOutfit != inventory.selectedOutfit) {
            currentOutfit = inventory.selectedOutfit
            sheruInstance = ModelInstance(models.sheruModels[currentOutfit]!!)
            setupCharacterInstance()
        }
    }

    fun reset(x: Float = 0f, z: Float = -15f) {
        position.set(x, 0f, z)
        verticalVel = 0f
        isGrounded = true
        health = maxHealth
        isDriving = false
        actionTimer = 0f
        animState = PlayerAnimState.IDLE
    }

    fun updateOnFoot(delta: Float, input: InputController, camYaw: Float) {
        syncOutfitIfChanged()
        animTime += delta
        if (actionTimer > 0f) actionTimer -= delta

        val ix = input.moveX
        val iy = input.moveY
        val mag = sqrt(ix * ix + iy * iy).coerceAtMost(1f)

        val camRad = camYaw * MathUtils.degreesToRadians
        val forwardX = -sin(camRad)
        val forwardZ = -cos(camRad)
        val rightX = cos(camRad)
        val rightZ = -sin(camRad)

        val moveWorldX = rightX * ix + forwardX * iy
        val moveWorldZ = rightZ * ix + forwardZ * iy

        val running = mag > 0.68f && !input.aimToggled
        val speed = if (input.aimToggled) 5.2f else if (running) 10.6f else 6.0f
        currentSpeed = mag * speed

        if (mag > 0.08f) {
            position.x += moveWorldX * speed * delta
            position.z += moveWorldZ * speed * delta

            val targetYaw = if (input.aimToggled) {
                camYaw + 180f
            } else {
                atan2(moveWorldX, moveWorldZ) * MathUtils.radiansToDegrees
            }
            rotationYaw = MathUtils.lerpAngleDeg(rotationYaw, targetYaw, (delta * 12f).coerceAtMost(1f))
        } else if (input.aimToggled) {
            rotationYaw = MathUtils.lerpAngleDeg(rotationYaw, camYaw + 180f, (delta * 14f).coerceAtMost(1f))
        }

        if (input.jumpPressed && isGrounded) {
            verticalVel = 9.4f
            isGrounded = false
        }

        verticalVel -= 22f * delta
        position.y += verticalVel * delta
        if (position.y <= 0f) {
            position.y = 0f
            verticalVel = 0f
            isGrounded = true
        }

        world.resolveCircleCollision(position, 0.65f)

        animState = when {
            !isGrounded -> PlayerAnimState.JUMP
            actionTimer > 0f && animState == PlayerAnimState.PUNCH -> PlayerAnimState.PUNCH
            actionTimer > 0f && animState == PlayerAnimState.FIGHT_KICK -> PlayerAnimState.FIGHT_KICK
            mag > 0.08f && running -> PlayerAnimState.RUN
            mag > 0.08f -> PlayerAnimState.WALK
            inventory.currentWeapon != WeaponType.FISTS || input.aimToggled -> PlayerAnimState.WEAPON_HOLD
            else -> PlayerAnimState.IDLE
        }

        audio.updateFootstep(delta, isGrounded && mag > 0.15f, running)
        updateAnimations(delta)
    }

    fun updateDrivingPose(seatPos: Vector3, carYaw: Float) {
        syncOutfitIfChanged()
        position.set(seatPos)
        rotationYaw = carYaw
        animState = PlayerAnimState.DRIVING
        updateAnimations(0.016f)
    }

    fun triggerPunch() {
        animState = PlayerAnimState.PUNCH
        actionTimer = 0.28f
    }

    fun triggerKick() {
        animState = PlayerAnimState.FIGHT_KICK
        actionTimer = 0.34f
    }

    fun heal(amount: Float) {
        health = (health + amount).coerceAtMost(maxHealth)
    }

    fun takeDamage(amount: Float) {
        health = (health - amount).coerceAtLeast(0f)
    }

    private fun pickSkeletalClip(): String? {
        val anims = sheruInstance.animations
        if (anims.size == 0) return null
        val keywords = when (animState) {
            PlayerAnimState.RUN -> arrayOf("run", "sprint")
            PlayerAnimState.WALK -> arrayOf("walk")
            PlayerAnimState.JUMP -> arrayOf("jump", "fall")
            PlayerAnimState.PUNCH -> arrayOf("punch", "attack", "hit")
            PlayerAnimState.FIGHT_KICK -> arrayOf("kick", "attack")
            PlayerAnimState.DRIVING -> arrayOf("sit", "driv")
            PlayerAnimState.WEAPON_HOLD -> arrayOf("aim", "hold", "idle")
            PlayerAnimState.IDLE -> arrayOf("idle", "stand")
        }
        for (kw in keywords) {
            for (a in anims) {
                if (a.id.lowercase().contains(kw)) return a.id
            }
        }
        return anims.first().id
    }

    private fun updateAnimations(delta: Float) {
        val ctrl = animController
        if (ctrl != null) {
            val targetClip = pickSkeletalClip()
            if (targetClip != null && targetClip != currentClipId) {
                currentClipId = targetClip
                ctrl.animate(targetClip, -1, 1f, null, 0.16f)
            }
            ctrl.update(delta)
            sheruInstance.transform.setToTranslation(position)
            sheruInstance.transform.rotate(Vector3.Y, rotationYaw)
            sheruInstance.transform.scale(externalScale, externalScale, externalScale)
            shadowInstance.transform.setToTranslation(position.x, 0.06f, position.z)
            shadowInstance.transform.scale(1.15f, 1f, 1.15f)
            return
        }

        val inst = sheruInstance
        val lArm = inst.getNode("leftArm")
        val lFore = inst.getNode("leftForearm")
        val rArm = inst.getNode("rightArm")
        val rFore = inst.getNode("rightForearm")
        val lLeg = inst.getNode("leftLeg")
        val lShin = inst.getNode("leftShin")
        val rLeg = inst.getNode("rightLeg")
        val rShin = inst.getNode("rightShin")
        val torso = inst.getNode("torso")
        val head = inst.getNode("head")
        val tail = inst.getNode("tail")
        val wepNode = inst.getNode("weaponNode")

        val hasWeapon = inventory.currentWeapon != WeaponType.FISTS && animState != PlayerAnimState.DRIVING
        wepNode?.scale?.set(if (hasWeapon) 1f else 0f, if (hasWeapon) 1f else 0f, if (hasWeapon) 1f else 0f)

        lArm?.rotation?.idt(); lFore?.rotation?.idt()
        rArm?.rotation?.idt(); rFore?.rotation?.idt()
        lLeg?.rotation?.idt(); lShin?.rotation?.idt()
        rLeg?.rotation?.idt(); rShin?.rotation?.idt()
        torso?.rotation?.idt(); head?.rotation?.idt()
        tail?.rotation?.setEulerAngles(sin(animTime * (if (animState == PlayerAnimState.RUN) 9f else 3.5f)) * 16f, 0f, 0f)

        var bobY = 0f
        when (animState) {
            PlayerAnimState.IDLE -> {
                val breath = sin(animTime * 2.5f) * 3f
                lArm?.rotation?.setEulerAngles(0f, breath, -6f)
                lFore?.rotation?.setEulerAngles(0f, -12f, 0f)
                rArm?.rotation?.setEulerAngles(0f, -breath, 6f)
                rFore?.rotation?.setEulerAngles(0f, -12f, 0f)
            }
            PlayerAnimState.WALK, PlayerAnimState.RUN -> {
                val isRun = animState == PlayerAnimState.RUN
                val freq = if (isRun) 13f else 7.5f
                val amp = if (isRun) 48f else 28f
                val phase = animTime * freq
                val swing = sin(phase) * amp
                bobY = kotlin.math.abs(sin(phase)) * (if (isRun) 0.08f else 0.03f)

                lLeg?.rotation?.setEulerAngles(0f, swing, 0f)
                rLeg?.rotation?.setEulerAngles(0f, -swing, 0f)
                lShin?.rotation?.setEulerAngles(0f, max(0f, -sin(phase)) * (if (isRun) 58f else 28f) + 8f, 0f)
                rShin?.rotation?.setEulerAngles(0f, max(0f, sin(phase)) * (if (isRun) 58f else 28f) + 8f, 0f)

                lArm?.rotation?.setEulerAngles(0f, -swing * 0.85f, -7f)
                lFore?.rotation?.setEulerAngles(0f, if (isRun) -58f else -24f, 0f)
                if (hasWeapon) {
                    rArm?.rotation?.setEulerAngles(0f, -45f, 0f)
                    rFore?.rotation?.setEulerAngles(0f, -45f, 0f)
                } else {
                    rArm?.rotation?.setEulerAngles(0f, swing * 0.85f, 7f)
                    rFore?.rotation?.setEulerAngles(0f, if (isRun) -58f else -24f, 0f)
                }
                torso?.rotation?.setEulerAngles(0f, if (isRun) 14f else 4f, 0f)
            }
            PlayerAnimState.JUMP -> {
                lArm?.rotation?.setEulerAngles(0f, -110f, -22f)
                lFore?.rotation?.setEulerAngles(0f, -35f, 0f)
                rArm?.rotation?.setEulerAngles(0f, -110f, 22f)
                rFore?.rotation?.setEulerAngles(0f, -35f, 0f)
                lLeg?.rotation?.setEulerAngles(0f, -38f, 0f)
                lShin?.rotation?.setEulerAngles(0f, 55f, 0f)
                rLeg?.rotation?.setEulerAngles(0f, 18f, 0f)
                rShin?.rotation?.setEulerAngles(0f, 25f, 0f)
            }
            PlayerAnimState.PUNCH -> {
                rArm?.rotation?.setEulerAngles(-18f, -92f, 0f)
                rFore?.rotation?.setEulerAngles(0f, -12f, 0f)
                lArm?.rotation?.setEulerAngles(15f, -35f, -10f)
                lFore?.rotation?.setEulerAngles(0f, -75f, 0f)
                torso?.rotation?.setEulerAngles(-26f, 12f, 0f)
            }
            PlayerAnimState.FIGHT_KICK -> {
                rLeg?.rotation?.setEulerAngles(0f, -85f, 10f)
                rShin?.rotation?.setEulerAngles(0f, 12f, 0f)
                lArm?.rotation?.setEulerAngles(0f, -45f, -18f)
                rArm?.rotation?.setEulerAngles(0f, 35f, 18f)
                torso?.rotation?.setEulerAngles(18f, -14f, 0f)
            }
            PlayerAnimState.WEAPON_HOLD -> {
                rArm?.rotation?.setEulerAngles(0f, -65f, 0f)
                rFore?.rotation?.setEulerAngles(0f, -25f, 0f)
                lArm?.rotation?.setEulerAngles(16f, -45f, 10f)
                lFore?.rotation?.setEulerAngles(0f, -40f, 0f)
            }
            PlayerAnimState.DRIVING -> {
                lLeg?.rotation?.setEulerAngles(0f, -78f, 0f)
                lShin?.rotation?.setEulerAngles(0f, 75f, 0f)
                rLeg?.rotation?.setEulerAngles(0f, -78f, 0f)
                rShin?.rotation?.setEulerAngles(0f, 75f, 0f)
                lArm?.rotation?.setEulerAngles(0f, -52f, 12f)
                lFore?.rotation?.setEulerAngles(0f, -28f, 0f)
                rArm?.rotation?.setEulerAngles(0f, -52f, -12f)
                rFore?.rotation?.setEulerAngles(0f, -28f, 0f)
            }
        }

        inst.calculateTransforms()
        inst.transform.setToTranslation(position.x, position.y + bobY, position.z)
        inst.transform.rotate(Vector3.Y, rotationYaw)

        shadowInstance.transform.setToTranslation(position.x, 0.06f, position.z)
        shadowInstance.transform.scale(1.1f, 1f, 1.1f)
    }

    fun getForwardDirection(out: Vector3): Vector3 {
        val rad = rotationYaw * MathUtils.degreesToRadians
        return out.set(sin(rad), 0f, cos(rad)).nor()
    }

    fun render(batch: ModelBatch, camPos: Vector3) {
        if (!isDriving) {
            batch.render(shadowInstance)
        }
        batch.render(sheruInstance, world.environment)
    }
}