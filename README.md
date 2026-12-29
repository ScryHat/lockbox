# The Lockbox

[Play The Lockbox](https://scryhat.github.io/lockbox/) or open
`docs/index.html` directly in a browser. The game uses plain JavaScript,
HTML Canvas and CSS. All graphics are drawn locally. There are no build steps,
network requests, external assets or Minecraft dependencies.

Set the pins from left to right. Tap the lock, click the button or press
Space while the white bar is in the green band. The hanging teal button
below the lock changes from **Start** to **Set pin** and finally **Open**.
Untimed rounds start immediately.
The bar inside the lock above the pins drains as time passes, refills with bonuses, turns amber at
10 seconds and red at 5. The lower plate shows loot percentage, pin progress,
bonus time and remaining misses. Browser controls sit below the lock.
Escape forfeits a timed attempt. Only Custom practice can pause or resume.
Changing difficulty, Retry and New chest start fresh with a new pick and chest.
After the final pin, select **Open** to leave the puzzle and preview a
sample chest inventory. **Play again** starts another round.

| Difficulty | Pins | Seconds | Green band | Speed | Misses allowed | Pins lost |
| --- | ---: | ---: | --- | --- | ---: | ---: |
| Novice | 3 | 10 | 30–37% | 1.55× | 3 | 0 |
| Apprentice | 4 | 9 | 20–26% | 2.25× | 2 | 0 |
| Journeyman | 5 | 8 | 12–15% | 3.6× | 1 | 1 |
| Expert | 6 | 7 | 7–9% | 5× | 0 | 2 |
| Master | 7 | 6 | 4–6% | 6.5× | −1 | 0 |
| Custom | 5 | Unlimited | Adjustable | Adjustable | Unlimited | 0 |

Master starts at −1 before adding Chance. With +0 or +1 Chance the first
miss jams the lock; +2 allows one miss. No attributes are required to start.
Timed rounds award one second for the brighter center. Regaining
lost pins earns no bonus. Exceeding the miss allowance or running out of
time ends the round. Each preset varies target position, width, direction
and speed per pin. Custom keeps the original timing sliders.

Every tier can be attempted without attributes. Presets start with a plain
pick and show default wear per attempt. **Test attributes** restarts the
round with the example pick's +12 Precision, +35 Control, +3 Chance and
+10 seconds, without enchantments. Treasure reward previews show base loot bonuses
of 0/5/10/15/20% plus 5/6/7/8/10% for no misses. Any green hit qualifies.
The sample inventory is fixed; the preview does not roll a Minecraft loot
pool or persist jam timers across fresh chests.

Uncheck **Animated pick** to use the original artwork without restarting.
The original view is the default when your device requests reduced motion.

## Sharing

Send just `docs/index.html` for offline play. GitHub Pages serves `/docs`
from the `main` branch.

## Minecraft 26.1 to 26.4: adventure map locks

Use Java 25 and `./gradlew -Pmc=26.4 build releaseJars`, or `-Pmc=26.1`, `26.2` or `26.3`.
Without `-Pmc` it builds for 26.4. Install the matching mod on **server and clients**,
one runtime jar per installation:

| Minecraft | Jars in `build/release/` | Fabric Loader and API | NeoForge |
| --- | --- | --- | --- |
| 26.4 and 26.4.1 | `26.4/lockbox_26.4_<loader>_<version>.jar` | 0.20.1+, 0.169.4+26.4 or newer | 26.4.0.34-beta+ |
| 26.3 | `26.3/lockbox_26.3_<loader>_<version>.jar` | 0.19.5+, 0.161.0+26.3 or newer | 26.3.0.76+ |
| 26.2 | `26.2/lockbox_26.2_<loader>_<version>.jar` | 0.19.3+, 0.156.0+26.2 or newer | 26.2.0.41-beta+ |
| 26.1, 26.1.1 and 26.1.2 | `26.1/lockbox_26.1_<loader>_<version>.jar` | 0.18.5+, 0.145.1+26.1 or newer | 26.1.0.19-beta+ |

Each jar is built for the first release of its Minecraft line and accepts that line's
patches, but not the next line. Use the Fabric API build for your exact Minecraft version.

All lines share one codebase. `versions/<line>.properties` holds each line's versions. The few
classes that touch APIs that differ live in `java-<lines>` folders beside the shared `java` ones,
such as `common/src/main/java-26.1-26.3`. `sources` in the line's file says which folders it uses;
every line gets the same classes from them. Add `-PnewestPatch`
to a run or test command to use the line's newest patch; CI tests both. When a patch comes out,
add it to `patches` and update the `newest*` versions. For a new line, also add it to the workflow.

### Builds and release publishing

[Lockbox jars](https://github.com/ScryHat/lockbox/actions/workflows/lockbox.yml)
builds both loaders on mod, build or workflow changes pushed to any branch
and on pull requests. Browser-only changes stay out of this workflow.
All `v*` tags and manual runs also build. Download the `lockbox-<minecraft>-<version>`
artifact for a line's two runtime jars. **Successful mod updates pushed to `main`
publish automatically**, including merged pull requests. Unmerged PRs and
other branches only build; they never receive the catalog credential.

**One-time admin setup:** create a fine-grained token for a dedicated release
account with access only to `ScryHat/scryhat-mc-mods`, **Contents: Read and
write** plus automatic metadata read. The account must already have permission
to push to the target `main`; obtain organization approval if required. In
`ScryHat/lockbox` → Settings → Secrets and variables → Actions, add it as
`SCRYHAT_MODS_TOKEN`. Protect `main`, workflow edits and `v*` tags so only
trusted maintainers can release. The token is used only for the catalog push.
Without it normal CI still builds and uploads jars.

**Before merging or pushing changed binaries**, bump `modVersion` in
`gradle.properties` and add `## <modVersion>` notes to `CHANGELOG.md` in
the same change. Use dotted numeric versions. No tag is needed. You can also
publish with a tag matching `v<modVersion>` on a commit reachable from `main`,
or choose **Run workflow** on `main` and check **Publish**. Manual runs
default to build-only. In [ScryHat/scryhat-mc-mods](https://github.com/ScryHat/scryhat-mc-mods),
the workflow puts every line's jars and a dated changelog under `mods/lockbox/<minecraft>/`,
updates the root catalog and `mods/lockbox/README.md` downloads table, and
records the download-site requirements in `mods/lockbox/mod.json`.
Existing releases are retained. Identical reruns need no new commit; different
bytes at an existing path require a new mod version. No force pushes.

**Local dry run:** run `./gradlew build releaseJars` once
for each line (`-Pmc=26.1` and so on), then
`python3 .github/catalog.py --catalog /path/to/disposable-catalog-copy`
with Python 3.11+. The script checks both jars and writes only to that local
copy. Pass the repository root, not its `mods/` folder. From that checkout,
run `node scripts/build-site.mjs` and check that `_site/mods.json` lists both
loaders with paths under `mods/lockbox/<minecraft>/`. Omit `--catalog` to
validate the jars without writing.

### Mapper walkthrough

Place a normal or trapped chest, fill it, and close it. For example, if the
chest is at `100 64 200`, run these as a mapper (permission level 2):

```mcfunction
/lockbox chest 100 64 200 lock journeyman
/lockbox chest 100 64 200 inspect
/give @s lockbox:lockpick 1
```

Right-click the chest with the pick in your **main hand**. Click **Start**,
then click the lock or **Set Pin** when the moving white bar crosses the
green band. Space also activates the current action. Work left to right.
The bright center awards +1 second. Regaining lost pins earns no time. The last
pin unlocks the chest for everyone. Click **Open** or press Space to see
that chest's real inventory. Closing the screen after winning leaves it unlocked.

To skip the puzzle, give the player a matching or higher skeleton key instead:

```mcfunction
/give @s lockbox:journeyman_skeleton_key 1
```

Hold the key in your **main hand** and right-click the chest normally with
the lid clear. The chest opens and stays unlocked for everyone. Survival and
Adventure spend one key; Creative keeps it. A higher key works too, **even
if that spends a Master key on a Novice lock**. A weaker key, a key in the
offhand or inventory, a blocked lid or an already unlocked chest costs nothing.
To remove the lock without a key, use `/lockbox chest 100 64 200 unlock`.

Tiers in ascending order are `novice`, `apprentice`, `journeyman`, `expert`
and `master`. Key IDs follow `lockbox:<tier>_skeleton_key`. Keys have no
recipes or automatic distribution. Map authors decide where to supply them.

### Optional reward chests

Lockbox works without a loot mod. Ordinary and trapped Minecraft chests
never receive a reward modifier or display a loot offer. For a participating
reward chest, the screen shows the base bonus and the extra bonus for a
flawless pick separately. Any green hit counts; the bright center is only
for bonus time. The first miss or One Last Turn permanently removes the
flawless bonus for that attempt. A successful unlock shows the total earned.
For example, an Expert offer of +15% and +8% yields +23% clean or +15%
after a miss if equipped with extra Chance. These are additive points, not a multiplier on existing stats.

A skull beside **Start** warns that a final jam destroys the chest for everyone
and leaves only salvage. Hover over the skull or Start for details. Pressing
Start or Space still begins immediately; there is no confirmation dialog.

On the server, a provider handles its own main-hand chest interaction and
calls `io.github.product17.lockbox.api.RewardLocks.begin(player, target)`.
The provider snapshots its tier, percentages and chest identity in `Target`,
validates ownership/access and persists jams. `unlock(player, flawless)`
must atomically claim the lock and return true only for the winner. A
qualifying key bypasses jams and passes `false`; picking defers `open`
until the player presses Open and the target passes `canOpen`. The provider
owns all loot settings, rolls and storage. The client sends no loot amounts
or success flags. Use matching Lockbox builds on the server and clients.

`Target.breakOnFailure()` defaults to `false`. Return `true` only for the
shared destruction rule described above. The server snapshots this flag and
requires the optional `lockbox:puzzle_risky_v1` client channel for flagged
picks. Clients without it can still use keys and ordinary `lockbox:puzzle_v3`
locks. The provider still handles the final jam and salvage.

For local 26.2 integration testing, run `./gradlew -Pmc=26.2 build releaseJars`.
The matching Fabric and NeoForge jars are in `build/release/26.2/`.

### Enhanced lockpick and One Last Turn

As an operator, use this **in chat** to give yourself an enhanced pick:

```mcfunction
/function lockbox:give_master_pick
```

The equivalent `/give` is longer than the chat limit. Paste this single line
into a command block, or omit the leading slash in the server console.
`@p` targets the nearest player; substitute a player name to choose one.

```mcfunction
/give @p lockbox:lockpick[attribute_modifiers=[{type:'lockbox:precision',id:'lockbox:p',amount:12,operation:'add_value',slot:'mainhand'},{type:'lockbox:control',id:'lockbox:c',amount:35,operation:'add_value',slot:'mainhand'},{type:'lockbox:chance',id:'lockbox:m',amount:3,operation:'add_value',slot:'mainhand'},{type:'lockbox:time',id:'lockbox:t',amount:10,operation:'add_value',slot:'mainhand'}],enchantments={'lockbox:one_last_turn':1,'minecraft:unbreaking':3,'minecraft:mending':1}] 1
```

This example adds 12 percentage points of green width, slows the bar by 35%,
allows three more misses and adds 10 seconds. A default Master lock therefore
has a 16–18% band, 2 allowed misses and 16 seconds. The four bonuses are
player attributes, not enchantments. Modifiers on other equipped items also
work; set `slot` to the appropriate slot and give each modifier its own ID.
The server snapshots the gear and datapack bonuses when the puzzle opens.

**One Last Turn** (`lockbox:one_last_turn`) is a single-level, lockpick-only
treasure enchantment. It is not in normal enchanting or random loot. The
first timeout or miss beyond the allowance triggers a chime and a gold
banner **instead of** ending the round. Set pins stay set, the original
timer and chances refill. Regaining old progress
still earns no bonuses. The second failure follows the usual jam/timeout rules.

Once the gold banner appears, the original pick breaks at the end, even on
success, cancellation, switching away or disconnect. Unbreaking, Mending,
unbreakable and Creative cannot prevent this cost. A win still allows Open.
Leaving before activation never grants a retry and uses normal wear rules.

### Map boundaries

Read the tier from the padlock finish and shape: **Novice** compact copper,
**Apprentice** silver with clipped corners, **Journeyman** rectangular brass,
**Expert** a tapered teal shield, and **Master** dark Netherite with reinforced
edges. Normal and trapped
chests show one padlock, centered on the front latch even on doubles. It
stays visible through picking and jams, disappears on the final pin (before
**Open**), a valid key or a mapper unlock, and changes immediately on relock.
Observers receive only the tier or absence, never contents or jam history.

Either half of a double chest addresses both halves. Locks are saved in the
chest block entity (`lockbox:tier`) and travel with structure templates. A
locked chest hides its inventory from players and blocks insertion and
extraction through hoppers, Fabric transfer storage and NeoForge item handlers.
Unlocking restores access to the existing contents. Commands cannot mark a
chest with a vanilla lock; `unlock` only clears the Lockbox marker.

Nothing is locked automatically. No world generation, loot tables, recipes
or general block protection are added. Use Adventure mode or map rules for
other blocks. Operator edits and mods that bypass normal break or inventory
APIs are outside the protection boundary.

### Breaking locked chests

The top-level `locked_chest_break_behavior` in `data/lockbox/lockpicking/defaults.json`
applies to Lockbox-locked normal and trapped chests only. Run `/reload`, then
`/lockbox settings` to verify it. Changes apply to existing locks without
placing them again. Unlocked chests and vanilla-only locks are unchanged.

| Value | Player breaking and destructive explosions | Creative editing |
| --- | --- | --- |
| `prevent` (default, including older packs) | The chest remains locked and intact. | Removes the chest without drops. |
| `destroy` | Contents are discarded without rolling loot. The empty chest block follows vanilla drop rules. | Removes the chest without drops. |
| `drop` | Normal vanilla drops, including loose inventory or generated loot. | Contents spill; no chest item. |
| `preserve` | One sealed chest item per broken half, no loose contents or extra chest item. | Same sealed drop. |

With `preserve`, block drops must be enabled. A destructive explosion that
breaks a chest produces a sealed item even when vanilla explosion decay
would remove the shell. A sealed chest is still an item: collect it before
it despawns. Place it in the **same world** to restore that half's inventory
or pending loot table and seed, plus its lock tier. Player jams do not travel
to a new placement. A surviving half stays locked. Unlock before breaking
if you want ordinary drops.

Only a single-use reference travels with the item. The contents live in
`data/lockbox/preserved_chests.dat` in the world save; include it in backups.
Copying the item does not duplicate the contents. Once redeemed, additional
copies place empty chests. Lost items can leave an unclaimed entry in that
save file. Do not use sealed chests as crafting ingredients or move them
between worlds.

Run isolated chest, timing, jam and durability tests with
`./gradlew :fabric:runGameTest :neoforge:runGameTestServer`. On a desktop,
`./gradlew :fabric:runClientGameTest` plays an isolated singleplayer world
and saves screenshots under `fabric/build/run/clientGameTest/screenshots/`.

### Picking attempts and jams

The uncraftable lockpick has 100 durability. Escape before Start costs
nothing. Once started, the timer runs continuously. Escape, disconnect,
changing tools, leaving reach or losing access (including another player
opening the lock first) ends that attempt with timeout wear but no jam.
Keep the pick selected and the chest accessible through Open. The server
checks both halves again before opening and never opens a replacement.

These top-level fields in `data/lockbox/lockpicking/defaults.json` control
new attempts (excerpt, not a complete override):

```json
{
  "jam_reset_time": 20,
  "jam_scope": "self",
  "durability": {"per_pin": 1, "per_miss": 5, "failure_per_tier": 5}
}
```

- `jam_reset_time`: positive gameplay minutes (up to 2147483647, fractional
  ticks round up) or the string `"disabled"` for no automatic reset.
  Default: 20 minutes, exactly 24,000 server game ticks after the jam.
  Sleeping, changing daylight and time offline do not advance this timer.
  It runs while the chest's chunk is unloaded and survives saves and restarts.
- `jam_scope`: `"self"` blocks only the player who jammed the lock, tracked
  by UUID. `"all"` blocks everyone. Only exceeding the allowed misses jams
  the lock. A timeout, ordinary miss or wrong key never does. `/lockbox chest
  100 64 200 inspect` shows shared and personal jam status. Both halves share
  the restriction. Expiry only allows another attempt; it never changes the
  lock or contents. A valid key or mapper unlock clears all jams. A newly
  assigned lock or placed structure starts without jam history.
- `durability`: each cost is an integer from 0 to 1000. Every successful pin
  costs 1, including one regained after a setback. A miss costs 5 **instead**
  of 1, including the last miss. Jam and timeout add `failure_per_tier` times
  the tier number (Novice 1 through Master 5). For example, a Master jam
  after one hit and one miss without buffs costs 31. Success adds no penalty. The original
  pick takes the total once at the last pin, jam or timeout, using Minecraft
  damage and break handling. Opening the inventory is not a second charge.

The server generates the pins and judges each tap in milliseconds. The
client sends an action and the age of its last rendered frame, not a hit
result. The server bounds that age by elapsed time and measured latency
plus 75 ms of scheduling tolerance (300 ms maximum total). Very high
latency or frame stalls can still affect timing. Session IDs and revisions
prevent old clicks advancing another pin. Reloading settings does not alter
active attempts or existing jam deadlines.

### Server settings

The offline browser game mirrors the five bundled presets, not server overrides:
**10 / 9 / 8 / 7 / 6 seconds**, Novice through Master.

### Override example

1. In the world's `datapacks/` folder, create `my-locks/pack.mcmeta`:

   ```json
   {"pack":{"description":"My Lockbox settings","min_format":[101,1],"max_format":[129,0]}}
   ```

2. Copy the **complete** [bundled defaults](common/src/main/resources/data/lockbox/lockpicking/defaults.json)
   to `my-locks/data/lockbox/lockpicking/defaults.json`. For example, change
   `tiers.apprentice.seconds` to `13.5` and `bonuses.time` to `2`.
3. Run `/reload`, then `/lockbox settings` (permission level 2 or console).
   Check the active source pack and Apprentice `startingSeconds=15.5`.
   Use `/datapack list enabled` to check pack order. If disabled, run
   `/datapack enable "file/my-locks" last`. Remove the override and reload
   to return to the next highest priority file.

The highest priority `lockbox:lockpicking/defaults.json` replaces the whole
file, not individual fields. Older files can omit `locked_chest_break_behavior`,
`jam_reset_time`, `jam_scope`
or the whole `durability` object to use their defaults. Duplicate, unknown,
missing required, mistyped or out-of-range values reject the entire file. The log and command
report the error and the active source. Lockbox retains the last valid snapshot
for this server, or the bundled defaults on invalid startup. A successful
Minecraft `/reload` alone does not mean Lockbox accepted the file.

### Fields

- `tiers`: `novice`, `apprentice`, `journeyman`, `expert`, `master`. Each has
  integer `pins` (1–100), `seconds` (0.001–86400), inclusive integer green
  width percentages `green_min` and `green_max` (1–100), `speed` multiplier
  (0.001–100), integer `allowed_misses` (−1 to 10000; add whole Chance points
  before clamping to zero, then the next excess miss fails) and integer
  `pins_lost` per miss (0 through `pins`).
- `movement`: `center_min` and `center_max` are fractions of the track from
  the top (0–1); even the widest band must fit at both extremes. Multiply
  `traversals_per_second` by tier speed and a per-pin multiplier between
  `speed_min` and `speed_max` (each rate or multiplier 0.001–100). One
  traversal is one way. `start_at_top_chance` is a probability (0–1).
  Each minimum must be at most its maximum.
- `rewards`: `perfect_inset` removes a fraction from **each** edge of the
  green band (0 to less than 0.5; 0.36 leaves the center 28% before rounding).
  `perfect_seconds` (0–86400) defaults to +1 on new pins only.
  Legacy `streak_seconds` and `streak_pins` are accepted but no longer award time.
- `input`: `hit_ms`, `miss_ms`, `unlock_ms`, `failure_ms` are integer delays
  before the next input (0–60000 milliseconds).
- `bonuses`: baseline `precision`, `control`, `chance` (0–100 points each)
  and `time` (0–86400 seconds). All default to zero. On the server thread,
  `Lockbox.settings(server).resolve(difficulty, equipment)` adds equipment
  contributions field by field. Pass `LockpickingSettings.Bonuses.NONE` for
  none. `lockbox:precision` adds percentage points to the green band, up to
  the entire track. `lockbox:control` reduces speed by one percent per point
  (80% maximum). `lockbox:chance` adds one allowed miss per whole point after
  combining bonuses (up to 100 extra). `lockbox:time` adds seconds (up to
  86400 extra). Reloads only affect future attempts.
