package com.sherubhai.game.world

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader
import com.badlogic.gdx.graphics.g3d.loader.ObjLoader
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.SphereShapeBuilder
import com.badlogic.gdx.utils.JsonReader
import com.sherubhai.game.data.OutfitType
import com.sherubhai.game.data.VehicleType
import net.mgsx.gltf.loaders.glb.GLBLoader
import net.mgsx.gltf.loaders.gltf.GLTFLoader
import net.mgsx.gltf.scene3d.scene.SceneAsset

class ProceduralModels {
    private val builder = ModelBuilder()
    private val disposableTextures = ArrayList<Texture>()
    private val disposableModels = ArrayList<Model>()
    private val disposableSceneAssets = ArrayList<SceneAsset>()

    lateinit var roadTex: Texture
    lateinit var sidewalkTex: Texture
    lateinit var grassTex: Texture
    lateinit var buildingTexBlue: Texture
    lateinit var buildingTexBrick: Texture
    lateinit var shadowDiscModel: Model
    lateinit var markerBeaconModel: Model
    lateinit var cashPickupModel: Model
    lateinit var medPickupModel: Model
    lateinit var ammoPickupModel: Model
    lateinit var bulletModel: Model
    lateinit var particleBoxModel: Model

    val vehicleModels = HashMap<VehicleType, Model>()
    val sheruModels = HashMap<OutfitType, Model>()
    var hasExternalSheruModel = false

    lateinit var npcCivModel: Model
    lateinit var npcPoliceModel: Model
    lateinit var npcGangModel: Model
    lateinit var npcBossModel: Model
    lateinit var npcFriendModel: Model

    private val posNorm = (Usage.Position or Usage.Normal).toLong()
    private val posNormTex = (Usage.Position or Usage.Normal or Usage.TextureCoordinates).toLong()

    init {
        createTextures()
        createSharedProps()

        val extSheru = loadOverrideOrNull(
            "models/character/sheru.glb",
            "models/character/sheru.gltf",
            "models/character/sheru.g3db",
            "models/character/sheru.obj"
        )
        hasExternalSheruModel = extSheru != null
        for (outfit in OutfitType.entries) {
            sheruModels[outfit] = extSheru ?: buildSheruModel(outfit)
        }
        for (vt in VehicleType.entries) {
            vehicleModels[vt] = loadOverrideOrNull(
                "models/vehicles/${vt.id}.glb",
                "models/vehicles/${vt.id}.gltf",
                "models/vehicles/${vt.id}.g3db",
                "models/vehicles/${vt.id}.obj"
            ) ?: buildVehicleModel(vt)
        }
        npcCivModel = buildNpcModel(Color(0.22f, 0.55f, 0.80f, 1f), Color(0.85f, 0.72f, 0.60f, 1f), 1.0f)
        npcPoliceModel = buildNpcModel(Color(0.08f, 0.16f, 0.42f, 1f), Color(0.85f, 0.72f, 0.60f, 1f), 1.05f)
        npcGangModel = buildNpcModel(Color(0.76f, 0.14f, 0.16f, 1f), Color(0.75f, 0.60f, 0.48f, 1f), 1.06f)
        npcBossModel = buildNpcModel(Color(0.18f, 0.06f, 0.25f, 1f), Color(0.90f, 0.72f, 0.20f, 1f), 1.32f)
        npcFriendModel = buildNpcModel(Color(0.18f, 0.78f, 0.40f, 1f), Color(0.92f, 0.78f, 0.66f, 1f), 1.0f)
    }

    private fun loadOverrideOrNull(glbPath: String, gltfPath: String, g3dbPath: String, objPath: String): Model? {
        return try {
            val fGlb = Gdx.files.internal(glbPath)
            if (fGlb.exists()) {
                val sa = GLBLoader().load(fGlb)
                disposableSceneAssets.add(sa)
                return sa.scene.model
            }
            val fGltf = Gdx.files.internal(gltfPath)
            if (fGltf.exists()) {
                val sa = GLTFLoader().load(fGltf)
                disposableSceneAssets.add(sa)
                return sa.scene.model
            }
            val fG3db = Gdx.files.internal(g3dbPath)
            if (fG3db.exists()) {
                val m = G3dModelLoader(JsonReader()).loadModel(fG3db)
                disposableModels.add(m)
                return m
            }
            val fObj = Gdx.files.internal(objPath)
            if (fObj.exists()) {
                val m = ObjLoader().loadModel(fObj)
                disposableModels.add(m)
                return m
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun createTextures() {
        roadTex = makeTexture(128, 128, true) { pm ->
            pm.setColor(0.17f, 0.18f, 0.21f, 1f)
            pm.fill()
            pm.setColor(0.22f, 0.23f, 0.26f, 1f)
            for (i in 0 until 60) {
                pm.drawPixel((i * 19) % 128, (i * 37) % 128)
            }
            pm.setColor(0.95f, 0.80f, 0.15f, 1f)
            pm.fillRectangle(61, 0, 6, 128)
            pm.setColor(0.9f, 0.9f, 0.9f, 1f)
            pm.fillRectangle(6, 12, 4, 34)
            pm.fillRectangle(6, 76, 4, 34)
            pm.fillRectangle(118, 12, 4, 34)
            pm.fillRectangle(118, 76, 4, 34)
        }

        sidewalkTex = makeTexture(64, 64, true) { pm ->
            pm.setColor(0.62f, 0.64f, 0.68f, 1f)
            pm.fill()
            pm.setColor(0.50f, 0.52f, 0.56f, 1f)
            pm.drawRectangle(0, 0, 64, 64)
            pm.drawLine(0, 32, 64, 32)
            pm.drawLine(32, 0, 32, 64)
        }

        grassTex = makeTexture(64, 64, true) { pm ->
            pm.setColor(0.18f, 0.56f, 0.22f, 1f)
            pm.fill()
            pm.setColor(0.24f, 0.66f, 0.28f, 1f)
            for (i in 0 until 80) {
                pm.fillRectangle((i * 17) % 60, (i * 29) % 60, 3, 3)
            }
        }

        buildingTexBlue = makeTexture(128, 128, true) { pm ->
            pm.setColor(0.24f, 0.34f, 0.48f, 1f)
            pm.fill()
            for (y in 8 until 120 step 24) {
                for (x in 8 until 120 step 24) {
                    pm.setColor(0.60f, 0.82f, 0.95f, 1f)
                    pm.fillRectangle(x, y, 16, 16)
                    pm.setColor(0.85f, 0.95f, 1f, 0.5f)
                    pm.fillRectangle(x + 2, y + 2, 5, 10)
                }
            }
        }

        buildingTexBrick = makeTexture(128, 128, true) { pm ->
            pm.setColor(0.68f, 0.45f, 0.35f, 1f)
            pm.fill()
            for (y in 10 until 120 step 26) {
                for (x in 10 until 120 step 26) {
                    pm.setColor(0.95f, 0.88f, 0.65f, 1f)
                    pm.fillRectangle(x, y, 16, 16)
                    pm.setColor(0.25f, 0.22f, 0.20f, 1f)
                    pm.drawRectangle(x, y, 16, 16)
                }
            }
        }
    }

    private fun makeTexture(w: Int, h: Int, repeat: Boolean, draw: (Pixmap) -> Unit): Texture {
        val pm = Pixmap(w, h, Pixmap.Format.RGBA8888)
        draw(pm)
        val tex = Texture(pm)
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        if (repeat) tex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat)
        pm.dispose()
        disposableTextures.add(tex)
        return tex
    }

    private fun createFlameShirtTexture(outfit: OutfitType): Texture {
        val baseShirt = if (outfit == OutfitType.FLAME_JACKET) Color(0.95f, 0.96f, 0.98f, 1f) else outfit.jacketColor
        val flameColor = if (outfit == OutfitType.FLAME_JACKET) Color(0.08f, 0.32f, 0.88f, 1f) else outfit.trimColor
        val flameGlow = if (outfit == OutfitType.FLAME_JACKET) Color(0.22f, 0.56f, 1f, 1f) else outfit.trimColor
        return makeTexture(256, 256, false) { pm ->
            pm.setColor(baseShirt)
            pm.fill()
            pm.setColor(flameColor)
            val peaks = intArrayOf(12, 34, 58, 82, 174, 198, 222, 244)
            for (px in peaks) {
                pm.fillTriangle(px - 18, 20, px, 175, px + 18, 20)
            }
            pm.setColor(flameGlow)
            for (px in peaks) {
                pm.fillTriangle(px - 8, 24, px, 138, px + 8, 24)
            }
            pm.setColor(0.98f, 0.99f, 1f, 1f)
            pm.fillRectangle(100, 0, 56, 256)
        }
    }

    private fun createFlameSleeveTexture(outfit: OutfitType): Texture {
        val baseShirt = if (outfit == OutfitType.FLAME_JACKET) Color(0.95f, 0.96f, 0.98f, 1f) else outfit.jacketColor
        val flameColor = if (outfit == OutfitType.FLAME_JACKET) Color(0.08f, 0.32f, 0.88f, 1f) else outfit.trimColor
        return makeTexture(128, 128, false) { pm ->
            pm.setColor(baseShirt)
            pm.fill()
            pm.setColor(flameColor)
            for (x in 8 until 124 step 22) {
                pm.fillTriangle(x - 10, 0, x, 92, x + 10, 0)
            }
            pm.setColor(0.80f, 0.83f, 0.88f, 1f)
            pm.fillRectangle(0, 108, 128, 8)
        }
    }

    private fun createSharedProps() {
        val shadowTex = makeTexture(64, 64, false) { pm ->
            for (y in 0 until 64) {
                for (x in 0 until 64) {
                    val dx = (x - 31.5f) / 31.5f
                    val dy = (y - 31.5f) / 31.5f
                    val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                    val alpha = (1f - dist).coerceIn(0f, 1f) * 0.52f
                    pm.setColor(0f, 0f, 0f, alpha)
                    pm.drawPixel(x, y)
                }
            }
        }
        builder.begin()
        val sNode = builder.node()
        sNode.id = "shadow"
        val sMat = Material(TextureAttribute.createDiffuse(shadowTex), BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA))
        val sMpb = builder.part("disc", GL20.GL_TRIANGLES, posNormTex, sMat)
        BoxShapeBuilder.build(sMpb, 0f, 0f, 0f, 1f, 0.02f, 1f)
        shadowDiscModel = builder.end().also { disposableModels.add(it) }

        builder.begin()
        val mMat = Material(ColorAttribute.createDiffuse(Color(1f, 0.82f, 0.1f, 0.55f)), BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA))
        val mRingMat = Material(ColorAttribute.createDiffuse(Color(1f, 0.85f, 0.1f, 1f)))
        builder.node().apply { id = "pillar"; translation.set(0f, 4f, 0f) }
        CylinderShapeBuilder.build(builder.part("beam", GL20.GL_TRIANGLES, posNorm, mMat), 1.4f, 8f, 1.4f, 12)
        builder.node().apply { id = "ring"; translation.set(0f, 0.25f, 0f) }
        CylinderShapeBuilder.build(builder.part("ringPart", GL20.GL_TRIANGLES, posNorm, mRingMat), 3.4f, 0.2f, 3.4f, 16)
        markerBeaconModel = builder.end().also { disposableModels.add(it) }

        cashPickupModel = buildBoxModel(0.75f, 0.45f, 0.45f, Color(0.15f, 0.82f, 0.28f, 1f))
        medPickupModel = buildBoxModel(0.70f, 0.55f, 0.45f, Color(0.95f, 0.22f, 0.22f, 1f))
        ammoPickupModel = buildBoxModel(0.70f, 0.50f, 0.50f, Color(0.95f, 0.72f, 0.15f, 1f))
        bulletModel = buildSphereModel(0.24f, Color(1f, 0.88f, 0.25f, 1f))
        particleBoxModel = buildBoxModel(0.25f, 0.25f, 0.25f, Color(1f, 0.65f, 0.18f, 1f))
    }

    private fun buildBoxModel(w: Float, h: Float, d: Float, color: Color): Model {
        builder.begin()
        builder.node()
        val mpb = builder.part("box", GL20.GL_TRIANGLES, posNorm, Material(ColorAttribute.createDiffuse(color)))
        BoxShapeBuilder.build(mpb, 0f, 0f, 0f, w, h, d)
        return builder.end().also { disposableModels.add(it) }
    }

    private fun buildSphereModel(d: Float, color: Color): Model {
        builder.begin()
        builder.node()
        val mpb = builder.part("sph", GL20.GL_TRIANGLES, posNorm, Material(ColorAttribute.createDiffuse(color)))
        SphereShapeBuilder.build(mpb, d, d, d, 8, 8)
        return builder.end().also { disposableModels.add(it) }
    }

    private fun buildSheruModel(outfit: OutfitType): Model {
        val furWhite = Material(ColorAttribute.createDiffuse(Color(0.96f, 0.96f, 0.95f, 1f)))
        val maneCream = Material(ColorAttribute.createDiffuse(Color(0.90f, 0.89f, 0.85f, 1f)))
        val maneShade = Material(ColorAttribute.createDiffuse(Color(0.82f, 0.81f, 0.77f, 1f)))
        val shirtMat = Material(TextureAttribute.createDiffuse(createFlameShirtTexture(outfit)))
        val sleeveMat = Material(TextureAttribute.createDiffuse(createFlameSleeveTexture(outfit)))
        val tankMat = Material(ColorAttribute.createDiffuse(Color(0.98f, 0.99f, 1f, 1f)))
        val trouserMat = Material(ColorAttribute.createDiffuse(outfit.trouserColor))
        val cargoMat = Material(ColorAttribute.createDiffuse(Color(0.87f, 0.89f, 0.93f, 1f)))
        val shoeWhiteMat = Material(ColorAttribute.createDiffuse(Color(0.97f, 0.97f, 0.99f, 1f)))
        val goldMat = Material(ColorAttribute.createDiffuse(Color(0.95f, 0.76f, 0.18f, 1f)))
        val blackBeltMat = Material(ColorAttribute.createDiffuse(Color(0.08f, 0.08f, 0.10f, 1f)))
        val darkMat = Material(ColorAttribute.createDiffuse(Color(0.10f, 0.08f, 0.09f, 1f)))
        val iceBlueEyeMat = Material(ColorAttribute.createDiffuse(Color(0.16f, 0.74f, 1.0f, 1f)))

        builder.begin()

        // TORSO
        builder.node().apply { id = "torso"; translation.set(0f, 1.15f, 0f) }
        BoxShapeBuilder.build(builder.part("shirt", GL20.GL_TRIANGLES, posNormTex, shirtMat), 0f, 0.06f, 0f, 0.66f, 0.66f, 0.35f)
        BoxShapeBuilder.build(builder.part("tank", GL20.GL_TRIANGLES, posNorm, tankMat), 0f, 0.06f, 0.03f, 0.24f, 0.63f, 0.33f)
        BoxShapeBuilder.build(builder.part("collarL", GL20.GL_TRIANGLES, posNorm, tankMat), -0.14f, 0.36f, 0.12f, 0.14f, 0.10f, 0.16f)
        BoxShapeBuilder.build(builder.part("collarR", GL20.GL_TRIANGLES, posNorm, tankMat), 0.14f, 0.36f, 0.12f, 0.14f, 0.10f, 0.16f)
        BoxShapeBuilder.build(builder.part("chainL", GL20.GL_TRIANGLES, posNorm, goldMat), -0.09f, 0.25f, 0.19f, 0.045f, 0.24f, 0.04f)
        BoxShapeBuilder.build(builder.part("chainR", GL20.GL_TRIANGLES, posNorm, goldMat), 0.09f, 0.25f, 0.19f, 0.045f, 0.24f, 0.04f)
        BoxShapeBuilder.build(builder.part("pendant", GL20.GL_TRIANGLES, posNorm, goldMat), 0f, 0.12f, 0.20f, 0.13f, 0.13f, 0.05f)
        BoxShapeBuilder.build(builder.part("waist", GL20.GL_TRIANGLES, posNorm, trouserMat), 0f, -0.31f, 0f, 0.54f, 0.16f, 0.31f)
        BoxShapeBuilder.build(builder.part("belt", GL20.GL_TRIANGLES, posNorm, blackBeltMat), 0f, -0.25f, 0f, 0.56f, 0.075f, 0.33f)
        BoxShapeBuilder.build(builder.part("buckle", GL20.GL_TRIANGLES, posNorm, goldMat), 0f, -0.25f, 0.17f, 0.13f, 0.10f, 0.04f)

        // HEAD
        builder.node().apply { id = "head"; translation.set(0f, 1.66f, 0f) }
        SphereShapeBuilder.build(builder.part("maneCore", GL20.GL_TRIANGLES, posNorm, maneCream), 0.56f, 0.60f, 0.52f, 12, 12)
        BoxShapeBuilder.build(builder.part("maneTop", GL20.GL_TRIANGLES, posNorm, maneCream), 0f, 0.22f, -0.05f, 0.48f, 0.22f, 0.42f)
        BoxShapeBuilder.build(builder.part("maneBack1", GL20.GL_TRIANGLES, posNorm, maneShade), 0f, -0.04f, -0.18f, 0.58f, 0.46f, 0.26f)
        BoxShapeBuilder.build(builder.part("maneBack2", GL20.GL_TRIANGLES, posNorm, maneCream), 0f, -0.22f, -0.16f, 0.46f, 0.24f, 0.22f)
        BoxShapeBuilder.build(builder.part("maneSideL", GL20.GL_TRIANGLES, posNorm, maneCream), -0.24f, -0.02f, 0.02f, 0.18f, 0.44f, 0.34f)
        BoxShapeBuilder.build(builder.part("maneSideR", GL20.GL_TRIANGLES, posNorm, maneCream), 0.24f, -0.02f, 0.02f, 0.18f, 0.44f, 0.34f)
        BoxShapeBuilder.build(builder.part("face", GL20.GL_TRIANGLES, posNorm, furWhite), 0f, 0.02f, 0.08f, 0.35f, 0.35f, 0.34f)
        BoxShapeBuilder.build(builder.part("snout", GL20.GL_TRIANGLES, posNorm, furWhite), 0f, -0.04f, 0.26f, 0.19f, 0.11f, 0.14f)
        BoxShapeBuilder.build(builder.part("jaw", GL20.GL_TRIANGLES, posNorm, furWhite), 0f, -0.15f, 0.24f, 0.15f, 0.06f, 0.12f)
        BoxShapeBuilder.build(builder.part("mouth", GL20.GL_TRIANGLES, posNorm, darkMat), 0f, -0.10f, 0.25f, 0.13f, 0.06f, 0.10f)
        BoxShapeBuilder.build(builder.part("nose", GL20.GL_TRIANGLES, posNorm, darkMat), 0f, -0.01f, 0.34f, 0.07f, 0.045f, 0.04f)
        BoxShapeBuilder.build(builder.part("earL", GL20.GL_TRIANGLES, posNorm, furWhite), -0.17f, 0.24f, 0.04f, 0.10f, 0.11f, 0.07f)
        BoxShapeBuilder.build(builder.part("earR", GL20.GL_TRIANGLES, posNorm, furWhite), 0.17f, 0.24f, 0.04f, 0.10f, 0.11f, 0.07f)
        BoxShapeBuilder.build(builder.part("eyeL", GL20.GL_TRIANGLES, posNorm, iceBlueEyeMat), -0.085f, 0.07f, 0.25f, 0.065f, 0.048f, 0.03f)
        BoxShapeBuilder.build(builder.part("eyeR", GL20.GL_TRIANGLES, posNorm, iceBlueEyeMat), 0.085f, 0.07f, 0.25f, 0.065f, 0.048f, 0.03f)

        // LEFT ARM (Upper + Forearm Elbow Joint)
        builder.node().apply { id = "leftArm"; translation.set(-0.44f, 1.44f, 0f) }
        BoxShapeBuilder.build(builder.part("lSleeve", GL20.GL_TRIANGLES, posNormTex, sleeveMat), 0f, -0.13f, 0f, 0.22f, 0.27f, 0.22f)
        builder.node().apply { id = "leftForearm"; translation.set(0f, -0.26f, 0f) }
        BoxShapeBuilder.build(builder.part("lForearm", GL20.GL_TRIANGLES, posNorm, furWhite), 0f, -0.11f, 0f, 0.18f, 0.24f, 0.18f)
        BoxShapeBuilder.build(builder.part("watch", GL20.GL_TRIANGLES, posNorm, goldMat), 0f, -0.20f, 0f, 0.20f, 0.07f, 0.20f)
        BoxShapeBuilder.build(builder.part("lHand", GL20.GL_TRIANGLES, posNorm, furWhite), 0f, -0.29f, 0f, 0.17f, 0.14f, 0.17f)

        // RIGHT ARM (Upper + Forearm Elbow Joint + Weapon Mount)
        builder.node().apply { id = "rightArm"; translation.set(0.44f, 1.44f, 0f) }
        BoxShapeBuilder.build(builder.part("rSleeve", GL20.GL_TRIANGLES, posNormTex, sleeveMat), 0f, -0.13f, 0f, 0.22f, 0.27f, 0.22f)
        builder.node().apply { id = "rightForearm"; translation.set(0f, -0.26f, 0f) }
        BoxShapeBuilder.build(builder.part("rForearm", GL20.GL_TRIANGLES, posNorm, furWhite), 0f, -0.11f, 0f, 0.18f, 0.24f, 0.18f)
        BoxShapeBuilder.build(builder.part("bracelet", GL20.GL_TRIANGLES, posNorm, goldMat), 0f, -0.20f, 0f, 0.20f, 0.06f, 0.20f)
        BoxShapeBuilder.build(builder.part("rHand", GL20.GL_TRIANGLES, posNorm, furWhite), 0f, -0.29f, 0f, 0.17f, 0.14f, 0.17f)

        builder.node().apply { id = "weaponNode"; translation.set(0f, -0.30f, 0.16f) }
        BoxShapeBuilder.build(builder.part("wepBody", GL20.GL_TRIANGLES, posNorm, darkMat), 0f, 0f, 0.16f, 0.08f, 0.10f, 0.42f)

        // TAIL
        builder.node().apply { id = "tail"; translation.set(0f, 0.85f, -0.16f) }
        BoxShapeBuilder.build(builder.part("tailUpper", GL20.GL_TRIANGLES, posNorm, furWhite), 0f, -0.18f, -0.14f, 0.075f, 0.42f, 0.075f)
        BoxShapeBuilder.build(builder.part("tailTuft", GL20.GL_TRIANGLES, posNorm, maneCream), 0f, -0.44f, -0.24f, 0.13f, 0.17f, 0.13f)

        // LEFT LEG (Thigh + Shin Knee Joint + White/Gold Sneaker)
        builder.node().apply { id = "leftLeg"; translation.set(-0.165f, 0.80f, 0f) }
        BoxShapeBuilder.build(builder.part("lThigh", GL20.GL_TRIANGLES, posNorm, trouserMat), 0f, -0.18f, 0f, 0.24f, 0.36f, 0.24f)
        BoxShapeBuilder.build(builder.part("lPocket", GL20.GL_TRIANGLES, posNorm, cargoMat), -0.12f, -0.22f, 0f, 0.04f, 0.18f, 0.16f)
        builder.node().apply { id = "leftShin"; translation.set(0f, -0.36f, 0f) }
        BoxShapeBuilder.build(builder.part("lShin", GL20.GL_TRIANGLES, posNorm, trouserMat), 0f, -0.16f, 0f, 0.21f, 0.32f, 0.21f)
        BoxShapeBuilder.build(builder.part("lShoeBase", GL20.GL_TRIANGLES, posNorm, shoeWhiteMat), 0f, -0.36f, 0.05f, 0.23f, 0.14f, 0.33f)
        BoxShapeBuilder.build(builder.part("lShoeGoldToe", GL20.GL_TRIANGLES, posNorm, goldMat), 0f, -0.38f, 0.17f, 0.235f, 0.09f, 0.11f)
        BoxShapeBuilder.build(builder.part("lShoeGoldHeel", GL20.GL_TRIANGLES, posNorm, goldMat), 0f, -0.34f, -0.07f, 0.24f, 0.16f, 0.11f)

        // RIGHT LEG (Thigh + Shin Knee Joint + White/Gold Sneaker)
        builder.node().apply { id = "rightLeg"; translation.set(0.165f, 0.80f, 0f) }
        BoxShapeBuilder.build(builder.part("rThigh", GL20.GL_TRIANGLES, posNorm, trouserMat), 0f, -0.18f, 0f, 0.24f, 0.36f, 0.24f)
        BoxShapeBuilder.build(builder.part("rPocket", GL20.GL_TRIANGLES, posNorm, cargoMat), 0.12f, -0.22f, 0f, 0.04f, 0.18f, 0.16f)
        builder.node().apply { id = "rightShin"; translation.set(0f, -0.36f, 0f) }
        BoxShapeBuilder.build(builder.part("rShin", GL20.GL_TRIANGLES, posNorm, trouserMat), 0f, -0.16f, 0f, 0.21f, 0.32f, 0.21f)
        BoxShapeBuilder.build(builder.part("rShoeBase", GL20.GL_TRIANGLES, posNorm, shoeWhiteMat), 0f, -0.36f, 0.05f, 0.23f, 0.14f, 0.33f)
        BoxShapeBuilder.build(builder.part("rShoeGoldToe", GL20.GL_TRIANGLES, posNorm, goldMat), 0f, -0.38f, 0.17f, 0.235f, 0.09f, 0.11f)
        BoxShapeBuilder.build(builder.part("rShoeGoldHeel", GL20.GL_TRIANGLES, posNorm, goldMat), 0f, -0.34f, -0.07f, 0.24f, 0.16f, 0.11f)

        val m = builder.end()
        fun reparent(parentId: String, childId: String) {
            val p = m.getNode(parentId)
            val c = m.getNode(childId)
            if (p != null && c != null) {
                m.nodes.removeValue(c, true)
                p.addChild(c)
            }
        }
        reparent("leftArm", "leftForearm")
        reparent("rightArm", "rightForearm")
        reparent("rightForearm", "weaponNode")
        reparent("leftLeg", "leftShin")
        reparent("rightLeg", "rightShin")

        disposableModels.add(m)
        return m
    }

    private fun buildVehicleModel(type: VehicleType): Model {
        val wheelMat = Material(ColorAttribute.createDiffuse(Color(0.10f, 0.10f, 0.12f, 1f)))
        val glassMat = Material(ColorAttribute.createDiffuse(Color(0.18f, 0.28f, 0.40f, 1f)))
        val headLightMat = Material(ColorAttribute.createDiffuse(Color(1f, 0.95f, 0.7f, 1f)))
        val tailLightMat = Material(ColorAttribute.createDiffuse(Color(0.95f, 0.15f, 0.15f, 1f)))

        builder.begin()
        if (type.isBike) {
            val frameMat = Material(ColorAttribute.createDiffuse(Color(0.10f, 0.48f, 0.95f, 1f)))
            val chromeMat = Material(ColorAttribute.createDiffuse(Color(0.82f, 0.85f, 0.90f, 1f)))
            builder.node().apply { id = "body" }
            BoxShapeBuilder.build(builder.part("chassis", GL20.GL_TRIANGLES, posNorm, frameMat), 0f, 0.62f, 0f, 0.55f, 0.42f, 1.85f)
            BoxShapeBuilder.build(builder.part("seat", GL20.GL_TRIANGLES, posNorm, wheelMat), 0f, 0.84f, -0.25f, 0.42f, 0.16f, 0.78f)
            BoxShapeBuilder.build(builder.part("handle", GL20.GL_TRIANGLES, posNorm, chromeMat), 0f, 1.05f, 0.60f, 0.75f, 0.08f, 0.10f)
            BoxShapeBuilder.build(builder.part("hl", GL20.GL_TRIANGLES, posNorm, headLightMat), 0f, 0.80f, 0.95f, 0.22f, 0.16f, 0.08f)

            builder.node().apply { id = "wheelFL"; translation.set(0f, 0.36f, 0.78f) }
            BoxShapeBuilder.build(builder.part("wF", GL20.GL_TRIANGLES, posNorm, wheelMat), 0f, 0f, 0f, 0.22f, 0.68f, 0.68f)
            builder.node().apply { id = "wheelRL"; translation.set(0f, 0.36f, -0.78f) }
            BoxShapeBuilder.build(builder.part("wR", GL20.GL_TRIANGLES, posNorm, wheelMat), 0f, 0f, 0f, 0.25f, 0.70f, 0.70f)
        } else {
            val bodyColor = when (type) {
                VehicleType.SPORTS_CAR -> Color(0.92f, 0.16f, 0.12f, 1f)
                VehicleType.POLICE_CAR -> Color(0.10f, 0.14f, 0.22f, 1f)
                else -> Color(0.24f, 0.55f, 0.82f, 1f)
            }
            val bodyMat = Material(ColorAttribute.createDiffuse(bodyColor))
            val stripeMat = Material(ColorAttribute.createDiffuse(Color(0.96f, 0.97f, 1f, 1f)))

            builder.node().apply { id = "body" }
            val hBody = if (type == VehicleType.SPORTS_CAR) 0.55f else 0.66f
            BoxShapeBuilder.build(builder.part("hull", GL20.GL_TRIANGLES, posNorm, bodyMat), 0f, 0.62f, 0f, 2.05f, hBody, 4.35f)
            BoxShapeBuilder.build(builder.part("cabin", GL20.GL_TRIANGLES, posNorm, glassMat), 0f, 1.15f, -0.15f, 1.72f, 0.54f, 2.15f)
            BoxShapeBuilder.build(builder.part("roof", GL20.GL_TRIANGLES, posNorm, if (type == VehicleType.POLICE_CAR) stripeMat else bodyMat), 0f, 1.44f, -0.15f, 1.66f, 0.08f, 1.85f)
            if (type == VehicleType.SPORTS_CAR) {
                BoxShapeBuilder.build(builder.part("stripe", GL20.GL_TRIANGLES, posNorm, stripeMat), 0f, 0.91f, 0.2f, 0.36f, 0.04f, 3.8f)
                BoxShapeBuilder.build(builder.part("spoiler", GL20.GL_TRIANGLES, posNorm, wheelMat), 0f, 1.08f, -2.0f, 1.92f, 0.10f, 0.34f)
            }
            if (type == VehicleType.POLICE_CAR) {
                val redM = Material(ColorAttribute.createDiffuse(Color(1f, 0.1f, 0.1f, 1f)))
                val blueM = Material(ColorAttribute.createDiffuse(Color(0.1f, 0.4f, 1f, 1f)))
                BoxShapeBuilder.build(builder.part("doorW", GL20.GL_TRIANGLES, posNorm, stripeMat), 0f, 0.65f, 0f, 2.08f, 0.52f, 1.65f)
                BoxShapeBuilder.build(builder.part("sirenR", GL20.GL_TRIANGLES, posNorm, redM), -0.35f, 1.56f, -0.1f, 0.55f, 0.16f, 0.30f)
                BoxShapeBuilder.build(builder.part("sirenB", GL20.GL_TRIANGLES, posNorm, blueM), 0.35f, 1.56f, -0.1f, 0.55f, 0.16f, 0.30f)
            }
            BoxShapeBuilder.build(builder.part("hlL", GL20.GL_TRIANGLES, posNorm, headLightMat), -0.68f, 0.64f, 2.18f, 0.38f, 0.18f, 0.08f)
            BoxShapeBuilder.build(builder.part("hlR", GL20.GL_TRIANGLES, posNorm, headLightMat), 0.68f, 0.64f, 2.18f, 0.38f, 0.18f, 0.08f)
            BoxShapeBuilder.build(builder.part("tlL", GL20.GL_TRIANGLES, posNorm, tailLightMat), -0.68f, 0.66f, -2.18f, 0.40f, 0.18f, 0.08f)
            BoxShapeBuilder.build(builder.part("tlR", GL20.GL_TRIANGLES, posNorm, tailLightMat), 0.68f, 0.66f, -2.18f, 0.40f, 0.18f, 0.08f)

            val wheelOffsets = arrayOf(
                "wheelFL" to floatArrayOf(-1.02f, 0.36f, 1.35f),
                "wheelFR" to floatArrayOf(1.02f, 0.36f, 1.35f),
                "wheelRL" to floatArrayOf(-1.02f, 0.36f, -1.35f),
                "wheelRR" to floatArrayOf(1.02f, 0.36f, -1.35f)
            )
            for ((wId, off) in wheelOffsets) {
                builder.node().apply { id = wId; translation.set(off[0], off[1], off[2]) }
                BoxShapeBuilder.build(builder.part(wId, GL20.GL_TRIANGLES, posNorm, wheelMat), 0f, 0f, 0f, 0.28f, 0.72f, 0.72f)
            }
        }
        return builder.end().also { disposableModels.add(it) }
    }

    private fun buildNpcModel(shirt: Color, skin: Color, scale: Float): Model {
        val shirtMat = Material(ColorAttribute.createDiffuse(shirt))
        val skinMat = Material(ColorAttribute.createDiffuse(skin))
        val pantMat = Material(ColorAttribute.createDiffuse(Color(0.18f, 0.20f, 0.25f, 1f)))
        builder.begin()
        builder.node().apply { id = "torso"; translation.set(0f, 1.1f * scale, 0f) }
        BoxShapeBuilder.build(builder.part("body", GL20.GL_TRIANGLES, posNorm, shirtMat), 0f, 0f, 0f, 0.54f * scale, 0.64f * scale, 0.30f * scale)
        builder.node().apply { id = "head"; translation.set(0f, 1.60f * scale, 0f) }
        BoxShapeBuilder.build(builder.part("hd", GL20.GL_TRIANGLES, posNorm, skinMat), 0f, 0f, 0f, 0.34f * scale, 0.36f * scale, 0.34f * scale)
        builder.node().apply { id = "leftArm"; translation.set(-0.36f * scale, 1.36f * scale, 0f) }
        BoxShapeBuilder.build(builder.part("la", GL20.GL_TRIANGLES, posNorm, shirtMat), 0f, -0.26f * scale, 0f, 0.16f * scale, 0.52f * scale, 0.16f * scale)
        builder.node().apply { id = "rightArm"; translation.set(0.36f * scale, 1.36f * scale, 0f) }
        BoxShapeBuilder.build(builder.part("ra", GL20.GL_TRIANGLES, posNorm, shirtMat), 0f, -0.26f * scale, 0f, 0.16f * scale, 0.52f * scale, 0.16f * scale)
        builder.node().apply { id = "leftLeg"; translation.set(-0.14f * scale, 0.78f * scale, 0f) }
        BoxShapeBuilder.build(builder.part("ll", GL20.GL_TRIANGLES, posNorm, pantMat), 0f, -0.38f * scale, 0f, 0.18f * scale, 0.76f * scale, 0.18f * scale)
        builder.node().apply { id = "rightLeg"; translation.set(0.14f * scale, 0.78f * scale, 0f) }
        BoxShapeBuilder.build(builder.part("rl", GL20.GL_TRIANGLES, posNorm, pantMat), 0f, -0.38f * scale, 0f, 0.18f * scale, 0.76f * scale, 0.18f * scale)
        return builder.end().also { disposableModels.add(it) }
    }

    fun dispose() {
        for (m in disposableModels) m.dispose()
        for (sa in disposableSceneAssets) sa.dispose()
        for (t in disposableTextures) t.dispose()
    }
}