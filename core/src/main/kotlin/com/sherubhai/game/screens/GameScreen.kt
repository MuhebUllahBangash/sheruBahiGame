package com.sherubhai.game.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.SheruGame
import com.sherubhai.game.controllers.InputController
import com.sherubhai.game.controllers.PlayerController
import com.sherubhai.game.controllers.ThirdPersonCamera
import com.sherubhai.game.data.VehicleType
import com.sherubhai.game.data.WeaponType
import com.sherubhai.game.managers.*
import com.sherubhai.game.world.ProceduralModels

class GameScreen(
    private val game: SheruGame,
    initialMissionIndex: Int
) : Screen {
    private val models = ProceduralModels()
    private val modelBatch = ModelBatch(DefaultShaderProvider(DefaultShader.Config().apply { numDirectionalLights = 2; numPointLights = 2; numBones = 64 }))
    private val spriteBatch = SpriteBatch()
    private val shapes = ShapeRenderer()
    private val font = BitmapFont()

    private val cam3D = PerspectiveCamera(62f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat()).apply {
        near = 0.3f
        far = 260f
    }

    private val world = WorldManager(models, game.settings)
    private val input = InputController()
    private val tpCamera = ThirdPersonCamera(cam3D, game.settings)
    private val player = PlayerController(models, world, game.inventory, game.audio)
    private val vehicleManager = VehicleManager(models, world, game.settings, game.inventory, game.audio)
    private val npcManager = NPCManager(models, world, game.settings)
    private val policeManager = PoliceManager(npcManager, vehicleManager, game.audio)
    private val combatManager = CombatManager(models, game.inventory, npcManager, game.audio, policeManager)
    private val missionManager = MissionManager(
        models, game.saveManager, game.inventory, npcManager, vehicleManager, policeManager, game.audio
    )
    private val hud = HUDManager(font, shapes, spriteBatch)

    private var appPaused = false

    init {
        missionManager.startMission(initialMissionIndex)
    }

    override fun show() {
        input.layout(Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat())
        Gdx.input.inputProcessor = input
        game.audio.startMusic()
    }

    override fun render(delta: Float) {
        if (appPaused) return
        val dt = delta.coerceAtMost(0.05f)

        input.isModalOpen = hud.overlayMode != HUDManager.OverlayMode.NONE
        input.pollKeyboard()

        if (input.pausePressed) {
            game.audio.playClick()
            hud.overlayMode = if (hud.overlayMode == HUDManager.OverlayMode.NONE)
                HUDManager.OverlayMode.PAUSE else HUDManager.OverlayMode.NONE
        }

        if (hud.overlayMode != HUDManager.OverlayMode.NONE) {
            handleOverlayInput()
        } else {
            updateGameplay(dt)
        }

        val sky = world.getSkyColor()
        Gdx.gl.glViewport(0, 0, Gdx.graphics.width, Gdx.graphics.height)
        Gdx.gl.glClearColor(sky.r, sky.g, sky.b, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)

        modelBatch.begin(cam3D)
        world.render(modelBatch, cam3D)
        vehicleManager.render(modelBatch, cam3D)
        npcManager.render(modelBatch, cam3D)
        player.render(modelBatch, cam3D.position)
        combatManager.render(modelBatch)
        missionManager.render(modelBatch)
        modelBatch.end()

        val w = Gdx.graphics.width.toFloat()
        val h = Gdx.graphics.height.toFloat()
        hud.renderHud(w, h, input, player, game.inventory, missionManager, policeManager, vehicleManager, npcManager, combatManager, cam3D)
        hud.renderOverlay(w, h, missionManager, game.settings, game.inventory)

        input.consumeFrameEvents()
    }

    private fun updateGameplay(dt: Float) {
        if (input.vehiclePressed) {
            vehicleManager.tryToggleEnterExit(player)
        }

        // Open Garage/Shop when interacting near Sheru's Garage or City Market
        if (input.interactPressed) {
            val nearGarage = Vector3.dst2(player.position.x, 0f, player.position.z, -42f, 0f, -30f) < 11f * 11f
            val nearMarket = Vector3.dst2(player.position.x, 0f, player.position.z, 42f, 0f, 24f) < 11f * 11f
            if (nearGarage || nearMarket) {
                game.audio.playClick()
                hud.overlayMode = HUDManager.OverlayMode.SHOP_GARAGE
                return
            }
        }

        if (!player.isDriving) {
            player.updateOnFoot(dt, input, tpCamera.yaw)
        }
        vehicleManager.update(dt, input, player)

        val vehYaw = vehicleManager.playerVehicle?.yaw ?: player.rotationYaw
        tpCamera.update(dt, player.position, input, player.isDriving, input.aimToggled, vehYaw)

        world.update(dt, player.position)

        // Pickups collection
        for (p in world.pickups) {
            if (p.respawnTimer <= 0f && p.pos.dst2(player.position.x, 0.7f, player.position.z) < 2.1f * 2.1f) {
                p.respawnTimer = 25f
                game.audio.playPickup()
                when (p.kind) {
                    WorldManager.PickupKind.CASH -> game.inventory.addCash(75)
                    WorldManager.PickupKind.MEDKIT -> player.heal(45f)
                    WorldManager.PickupKind.AMMO -> {
                        if (game.inventory.isWeaponUnlocked(WeaponType.PISTOL)) game.inventory.addAmmo(WeaponType.PISTOL, 18)
                        if (game.inventory.isWeaponUnlocked(WeaponType.RIFLE)) game.inventory.addAmmo(WeaponType.RIFLE, 25)
                    }
                }
            }
        }

        npcManager.update(
            dt,
            player.position,
            playerCarDamage = { policeManager.addCrimeHeat(1) },
            onPlayerHit = { dmg -> player.takeDamage(dmg) },
            isPlayerDriving = player.isDriving,
            carSpeed = player.currentSpeed
        )

        combatManager.update(dt, input, player, tpCamera.yaw)
        policeManager.update(dt, player.position)
        missionManager.update(dt, player, input)

        if (missionManager.state != MissionManager.State.ACTIVE) {
            hud.overlayMode = HUDManager.OverlayMode.MISSION_RESULT
            game.audio.updateEngine(false, 0f)
            game.audio.updateSiren(0)
        }
    }

    private fun handleOverlayInput() {
        if (input.modalTapX < 0f) return
        val x = input.modalTapX
        val y = input.modalTapY
        for ((id, rect) in hud.panelRects) {
            if (!rect.contains(x, y)) continue
            game.audio.playClick()
            when (id) {
                "resume", "back" -> hud.overlayMode = HUDManager.OverlayMode.NONE
                "restart" -> {
                    player.reset()
                    vehicleManager.spawnInitialVehicles()
                    missionManager.startMission(missionManager.currentIndex)
                    hud.overlayMode = HUDManager.OverlayMode.NONE
                }
                "garage" -> hud.overlayMode = HUDManager.OverlayMode.SHOP_GARAGE
                "settings" -> hud.overlayMode = HUDManager.OverlayMode.SETTINGS
                "mainmenu" -> {
                    game.audio.updateEngine(false, 0f)
                    game.audio.updateSiren(0)
                    game.returnToMainMenu()
                }
                "gfx" -> {
                    game.settings.cycleQuality()
                    cam3D.far = game.settings.graphicsQuality.drawDistance + 40f
                    cam3D.update()
                }
                "sfx" -> game.settings.soundVolume = if (game.settings.soundVolume > 0.85f) 0f else (game.settings.soundVolume + 0.25f).coerceAtMost(1f)
                "bgm" -> {
                    game.settings.musicVolume = if (game.settings.musicVolume > 0.85f) 0f else (game.settings.musicVolume + 0.25f).coerceAtMost(1f)
                    game.audio.refreshVolumes()
                }
                "daynight" -> game.settings.dayNightCycle = !game.settings.dayNightCycle
                "w_bat" -> game.inventory.buyOrSelectWeapon(WeaponType.BAT)
                "w_pistol" -> game.inventory.buyOrSelectWeapon(WeaponType.PISTOL)
                "w_rifle" -> game.inventory.buyOrSelectWeapon(WeaponType.RIFLE)
                "ammo_pack" -> {
                    if (game.inventory.currentWeapon.isRanged) {
                        game.inventory.buyAmmo(game.inventory.currentWeapon)
                    } else if (game.inventory.isWeaponUnlocked(WeaponType.PISTOL)) {
                        game.inventory.buyAmmo(WeaponType.PISTOL)
                    }
                }
                "heal_full" -> if (game.inventory.spendCash(50)) player.heal(100f)
                "v_bike" -> spawnFromGarage(VehicleType.MOTORCYCLE)
                "v_sports" -> spawnFromGarage(VehicleType.SPORTS_CAR)
                "v_police" -> spawnFromGarage(VehicleType.POLICE_CAR)
                "mission_primary" -> {
                    if (missionManager.state == MissionManager.State.SUCCESS) {
                        player.heal(100f)
                        missionManager.nextMission()
                    } else {
                        player.reset()
                        vehicleManager.spawnInitialVehicles()
                        missionManager.startMission(missionManager.currentIndex)
                    }
                    hud.overlayMode = HUDManager.OverlayMode.NONE
                }
            }
            break
        }
    }

    private fun spawnFromGarage(vt: VehicleType) {
        if (game.inventory.buyOrSelectVehicle(vt)) {
            vehicleManager.spawnVehicle(vt, player.position.x + 3.2f, player.position.z + 3.2f, player.rotationYaw, isTraffic = false)
            hud.overlayMode = HUDManager.OverlayMode.NONE
        }
    }

    override fun resize(width: Int, height: Int) {
        cam3D.viewportWidth = width.toFloat()
        cam3D.viewportHeight = height.toFloat()
        cam3D.update()
        input.layout(width.toFloat(), height.toFloat())
    }

    override fun pause() {
        appPaused = true
        game.audio.pauseAll()
        game.saveManager.saveAll()
    }

    override fun resume() {
        appPaused = false
        game.audio.resumeAll()
    }

    override fun hide() {
        game.audio.pauseAll()
    }

    override fun dispose() {
        modelBatch.dispose()
        spriteBatch.dispose()
        shapes.dispose()
        font.dispose()
        world.dispose()
        models.dispose()
    }
}