package com.monotonechess.engine

enum class DifficultyLevel(
    val elo: Int,
    val label: String,
    val searchDepth: Int,
    val useQuiescence: Boolean,
    val rootNoiseCp: Int,
    val bookDepthPlies: Int,
    val maxTimeMs: Long = 1500L
) {
    ELO_500(
        elo = 500,
        label = "500",
        searchDepth = 1,
        useQuiescence = true,
        rootNoiseCp = 260,
        bookDepthPlies = 2
    ),
    ELO_550(
        elo = 550,
        label = "550",
        searchDepth = 1,
        useQuiescence = true,
        rootNoiseCp = 200,
        bookDepthPlies = 3
    ),
    ELO_600(
        elo = 600,
        label = "600",
        searchDepth = 1,
        useQuiescence = true,
        rootNoiseCp = 145,
        bookDepthPlies = 4
    ),
    ELO_650(
        elo = 650,
        label = "650",
        searchDepth = 1,
        useQuiescence = true,
        rootNoiseCp = 95,
        bookDepthPlies = 5
    ),
    ELO_700(
        elo = 700,
        label = "700",
        searchDepth = 2,
        useQuiescence = true,
        rootNoiseCp = 100,
        bookDepthPlies = 6
    );

    companion object {
        fun fromElo(elo: Int): DifficultyLevel =
            entries.firstOrNull { it.elo == elo } ?: ELO_550
    }
}
