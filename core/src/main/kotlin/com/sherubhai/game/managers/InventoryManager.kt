package com.sherubhai.game.managers

import com.sherubhai.game.data.OutfitType
import com.sherubhai.game.data.VehicleType
import com.sherubhai.game.data.WeaponType

class InventoryManager(private val saveManager: SaveManager) {
    var currentWeapon: WeaponType = WeaponType.FISTS
        private set

    val cash: Int get() = saveManager.cash
    val selectedVehicle: VehicleType get() = saveManager.selectedVehicle
    val selectedOutfit: OutfitType get() = saveManager.selectedOutfit

    fun addCash(amount: Int) {
        saveManager.cash = (saveManager.cash + amount).coerceAtLeast(0)
        saveManager.saveAll()
    }

    fun spendCash(amount: Int): Boolean {
        if (saveManager.cash < amount) return false
        saveManager.cash -= amount
        saveManager.saveAll()
        return true
    }

    fun isVehicleUnlocked(type: VehicleType) = saveManager.unlockedVehicles.contains(type)

    fun buyOrSelectVehicle(type: VehicleType): Boolean {
        if (isVehicleUnlocked(type)) {
            saveManager.selectedVehicle = type
            saveManager.saveAll()
            return true
        }
        if (spendCash(type.price)) {
            saveManager.unlockedVehicles.add(type)
            saveManager.selectedVehicle = type
            saveManager.saveAll()
            return true
        }
        return false
    }

    fun isOutfitUnlocked(type: OutfitType) = saveManager.unlockedOutfits.contains(type)

    fun buyOrSelectOutfit(type: OutfitType): Boolean {
        if (isOutfitUnlocked(type)) {
            saveManager.selectedOutfit = type
            saveManager.saveAll()
            return true
        }
        if (spendCash(type.price)) {
            saveManager.unlockedOutfits.add(type)
            saveManager.selectedOutfit = type
            saveManager.saveAll()
            return true
        }
        return false
    }

    fun isWeaponUnlocked(type: WeaponType) = saveManager.unlockedWeapons.contains(type)

    fun getAmmo(type: WeaponType): Int {
        if (!type.isRanged) return -1
        return saveManager.weaponAmmo[type.ordinal]
    }

    fun addAmmo(type: WeaponType, amount: Int) {
        if (!type.isRanged) return
        saveManager.weaponAmmo[type.ordinal] += amount
        saveManager.saveAll()
    }

    fun consumeAmmo(type: WeaponType): Boolean {
        if (!type.isRanged) return true
        val cur = saveManager.weaponAmmo[type.ordinal]
        if (cur <= 0) return false
        saveManager.weaponAmmo[type.ordinal] = cur - 1
        return true
    }

    fun buyOrSelectWeapon(type: WeaponType): Boolean {
        if (isWeaponUnlocked(type)) {
            currentWeapon = type
            return true
        }
        if (spendCash(type.price)) {
            saveManager.unlockedWeapons.add(type)
            if (type.isRanged) {
                saveManager.weaponAmmo[type.ordinal] += type.ammoPackSize
            }
            currentWeapon = type
            saveManager.saveAll()
            return true
        }
        return false
    }

    fun buyAmmo(type: WeaponType): Boolean {
        if (!type.isRanged || !isWeaponUnlocked(type)) return false
        if (spendCash(type.ammoPrice)) {
            saveManager.weaponAmmo[type.ordinal] += type.ammoPackSize
            saveManager.saveAll()
            return true
        }
        return false
    }

    fun cycleWeapon(): WeaponType {
        val all = WeaponType.entries
        var idx = currentWeapon.ordinal
        for (step in 1..all.size) {
            val candidate = all[(idx + step) % all.size]
            if (isWeaponUnlocked(candidate)) {
                currentWeapon = candidate
                return candidate
            }
        }
        return currentWeapon
    }

    fun selectWeapon(type: WeaponType) {
        if (isWeaponUnlocked(type)) currentWeapon = type
    }
}