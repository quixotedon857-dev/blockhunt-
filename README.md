# Thai Block Hunt (Forge 1.20.1)

A random **Thai consonant** appears. Stand on a block whose **Thai name starts with that letter** - everything else in the
chunks around you vanishes top-to-bottom, then comes back exactly as it was (containers included).
Works in singleplayer, LAN and on dedicated servers (install on the server **and** every client).

ม็อด Minecraft Forge 1.20.1 — สุ่มพยัญชนะไทย ยืนบนบล็อกที่ชื่อภาษาไทยขึ้นต้นด้วยตัวอักษรนั้น ไม่งั้นชังก์จะหาย แล้วคืนสภาพให้

## Features
- Thai names for **every vanilla block**, generated from a Thai word list (e.g. `red_nether_bricks` → อิฐเนเธอร์สีแดง).
  Hover any block item to see its Thai name and first letter; matching blocks show **SAFE** during the hunt.
- Random event interval, configurable find / wipe / hold / restore times, chunk radius 0–8 (up to 17×17).
- Blocks you place during the search phase survive the wipe.
- Anti-cheat: while chunks are vanishing (wipe, hold, restore) nobody can place, break, open containers or use buckets.
- Original music and sound effects (synthesized for this mod - nothing from Minecraft).
- English UI; only the hunted Thai letter / names are Thai.
- Late joiners get the HUD and music; chunks are restored automatically if the server stops mid-event.

## Settings & permissions
Press **K** in a world to open settings. Settings live on the server and **only the owner can change them**:
- singleplayer / LAN: the host
- dedicated server: operators with permission level 4 (default for `/op`)

Commands (owner only): `/thaihunt start [letter]`, `/thaihunt stop`

## Custom Thai names
`config/thaiblockhunt_overrides.json` - override or add any block (also modded blocks):
```json
{ "minecraft:stone": "หิน", "examplemod:ruby_block": "ทับทิม" }
```

## Build
JDK 17 + `gradle build` (Gradle 8.1.1) → `build/libs`. GitHub Actions builds it automatically.

## Notes
- If the game crashes mid-event, the wiped chunks are lost. Back up your world.
- The Thai names are this mod's own translations and may differ slightly from Minecraft's Thai language pack.
- License: MIT
