package com.sherubhai.game.managers

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.sherubhai.game.data.GraphicsQuality
import com.sherubhai.game.data.OutfitType
import com.sherubhai.game.data.VehicleType
import com.sherubhai.game.data.WeaponType

class SaveManager {
    private val prefs: Preferences = Gdx.app.getPreferences("sheru_bhai_city_v1")

    var cash: Int = 300
    var highestMissionUnlocked: Int = 0
    val completedMissions = BooleanArray(10)

    val unlockedVehicles = HashSet<VehicleType>()
    var selectedVehicle: VehicleType = VehicleType.CITY_SEDAN

    val unlockedOutfits = HashSet<OutfitType>()
    var selectedOutfit: OutfitType = OutfitType.FLAME_JACKET

    val unlockedWeapons = HashSet<WeaponType>()
    val weaponAmmo = IntArray(WeaponType.entries.size)

    var graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM
    var soundVolume: Float = 0.8f
    var musicVolume: Float = 0.55f
    var cameraSensitivity: Float = 1.0f
    var dayNightCycle: Boolean = true

    init {
        loadAll()
    }

    fun loadAll() {
        cash = prefs.getInteger("cash", 300)
        highestMissionUnlocked = prefs.getInteger("highestMission", 0).coerceIn(0, 9)

        val compStr = prefs.getString("completedMissions", "")
        for (i in completedMissions.indices) {
            completedMissions[i] = compStr.getOrNull(i) == '1'
        }

        unlockedVehicles.clear()
        unlockedVehicles.add(VehicleType.CITY_SEDAN)
        val vehCsv = prefs.getString("unlockedVehicles", "sedan")
        for (v in VehicleType.entries) {
            if (vehCsv.contains(v.id)) unlockedVehicles.add(v)
        }
        selectedVehicle = VehicleType.entries.firstOrNull {
            it.id == prefs.getString("selectedVehicle", "sedan")
        } ?: VehicleType.CITY_SEDAN
        if (!unlockedVehicles.contains(selectedVehicle)) selectedVehicle = VehicleType.CITY_SEDAN

        unlockedOutfits.clear()
        unlockedOutfits.add(OutfitType.FLAME_JACKET)
        val outCsv = prefs.getString("unlockedOutfits", "flame")
        for (o in OutfitType.entries) {
            if (outCsv.contains(o.id)) unlockedOutfits.add(o)
        }
        selectedOutfit = OutfitType.entries.firstOrNull {
            it.id == prefs.getString("selectedOutfit", "flame")
        } ?: OutfitType.FLAME_JACKET
        if (!unlockedOutfits.contains(selectedOutfit)) selectedOutfit = OutfitType.FLAME_JACKET

        unlockedWeapons.clear()
        unlockedWeapons.add(WeaponType.FISTS)
        val wepCsv = prefs.getString("unlockedWeapons", "fists")
        for (w in WeaponType.entries) {
            if (wepCsv.contains(w.id)) unlockedWeapons.add(w)
            weaponAmmo[w.ordinal] = prefs.getInteger("ammo_${w.id}", if (w == WeaponType.PISTOL) 24 else 0)
        }

        graphicsQuality = GraphicsQuality.entries.getOrElse(
            prefs.getInteger("graphicsQuality", GraphicsQuality.MEDIUM.ordinal)
        ) { GraphicsQuality.MEDIUM }
        soundVolume = prefs.getFloat("soundVolume", 0.8f).coerceIn(0f, 1f)
        musicVolume = prefs.getFloat("musicVolume", 0.55f).coerceIn(0f, 1f)
        cameraSensitivity = prefs.getFloat("cameraSensitivity", 1.0f).coerceIn(0.4f, 2.0f)
        dayNightCycle = prefs.getBoolean("dayNightCycle", true)
    }

    fun saveAll() {
        prefs.putInteger("cash", cash)
        prefs.putInteger("highestMission", highestMissionUnlocked)
        prefs.putString("completedMissions", completedMissions.joinToString("") { if (it) "1" else "0" })
        prefs.putString("unlockedVehicles", unlockedVehicles.joinToString(",") { it.id })
        prefs.putString("selectedVehicle", selectedVehicle.id)
        prefs.putString("unlockedOutfits", unlockedOutfits.joinToString(",") { it.id })
        prefs.putString("selectedOutfit", selectedOutfit.id)
        prefs.putString("unlockedWeapons", unlockedWeapons.joinToString(",") { it.id })
        for (w in WeaponType.entries) {
            prefs.putInteger("ammo_${w.id}", weaponAmmo[w.ordinal])
        }
        prefs.putInteger("graphicsQuality", graphicsQuality.ordinal)
        prefs.putFloat("soundVolume", soundVolume)
        prefs.putFloat("musicVolume", musicVolume)
        prefs.putFloat("cameraSensitivity", cameraSensitivity)
        prefs.putBoolean("dayNightCycle", dayNightCycle)
        prefs.flush()
    }
}