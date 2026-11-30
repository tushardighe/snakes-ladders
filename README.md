# Snakes and Ladders

A calm, large-print Snakes and Ladders for one Android tablet. One player against the tablet (or two people passing it), a 6×6 board, one big Roll button. Kotlin and Jetpack Compose, single activity, no accounts and no ads.

The full specification is in [docs/snakes-and-ladders-prd.md](docs/snakes-and-ladders-prd.md).

## Build and install

```
gradlew assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Unit tests: `gradlew testDebugUnitTest`.

## Settings sheet

Options live in a Google Sheet, in a tab named `Snakes`, with a header row and two columns, `setting` and `value`. Share the sheet as "Anyone with the link can view" and paste its link into Setup (hold the flower for two seconds).

| Setting | Allowed values | Default | Takes effect |
|---|---|---|---|
| opponent | `tablet`, `person` | `tablet` | Next new game |
| pace | `normal`, `slow` | `normal` | Immediately |
| colour | `rose`, `plum`, `lavender` | `rose` | Immediately |
| sounds | `yes`, `no` | `yes` | Immediately |

## Screenshots

Taken on an emulator at 2120×3000 (portrait) and 3000×2120 (landscape). They are a reference for how each screen should look.

### Portrait

| New game | Her turn | Tablet's turn |
|---|---|---|
| ![A new game, both tokens on square 1](docs/screenshots/portrait-start.png) | ![Mid-game, waiting for her to roll](docs/screenshots/portrait-play.png) | ![The tablet's token moving, Roll button dimmed](docs/screenshots/portrait-tablet-turn.png) |

| "Start a new game?" | She wins | The tablet wins |
|---|---|---|
| ![The new game confirmation card](docs/screenshots/portrait-new-game.png) | ![The "You won!" card](docs/screenshots/portrait-you-won.png) | ![The "Well played!" card](docs/screenshots/portrait-well-played.png) |

### Landscape

| Against the tablet | Two people (`opponent` = `person`) |
|---|---|
| ![Landscape layout, mid-game](docs/screenshots/landscape-play.png) | ![Two-person wording after a ladder](docs/screenshots/landscape-two-people.png) |

| Hindi, after a snake | Plum accent (`colour` = `plum`) |
|---|---|
| ![Hindi text with Western numerals](docs/screenshots/landscape-hindi.png) | ![The plum accent colour](docs/screenshots/landscape-plum.png) |

### Setup

Reached by holding the flower for two seconds.

![The Setup screen with default settings](docs/screenshots/landscape-setup.png)
