package com.sherubhai.game.managers

import com.sherubhai.game.data.GraphicsQuality

class SettingsManager(private val saveManager: SaveManager) {
    var graphicsQuality: GraphicsQuality
        get() = saveManager.graphicsQuality
        set(value) {
            saveManager.graphicsQuality = value
            saveManager.saveAll()
        }

    var soundVolume: Float
        get() = saveManager.soundVolume
        set(value) {
            saveManager.soundVolume = value.coerceIn(0f, 1f)
            saveManager.saveAll()
        }

    var musicVolume: Float
        get() = saveManager.musicVolume
        set(value) {
            saveManager.musicVolume = value.coerceIn(0f, 1f)
            saveManager.saveAll()
        }

    var cameraSensitivity: Float
        get() = saveManager.cameraSensitivity
        set(value) {
            saveManager.cameraSensitivity = value.coerceIn(0.4f, 2.0f)
            saveManager.saveAll()
        }

    var dayNightCycle: Boolean
        get() = saveManager.dayNightCycle
        set(value) {
            saveManager.dayNightCycle = value
            saveManager.saveAll()
        }

    fun cycleQuality(): GraphicsQuality {
        val next = GraphicsQuality.entries[(graphicsQuality.ordinal + 1) % GraphicsQuality.entries.size]
        graphicsQuality = next
        return next
    }
}