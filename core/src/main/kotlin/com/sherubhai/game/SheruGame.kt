package com.sherubhai.game

import com.badlogic.gdx.Game
import com.sherubhai.game.managers.AudioManager
import com.sherubhai.game.managers.InventoryManager
import com.sherubhai.game.managers.SaveManager
import com.sherubhai.game.managers.SettingsManager
import com.sherubhai.game.screens.GameScreen
import com.sherubhai.game.screens.MainMenuScreen

class SheruGame : Game() {
    lateinit var saveManager: SaveManager
    lateinit var settings: SettingsManager
    lateinit var audio: AudioManager
    lateinit var inventory: InventoryManager

    override fun create() {
        saveManager = SaveManager()
        settings = SettingsManager(saveManager)
        audio = AudioManager(settings)
        audio.init()
        inventory = InventoryManager(saveManager)
        setScreen(MainMenuScreen(this))
    }

    fun startGame(missionIndex: Int) {
        val old = screen
        setScreen(GameScreen(this, missionIndex))
        old?.dispose()
    }

    fun returnToMainMenu() {
        val old = screen
        setScreen(MainMenuScreen(this))
        old?.dispose()
    }

    override fun dispose() {
        screen?.dispose()
        saveManager.saveAll()
        audio.dispose()
    }
}