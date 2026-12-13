# FreeCell (Android)

A classic FreeCell solitaire game for Android, written in Kotlin with no external assets — all cards are drawn on a custom `View` via `Canvas`.

## Features

- Full FreeCell rules: 8 cascades, 4 free cells, 4 foundations
- Drag & drop single cards and valid runs (with supermove capacity checks)
- Tap a card to auto-move it (foundation → cascade → free cell)
- **Auto** button sends every eligible card to the foundations
- Unlimited **Undo**
- Deterministic, numbered deals (game number shown in the bottom bar — replay a game by asking for the same number)
- Win detection with a congratulation dialog; game number survives rotation/process death
- Material 3 theme, adaptive launcher icon

## Build & run

Open the project in **Android Studio** (Ladybug or newer recommended) and press **Run**, or from the command line:

```bash
./gradlew :app:assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

- `minSdk` 26 (Android 8.0), `targetSdk` 34
- Requires JDK 17

## Project layout

```
app/src/main/java/com/example/freecell/
├── MainActivity.kt          # UI shell: New / Undo / Auto buttons, dialogs
├── game/
│   ├── Card.kt              # Card, Suit, PileType, Move models
│   └── GameEngine.kt        # Rules, deal, supermoves, undo, auto-play, win check
└── ui/
    └── GameView.kt          # Custom view: layout metrics, rendering, touch/drag
```

## Rules implemented

- Cards move to cascades in descending rank with alternating colors.
- Foundations build up by suit from Ace to King; cards can be pulled back off foundations.
- Each free cell holds one card.
- A run of *n* cards can move between cascades when `(free cells empty + 1) × 2^(empty cascades, excluding the destination) ≥ n`.
