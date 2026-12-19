# Changelog

Versioning: `X.0.0` for major breaking updates, `X.Y.0` for big updates (new mod support or features), `X.Y.Z` for small updates or fixes.

## 3.0.0

### Flowing Fluids 2.0.3 support and pipe water duplication fix

* **Dual Flowing Fluids 1.0.6+ and 2.0.3+ support.** `FlowingFluidsPipeRules` now reads `waterLogFlowModeV2` on Flowing Fluids 2.0.3+ and falls back to `waterLogFlowMode` on 1.0.6+, fixing the `NoSuchFieldError` that silently disabled pipe flow protection on Flowing Fluids 2.0.3. Added `IN_AND_OUT` to `WaterlogFlowOverride`, deduplicated non-displacer fluid registration, and hardened all compat mixins with `@Pseudo` and `"required": false`.
* **New `FF <-> Fluidlogged` sync bridge (`fluidlogged_pipes.syncBridge`, default on).** When Flowing Fluids removes fluid from a Fluidlogged pipe, Fluid Compat now clears Fluidlogged's hidden chunk-section fluid map (`fluidlogged$fluidStates`) and blocks double-storage resurrection on Mekanism transmitters (`FLUID_LOGGED`) and Flowing Fluids 2.0.3 leveled pipes.
* **Fixed `RemovalGuard` ("keep blocks without fluid" patch) with Fluidlogged.** The patch previously checked only `state.getFluidState().isEmpty()`, which cancelled fluid removal on Fluidlogged pipes and caused infinite water duplication. It now checks `level.getFluidState(pos)` as well and clears hidden Fluidlogged fluid without destroying the pipe block.
* **Upgraded `OrphanPipeWaterJanitor`.** Now detects and clears all three pipe water stores (`WATERLOGGED` / Flowing Fluids 2.0.3 leveled waterlog, `BucketPickup` / Mekanism `FLUID_LOGGED`, and Fluidlogged hidden fluid storage), ignores stagnant level-1 puddles that used to block cleanup, and cleans up dimension queues on unload. Added MDG `FluidPipeBlock` and Ad Astra `PipeBlock` to the default pipe class list.

### Complete pond draining and core engine updates

* **128-cell Fluid-Only BFS draining.** `FlowingFluidsDrainBackend` now walks only connected cells that hold the target fluid instead of filling the search queue with air cells, allowing pumps to pull thin level-1 sheets cleanly. Added read-only `probeAvailable(...)` and `supportsThinLayers()` to `DrainBackend`.
* **Unified `FluidCreditLedger`.** All supported pumps now share exact rational millibucket accounting (`pumps.drainPercent` works evenly across machines without rounding loss or voiding partial remainders).
* **Working ring sweeps (`SweepPlanner` and `PumpSweepHelper`).** Fixed `SweepPlanner` getting stuck on undrainable pipes, added `{0, -1, +1}` layer scanning and automatic fluid discovery when an intake cell is already empty, and wired `PumpSweepHelper` into every supported pump module.
* **Auto-recovering `SweepGovernor` and clean world reloads.** Temporary server lag spikes (`sweep.emergencyMspt`) now pause sweeping for a cooldown and resume automatically once tick time recovers instead of latching sweeping off until restart. Fixed sparse-window averaging, and wired `CompatCircuitBreaker`, `AutoBalance`, `SweepGovernor`, and mixin reach flags to reset on server start/stop.

### Mod compatibility upgrades

* **Modern Industrialization:** Added per-pump `FluidCreditLedger` (fixes rounding loss on partial tank space and `drainPercent` on Bronze pumps) and `PumpSweepHelper`, fixed the 3x3 diagonal corner stall in `getWaterSourceCount`, and excluded Flowing Fluids 2.0.3 leveled-waterlogged MI pipes from being counted as water sources.
* **Mekanism:** Electric Pump now drains thin layers and sweeps leftovers (`mekanism_electric_pump.drainThinWater`), scales Filter Upgrade Heavy Water accurately through the ledger, and skips waterlogged pipes like `BlockTransmitter`. Fluidic Plenisher now refunds thin layers already present when placing source blocks (`mekanism_electric_pump.plenisherRefundThinLayers`), only recording refunds when placement actually succeeds.
* **Mekanism Elements:** Seawater Pump switched to `FluidCreditLedger` (fixes the 20% water loss on 200 mB cycles), probes available fluid before draining under `ShortfallBehavior.STOP` so water is never drained and discarded, sweeps nearby thin water, and enforces `enabled` on the thin-water hook.
* **Mekanism Diesel Generators:** Shaft, Inline, and End-Suction Pumps now drain thin layers and sweep leftovers (`mekanism_diesel_generators.drainThinWater`), fixing the stall after the first tick when water drops from level 8 to 7. Added finite world draining and sweep for the Offshore Seawater Lift Pump (`OFS_LIFT_PUMP`, `mekanism_diesel_generators.finiteLiftPump`).
* **Ad Astra:** Water Pump now sweeps leftovers, uses `FluidCreditLedger` (`pumps.drainPercent`), checks available water/credit before running so it stops burning 20 FE/t on dry or waterlogged cells, and registers Ad Astra pipes.
* **GregTech CEu Modern:** Fixed the early return in `GtPumpBridge` that blocked ring sweeping once the pump head emptied, scaled EU cost proportionally to drained levels, and replaced the repeated `SIMULATE` loop with a single tank-room check.
* **Ender IO:** Updated Drain hook for Ender IO 8.2.15-beta+, added ring sweeping and tank-room capping, and fixed Niard duplicating up to 875 mB when block placement was cancelled.
* **PneumaticCraft: Repressurized:** Liquid Hopper now drains all managed finite fluids, sweeps leftovers, and reads Dispenser Upgrades per hopper instead of through shared static fields. Fixed the Liquid Hopper screen button losing or misidentifying its hopper by reading the block entity from the open menu instead of the player's crosshair. Added Gas Lift thin-water sweeping before digging down (`pneumaticcraft_pickup.gasLiftThinWater`).
* **Alex's Caves (`2.0.4`):** Fixed Drain fill plan TOCTOU race by re-reading live fluid levels before each write and never overwriting solid blocks, fixed filling lower pockets beneath a full center column, and added thin-layer sweeping above the Drain.
* **Immersive Engineering:** Normalized flowing fluids to source before checking finite tags, scoped the `Utils` fluid drain hook to active pump ticks, and switched hook failure tracking to the auto-resetting `CompatCircuitBreaker`.
* **Create:** Added opt-in `create.allowOpenPipeThinWater` (default `false`) to let Open-Ended Pipes pull leftover thin layers (1-7 levels) without over-filling; startup probe now checks `waterLogFlowModeV2`.

### Optional HydroVoxel (`[hydro_voxel]`, off by default)

* Added opt-in **HydroVoxel** (`hydro_voxel.enabled = false` by default, safe default mode `PIPES_AND_TAGGED`). Analyzes `VoxelShape` openings (with an L1 identity + L2 structural cache) to transfer finite water directly across pipes or tagged grates with zero fluid stored inside those blocks, supports porous pump suction (`hydro_voxel.porousPumpSuction`), and wakes adjacent fluid when neighbor updates change openings (such as adding or removing facades).
* Added block tags `fluidcompat:porous_blocks`, `fluidcompat:impermeable_blocks`, and `fluidcompat:permeable_grates`.

### Jade, YACL, performance, and polish

* **Universal Jade tooltips:** Added `PumpProbeRegistry` so every supported pump displays finite-fluid Jade tooltips, not only Modern Industrialization pumps.
* **YACL config screen fixes:** Pipe class settings now unlock when Flowing Fluids or Fluidlogged is loaded, `drainPercent` and `minTicksBetweenIntakes` moved to the shared core section, input bounds match the TOML specs, restart flags are shown on restart-required options, and all 3.0.0 options are exposed.
* **Lower tick-thread overhead:** Replaced hot-path reflection and global synchronized weak maps with cached `VarHandle`/`MethodHandle` lookups and per-block-entity fields, throttled `setChanged()` saves, and stopped flushing `fluidcompat.log` synchronously on every debug/info line.
* Fixed `"fluidcompt"` typo in `en_us.json` and added missing optional dependencies for `enderio`, `gtceu`, and `ad_astra` in `neoforge.mods.toml`.

### Breaking changes

* **API v2:** Bumped `FluidCompatApi.API_VERSION` from `1` to `2` (added `FluidCreditLedger`, `PumpProbeRegistry`, updated `FluidSweepRequest` / `FluidSweepResult`, and new default methods on `DrainBackend` and `CompatModule`).
* **Removed config key:** `pneumaticcraft_pickup.requireOutputContainer` has been removed (use `pneumaticcraft_pickup.liquidHopperLeftoverNeedsOutput`). Legacy config file migration (`fluidcompact-*.toml` -> `fluidcompat-*.toml`) is still kept in 3.0.0.
* **Unified `pumps.drainPercent`:** Global `pumps.drainPercent` now applies consistently across supported pumps through `FluidCreditLedger` (Seawater Pump continues to use its own `mekanism_elements_seawater_pump.drainPercent`).

## 2.4.0

* **New: Ad Astra support** (Water Pump). The pump never took anything from the world: it only checked that there was
  water under it and added fluid to its tank every tick, so its water was endless. The world now pays for every
  millibucket the pump makes, in whole levels, and the pump slows down or stops when the water under it really runs
  short. It also keeps working when the water under it is a thin Flowing Fluids layer instead of a full source block.
  * Switches in the new `ad_astra_water_pump` section: `enabled`, `drainThinWater`; also in the "Mod Compat List" tab.
* **New: GregTech CEu Modern support** (electric Pump). The Pump takes whole source blocks and was already finite, but
  it walked past the thin layers Flowing Fluids leaves behind and sat idle next to puddles. When it has no source block
  left, it now drains the thin water around its pump head and its tank receives exactly what the world gave up. It pays
  the energy of one normal cycle for it.
  * Switches in the new `gtceu_pump` section: `enabled`, `drainLeftovers`.
* New `sweep` section: the shared limits of this leftover draining (sweeps per tick, cost limit, emergency tick time,
  search reach). It stops itself when the server lags and starts again after a cooldown, and a stop in one world does
  not carry over to the next one. Also in the "Mod Compat List" tab.
* Each hook checks the other mod's code when it loads and switches itself off with a log line if that code looks
  different. The log says "hook allowed" when the check passes and "reached for the first time" when the game really
  uses the hook.
* Tests for the Ad Astra accounting and for the code checks of Ad Astra, Ender IO and the Seawater Pump.

## 2.3.0

* **New: Ender IO support**.
  * **Drain:** it only ever took source blocks, so it never made water, but it ignored the thin layers Flowing Fluids
    leaves behind and it stopped as soon as the block under it was such a layer. It now takes those layers too, as
    exactly the water they hold (125 mB per level), paid by the world, and keeps running on them. Source blocks are
    still handled by Ender IO itself.
  * **Niard (fluid placer):** over a thin layer of its own fluid it turned the layer into a full source block and
    charged a whole bucket, so the part the layer already held was lost. It now pays only what the world gains.
  * **Conduit bundle:** now counts as a submerged pipe for Flowing Fluids (it is added next to your pipe list, the list
    in the config is untouched), like the Modern Industrialization or Mekanism pipes.
  * Industrial Insulation (a sponge) needs nothing: it only removes water. No other Ender IO machine takes fluid from
    or puts fluid into the world.
  * Switches in the new `enderio` section: `enabled`, `conduitBundlesAsPipes` (restart), `drainThinFluids`,
    `niardRefundReplacedLevels`; also in the "Mod Compat List" tab. Each hook checks Ender IO's code when it loads and
    switches itself off with a log line if that code looks different.
  * Known limit: a thin layer costs the Drain a full bucket's worth of energy (Ender IO's own price per step).
* The log says "hook allowed" when the code check passes and "for the first time" when a hook is really used by the
  game (same as the Seawater Pump since 2.2.4).

## 2.2.4

* **Fixed: the Mekanism Elements Seawater Pump stopped working after a cycle or two, even in an ocean.** The pump only
  runs while the block below it is a full water source, and every cycle Fluid Compat makes the world pay for the seawater
  out of that very block. With Flowing Fluids that block ends up as a thin layer, which the pump does not accept, so it
  stopped for good (full energy, empty tank, "active: false"). The pump now also accepts a thin water layer below it.
  The world still pays for every unit of seawater, so nothing is created; when the water really runs short the
  existing "When Water Runs Short" setting decides what the pump makes.
  * Switch: `mekanism_elements_seawater_pump.drainThinWater` (default true, also in the "Mod Compat List" tab).
  * It checks the pump's code when it loads and switches itself off if that code looks different.
* The log now says what really happened. "hook allowed" only means the code check passed; a separate line
  "hook reached for the first time" appears when a pump cycle actually runs through Fluid Compat. A hook whose config
  never loaded is reported as such.
* Orphan pipe cleanup has a second per-tick limit: block entities visited (2048 per tick, shrunk while the server lags),
  next to the 8 chunks per tick. A very dense industrial chunk can no longer make eight chunks' worth of work land in
  one tick; at least one chunk is always processed so the queue still empties. With detail logging on, the log shows
  chunks, block entities and microseconds of a cleanup tick.
* Mekanism Diesel Generators pumps: the failure counter, the "switched off" state and the unused-water remainders are
  reset when a server starts, so an integrated server restart begins clean. A dropped remainder can only cost the world.
* First unit tests (`src/test`, JUnit 5): the thin water rule, the cleanup budget and the Seawater Pump code check.
  They test small classes only; they say nothing about the running game.

## 2.2.3

* **New: faster fluid interaction checks (big server tick saving with Flowing Fluids).** NeoForge checks whether a fluid
  reacts with something next to it (lava meets water and similar) on nearly every neighbour update and every placement
  of a liquid block, and Flowing Fluids changes fluid levels all the time. In a server profile of a 300+ mod pack this
  check took more than half of the whole server thread. Now the check is skipped when a liquid block only changed its
  level inside the same fluid. The fluid tick that keeps water flowing is still scheduled, and every change between two
  different fluids or blocks (water next to lava, a block replaced by a liquid) is still checked in full.
  * Switch: `flowing_fluid_patches.fastInteractionChecks` (default true, game restart needed, also in the
    "Mod Compat List" tab). `disablePatches` and `general.compatEnabled = false` turn it off too.
  * It checks the game code when it loads and switches itself off if that code looks different.
  * Known limit: a modded reaction that depends on the fluid's own level (not only on what is next to it) may react a
    little later. If you ever see a fluid reaction that no longer happens, turn the option off and tell us which mod.
* Flowing Fluids patches are now four: water wheel flow updates, negative removal amounts, keeping blocks that hold no
  fluid, and the fast interaction checks.

## 2.2.2

* **The mod id, config files, log files and tag ids now use the name Fluid Compat.** Your old settings are copied
  automatically the first time you start (`fluidcompact-common.toml` and `fluidcompact-compat.toml` are copied to
  `fluidcompat-common.toml` and `fluidcompat-compat.toml`, the old files stay where they are). Datapacks that used the
  tags `fluidcompact:managed_fluids`, `finite_pumps`, `compat_finite_pumps` or `fluid_passable_blocks` must now use the
  `fluidcompat:` namespace. Per-hopper settings and pump counters saved in existing worlds start fresh.
* **New Flowing Fluids patch: keep blocks that hold no fluid.** When Flowing Fluids is told to remove all fluid from a
  cell, it turns whatever is there into air, even a solid block. The patch keeps such a block and writes the position
  and block to the log. This is a safety net for the "air blocks appear in water" reports, not a confirmed fix of them.
  Like the other patches it switches itself off if Flowing Fluids changes that code, and `disablePatches` turns it off.

## 2.2.1

* **The master switch now really is a master switch.** `general.compatEnabled = false` used to stop only the setup of
  the compat modules; the pump and drain hooks of the other mods kept working. Now every optional hook hands control
  back to the original code, and the Liquid Hopper button disappears too. Modern Industrialization's core pump limit
  keeps working with the switch off, as the option has always said.
* **New: Flowing Fluids bug-fix patches.** Two small repairs for bugs inside Flowing Fluids itself:
  * Create water wheels were never told that water flowed next to them (Flowing Fluids looked for the wheel at the
    wrong position). Edit: Traben has a fix for this bug (version 1.0.8), but there is no need to disable the patch, as a bypass mechanism is already in place.
  * A mod asking Flowing Fluids to remove a *negative* amount of fluid turned a thin water layer into a full source
    block. Such a request is now refused and logged with the name of the caller.
    
  Each patch checks the Flowing Fluids code when the game loads and switches itself off if Flowing Fluids already
  fixed it or changed it. Turn them all off with `flowing_fluid_patches.disablePatches` (game restart needed; also in
  the "Mod Compat List" tab). `general.compatEnabled = false` turns them off too.
* The Flowing Fluids API is now asked for once instead of once per second, so the "API requested by" line no longer
  repeats in `latest.log`.
* The orphan pipe water cleaner is no longer started when no pipe block was found.
* PneumaticCraft hopper: the "upgrade was just tried" marker now also remembers the dimension.
* Changed the name of the mod and its API.

## 2.2.0

* **New: Mekanism Diesel Generators.** Its Create-powered **Shaft Pump** and **Inline Pump** filled their tank from any
  water source block without taking anything out of the world, so with Flowing Fluids they made endless water. Now the
  world pays for exactly the water the pump receives, every tick it pumps, using the same intake rules as every other
  pump (`pumps.drainPercent` applies). When the water runs short the pump slows down instead of inventing water. The hook
  only applies while Create is installed (the pumps do not exist without it) and is checked against the pump's code
  when the game loads: if a Mekanism Diesel Generators update changes how the pump works, the hook stays off and the log
  says why. New option `mekanism_diesel_generators.enabled` and a matching group in "Mod Compat List".
  Mekanism Diesel Generators' other machines need no hook: the Oil Pumpjack uses underground deposits, and the cooling
  tower, digester and pipes only handle fluid inside their own tanks.
* Create 6.0.10 was checked for conflicts with the new hook: none of its mixins touch fluid tanks, block entities or
  the pump class, and Fluid Compat's Create exclusion only matches Create's own blocks.
* **Auto Balanced Compat moved into the core** (`core.balance`): it is the shared optimisation system of the whole mod,
  not a Flowing Fluids feature. Behaviour and config are unchanged.
* **Lighter intake path.** Finding the drain backend no longer copies a list and builds a stream on every intake
  (336 bytes per intake down to 16), which matters for pumps that work every tick. Same result, same API.
* Housekeeping: removed five stray duplicate source files (copies without the `.java` extension) from the repository.
* README: "What it does" is now the purpose of the mod, with a new **Supported mods** section.

## 2.1.1

* **Immersive Engineering: no more cobblestone from the Fluid Pump for finite fluids, including on blocks that had
  already dried.** The pump builds its work list first and takes the blocks later. With Flowing Fluids a thin layer can
  flow away in between; the pump still "takes" that empty block, spends energy and puts cobblestone there. The decision
  now also looks at the fluid the pump is working on. The debug log says `block already empty, pump works on a finite
  fluid` when this case is caught.
* **Immersive Engineering: the Fluid Pump now empties a pond completely.** It also takes the thin layers Flowing Fluids
  leaves behind (`immersive_engineering.drainThinFluids`).
* **New guard for the pump.** The Immersive Engineering hooks are now checked as one contract (`PumpContract`, a separate
  class that only needs ASM): the pump's fields, the exact number and order of the calls the hooks rely on, and the two
  helper methods in `Utils`. If an Immersive Engineering update changes any of it, **all** Immersive Engineering hooks
  stay off, the log says why, and the pump works like in plain Immersive Engineering. A hook that keeps failing while
  the game runs also switches itself off for the session. The pump guard also checks that the area search still stores the fluid it searches for.

## 2.1.0

* **New: Immersive Engineering.** The Fluid Pump no longer makes endless water (or lava, if lava source conversion is on)
  out of a pool with two source blocks. Flowing Fluids does not change that rule, so the pump filled its tank from
  nothing. With Fluid Compat the pump takes real source blocks out of the world, 1000 mB per block, the way it already
  works for oil. The Fluid Placer needs no hook: it puts one source block down per 1000 mB taken from its tank.
* **Immersive Petroleum** needs no hook (it shows up in the compat list): its pumpjacks and derricks draw from
  underground reservoirs, and its fluids can never turn into source blocks by themselves.
* The pump no longer leaves cobblestone where it emptied a block of a finite fluid. Immersive Engineering replaces
  every emptied block with cobblestone (its own `pump_placeCobble` option and a per-pump toggle); for a finite fluid
  that left stone where the pond should shrink. Fluid Compat skips the replacement for finite fluids only, so
  Flowing Fluids can refill or drain the area. New option `immersive_engineering.noCobbleForFiniteFluids`.
* Each Immersive Engineering hook is checked on its own against the pump's code when the game loads; a hook whose
  target changed stays off with a log line, and a hook that keeps failing switches itself off for the session.
* New options `immersive_engineering.finitePump` and `noCobbleForFiniteFluids`, with a matching group in "Mod Compat List".
* Known limit: the Fluid Pump only takes whole source blocks, so thin water layers stay behind, as with any pump that
  uses sources only.

## 2.0.0 - Official release

First stable release. It contains everything from the 1.3.x betas (Alex's Caves Drain, thin-water pumping for Modern
Industrialization pumps, the PneumaticCraft Liquid Hopper fixes, the fail-open hooks and the pipe-water cleanup) and
these final changes:

* **Public API is frozen.** `me.thanhtnt2.fluidcompat.api`, `api.event` and `api.compat` only gain members during 2.x;
  nothing is removed or changed in meaning. Everything else is internal.
* Safer hook loading: the PneumaticCraft pickup hook is now tied to the one flag it was written for
  (`dontUpdateInfiniteWaterSources`), and the Modern Industrialization thin-water hook checks the method it redirects
  and says so in the log when it has to stay off.
* `fluidcompat.log` rolls over at 16 MB (the first part of the run goes to `fluidcompat-rolled.log`), so debug mode
  can no longer fill a disk. The orphan-pipe cleanup also logs a repeating error only once a minute.
* The debug snapshot now shows `leftoverNeedsOutput`, the option that is actually used.
* Worlds saved by 1.2.x and 1.3.x load unchanged. The old `requireOutputContainer` key stays in the config file, ignored;
  it will be removed in 3.0.

Measured in a stress test (60 MI pumps, 21 Liquid Hoppers, 13,800 water cells): Fluid Compat used about 0.1% of the
tick time and about 3 KB of memory; the cost of a big water simulation comes from Flowing Fluids itself.

## 1.3.2

* Fix: Modern Industrialization water pumps now also take the thin, non-source water layers Flowing Fluids leaves
  behind, so a pond can be drained to the last level. Before, such a layer made the pump run without producing water.
  The output per pump tier is still Modern Industrialization's own (bronze 125 mB, steel 250 mB, electric 2000 mB per
  water cell and cycle) and is always paid by the world. New option `modern_industrialization_pumps.drainThinWater`.
* Fix: the PneumaticCraft Liquid Hopper no longer needs a container on its output side to drain leftover water; with no
  output the hopper's own tank simply fills. The old `requireOutputContainer` key is ignored; the new
  `liquidHopperLeftoverNeedsOutput` (default off) replaces it. Skipped hoppers now log why when verbose/debug is on.
* Alex's Caves: a Copper Valve on any of the four sides of the Drain now also lets it take fluid from around the valve.
* Alex's Caves: kept the community-requested valve-above handling and the new skip-reason log lines.
* Hardening: every hook now also catches `LinkageError` (a changed Flowing Fluids API) and writes a repeating failure at
  most once a minute (`FluidCompatLog.errorThrottled`) instead of a stack trace on every tick.
* Alex's Caves: an error after the world was already charged no longer hands the Drain back to the original logic, so
  the same fluid cannot be moved twice.
* Optimisation: the pipe cleanup takes fewer chunks per tick while the server lags, reads the debug flag once per chunk,
  and the Drain sound/bubble lookup no longer takes a lock on every cycle.
* README now lists exactly which versions of each mod were checked.

## 1.3.1

* Fix: the Modern Industrialization pump hook now fails open like every other hook. An error inside it (for example a
  listener of another mod) is logged once a minute and the pump keeps running, instead of crashing the server with
  "Ticking block entity".
* Optimisation: the waterlogged-pipe cleanup no longer scans every chunk around the players in a single tick. The
  chunk list is worked off a few chunks per tick (same interval, same result), and almost every tick now exits at once.
* Optimisation: Liquid Hoppers that nobody configured no longer get a saved Fluid Compat data attachment just by
  running the leftover-water check.
* Optimisation: the intake log and the Alex's Caves Drain build no log text while verbose/debug logging is off, and the
  verbose-log throttle table forgets machines whose window has passed.
* Alex's Caves: a Drain above an already full tank no longer re-checks the whole tank every cycle.
* Hardening: the PneumaticCraft pickup hook is switched off with a warning (instead of answering wrongly) if a future
  PneumaticCraft reads more than one config flag in that method.

## 1.3.0

* **New: Alex's Caves.** The Drain now works with Flowing Fluids. When a Copper Valve (or any redstone signal) opens it, the Drain
  takes fluid from above and puts exactly the same amount below, level by level, so no water is created or destroyed.
  The Copper Valve itself needs no hook: it only sends the redstone signal.
* New config section `alexscaves_drain` (speed, interval, sideways spread, effects) and a matching group in "Mod Compat List".
* If the Drain has nowhere to put the fluid, it waits instead of deleting it.

## 1.2.0

* New: Create is checked at startup. Flowing Fluids already supports Create by itself, so Fluid Compat adds no Create hooks;
  it keeps its pipe features away from Create's blocks and warns when Flowing Fluids' Create settings contradict finite water.
* New: Auto Balanced Compat (enabled by default). While the server lags, Fluid Compat stretches the intervals of its own
  optional housekeeping. It follows Flowing Fluids' own tick-time target and never touches the finite-water logic.
* Optimisation: idle Liquid Hoppers allocate nothing per call and no longer touch the saved data of their chunk.
* Cleanup: one pipe matcher instead of two identical copies.

## 1.1.1

* Liquid Hopper can now also drain the thin leftover water of a pond (partial levels that PneumaticCraft cannot pick up).
* New on/off button in the Liquid Hopper screen, per hopper.
* New options: drain leftover water without a Dispenser Upgrade (off by default), require a connected container, retry delay.
* Works with the tanks of any mod through the standard fluid capability; redstone control is PneumaticCraft's own.

## 1.1.0

* **New: PneumaticCraft: Repressurized.** Liquid Hopper and Gas Lift no longer duplicate water: PneumaticCraft's
  "leave the source block when it has two water neighbours" rule is switched off while water is finite.
  Drones (Liquid Import) already remove every source block, so they need no hook.
* New config section `pneumaticcraft_pickup`, new group in the "Mod Compat List" tab, JEI info page for the pumps.
* Optimisation: the Modern Industrialization hook allocates no block positions while scanning around a pump.
* Optimisation: the pipe cleanup uses a primitive set instead of boxed numbers.
* Checked and documented: the pump statistics are four flat numbers (no block coordinates), and the
  Modern Industrialization code is only reachable behind a mod-presence guard.
