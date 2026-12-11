package com.sherubhai.game.managers

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.controllers.InputController
import com.sherubhai.game.controllers.PlayerController
import com.sherubhai.game.data.WeaponType

class HUDManager(
    private val font: BitmapFont,
    private val shapes: ShapeRenderer,
    private val spriteBatch: SpriteBatch
) {
    private val layout = GlyphLayout()
    private val projTmp = Vector3()

    enum class OverlayMode { NONE, PAUSE, SETTINGS, SHOP_GARAGE, MISSION_RESULT }
    var overlayMode = OverlayMode.NONE

    val panelRects = ArrayList<Pair<String, Rectangle>>()

    fun renderHud(
        w: Float,
        h: Float,
        input: InputController,
        player: PlayerController,
        inventory: InventoryManager,
        mission: MissionManager,
        police: PoliceManager,
        vehicleManager: VehicleManager,
        npcManager: NPCManager,
        combat: CombatManager,
        cam3D: PerspectiveCamera
    ) {
        val unit = (h / 720f).coerceIn(0.75f, 2.2f)

        // 1. Touch controls + bars with ShapeRenderer
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.projectionMatrix.setToOrtho2D(0f, 0f, w, h)
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Health bar background & fill
        val barW = 240f * unit
        val barH = 22f * unit
        val barX = 22f * unit
        val barY = h - 42f * unit
        shapes.setColor(0.08f, 0.08f, 0.12f, 0.78f)
        shapes.rect(barX - 3f, barY - 3f, barW + 6f, barH + 6f)
        val hpRatio = (player.health / player.maxHealth).coerceIn(0f, 1f)
        shapes.setColor(1f - hpRatio * 0.7f, 0.2f + hpRatio * 0.7f, 0.2f, 0.95f)
        shapes.rect(barX, barY, barW * hpRatio, barH)

        // Mission Objective Top Banner
        shapes.setColor(0.06f, 0.10f, 0.20f, 0.78f)
        shapes.rect(w * 0.5f - 230f * unit, h - 56f * unit, 460f * unit, 44f * unit)

        // Mini-map (bottom-left above joystick or top-left below cash)
        val mapSize = 128f * unit
        val mapX = 22f * unit
        val mapY = h - 220f * unit
        shapes.setColor(0.08f, 0.13f, 0.18f, 0.80f)
        shapes.rect(mapX, mapY, mapSize, mapSize)
        shapes.setColor(0.28f, 0.30f, 0.35f, 0.9f)
        // Mini-map road crossbars
        shapes.rect(mapX + mapSize * 0.48f, mapY, 4f * unit, mapSize)
        shapes.rect(mapX, mapY + mapSize * 0.48f, mapSize, 4f * unit)
        // Player dot
        val pxMap = mapX + ((player.position.x + 150f) / 300f).coerceIn(0.05f, 0.95f) * mapSize
        val pzMap = mapY + (1f - ((player.position.z + 150f) / 300f).coerceIn(0.05f, 0.95f)) * mapSize
        shapes.setColor(0.2f, 0.9f, 1f, 1f)
        shapes.circle(pxMap, pzMap, 5f * unit)
        // Objective dot
        val txMap = mapX + ((mission.currentTarget.x + 150f) / 300f).coerceIn(0.05f, 0.95f) * mapSize
        val tzMap = mapY + (1f - ((mission.currentTarget.z + 150f) / 300f).coerceIn(0.05f, 0.95f)) * mapSize
        shapes.setColor(1f, 0.85f, 0.1f, 1f)
        shapes.circle(txMap, tzMap, 5f * unit)
        // Enemy dots
        shapes.setColor(1f, 0.22f, 0.22f, 1f)
        for (n in npcManager.npcs) {
            if (n.health > 0f && (n.role == NpcRole.GANG || n.role == NpcRole.POLICE || n.role == NpcRole.BOSS)) {
                val ex = mapX + ((n.pos.x + 150f) / 300f).coerceIn(0.03f, 0.97f) * mapSize
                val ez = mapY + (1f - ((n.pos.z + 150f) / 300f).coerceIn(0.03f, 0.97f)) * mapSize
                shapes.circle(ex, ez, 3.2f * unit)
            }
        }

        // Virtual Joystick
        shapes.setColor(1f, 1f, 1f, 0.22f)
        shapes.circle(input.joyCenter.x, input.joyCenter.y, input.joyRadius)
        shapes.setColor(0.20f, 0.72f, 1f, 0.65f)
        shapes.circle(input.joyKnob.x, input.joyKnob.y, input.joyRadius * 0.42f)

        // Action Buttons
        fun drawBtn(c: com.badlogic.gdx.math.Circle, r: Float, g: Float, b: Float, a: Float = 0.55f) {
            shapes.setColor(r, g, b, a)
            shapes.circle(c.x, c.y, c.radius)
        }
        drawBtn(input.btnShoot, 0.92f, 0.22f, 0.18f, 0.68f)
        drawBtn(input.btnPunch, 0.95f, 0.58f, 0.15f)
        drawBtn(input.btnKick, 0.90f, 0.42f, 0.12f)
        drawBtn(input.btnJump, 0.22f, 0.68f, 0.95f)
        drawBtn(input.btnAim, if (input.aimToggled) 0.15f else 0.35f, if (input.aimToggled) 0.88f else 0.40f, 0.50f)
        drawBtn(input.btnInteract, 0.25f, 0.80f, 0.42f)
        val nearVeh = vehicleManager.isNearVehicle(player.position)
        drawBtn(input.btnVehicle, if (nearVeh) 1f else 0.45f, if (nearVeh) 0.78f else 0.45f, 0.18f, if (nearVeh) 0.78f else 0.38f)

        // Weapon & Pause buttons
        shapes.setColor(0.12f, 0.18f, 0.32f, 0.80f)
        shapes.rect(input.btnWeapon.x, input.btnWeapon.y, input.btnWeapon.width, input.btnWeapon.height)
        shapes.setColor(0.15f, 0.18f, 0.24f, 0.82f)
        shapes.rect(input.btnPause.x, input.btnPause.y, input.btnPause.width, input.btnPause.height)

        // Aim Crosshair
        if (input.aimToggled) {
            shapes.setColor(1f, 0.9f, 0.2f, 0.85f)
            shapes.rect(w * 0.5f - 14f, h * 0.5f - 1.5f, 28f, 3f)
            shapes.rect(w * 0.5f - 1.5f, h * 0.5f - 14f, 3f, 28f)
        }

        shapes.end()

        // 2. HUD Labels + 3D Floating Damage Indicators
        spriteBatch.projectionMatrix.setToOrtho2D(0f, 0f, w, h)
        spriteBatch.begin()
        font.data.setScale(1.15f * unit)

        font.color = Color.WHITE
        font.draw(spriteBatch, "HP ${player.health.toInt()}/${player.maxHealth.toInt()}", barX + 8f * unit, barY + 18f * unit)

        font.color = Color(0.35f, 1f, 0.45f, 1f)
        font.draw(spriteBatch, "CASH: $${inventory.cash}", barX, barY - 14f * unit)

        // Wanted Stars
        font.color = if (police.wantedStars > 0) Color(1f, 0.28f, 0.22f, 1f) else Color.LIGHT_GRAY
        val starsStr = if (police.wantedStars == 0) "WANTED: NONE" else "WANTED: " + "* ".repeat(police.wantedStars)
        font.draw(spriteBatch, starsStr, barX, barY - 40f * unit)

        // Objective text centered
        font.color = Color(1f, 0.88f, 0.25f, 1f)
        drawCentered(mission.getObjectiveHint(), w * 0.5f, h - 25f * unit)

        if (mission.bannerTimer > 0f) {
            font.data.setScale(1.45f * unit)
            font.color = Color.CYAN
            drawCentered(mission.statusBanner, w * 0.5f, h * 0.78f)
            font.data.setScale(1.15f * unit)
        }

        // Weapon & Pause labels
        val wep = inventory.currentWeapon
        val ammoStr = if (wep.isRanged) " [${inventory.getAmmo(wep)}]" else ""
        font.color = Color.WHITE
        font.draw(spriteBatch, wep.displayName + ammoStr, input.btnWeapon.x + 10f * unit, input.btnWeapon.y + 42f * unit)
        drawCentered("||", input.btnPause.x + input.btnPause.width * 0.5f, input.btnPause.y + input.btnPause.height * 0.64f)

        // Touch button short labels
        font.data.setScale(0.95f * unit)
        drawCentered("SHOOT", input.btnShoot.x, input.btnShoot.y + 6f * unit)
        drawCentered("PUNCH", input.btnPunch.x, input.btnPunch.y + 6f * unit)
        drawCentered("KICK", input.btnKick.x, input.btnKick.y + 6f * unit)
        drawCentered("JUMP", input.btnJump.x, input.btnJump.y + 6f * unit)
        drawCentered("AIM", input.btnAim.x, input.btnAim.y + 6f * unit)
        drawCentered("ACT", input.btnInteract.x, input.btnInteract.y + 6f * unit)
        drawCentered(if (player.isDriving) "EXIT" else "DRIVE", input.btnVehicle.x, input.btnVehicle.y + 6f * unit)

        // Floating damage indicators
        font.data.setScale(1.25f * unit)
        for (d in combat.damageIndicators) {
            if (!d.active) continue
            projTmp.set(d.worldPos)
            cam3D.project(projTmp)
            if (projTmp.z in 0f..1f) {
                font.color = d.color
                font.draw(spriteBatch, d.text, projTmp.x, projTmp.y)
            }
        }

        spriteBatch.end()
    }

    fun renderOverlay(
        w: Float,
        h: Float,
        mission: MissionManager,
        settings: SettingsManager,
        inventory: InventoryManager
    ) {
        if (overlayMode == OverlayMode.NONE) return
        val unit = (h / 720f).coerceIn(0.75f, 2.2f)
        panelRects.clear()

        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.projectionMatrix.setToOrtho2D(0f, 0f, w, h)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(0f, 0f, 0f, 0.72f)
        shapes.rect(0f, 0f, w, h)

        val pw = 620f * unit
        val ph = 460f * unit
        val px = w * 0.5f - pw * 0.5f
        val py = h * 0.5f - ph * 0.5f
        shapes.setColor(0.09f, 0.14f, 0.26f, 0.96f)
        shapes.rect(px, py, pw, ph)

        fun addButton(id: String, bx: Float, by: Float, bw: Float, bh: Float, r: Float, g: Float, b: Float) {
            shapes.setColor(r, g, b, 1f)
            shapes.rect(bx, by, bw, bh)
            panelRects.add(id to Rectangle(bx, by, bw, bh))
        }

        when (overlayMode) {
            OverlayMode.PAUSE -> {
                val bw = 320f * unit
                val bh = 54f * unit
                val bx = w * 0.5f - bw * 0.5f
                addButton("resume", bx, py + 310f * unit, bw, bh, 0.14f, 0.65f, 0.30f)
                addButton("restart", bx, py + 240f * unit, bw, bh, 0.18f, 0.45f, 0.85f)
                addButton("garage", bx, py + 170f * unit, bw, bh, 0.82f, 0.56f, 0.12f)
                addButton("settings", bx, py + 100f * unit, bw, bh, 0.30f, 0.36f, 0.52f)
                addButton("mainmenu", bx, py + 30f * unit, bw, bh, 0.75f, 0.20f, 0.20f)
            }
            OverlayMode.SETTINGS -> {
                val bw = 380f * unit
                val bh = 54f * unit
                val bx = w * 0.5f - bw * 0.5f
                addButton("gfx", bx, py + 300f * unit, bw, bh, 0.18f, 0.45f, 0.82f)
                addButton("sfx", bx, py + 230f * unit, bw, bh, 0.18f, 0.45f, 0.82f)
                addButton("bgm", bx, py + 160f * unit, bw, bh, 0.18f, 0.45f, 0.82f)
                addButton("daynight", bx, py + 90f * unit, bw, bh, 0.18f, 0.45f, 0.82f)
                addButton("back", bx, py + 22f * unit, bw, bh, 0.25f, 0.68f, 0.35f)
            }
            OverlayMode.SHOP_GARAGE -> {
                val bw = 270f * unit
                val bh = 50f * unit
                addButton("w_bat", px + 24f * unit, py + 305f * unit, bw, bh, 0.20f, 0.46f, 0.82f)
                addButton("w_pistol", px + 24f * unit, py + 240f * unit, bw, bh, 0.20f, 0.46f, 0.82f)
                addButton("w_rifle", px + 24f * unit, py + 175f * unit, bw, bh, 0.20f, 0.46f, 0.82f)
                addButton("ammo_pack", px + 24f * unit, py + 110f * unit, bw, bh, 0.82f, 0.54f, 0.12f)

                addButton("heal_full", px + 324f * unit, py + 305f * unit, bw, bh, 0.16f, 0.68f, 0.32f)
                addButton("v_bike", px + 324f * unit, py + 240f * unit, bw, bh, 0.20f, 0.46f, 0.82f)
                addButton("v_sports", px + 324f * unit, py + 175f * unit, bw, bh, 0.20f, 0.46f, 0.82f)
                addButton("v_police", px + 324f * unit, py + 110f * unit, bw, bh, 0.20f, 0.46f, 0.82f)
                addButton("back", w * 0.5f - 140f * unit, py + 25f * unit, 280f * unit, 52f * unit, 0.72f, 0.22f, 0.22f)
            }
            OverlayMode.MISSION_RESULT -> {
                val bw = 320f * unit
                val bh = 60f * unit
                val bx = w * 0.5f - bw * 0.5f
                addButton("mission_primary", bx, py + 135f * unit, bw, bh, 0.16f, 0.72f, 0.34f)
                addButton("mainmenu", bx, py + 55f * unit, bw, bh, 0.28f, 0.38f, 0.58f)
            }
            OverlayMode.NONE -> {}
        }
        shapes.end()

        spriteBatch.projectionMatrix.setToOrtho2D(0f, 0f, w, h)
        spriteBatch.begin()
        font.data.setScale(1.65f * unit)
        font.color = Color(1f, 0.85f, 0.2f, 1f)

        val title = when (overlayMode) {
            OverlayMode.PAUSE -> "GAME PAUSED"
            OverlayMode.SETTINGS -> "SETTINGS"
            OverlayMode.SHOP_GARAGE -> "SHOP & GARAGE  ($${inventory.cash})"
            OverlayMode.MISSION_RESULT -> if (mission.state == MissionManager.State.SUCCESS) "MISSION COMPLETE!" else "MISSION FAILED!"
            OverlayMode.NONE -> ""
        }
        drawCentered(title, w * 0.5f, py + ph - 26f * unit)

        font.data.setScale(1.18f * unit)
        font.color = Color.WHITE
        if (overlayMode == OverlayMode.MISSION_RESULT) {
            val m = mission.missions[mission.currentIndex]
            val sub = if (mission.state == MissionManager.State.SUCCESS)
                "Reward Earned: +$${m.reward} | Total: $${inventory.cash}"
            else
                "Try again! Check health and timer."
            drawCentered(sub, w * 0.5f, py + 260f * unit)
        }

        for ((id, rect) in panelRects) {
            val label = when (id) {
                "resume" -> "RESUME GAME"
                "restart" -> "RESTART MISSION"
                "garage" -> "SHOP & GARAGE"
                "settings" -> "SETTINGS"
                "mainmenu" -> "MAIN MENU"
                "gfx" -> "GRAPHICS: ${settings.graphicsQuality.label}"
                "sfx" -> "SFX VOLUME: ${(settings.soundVolume * 100).toInt()}%"
                "bgm" -> "MUSIC VOLUME: ${(settings.musicVolume * 100).toInt()}%"
                "daynight" -> "DAY/NIGHT: ${if (settings.dayNightCycle) "ON" else "OFF"}"
                "back" -> "CLOSE"
                "w_bat" -> if (inventory.isWeaponUnlocked(WeaponType.BAT)) "EQUIP GOLDEN BAT" else "GOLDEN BAT ($200)"
                "w_pistol" -> if (inventory.isWeaponUnlocked(WeaponType.PISTOL)) "EQUIP PISTOL" else "PISTOL ($400)"
                "w_rifle" -> if (inventory.isWeaponUnlocked(WeaponType.RIFLE)) "EQUIP RIFLE" else "PULSE RIFLE ($900)"
                "ammo_pack" -> "BUY AMMO (+PACK)"
                "heal_full" -> "HEAL 100 HP ($50)"
                "v_bike" -> if (inventory.isVehicleUnlocked(com.sherubhai.game.data.VehicleType.MOTORCYCLE)) "SPAWN SUPERBIKE" else "SUPERBIKE ($350)"
                "v_sports" -> if (inventory.isVehicleUnlocked(com.sherubhai.game.data.VehicleType.SPORTS_CAR)) "SPAWN LION GT" else "LION GT ($800)"
                "v_police" -> if (inventory.isVehicleUnlocked(com.sherubhai.game.data.VehicleType.POLICE_CAR)) "SPAWN CRUISER" else "CRUISER ($1200)"
                "mission_primary" -> if (mission.state == MissionManager.State.SUCCESS) "NEXT MISSION" else "RETRY MISSION"
                else -> id
            }
            drawCentered(label, rect.x + rect.width * 0.5f, rect.y + rect.height * 0.62f)
        }

        spriteBatch.end()
    }

    private fun drawCentered(text: String, cx: Float, y: Float) {
        layout.setText(font, text)
        font.draw(spriteBatch, text, cx - layout.width * 0.5f, y)
    }
}