package com.monotonechess.data

import android.content.Context
import com.monotonechess.engine.DifficultyLevel
import com.monotonechess.ui.FirstMoveChoice
import com.monotonechess.ui.PlayerColorChoice

data class GameSettings(
    val difficulty: DifficultyLevel = DifficultyLevel.ELO_550,
    val colorChoice: PlayerColorChoice = PlayerColorChoice.WHITE,
    val firstMoveChoice: FirstMoveChoice = FirstMoveChoice.YOU
)

interface GameSettingsStore {
    fun load(): GameSettings
    fun save(settings: GameSettings)
}

class InMemoryGameSettingsStore(
    initial: GameSettings = GameSettings()
) : GameSettingsStore {
    private var current: GameSettings = initial

    override fun load(): GameSettings = current

    override fun save(settings: GameSettings) {
        current = settings
    }
}

class SharedPrefsGameSettingsStore(context: Context) : GameSettingsStore {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun load(): GameSettings {
        val difficulty = DifficultyLevel.fromElo(
            prefs.getInt(KEY_DIFFICULTY_ELO, DifficultyLevel.ELO_550.elo)
        )
        val colorChoice = prefs.getString(KEY_PLAYER_COLOR, null)
            ?.let { runCatching { PlayerColorChoice.valueOf(it) }.getOrNull() }
            ?: PlayerColorChoice.WHITE
        val firstMoveChoice = prefs.getString(KEY_FIRST_MOVE, null)
            ?.let { runCatching { FirstMoveChoice.valueOf(it) }.getOrNull() }
            ?: FirstMoveChoice.YOU

        return GameSettings(
            difficulty = difficulty,
            colorChoice = colorChoice,
            firstMoveChoice = firstMoveChoice
        )
    }

    override fun save(settings: GameSettings) {
        prefs.edit()
            .putInt(KEY_DIFFICULTY_ELO, settings.difficulty.elo)
            .putString(KEY_PLAYER_COLOR, settings.colorChoice.name)
            .putString(KEY_FIRST_MOVE, settings.firstMoveChoice.name)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "yazqueen_game_settings"
        private const val KEY_DIFFICULTY_ELO = "difficulty_elo"
        private const val KEY_PLAYER_COLOR = "player_color_choice"
        private const val KEY_FIRST_MOVE = "first_move_choice"
    }
}
