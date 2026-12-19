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
    ELO_400(
        elo = 400,
        label = "400",
        searchDepth = 1,
        useQuiescence = false,
        rootNoiseCp = 250,
        bookDepthPlies = 2
    ),
    ELO_600(
        elo = 600,
        label = "600",
        searchDepth = 1,
        useQuiescence = true,
        rootNoiseCp = 150,
        bookDepthPlies = 4
    ),
    ELO_800(
        elo = 800,
        label = "800",
        searchDepth = 2,
        useQuiescence = true,
        rootNoiseCp = 90,
        bookDepthPlies = 6
    ),
    ELO_1000(
        elo = 1000,
        label = "1000",
        searchDepth = 3,
        useQuiescence = true,
        rootNoiseCp = 45,
        bookDepthPlies = 8
    ),
    ELO_1200(
        elo = 1200,
        label = "1200",
        searchDepth = 3,
        useQuiescence = true,
        rootNoiseCp = 15,
        bookDepthPlies = 10
    );

    companion object {
        fun fromElo(elo: Int): DifficultyLevel =
            entries.firstOrNull { it.elo == elo } ?: ELO_800
    }
}
