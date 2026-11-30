# Simple Snakes and Ladders: Product Requirements

Version 1.0, 30 November 2026

A standalone app: it shares no code, data, settings or files with any other app, and this document contains everything needed to build it.

## 1. Purpose

Snakes and ladders for an 88-year-old with low vision, played against the tablet. A small board of 36 large squares, tokens told apart by shape, one big button to roll, and nothing to decide.

## 2. Design rules

These apply to every screen and override any other consideration.

1. **Nothing is communicated by colour alone.** Every state is also carried by a shape, a frame, a line or words. The player has low vision and difficulty telling some colours apart, green and purple in particular.
2. **Dark on light, high contrast.** Everything that matters is drawn in `#3D1029` on white, pale pink or yellow, at a contrast of at least 7:1.
3. **Large.** No control on her screen is smaller than 100 mockup pixels in either dimension.
4. **Tap only.** No dragging, swiping, long presses or double taps on her screen.
5. **Nothing is ever lost by accident.** The game saves itself after every move. Starting a new game asks first.
6. **No pressure.** No timer, no ranking, no streaks, no statistics.
7. **No choices on her screen.** Every option lives in the settings sheet. Her screen has only the controls needed to play.

## 3. Target device and platform

- OnePlus 12.1 inch tablet, Android 15 (confirm with `adb shell getprop ro.product.model` and `adb shell getprop ro.build.version.release`).
- Tablet only. Portrait and landscape.
- Kotlin, Jetpack Compose, single activity. `minSdk 30`.
- `INTERNET` permission, used only to read the settings sheet.
- Sideloaded APK, installed and launched like any other app. Its own project, package name and repository. No shared modules or libraries with other apps beyond public open-source dependencies.

## 4. Reference mockup

Canvas page: https://claude.ai/artifact/1gV2MMd1LN9kVrYua8mxe2#page-snakes

Two playable artboards: Landscape (1260 x 890) and Portrait (890 x 1260). Pixel values in this document are mockup pixels. Convert with:

```
scale = min(screenWidthDp, screenHeightDp) / 890
dp = mockupPx * scale
```

The mockup omits the New game confirmation card and all animation; both are specified here.

## 5. The game screen

### Shared elements

- **Headline:** shows the game's name (accent colour, weight 900) until there is something to say, then a short message (27 to 28 px, `#3D1029`, up to two lines). A message stays until her next accepted tap.
- **Flower:** 76 px, beside the headline. Decorative on a short tap. A 2 second hold opens Setup (section 7).
- **White buttons** (Undo, Help me): white, 4 px `#3D1029` border, radius 28, 30 px label, weight 900.
- **Accent button** (New game): accent fill, white 30 px label, radius 28.
- **Pressed state:** scale to 97 percent. Soft click sound on every accepted tap if sounds are on.
- **Debounce:** ignore a second tap on the same control within 300 ms.

There is no Undo and no Help me in this game. Her screen has two buttons: Roll and New game.

### 5.1 Layout

Padding 40 on all sides. Gaps 18 between rows.

**Landscape:** the board is a 770 square on the left. The right column (gap 36) holds:

| Row | Height | Content |
|---|---|---|
| 1 | 84 | Headline and flower |
| 2 | fills | Who is where (two lines), then the dice (170 square) |
| 3 | 100 | Roll button |
| 4 | 100 | New game button (white style) |

**Portrait:** one column, 810 wide: headline (84), board (810 square), a row with who is where on the left and the dice (112 square) on the right, then one 100 high row with Roll on the left (three fifths) and New game on the right.

### 5.2 Board

- 6 x 6 squares, 36 in all. Frame: 6 px `#3D1029` border, radius 22.
- Squares alternate white and `#FBE3EC`, with 3 px `#C99BB0` lines.
- Numbering starts at 1 in the bottom-left corner and snakes upward: the bottom row runs left to right, the next row right to left, and so on. Square 36 is in the top-left corner.
- Each square's number fills the square: 84 px, weight 900, `#5C2A44`, centred, with a thin (2.5 px) white edge.
- Drawing order: square colours, then ladders and snakes, then numbers, then tokens. Ladders and snakes are painted together at 55 percent strength, so the numbers on top of them stay the strongest thing in each square.
- A square with a token on it shows the token instead of its number.

The layout is fixed and the same in every game:

| Ladders (up) | Snakes (down) |
|---|---|
| 3 to 15 | 34 to 19 |
| 11 to 26 | 28 to 10 |
| 20 to 33 | 17 to 5 |

- **Ladder:** two straight rails 42 units apart (on a 600 unit board) with rungs about every 40 units. Rails and rungs are wood `#D08A3C` with a `#3D1029` outline, 15 units thick in all, on a white casing.
- **Snake:** a wavy body 26 units thick in the accent colour with a `#3D1029` outline and a white casing, narrowing to a point at the tail, with white dots along its centre. The round head (radius 26) is on the higher-numbered square and has two white eyes with dark pupils and a forked tongue.
- A ladder runs from near the bottom edge of its lower square to near the top edge of its upper square, and a snake's tail ends in the bottom-right corner of its square, so the ends show beside the numbers. Each snake's head and bend are placed so that no tail lies on a ladder and a snake crosses a ladder rather than lying along it.
- Ladders and snakes are told apart by form: straight with rungs, or wavy with a head. Colour is not needed to tell them apart.

### 5.3 Tokens

- **Her token:** a 76 px circle, blue `#1F5FD0` with a thick `#3D1029` rim.
- **The tablet's token:** a 70 px square, yellow `#FFD166` with a 10 px `#3D1029` border.
- Shape tells them apart, and so does lightness: in greyscale one is a dark disc and the other a light square. Neither is the colour of a ladder or a snake.
- Both have a 4 px white halo and sit in the middle of the square. When they share a square they stand side by side at 75 percent size.
- Both start on square 1.

### 5.4 Who is where

Two lines at 32 px, weight 900, each starting with a small copy of the token in its colours: "You: square n" and "Tablet: square n".

### 5.5 The dice

White, 6 px `#3D1029` border, radius 28, with `#3D1029` dots in the usual patterns for 1 to 6. Blank before the first roll. It is a display only; she rolls with the Roll button.

### 5.6 A turn

1. She taps **Roll the dice** (accent button, 36 px label).
2. The dice tumbles for 600 ms and settles on a fair random number from 1 to 6. Headline: "You rolled 4."
3. Her token moves one square at a time, 250 ms per square, so she can follow it.
4. If it lands at the foot of a ladder, it slides up over 600 ms and the headline adds "A ladder! Up to 15." If it lands on a snake's head, it slides down and the headline adds "A snake. Down to 5."
5. After a 1.5 second pause the tablet takes its turn in the same way, with "The tablet rolled 3." While the tablet is playing, the Roll button reads "Tablet is playing", is shown at 35 percent opacity, and ignores taps.
6. The Roll button returns to "Roll the dice".

Rules:

- She always goes first.
- A six does not give an extra turn.
- The first token to reach **or pass** square 36 wins. An exact roll is not needed.
- The dice are fair for both players.

With `pace` set to `slow`, every duration above is doubled.

### 5.7 Finishing

- She wins: a centred card with a large flower (140), "You won!" (60 px, accent), "You reached the last square first." (30 px) and one **New game** button. A short, gentle chime plays if sounds are on.
- The tablet wins: the same card with "Well played!" and "The tablet got there first this time." No sad sound and no change of colour.

### 5.8 New game

- Tapping New game shows a centred card over a dimmed screen: "Start a new game?" (50 px), "This game will be cleared." (30 px), and two 110 px high buttons: **Keep playing** (white, dark border, on the left) and **New game** (accent fill, on the right).
- Tapping outside the card or pressing system Back is the same as Keep playing.
- If the current game is already finished, New game starts at once without asking.

### 5.9 Other behaviour

- Opening the app always resumes the game in progress. There is no title screen or menu.
- System Back on the game screen does nothing. Home leaves the app.
- The screen stays on while the game is in the foreground.
- Status bar hidden (immersive mode).
- Rotation relayouts in place. If it happens during a move, the move completes at once.
- If the app is closed during the tablet's turn, the turn is completed before the state is saved.

## 6. Playing against another person

This is a secondary option. It is switched on only from the settings sheet (`opponent` = `person`) and never appears as a choice on her screen. The default is always the tablet.

When it is on:

- The two lines read "Circle: square n" and "Square: square n".
- The Roll button reads "Circle: roll the dice" or "Square: roll the dice" for whoever's turn it is, and is always active.
- Headlines read "Circle rolled 4." and "Square rolled 3."
- The finish card reads "Circle won!" or "Square won!" with "First to the last square."
- Circle always goes first.

## 7. Setup screen

Reached by pressing and holding the flower for 2 seconds. A thin ring fills around the flower from the 0.5 second mark; releasing early cancels. No password. It is the only screen besides the game.

Contents:

1. **Settings sheet link:** a text field and a Save button.
2. **Refresh now:** fetches the sheet immediately.
3. **Status:** time of the last successful fetch, or the last error in plain words.
4. **Current settings:** a read-only list of every setting in section 8 with the value now in use and whether it came from the sheet or is the default.
5. **Back to the game.**

There are no editable settings on this screen other than the link.

## 8. Remote settings from a Google Sheet

The admin changes options by editing a Google Sheet shared as "anyone with the link can view". The app has its own sheet link, its own fetching and parsing code, and its own cache. It does not read any other app's link or settings.

The app reads only a tab named `Snakes`. The admin may keep that tab in a spreadsheet of its own or alongside tabs used for other purposes.

### 8.1 Sheet format

Two columns, a header row, then one setting per row:

| setting | value |
|---|---|
| opponent | tablet |
| pace | normal |
| colour | rose |
| sounds | yes |

### 8.2 Settings

| Setting | Allowed values | Default | Takes effect |
|---|---|---|---|
| opponent | `tablet`, `person` | `tablet` | Next new game |
| pace | `normal`, `slow` | `normal` | Immediately |
| colour | `rose`, `plum`, `lavender` | `rose` | Immediately |
| sounds | `yes`, `no` | `yes` | Immediately |

`colour` sets the accent (headline, New game button): rose `#A8245F`, plum `#6E2A7F`, lavender `#5B4A9E`.

A setting marked "next new game" never interrupts a game in progress.

### 8.3 Fetching

- Read the tab as CSV over HTTPS: `https://docs.google.com/spreadsheets/d/<sheet id>/gviz/tq?tqx=out:csv&sheet=Snakes`. Extract the sheet id from whatever link form the admin pastes.
- Fetch when the app comes to the foreground if the last successful fetch is more than 15 minutes old, and on Refresh now.
- Timeout 10 seconds. Fetching never blocks or delays the game.
- Cache the last good settings in the app's private storage. Offline, or on any error, keep using the cache; with no cache, use the defaults.
- Parsing is forgiving: names and values are trimmed and case-insensitive; `yes/no`, `true/false`, `on/off` and `1/0` are all accepted; unknown rows are ignored; an invalid value falls back to that setting's default and is reported on the Setup screen.
- She never sees an error, a loading indicator or any sign that a fetch happened.
- Only settings are read. The app sends nothing about her play anywhere.

## 9. Visual design

| Token | Value |
|---|---|
| Ground | `#FFF0F5` |
| Ink | `#3D1029` |
| Secondary text | `#5C2A44` |
| Accent, default (rose) | `#A8245F` |
| Soft line | `#C99BB0` |
| Pale pink | `#F8DCE7` |
| Selected or suggested | `#FFD166` |
| Soft border and shadow | `#F3A9C4` |
| Dimmed overlay | `#3D1029` at 60 percent |

- **Typeface:** Nunito 700 and 900, bundled (SIL Open Font License).
- **Flower:** drawn in code, no image assets. On a 24 unit square: five round petals of radius 4 in `#EE7FA8`, centred at (12, 6.5), (17.2, 10.3), (15.2, 16.4), (8.8, 16.4) and (6.8, 10.3), and a centre of radius 2.6 at (12, 12) in `#FFD166`.
- **Cards over the screen:** white, radius 40, padding 48, 640 wide, centred.
- **Board tint:** `#FBE3EC` for alternate squares.

## 10. Language

- All text from string resources, English and Hindi, chosen by the device language.
- Numbers are always Western numerals.
- Strings to translate: Snakes and ladders, Roll the dice, Tablet is playing, You, Tablet, Circle, Square, square, You rolled n., The tablet rolled n., A ladder! Up to n., A snake. Down to n., You won!, You reached the last square first., Well played!, The tablet got there first this time., and the two-person wording in section 6, Start a new game?, This game will be cleared., Keep playing, New game, and the Setup screen text.

## 11. Saved state

Stored in the app's private storage and written after every move: both positions, whose turn it is, the last dice value and the opponent mode of the current game. Also the sheet link and the cached settings. A corrupt save falls back to a fresh game without a crash or a message.

## 12. Out of scope

Boards of other sizes, more than two players, choosing tokens or colours, extra turns on a six, exact-roll finishes, Undo. Also: adverts, accounts, sharing, achievements, daily challenges, themes, phone layout, and any in-app settings other than the sheet link.

## 13. Acceptance tests on the tablet

1. Square 1 is bottom-left, square 6 bottom-right, square 7 directly above square 6, and square 36 top-left.
2. Landing on 3, 11 and 20 climbs to 15, 26 and 33. Landing on 34, 28 and 17 slides to 19, 10 and 5.
3. Her token moves square by square, and the tablet then plays by itself after a pause.
4. Tapping Roll during the tablet's turn does nothing.
5. A roll that would pass square 36 wins.
6. Both finish cards appear with the right wording, and neither uses a sad sound.
7. Over 10,000 simulated rolls, each face comes up between 15 and 18.5 percent of the time.
8. With `opponent` set to `person`, the next new game uses the Circle and Square wording and the tablet never rolls by itself. Nothing on her screen offers this choice.
9. With `pace` set to `slow`, movement takes twice as long.
10. Both tokens on the same square are both fully visible.
11. Reopening the app after a reboot shows the same game exactly as she left it.
12. New game during a game asks first, and Keep playing returns with nothing changed. New game after finishing starts at once.
13. Viewed in greyscale (Developer options, Simulate colour space, Monochromacy), every state is still distinguishable.
14. With Wi-Fi off, the app starts and plays normally using the last settings, with no visible error.
15. An invalid value in the sheet falls back to the default and is reported on the Setup screen.
16. Holding the flower for 2 seconds opens Setup, and a short tap does nothing.
17. Switching the device language to Hindi changes all text.

## 14. Suggested build order

1. Board drawing: squares, numbers, ladders and snakes, checked against the mockup.
2. Turn logic with unit tests, then dice and token animation.
3. Saved state, finish cards, both orientations.
4. The two-person mode.
5. Setup screen and sheet settings.
6. Hindi strings, sounds, and the full acceptance pass.
