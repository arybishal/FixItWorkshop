# Changelog

## v0.2.0 — Fully 3D game rework (27 December 2026)

- Loading screen with original robot-mechanic mascot artwork, chunky
  glossy logo, animated progress bar and rotating tips
- Home is now a full 3D workshop scene: next object rotating on the
  podium with floating glossy screws/coins, avatar + coin pill + gear
  top bar, huge green Level button, chunky bottom navigation
  (Levels / Theme / Home / Shop / Team)
- Gameplay: soft light-blue scene, huge chunky rounded glossy parts,
  domed glossy screws, chunky colour boxes with 3 holes, ring tray,
  level progress bar, screw counter, zoom slider + reset view,
  glossy booster tiles
- Pre-level popup: select boosters before PLAY (Extra Slot/Box apply
  at start, Hammer/Shuffle charged only when used, deselect is free)
- Pause/Settings popup: Sound, Music (new generated loop), Vibration
  circular toggles, Bright/Dark theme, Combo on/off with help
- Combo system: screws straight into boxes build a streak,
  every 5 in a row pays +5 bonus coins
- Full Settings screen: Colorblind symbols toggle, Screw mode
  (Classic / Threaded), FeedBack, Share, Check for Updates, Mail,
  Privacy Policy and User Agreement in-app
- Themes: Cozy Workshop (default), Night Workshop (restore 3 objects),
  Garden Bench (restore 6 objects) with preview cards and progress
- Shop: Piggy Bank (+10 coins per win, claim free), daily FREE 50 coins,
  booster bundles bought with coins at a genuine discount, single
  boosters, coin packs marked Coming Soon (no fake purchases)
- Team screen: real progress toward finishing all 10 levels,
  milestone bonus, Teams clearly coming in the full version
- In-app updater completed: Settings check with clear result,
  background check on open, fixed-size game-styled update card with
  scrollable What's New, in-app download with progress, size/SHA-256
  verification, install via app provider, Later option
- New app icon (mascot), bold game font, all settings persisted
- Same signing key as v0.1.0: installs over it, progress preserved

## v0.1.0 — Prototype (27 December 2026)

First playable prototype of the 3D screw puzzle:

- 3D workshop scene (OpenGL ES): overlapping object parts with real depth,
  screws pop out and fly to colour boxes / tray, parts fall with rotation
- 10 solver-verified levels across 7 objects: Wooden Stool, Retro Radio,
  Desk Lamp, Red Toolbox, Garden Chair, Wall Clock, Grand Workbench
- Core rules: 2 open boxes × 3 screws, 5-slot tray, covered screws
  blocked (dimmed + shake feedback), part falls on last screw,
  win/lose detection, continue after fail (+2 slots & next box, 50 coins)
- Tutorial prompts with glowing suggested screw on levels 1–3
- Restoration animation + Workshop shelf (persisted)
- Coins (20/win) and 4 boosters: +Slot, +Box, Hammer, Shuffle
  (1 free each, then 100–150 coins)
- Colour-blind symbols on every screw colour
- Sound effects and vibration with Settings toggles; offline play
- In-app updater (GitHub Releases check, glass update card,
  in-app download/install) — repo/release not published yet
- App icon, portrait, Android 8+ (API 26), target API 35
