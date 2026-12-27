# Fix-It Workshop (prototype v0.2.0)

A **3D screw puzzle game** for Android. Unscrew worn objects part by part,
send each coloured screw to its matching box (or the holding tray), watch
parts fall away, and restore the object onto your workshop shelf.

Working title — final name to be checked against the store/trademarks
before any public release (see PRD open questions).

## Prototype scope (v0.2.0 — fully 3D game rework)

- True 3D rendering: custom OpenGL ES 2.0 renderer in native Kotlin —
  cuboid/cylinder/sphere geometry, perspective camera, diffuse lighting,
  screws pop toward the camera and fly to boxes/tray, parts fall with
  gravity + rotation, win = parts fly back restored with confetti.
- 10 levels, 7 objects (stool, radio, lamp, toolbox, chair, clock,
  workbench), every level verified solvable without boosters by the host
  solver in `tests/` (DFS over the exact game rules).
- Core rules: only uncovered screws move (covered ones are dimmed with a
  dark ring; tapping one shakes it with feedback), 2 open colour boxes
  holding 3 screws each, 5-slot tray, full box leaves and the next
  arrives with tray screws auto-moving in, part falls when its last screw
  is removed, win when every screw is boxed, lose when the tray is full
  and nothing can reach a box.
- Tutorial prompts + glowing suggested screw on levels 1–3.
- Restoration moment + Workshop shelf; restored objects, coins, boosters
  and progress persist after restart. Offline play.
- Coins: 20 per win. Boosters (1 free each, then coins): + tray slot
  (100), + box (150), hammer — remove any screw incl. covered (120),
  shuffle screw colours (100). Continue after fail: +2 tray slots and the
  next box opens, 50 coins, once per attempt.
- Colour-blind support: every screw colour also carries a symbol
  (★ ● ▲ ■ ◆ ♥) on the screw head, boxes and HUD preview.
- Sound effects + vibration, both toggleable in Settings.
- In-app updater code (Settings → Check for Updates + silent background
  check on open against GitHub Releases of `arybishal/FixItWorkshop`,
  glass-style card with feature list, in-app download + install). The
  repo/release is **not** published yet — that step follows phone testing.
- No ads, no in-app purchases, no accounts in the prototype.

## Build

Manual pipeline (no Gradle), same proven approach as Falful Drop:
aapt2 → kotlinc → d8 → zipalign → apksigner. Zero dependencies/native
libs, so one APK runs on arm64 phones and x86_64 LDPlayer.

```
python3 build.py          # smoke APK + game APK + verify
```

Output: `~/workspace/FixItWorkshop-v0.2.0.apk`
(package `com.arybishal.fixitworkshop`, versionName 0.2.0, versionCode 2,
minSdk 26 / Android 8, targetSdk 35).

Signing key lives in `keys/` (git-ignored, never publish; back up to the
private App-Keystores repo before any public release).

## Tests (host)

```
kotlinc -d build/host \
  app/src/main/kotlin/com/arybishal/fixitworkshop/Model.kt \
  app/src/main/kotlin/com/arybishal/fixitworkshop/Levels.kt \
  tests/SolverMain.kt
java -cp build/host:<kotlin-stdlib.jar> com.arybishal.fixitworkshop.SolverMainKt
```

Covers: colour counts/queue consistency, solver solution replay to WIN for
all 10 levels, covered/hammer/tray/box/part-fall/lose/continue rules,
booster effects, wallet never-negative. `tests/QueueSearch.kt` was used
to tune box-queue order for difficulty; `tools/preview_levels.py`
software-renders levels for visual layout audits; `tools/gen_assets.py`
generates sounds + icon.

## Known limits (prototype)

- Static/host-verified only; phone test pending.
- Shuffle booster can theoretically make a level unsolvable (counts are
  preserved; retry is free).
- Levels 1, 2 and 5 are deliberately gentle (random play usually wins);
  difficulty ramps from level 6.
- Shelf cards use simple drawn miniatures, not 3D renders.
