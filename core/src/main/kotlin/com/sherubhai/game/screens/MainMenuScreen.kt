package com.sherubhai.game.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.SheruGame
import com.sherubhai.game.data.OutfitType
import com.sherubhai.game.data.VehicleType
import com.sherubhai.game.world.ProceduralModels

class MainMenuScreen(private val game: SheruGame) : Screen {
    private enum class SubMenu { HOME, MISSIONS, GARAGE, CHARACTER, SETTINGS }

    private var subMenu = SubMenu.HOME
    private val models = ProceduralModels()
    private val modelBatch = ModelBatch(DefaultShaderProvider(DefaultShader.Config().apply { numDirectionalLights = 2; numPointLights = 0; numBones = 64 }))
    private val spriteBatch = SpriteBatch()
    private val shapes = ShapeRenderer()
    private val font = BitmapFont()
    private val layout = GlyphLayout()

    private val cam3D = PerspectiveCamera(50f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat()).apply {
        position.set(2.4f, 2.0f, 4.4f)
        lookAt(-0.8f, 1.0f, 0f)
        near = 0.2f
        far = 50f
        update()
    }
    private val env = Environment().apply {
        set(ColorAttribute(ColorAttribute.AmbientLight, 0.7f, 0.7f, 0.75f, 1f))
        add(DirectionalLight().set(1f, 0.96f, 0.88f, -0.5f, -0.7f, -0.6f))
    }

    private var previewYaw = 20f
    private var previewSheru = ModelInstance(models.sheruModels[game.inventory.selectedOutfit]!!)
    private var previewVehicle = ModelInstance(models.vehicleModels[game.inventory.selectedVehicle]!!)
    private val buttons = ArrayList<Pair<String, Rectangle>>()

    private val inputAdapter = object : InputAdapter() {
        override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            val x = screenX.toFloat()
            val y = Gdx.graphics.height - screenY.toFloat()
            for ((id, rect) in buttons) {
                if (rect.contains(x, y)) {
                    handleButton(id)
                    return true
                }
            }
            return false
        }
    }

    override fun show() {
        Gdx.input.inputProcessor = inputAdapter
        refreshPreviews()
        game.audio.startMusic()
    }

    private fun refreshPreviews() {
        previewSheru = ModelInstance(models.sheruModels[game.inventory.selectedOutfit]!!)
        previewVehicle = ModelInstance(models.vehicleModels[game.inventory.selectedVehicle]!!)
    }

    private fun handleButton(id: String) {
        game.audio.playClick()
        when (id) {
            "play" -> game.startGame(game.saveManager.highestMissionUnlocked)
            "missions" -> subMenu = SubMenu.MISSIONS
            "garage" -> subMenu = SubMenu.GARAGE
            "character" -> subMenu = SubMenu.CHARACTER
            "settings" -> subMenu = SubMenu.SETTINGS
            "exit" -> Gdx.app.exit()
            "back" -> subMenu = SubMenu.HOME
            "gfx" -> game.settings.cycleQuality()
            "sfx" -> {
                game.settings.soundVolume = if (game.settings.soundVolume > 0.85f) 0f else (game.settings.soundVolume + 0.25f).coerceAtMost(1f)
            }
            "bgm" -> {
                game.settings.musicVolume = if (game.settings.musicVolume > 0.85f) 0f else (game.settings.musicVolume + 0.25f).coerceAtMost(1f)
                game.audio.refreshVolumes()
            }
            "daynight" -> game.settings.dayNightCycle = !game.settings.dayNightCycle
            else -> {
                if (id.startsWith("m_")) {
                    val mIdx = id.removePrefix("m_").toIntOrNull() ?: 0
                    game.startGame(mIdx)
                } else if (id.startsWith("veh_")) {
                    val vt = VehicleType.valueOf(id.removePrefix("veh_"))
                    game.inventory.buyOrSelectVehicle(vt)
                    refreshPreviews()
                } else if (id.startsWith("out_")) {
                    val ot = OutfitType.valueOf(id.removePrefix("out_"))
                    game.inventory.buyOrSelectOutfit(ot)
                    refreshPreviews()
                }
            }
        }
    }

    override fun render(delta: Float) {
        Gdx.gl.glViewport(0, 0, Gdx.graphics.width, Gdx.graphics.height)
        Gdx.gl.glClearColor(0.06f, 0.11f, 0.24f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)

        previewYaw = (previewYaw + 34f * delta) % 360f
        previewSheru.transform.setToTranslation(1.25f, 0.05f, 0f).rotate(Vector3.Y, previewYaw)
        previewVehicle.transform.setToTranslation(1.35f, 0.05f, -0.4f).rotate(Vector3.Y, previewYaw).scale(0.65f, 0.65f, 0.65f)

        modelBatch.begin(cam3D)
        if (subMenu == SubMenu.GARAGE) modelBatch.render(previewVehicle, env)
        else modelBatch.render(previewSheru, env)
        modelBatch.end()

        drawUi()
    }

    private fun drawUi() {
        val w = Gdx.graphics.width.toFloat()
        val h = Gdx.graphics.height.toFloat()
        val unit = (h / 720f).coerceIn(0.75f, 2.2f)
        buttons.clear()

        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.projectionMatrix.setToOrtho2D(0f, 0f, w, h)
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Left UI card
        shapes.setColor(0.05f, 0.09f, 0.18f, 0.85f)
        shapes.rect(32f * unit, 32f * unit, 540f * unit, h - 64f * unit)

        fun addBtn(id: String, x: Float, y: Float, bw: Float, bh: Float, r: Float, g: Float, b: Float) {
            shapes.setColor(r, g, b, 1f)
            shapes.rect(x, y, bw, bh)
            buttons.add(id to Rectangle(x, y, bw, bh))
        }

        val lx = 64f * unit
        val bw = 476f * unit
        val bh = 54f * unit

        when (subMenu) {
            SubMenu.HOME -> {
                addBtn("play", lx, h - 250f * unit, bw, 64f * unit, 0.16f, 0.72f, 0.34f)
                addBtn("missions", lx, h - 328f * unit, bw, bh, 0.18f, 0.48f, 0.88f)
                addBtn("garage", lx, h - 396f * unit, bw, bh, 0.86f, 0.56f, 0.12f)
                addBtn("character", lx, h - 464f * unit, bw, bh, 0.24f, 0.58f, 0.86f)
                addBtn("settings", lx, h - 532f * unit, bw, bh, 0.30f, 0.36f, 0.52f)
                addBtn("exit", lx, h - 600f * unit, bw, bh, 0.74f, 0.20f, 0.22f)
            }
            SubMenu.MISSIONS -> {
                for (i in 0 until 10) {
                    val col = i % 2
                    val row = i / 2
                    val bx = lx + col * 242f * unit
                    val by = h - 245f * unit - row * 68f * unit
                    val unlocked = i <= game.saveManager.highestMissionUnlocked || game.saveManager.completedMissions[i]
                    if (unlocked) {
                        addBtn("m_$i", bx, by, 230f * unit, 54f * unit, 0.18f, 0.50f, 0.86f)
                    } else {
                        shapes.setColor(0.24f, 0.26f, 0.32f, 1f)
                        shapes.rect(bx, by, 230f * unit, 54f * unit)
                    }
                }
                addBtn("back", lx, 56f * unit, bw, bh, 0.74f, 0.22f, 0.22f)
            }
            SubMenu.GARAGE -> {
                for ((idx, vt) in VehicleType.entries.withIndex()) {
                    val selected = game.inventory.selectedVehicle == vt
                    addBtn("veh_${vt.name}", lx, h - (245f + idx * 78f) * unit, bw, 62f * unit,
                        if (selected) 0.16f else 0.18f, if (selected) 0.72f else 0.45f, if (selected) 0.34f else 0.82f)
                }
                addBtn("back", lx, 56f * unit, bw, bh, 0.74f, 0.22f, 0.22f)
            }
            SubMenu.CHARACTER -> {
                for ((idx, ot) in OutfitType.entries.withIndex()) {
                    val selected = game.inventory.selectedOutfit == ot
                    addBtn("out_${ot.name}", lx, h - (265f + idx * 84f) * unit, bw, 66f * unit,
                        if (selected) 0.16f else 0.18f, if (selected) 0.72f else 0.45f, if (selected) 0.34f else 0.82f)
                }
                addBtn("back", lx, 56f * unit, bw, bh, 0.74f, 0.22f, 0.22f)
            }
            SubMenu.SETTINGS -> {
                addBtn("gfx", lx, h - 255f * unit, bw, bh, 0.18f, 0.48f, 0.88f)
                addBtn("sfx", lx, h - 330f * unit, bw, bh, 0.18f, 0.48f, 0.88f)
                addBtn("bgm", lx, h - 405f * unit, bw, bh, 0.18f, 0.48f, 0.88f)
                addBtn("daynight", lx, h - 480f * unit, bw, bh, 0.18f, 0.48f, 0.88f)
                addBtn("back", lx, 56f * unit, bw, bh, 0.74f, 0.22f, 0.22f)
            }
        }
        shapes.end()

        spriteBatch.projectionMatrix.setToOrtho2D(0f, 0f, w, h)
        spriteBatch.begin()

        // Large Logo
        font.data.setScale(2.35f * unit)
        font.color = Color(1f, 0.84f, 0.15f, 1f)
        font.draw(spriteBatch, "SHERU BHAI", lx, h - 62f * unit)
        font.data.setScale(1.18f * unit)
        font.color = Color(0.45f, 0.85f, 1f, 1f)
        font.draw(spriteBatch, "THE KING OF CITY  |  CASH: $${game.inventory.cash}", lx, h - 118f * unit)

        font.color = Color.WHITE
        for ((id, rect) in buttons) {
            val txt = when (id) {
                "play" -> "PLAY GAME"
                "missions" -> "SELECT MISSION (${game.saveManager.highestMissionUnlocked + 1}/10)"
                "garage" -> "GARAGE (${game.inventory.selectedVehicle.displayName})"
                "character" -> "OUTFIT (${game.inventory.selectedOutfit.displayName})"
                "settings" -> "SETTINGS"
                "exit" -> "EXIT"
                "back" -> "BACK"
                "gfx" -> "GRAPHICS: ${game.settings.graphicsQuality.label}"
                "sfx" -> "SFX VOLUME: ${(game.settings.soundVolume * 100).toInt()}%"
                "bgm" -> "MUSIC VOLUME: ${(game.settings.musicVolume * 100).toInt()}%"
                "daynight" -> "DAY / NIGHT CYCLE: ${if (game.settings.dayNightCycle) "ON" else "OFF"}"
                else -> when {
                    id.startsWith("m_") -> {
                        val i = id.removePrefix("m_").toInt()
                        "MISSION ${i + 1}" + if (game.saveManager.completedMissions[i]) " [OK]" else ""
                    }
                    id.startsWith("veh_") -> {
                        val vt = VehicleType.valueOf(id.removePrefix("veh_"))
                        if (game.inventory.isVehicleUnlocked(vt)) "${vt.displayName} [OWNED]" else "${vt.displayName} - $${vt.price}"
                    }
                    id.startsWith("out_") -> {
                        val ot = OutfitType.valueOf(id.removePrefix("out_"))
                        if (game.inventory.isOutfitUnlocked(ot)) "${ot.displayName} [OWNED]" else "${ot.displayName} - $${ot.price}"
                    }
                    else -> id
                }
            }
            layout.setText(font, txt)
            font.draw(spriteBatch, txt, rect.x + (rect.width - layout.width) * 0.5f, rect.y + rect.height * 0.63f)
        }

        spriteBatch.end()
    }

    override fun resize(width: Int, height: Int) {
        cam3D.viewportWidth = width.toFloat()
        cam3D.viewportHeight = height.toFloat()
        cam3D.update()
    }

    override fun pause() {}
    override fun resume() {}
    override fun hide() {}
    override fun dispose() {
        modelBatch.dispose()
        spriteBatch.dispose()
        shapes.dispose()
        font.dispose()
        models.dispose()
    }
}