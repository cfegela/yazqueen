package com.monotonechess.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.monotonechess.R
import java.util.EnumMap

enum class MoveSoundPack {
    WOOD,
    PING
}

enum class MoveSoundEffect {
    MOVE,
    CAPTURE,
    CASTLE,
    CHECK,
    PROMOTION
}

interface MoveSoundPlayer {
    fun play(effect: MoveSoundEffect)
    fun release() {}
}

object NoOpMoveSoundPlayer : MoveSoundPlayer {
    override fun play(effect: MoveSoundEffect) = Unit
}

class AndroidMoveSoundPlayer(
    context: Context,
    soundPack: MoveSoundPack = MoveSoundPack.PING
) : MoveSoundPlayer {

    private val lock = Any()
    private val soundPool: SoundPool
    private val soundIds = EnumMap<MoveSoundEffect, Int>(MoveSoundEffect::class.java)
    private val loadedIds = HashSet<Int>()
    private var pendingSoundId: Int? = null
    private var pendingTimestampMs: Long = 0L
    private var released: Boolean = false

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attributes)
            .build()

        soundPool.setOnLoadCompleteListener { pool, sampleId, status ->
            if (status != 0) return@setOnLoadCompleteListener
            val shouldPlayNow = synchronized(lock) {
                if (released) return@synchronized false
                loadedIds.add(sampleId)
                val now = System.currentTimeMillis()
                if (pendingSoundId == sampleId && (now - pendingTimestampMs) <= PENDING_PLAY_WINDOW_MS) {
                    pendingSoundId = null
                    true
                } else {
                    false
                }
            }
            if (shouldPlayNow) {
                playLoaded(pool, sampleId)
            }
        }

        val appContext = context.applicationContext
        val resources = when (soundPack) {
            MoveSoundPack.WOOD -> mapOf(
                MoveSoundEffect.MOVE to R.raw.chess_move,
                MoveSoundEffect.CAPTURE to R.raw.chess_capture,
                MoveSoundEffect.CASTLE to R.raw.chess_castle,
                MoveSoundEffect.CHECK to R.raw.chess_check,
                MoveSoundEffect.PROMOTION to R.raw.chess_promote
            )
            MoveSoundPack.PING -> mapOf(
                MoveSoundEffect.MOVE to R.raw.ping_move,
                MoveSoundEffect.CAPTURE to R.raw.ping_capture,
                MoveSoundEffect.CASTLE to R.raw.ping_castle,
                MoveSoundEffect.CHECK to R.raw.ping_check,
                MoveSoundEffect.PROMOTION to R.raw.ping_promote
            )
        }
        resources.forEach { (effect, resId) ->
            soundIds[effect] = soundPool.load(appContext, resId, 1)
        }
    }

    override fun play(effect: MoveSoundEffect) {
        val sampleIdToPlay: Int? = synchronized(lock) {
            if (released) return@synchronized null
            val sampleId = soundIds[effect] ?: return@synchronized null
            if (sampleId in loadedIds) {
                sampleId
            } else {
                pendingSoundId = sampleId
                pendingTimestampMs = System.currentTimeMillis()
                null
            }
        }

        if (sampleIdToPlay != null) {
            playLoaded(soundPool, sampleIdToPlay)
        }
    }

    override fun release() {
        synchronized(lock) {
            if (released) return
            released = true
            pendingSoundId = null
            loadedIds.clear()
        }
        runCatching { soundPool.release() }
    }

    private fun playLoaded(pool: SoundPool, sampleId: Int) {
        runCatching {
            pool.play(
                sampleId,
                DEFAULT_VOLUME,
                DEFAULT_VOLUME,
                1,
                0,
                1.0f
            )
        }
    }

    companion object {
        private const val DEFAULT_VOLUME = 1.0f
        private const val PENDING_PLAY_WINDOW_MS = 500L
    }
}
