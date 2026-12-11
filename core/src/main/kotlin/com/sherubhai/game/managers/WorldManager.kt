package com.sherubhai.game.managers

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.environment.PointLight
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.ConeShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.data.AABB
import com.sherubhai.game.data.Landmark
import com.sherubhai.game.world.ProceduralModels
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class WorldManager(
    private val models: ProceduralModels,
    private val settings: SettingsManager
) {
    val environment = Environment()
    private val sunLight = DirectionalLight()
    private val streetPointLight = PointLight()
    private val skyColor = Color(0.45f, 0.72f, 0.96f, 1f)
    var timeOfDay = 10.5f // 0..24 hours

    val colliders = ArrayList<AABB>()
    val landmarks = ArrayList<Landmark>()
    val trafficLightsPos = ArrayList<Vector3>()
    val streetLightsPos = ArrayList<Vector3>()
    var trafficPhase = 0 // 0=NS Green, 1=Yellow, 2=EW Green

    private val cityModels = ArrayList<Model>()
    private val quadCaches = Array(4) { ModelCache() }
    private val quadCenters = arrayOf(
        Vector3(-75f, 10f, -75f),
        Vector3(75f, 10f, -75f),
        Vector3(-75f, 10f, 75f),
        Vector3(75f, 10f, 75f)
    )
    private lateinit var groundInstance: ModelInstance
    private val trafficSignalInstances = ArrayList<ModelInstance>()
    private lateinit var greenMat: Material
    private lateinit var redMat: Material

    enum class PickupKind { CASH, MEDKIT, AMMO }
    class WorldPickup(val kind: PickupKind, val pos: Vector3, val inst: ModelInstance) {
        var respawnTimer = 0f
    }
    val pickups = ArrayList<WorldPickup>()

    val cityHalfSize = 152f
    private var signalTimer = 0f

    init {
        setupLighting()
        buildCity()
        spawnPickups()
    }

    private fun setupLighting() {
        environment.set(ColorAttribute(ColorAttribute.AmbientLight, 0.55f, 0.55f, 0.60f, 1f))
        environment.set(ColorAttribute(ColorAttribute.Fog, skyColor.r, skyColor.g, skyColor.b, 1f))
        sunLight.set(1f, 0.95f, 0.85f, -0.5f, -0.8f, -0.4f)
        environment.add(sunLight)
        streetPointLight.set(1f, 0.82f, 0.45f, 0f, 6f, 0f, 22f)
        environment.add(streetPointLight)
    }

    private fun buildCity() {
        val mb = ModelBuilder()
        val posNorm = (Usage.Position or Usage.Normal).toLong()
        val posNormTex = (Usage.Position or Usage.Normal or Usage.TextureCoordinates).toLong()

        // Base ground + grass outskirts
        val grassMat = Material(TextureAttribute.createDiffuse(models.grassTex))
        mb.begin()
        mb.node()
        BoxShapeBuilder.build(mb.part("ground", GL20.GL_TRIANGLES, posNormTex, grassMat), 0f, -0.5f, 0f, 340f, 1f, 340f)
        val groundModel = mb.end().also { cityModels.add(it) }
        groundInstance = ModelInstance(groundModel)

        val roadMat = Material(TextureAttribute.createDiffuse(models.roadTex))
        val sideMat = Material(TextureAttribute.createDiffuse(models.sidewalkTex))
        val blueWall = Material(TextureAttribute.createDiffuse(models.buildingTexBlue))
        val brickWall = Material(TextureAttribute.createDiffuse(models.buildingTexBrick))
        val garageMat = Material(ColorAttribute.createDiffuse(Color(0.12f, 0.38f, 0.85f, 1f)))
        val policeMat = Material(ColorAttribute.createDiffuse(Color(0.14f, 0.24f, 0.54f, 1f)))
        val petrolMat = Material(ColorAttribute.createDiffuse(Color(0.88f, 0.18f, 0.15f, 1f)))
        val yellowMat = Material(ColorAttribute.createDiffuse(Color(0.95f, 0.78f, 0.15f, 1f)))
        val marketMat = Material(ColorAttribute.createDiffuse(Color(0.90f, 0.46f, 0.12f, 1f)))
        val trunkMat = Material(ColorAttribute.createDiffuse(Color(0.42f, 0.26f, 0.14f, 1f)))
        val leafMat = Material(ColorAttribute.createDiffuse(Color(0.14f, 0.58f, 0.20f, 1f)))
        val poleMat = Material(ColorAttribute.createDiffuse(Color(0.25f, 0.27f, 0.30f, 1f)))
        val lampGlowMat = Material(ColorAttribute.createDiffuse(Color(1f, 0.92f, 0.55f, 1f)))
        val waterMat = Material(ColorAttribute.createDiffuse(Color(0.20f, 0.65f, 0.95f, 1f)))
        greenMat = Material(ColorAttribute.createDiffuse(Color(0.1f, 0.9f, 0.2f, 1f)))
        redMat = Material(ColorAttribute.createDiffuse(Color(0.95f, 0.15f, 0.15f, 1f)))

        val staticInstances = ArrayList<ModelInstance>()

        fun addBox(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, mat: Material, isCollider: Boolean = true, tex: Boolean = false) {
            mb.begin()
            mb.node()
            val mpb = mb.part("b", GL20.GL_TRIANGLES, if (tex) posNormTex else posNorm, mat)
            BoxShapeBuilder.build(mpb, 0f, 0f, 0f, w, h, d)
            val m = mb.end().also { cityModels.add(it) }
            val inst = ModelInstance(m)
            inst.transform.setTranslation(x, y, z)
            staticInstances.add(inst)
            if (isCollider) {
                colliders.add(AABB(x - w * 0.5f, z - d * 0.5f, x + w * 0.5f, z + d * 0.5f, y + h * 0.5f))
            }
        }

        // Main & Cross Roads along X = -80, 0, 80 and Z = -80, 0, 80
        val roadLines = floatArrayOf(-80f, 0f, 80f)
        for (r in roadLines) {
            addBox(r, 0.02f, 0f, 14f, 0.05f, 300f, roadMat, isCollider = false, tex = true)
            addBox(0f, 0.03f, r, 300f, 0.05f, 14f, roadMat, isCollider = false, tex = true)
            // Sidewalks flanking roads
            addBox(r - 9f, 0.06f, 0f, 4f, 0.12f, 290f, sideMat, isCollider = false, tex = true)
            addBox(r + 9f, 0.06f, 0f, 4f, 0.12f, 290f, sideMat, isCollider = false, tex = true)
            addBox(0f, 0.05f, r - 9f, 290f, 0.10f, 4f, sideMat, isCollider = false, tex = true)
            addBox(0f, 0.05f, r + 9f, 290f, 0.10f, 4f, sideMat, isCollider = false, tex = true)
        }

        // Landmarks & Key City Buildings
        // 1. Sheru's Garage (-40, -40)
        addBox(-42f, 4f, -46f, 18f, 8f, 12f, garageMat)
        addBox(-42f, 6.2f, -38f, 18f, 1.0f, 6f, yellowMat, isCollider = false)
        addBox(-42f, 0.08f, -34f, 12f, 0.08f, 10f, sideMat, isCollider = false, tex = true)
        landmarks.add(Landmark("Sheru Garage", -42f, -30f, 10f))

        // 2. Police Station (42, -42)
        addBox(42f, 6f, -44f, 22f, 12f, 16f, policeMat)
        addBox(42f, 12.6f, -44f, 10f, 1.2f, 4f, yellowMat, isCollider = false)
        landmarks.add(Landmark("Police Station", 42f, -28f, 10f))

        // 3. Petrol Station (-42, 42)
        addBox(-44f, 3.5f, 48f, 16f, 7f, 10f, brickWall, tex = true)
        addBox(-42f, 5.5f, 34f, 18f, 0.8f, 10f, petrolMat, isCollider = false)
        addBox(-48f, 2.75f, 34f, 0.8f, 5.5f, 0.8f, yellowMat)
        addBox(-36f, 2.75f, 34f, 0.8f, 5.5f, 0.8f, yellowMat)
        addBox(-42f, 1.2f, 34f, 1.8f, 2.4f, 1.2f, petrolMat)
        landmarks.add(Landmark("Petrol Station", -42f, 26f, 10f))

        // 4. City Market & Shops (42, 42)
        addBox(36f, 4.5f, 42f, 14f, 9f, 14f, marketMat)
        addBox(52f, 5.5f, 44f, 12f, 11f, 14f, brickWall, tex = true)
        addBox(42f, 3.5f, 28f, 18f, 1f, 4f, yellowMat, isCollider = false)
        landmarks.add(Landmark("City Market", 42f, 24f, 10f))

        // 5. Central Park Plaza (-40, 110) & Apartments around outer blocks
        addBox(-40f, 0.08f, 112f, 38f, 0.10f, 38f, grassMat, isCollider = false, tex = true)
        addBox(-40f, 0.8f, 112f, 8f, 1.4f, 8f, sideMat, tex = true)
        addBox(-40f, 1.6f, 112f, 5f, 0.4f, 5f, waterMat, isCollider = false)
        landmarks.add(Landmark("Central Park", -40f, 100f, 12f))

        // 6. Rival Dock / Boss Arena (112, 112)
        addBox(114f, 7f, 118f, 24f, 14f, 18f, blueWall, tex = true)
        addBox(102f, 3.5f, 102f, 10f, 7f, 8f, marketMat)
        landmarks.add(Landmark("Harbor Plaza", 110f, 104f, 12f))

        // Outer City Apartments & Houses
        val apartments = arrayOf(
            floatArrayOf(-114f, -42f, 20f, 20f, 20f, 0f),
            floatArrayOf(-114f, -112f, 22f, 26f, 18f, 1f),
            floatArrayOf(-42f, -114f, 20f, 16f, 18f, 0f),
            floatArrayOf(42f, -114f, 18f, 22f, 18f, 1f),
            floatArrayOf(114f, -42f, 22f, 24f, 20f, 0f),
            floatArrayOf(114f, -112f, 20f, 18f, 18f, 1f),
            floatArrayOf(114f, 42f, 20f, 22f, 20f, 0f),
            floatArrayOf(-114f, 42f, 18f, 18f, 18f, 1f),
            floatArrayOf(-114f, 112f, 22f, 24f, 20f, 0f),
            floatArrayOf(42f, 114f, 20f, 18f, 18f, 1f)
        )
        for (a in apartments) {
            val mat = if (a[5] == 0f) blueWall else brickWall
            addBox(a[0], a[3] * 0.5f, a[1], a[2], a[3], a[4], mat, isCollider = true, tex = true)
        }

        // Reusable Tree Model & Streetlight Model
        mb.begin()
        mb.node().apply { translation.set(0f, 1.8f, 0f) }
        CylinderShapeBuilder.build(mb.part("trunk", GL20.GL_TRIANGLES, posNorm, trunkMat), 0.7f, 3.6f, 0.7f, 8)
        mb.node().apply { translation.set(0f, 4.6f, 0f) }
        ConeShapeBuilder.build(mb.part("crown", GL20.GL_TRIANGLES, posNorm, leafMat), 3.6f, 4.2f, 3.6f, 10)
        val treeModel = mb.end().also { cityModels.add(it) }

        val treeCoords = arrayOf(
            -55f to 98f, -25f to 98f, -55f to 126f, -25f to 126f,
            -25f to -25f, 25f to 25f, -64f to -25f, 64f to -64f,
            -95f to -20f, 95f to 20f, -95f to 64f, 95f to -64f
        )
        for ((tx, tz) in treeCoords) {
            val inst = ModelInstance(treeModel)
            inst.transform.setTranslation(tx, 0f, tz)
            staticInstances.add(inst)
            colliders.add(AABB(tx - 0.8f, tz - 0.8f, tx + 0.8f, tz + 0.8f, 6f))
        }

        // Streetlights
        mb.begin()
        mb.node().apply { translation.set(0f, 3.0f, 0f) }
        CylinderShapeBuilder.build(mb.part("pole", GL20.GL_TRIANGLES, posNorm, poleMat), 0.22f, 6.0f, 0.22f, 6)
        mb.node().apply { translation.set(0f, 5.9f, 0.55f) }
        BoxShapeBuilder.build(mb.part("lamp", GL20.GL_TRIANGLES, posNorm, lampGlowMat), 0f, 0f, 0f, 0.6f, 0.25f, 1.1f)
        val lampModel = mb.end().also { cityModels.add(it) }

        for (r in roadLines) {
            for (d in -120..120 step 40) {
                if (d == -80 || d == 0 || d == 80) continue
                val lx = r + 10.5f
                val lz = d.toFloat()
                val inst = ModelInstance(lampModel)
                inst.transform.setTranslation(lx, 0f, lz)
                staticInstances.add(inst)
                streetLightsPos.add(Vector3(lx, 5.8f, lz))
            }
        }

        // Traffic Signals at main intersections
        mb.begin()
        mb.node().apply { translation.set(0f, 2.5f, 0f) }
        CylinderShapeBuilder.build(mb.part("tp", GL20.GL_TRIANGLES, posNorm, poleMat), 0.25f, 5.0f, 0.25f, 6)
        mb.node().apply { id = "signalBox"; translation.set(0f, 4.9f, 0f) }
        BoxShapeBuilder.build(builderBoxMat(mb, greenMat), 0f, 0f, 0f, 0.7f, 1.3f, 0.7f)
        val sigModel = mb.end().also { cityModels.add(it) }

        for (ix in roadLines) {
            for (iz in roadLines) {
                val sx = ix + 9.5f
                val sz = iz + 9.5f
                trafficLightsPos.add(Vector3(ix, 0f, iz))
                val si = ModelInstance(sigModel)
                si.transform.setTranslation(sx, 0f, sz)
                trafficSignalInstances.add(si)
            }
        }

        // Partition static city into 4 Quadrant ModelCaches for ultra-fast GPU rendering + culling
        for (i in 0..3) quadCaches[i].begin()
        for (inst in staticInstances) {
            val p = Vector3()
            inst.transform.getTranslation(p)
            val q = (if (p.x >= 0f) 1 else 0) + (if (p.z >= 0f) 2 else 0)
            quadCaches[q].add(inst)
        }
        for (i in 0..3) quadCaches[i].end()
    }

    private fun builderBoxMat(mb: ModelBuilder, mat: Material) =
        mb.part("sig", GL20.GL_TRIANGLES, (Usage.Position or Usage.Normal).toLong(), mat)

    private fun spawnPickups() {
        val spots = arrayOf(
            PickupKind.CASH to Vector3(-20f, 0.7f, -40f),
            PickupKind.CASH to Vector3(20f, 0.7f, 40f),
            PickupKind.CASH to Vector3(-80f, 0.7f, 20f),
            PickupKind.CASH to Vector3(80f, 0.7f, -20f),
            PickupKind.MEDKIT to Vector3(-42f, 0.7f, 22f),
            PickupKind.MEDKIT to Vector3(42f, 0.7f, -22f),
            PickupKind.AMMO to Vector3(42f, 0.7f, 20f),
            PickupKind.AMMO to Vector3(-40f, 0.7f, 95f)
        )
        for ((kind, pos) in spots) {
            val m = when (kind) {
                PickupKind.CASH -> models.cashPickupModel
                PickupKind.MEDKIT -> models.medPickupModel
                PickupKind.AMMO -> models.ammoPickupModel
            }
            val inst = ModelInstance(m)
            inst.transform.setTranslation(pos)
            pickups.add(WorldPickup(kind, pos, inst))
        }
    }

    fun update(delta: Float, playerPos: Vector3) {
        // Day/Night cycle
        if (settings.dayNightCycle) {
            timeOfDay = (timeOfDay + delta * 0.14f) % 24f
        }
        updateDayNightLighting(playerPos)

        // Traffic light cycle
        signalTimer += delta
        if (signalTimer > 7f) {
            signalTimer = 0f
            trafficPhase = (trafficPhase + 1) % 3
            val mat = if (trafficPhase == 0) greenMat else redMat
            for (si in trafficSignalInstances) {
                si.materials.firstOrNull()?.set(mat)
            }
        }

        // Rotate active pickups
        for (p in pickups) {
            if (p.respawnTimer > 0f) {
                p.respawnTimer -= delta
            } else {
                p.inst.transform.rotate(Vector3.Y, 90f * delta)
            }
        }
    }

    private fun updateDayNightLighting(playerPos: Vector3) {
        // 6..18 is day, 18..20 sunset, 20..5 night
        val sunAngle = ((timeOfDay - 6f) / 24f) * (2f * PI.toFloat())
        val elevation = sin(sunAngle)
        val dayFactor = ((elevation + 0.25f) / 1.25f).coerceIn(0f, 1f)

        val rSky = 0.06f + 0.40f * dayFactor
        val gSky = 0.08f + 0.64f * dayFactor
        val bSky = 0.16f + 0.80f * dayFactor
        skyColor.set(rSky, gSky, bSky, 1f)

        val amb = 0.24f + 0.42f * dayFactor
        (environment.get(ColorAttribute.AmbientLight) as? ColorAttribute)?.color?.set(amb, amb, amb + 0.04f, 1f)
        (environment.get(ColorAttribute.Fog) as? ColorAttribute)?.color?.set(skyColor)

        sunLight.direction.set(cos(sunAngle), -kotlin.math.abs(elevation).coerceAtLeast(0.25f), -0.4f).nor()
        sunLight.color.set(0.35f + 0.65f * dayFactor, 0.35f + 0.60f * dayFactor, 0.42f + 0.48f * dayFactor, 1f)

        // Nearest streetlight glow at night
        var bestDist = Float.MAX_VALUE
        var bestPos = playerPos
        for (lp in streetLightsPos) {
            val d = lp.dst2(playerPos)
            if (d < bestDist) {
                bestDist = d
                bestPos = lp
            }
        }
        val nightFactor = (1f - dayFactor).coerceIn(0f, 1f)
        streetPointLight.position.set(bestPos)
        streetPointLight.intensity = 22f * nightFactor
    }

    fun getSkyColor(): Color = skyColor

    fun resolveCircleCollision(pos: Vector3, radius: Float) {
        pos.x = pos.x.coerceIn(-cityHalfSize, cityHalfSize)
        pos.z = pos.z.coerceIn(-cityHalfSize, cityHalfSize)

        for (b in colliders) {
            val closestX = pos.x.coerceIn(b.minX, b.maxX)
            val closestZ = pos.z.coerceIn(b.minZ, b.maxZ)
            val dx = pos.x - closestX
            val dz = pos.z - closestZ
            val dist2 = dx * dx + dz * dz
            if (dist2 < radius * radius) {
                val dist = kotlin.math.sqrt(dist2)
                if (dist > 0.0001f) {
                    val push = radius - dist
                    pos.x += (dx / dist) * push
                    pos.z += (dz / dist) * push
                } else {
                    pos.z = b.maxZ + radius
                }
            }
        }
    }

    fun render(batch: ModelBatch, cam: PerspectiveCamera) {
        batch.render(groundInstance, environment)
        for (i in 0..3) {
            if (cam.frustum.sphereInFrustum(quadCenters[i], 130f)) {
                batch.render(quadCaches[i], environment)
            }
        }
        val drawDist2 = settings.graphicsQuality.drawDistance * settings.graphicsQuality.drawDistance
        for (si in trafficSignalInstances) {
            val p = Vector3()
            si.transform.getTranslation(p)
            if (p.dst2(cam.position) < drawDist2 && cam.frustum.sphereInFrustum(p, 5f)) {
                batch.render(si, environment)
            }
        }
        for (p in pickups) {
            if (p.respawnTimer <= 0f && cam.frustum.sphereInFrustum(p.pos, 2f)) {
                batch.render(p.inst, environment)
            }
        }
    }

    fun dispose() {
        for (qc in quadCaches) qc.dispose()
        for (m in cityModels) m.dispose()
    }
}