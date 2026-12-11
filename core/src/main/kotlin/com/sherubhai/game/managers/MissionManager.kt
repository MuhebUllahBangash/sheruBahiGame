package com.sherubhai.game.managers

import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.Vector3
import com.sherubhai.game.controllers.InputController
import com.sherubhai.game.controllers.PlayerController
import com.sherubhai.game.data.MissionDef
import com.sherubhai.game.data.MissionType
import com.sherubhai.game.data.VehicleType
import com.sherubhai.game.world.ProceduralModels

class MissionManager(
    models: ProceduralModels,
    private val saveManager: SaveManager,
    private val inventory: InventoryManager,
    private val npcManager: NPCManager,
    private val vehicleManager: VehicleManager,
    private val policeManager: PoliceManager,
    private val audio: AudioManager
) {
    val missions = listOf(
        MissionDef(0, "1. King of the Streets", "Explore Central City Plaza & mark your turf.", MissionType.EXPLORE, 150, 120f, 0f, 40f),
        MissionDef(1, "2. Sheru's Garage", "Head over to Sheru's Garage to tune your ride.", MissionType.VISIT_GARAGE, 200, 120f, -42f, -30f),
        MissionDef(2, "3. Golden Crate", "Collect the secret golden package near Petrol Station.", MissionType.COLLECT_PACKAGE, 250, 120f, -42f, 26f),
        MissionDef(3, "4. Express Delivery", "Deliver the VIP parcel to City Market quickly!", MissionType.DELIVER_ITEM, 300, 95f, 42f, 24f),
        MissionDef(4, "5. Midnight Street Race", "Hop in a vehicle & hit all 3 race checkpoints!", MissionType.STREET_RACE, 450, 95f, 80f, 0f),
        MissionDef(5, "6. Heat Evader", "Escape the police chase and lose your wanted stars!", MissionType.ESCAPE_POLICE, 450, 110f, -40f, 100f),
        MissionDef(6, "7. Rival Gang Turf", "Defeat all 4 rival gangsters near Harbor Plaza!", MissionType.DEFEAT_GANG, 550, 140f, 110f, 104f),
        MissionDef(7, "8. Rescue Buddy", "Reach Central Park & press INTERACT to rescue friend!", MissionType.RESCUE_FRIEND, 600, 130f, -40f, 100f),
        MissionDef(8, "9. Super Stunt Run", "Drive fast & clear the 3-point city speed challenge!", MissionType.VEHICLE_CHALLENGE, 700, 85f, -80f, 0f),
        MissionDef(9, "10. Don Scar Final Boss", "Defeat Crime Boss Don Scar & his guards at Harbor!", MissionType.FINAL_BOSS, 1200, 180f, 110f, 104f)
    )

    enum class State { ACTIVE, SUCCESS, FAILED }

    var currentIndex = 0
    var state = State.ACTIVE
    var timeRemaining = 120f
    var subStep = 0
    var statusBanner = ""
    var bannerTimer = 0f

    private val beaconInst = ModelInstance(models.markerBeaconModel)
    private val raceCheckpoints = arrayOf(Vector3(80f, 0f, 0f), Vector3(80f, 0f, 80f), Vector3(0f, 0f, 80f))
    private val challengeCheckpoints = arrayOf(Vector3(-80f, 0f, 0f), Vector3(-80f, 0f, -80f), Vector3(0f, 0f, -80f))
    val currentTarget = Vector3()

    fun startMission(idx: Int) {
        currentIndex = idx.coerceIn(0, missions.lastIndex)
        val m = missions[currentIndex]
        state = State.ACTIVE
        timeRemaining = m.timeLimit
        subStep = 0
        currentTarget.set(m.targetX, 0f, m.targetZ)

        npcManager.clearRole(NpcRole.GANG)
        npcManager.clearRole(NpcRole.BOSS)
        npcManager.clearRole(NpcRole.FRIEND)
        policeManager.clearWanted()

        when (m.type) {
            MissionType.ESCAPE_POLICE -> {
                policeManager.setWanted(2)
            }
            MissionType.DEFEAT_GANG -> {
                npcManager.createNpc(NpcRole.GANG, 105f, 96f, 70f)
                npcManager.createNpc(NpcRole.GANG, 116f, 98f, 70f)
                npcManager.createNpc(NpcRole.GANG, 108f, 110f, 70f)
                npcManager.createNpc(NpcRole.GANG, 118f, 108f, 70f)
            }
            MissionType.RESCUE_FRIEND -> {
                npcManager.createNpc(NpcRole.FRIEND, -40f, 100f, 100f)
                npcManager.createNpc(NpcRole.GANG, -34f, 96f, 65f)
                npcManager.createNpc(NpcRole.GANG, -46f, 96f, 65f)
            }
            MissionType.FINAL_BOSS -> {
                npcManager.createNpc(NpcRole.BOSS, 110f, 104f, 240f)
                npcManager.createNpc(NpcRole.GANG, 103f, 98f, 75f)
                npcManager.createNpc(NpcRole.GANG, 117f, 98f, 75f)
            }
            else -> {}
        }
        showBanner("MISSION STARTED: ${m.title}")
    }

    fun showBanner(msg: String) {
        statusBanner = msg
        bannerTimer = 3.2f
    }

    fun update(delta: Float, player: PlayerController, input: InputController) {
        if (bannerTimer > 0f) bannerTimer -= delta
        if (state != State.ACTIVE) return

        val m = missions[currentIndex]
        timeRemaining -= delta
        if (timeRemaining <= 0f || player.health <= 0f) {
            state = State.FAILED
            audio.playFail()
            return
        }

        val pPos = player.position
        when (m.type) {
            MissionType.EXPLORE, MissionType.VISIT_GARAGE, MissionType.COLLECT_PACKAGE, MissionType.DELIVER_ITEM -> {
                if (Vector3.dst2(pPos.x, 0f, pPos.z, currentTarget.x, 0f, currentTarget.z) < 6.5f * 6.5f) {
                    completeMission()
                }
            }
            MissionType.STREET_RACE -> {
                currentTarget.set(raceCheckpoints[subStep])
                if (player.isDriving && Vector3.dst2(pPos.x, 0f, pPos.z, currentTarget.x, 0f, currentTarget.z) < 8f * 8f) {
                    subStep++
                    audio.playPickup()
                    if (subStep >= raceCheckpoints.size) completeMission()
                    else showBanner("Checkpoint ${subStep}/3!")
                }
            }
            MissionType.VEHICLE_CHALLENGE -> {
                currentTarget.set(challengeCheckpoints[subStep])
                if (player.isDriving && Vector3.dst2(pPos.x, 0f, pPos.z, currentTarget.x, 0f, currentTarget.z) < 8f * 8f) {
                    subStep++
                    audio.playPickup()
                    if (subStep >= challengeCheckpoints.size) completeMission()
                    else showBanner("Speed Gate ${subStep}/3!")
                }
            }
            MissionType.ESCAPE_POLICE -> {
                if (policeManager.wantedStars == 0) {
                    completeMission()
                }
            }
            MissionType.DEFEAT_GANG -> {
                val alive = npcManager.npcs.count { it.role == NpcRole.GANG && it.health > 0f }
                if (alive == 0) completeMission()
            }
            MissionType.RESCUE_FRIEND -> {
                val aliveGang = npcManager.npcs.count { it.role == NpcRole.GANG && it.health > 0f }
                val dist2 = Vector3.dst2(pPos.x, 0f, pPos.z, currentTarget.x, 0f, currentTarget.z)
                if (dist2 < 6f * 6f && (input.interactPressed || aliveGang == 0)) {
                    completeMission()
                }
            }
            MissionType.FINAL_BOSS -> {
                val bossAlive = npcManager.npcs.any { it.role == NpcRole.BOSS && it.health > 0f }
                val guardsAlive = npcManager.npcs.count { it.role == NpcRole.GANG && it.health > 0f }
                if (!bossAlive && guardsAlive == 0) completeMission()
            }
        }

        beaconInst.transform.setToTranslation(currentTarget)
        beaconInst.transform.rotate(Vector3.Y, 60f * delta)
    }

    private fun completeMission() {
        val m = missions[currentIndex]
        state = State.SUCCESS
        inventory.addCash(m.reward)
        saveManager.completedMissions[currentIndex] = true
        if (currentIndex + 1 > saveManager.highestMissionUnlocked && currentIndex + 1 < missions.size) {
            saveManager.highestMissionUnlocked = currentIndex + 1
        }
        saveManager.saveAll()
        audio.playWin()
    }

    fun nextMission(): Boolean {
        return if (currentIndex + 1 < missions.size) {
            startMission(currentIndex + 1)
            true
        } else {
            startMission(0)
            false
        }
    }

    fun getObjectiveHint(): String {
        val m = missions[currentIndex]
        return when (m.type) {
            MissionType.ESCAPE_POLICE -> "Evade Police (${policeManager.wantedStars} Stars) | ${timeRemaining.toInt()}s"
            MissionType.DEFEAT_GANG -> "Defeat Gangsters Left: ${npcManager.npcs.count { it.role == NpcRole.GANG && it.health > 0f }}"
            MissionType.STREET_RACE -> "Drive Gate ${subStep + 1}/3 | ${timeRemaining.toInt()}s"
            MissionType.VEHICLE_CHALLENGE -> "Speed Gate ${subStep + 1}/3 | ${timeRemaining.toInt()}s"
            else -> "${m.title} | ${timeRemaining.toInt()}s"
        }
    }

    fun render(batch: ModelBatch) {
        if (state == State.ACTIVE && missions[currentIndex].type != MissionType.ESCAPE_POLICE) {
            batch.render(beaconInst)
        }
    }
}