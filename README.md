# Yazqueen

An offline, monotone Android chess app built with Jetpack Compose and Kotlin.

## Features

- **100% Offline** — No network permissions; local Negamax + Alpha-Beta chess engine with quiescence search and an embedded opening book.
- **Minimalist Monotone UI** — Ink-on-paper chessboard with Pecita chess piece glyphs, smooth bot move glide animations, and subtle move sound effects.
- **Full Chess Rules** — Castling (tap/drag King two squares, King onto Rook, or drag Rook onto King), en passant, pawn promotion, checkmate, stalemate, threefold repetition, insufficient material, and 50-move draw detection.
- **Customizable Game Settings** — Configure difficulty (Elo), side (`White`, `Black`, `Random`), and who moves first (`You`, `Bot`, `Random`), plus turn undo and resign confirmation.

## Difficulty Levels

All levels use quiescence search (`useQuiescence = true`) to prevent blind capture-chain blunders, tapering move noise and opening book depth smoothly from 500 to 650 before stepping up to `searchDepth = 2` at 700.

| Level | `searchDepth` | `useQuiescence` | `rootNoiseCp` | `bookDepthPlies` | Feel |
|---|---:|:---:|---:|---:|---|
| **500** | 1 | `true` | 260 | 2 | Loose, forgiving play with occasional piece or pawn oversights |
| **550** *(default)* | 1 | `true` | 200 | 3 | Balanced casual play with occasional pawn and tactical slips |
| **600** | 1 | `true` | 145 | 4 | Tidy on trades while still missing deeper tactics |
| **650** | 1 | `true` | 95 | 5 | Solid fundamentals and clean exchanges |
| **700** | 2 | `true` | 100 | 6 | Sees 2-ply tactics and threats for a sharper challenge |

## Development

Requires JDK 17 and the Android SDK (compileSdk 35, minSdk 26).

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Install on an attached Android device
./gradlew installDebug
```
