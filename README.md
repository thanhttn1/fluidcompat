# Fluid Compat

> **An unofficial intermediary compatibility mod that helps Flowing Fluids understand other mods better.**
> Built for [Flowing Fluids](https://github.com/Traben-0/flowing_fluids) by Traben.
> Not affiliated with or endorsed by its author. It contains no Flowing Fluids code: it only calls its public API.
> **Flowing Fluids is a required dependency** and is not bundled. See [CREDITS.md](CREDITS.md).

Flowing Fluids makes fluids finite. Fluid Compat helps it **understand the pumps and drains of other mods**, which
normally create water from nothing or stop working on Flowing Fluids' partial water layers, so those machines drain the
world cleanly down to dry ground.

NeoForge 1.21.1 - license: MIT (`LICENSE.txt`).

## How it works

Fluid Compat sits between Flowing Fluids and other tech mods so moving water stays finite from full ponds down to the
last thin puddle:

* **Exact level accounting (`FluidCreditLedger`):** Flowing Fluids divides a full bucket into 8 levels (125 mB each),
  while many modded pumps draw odd cycle amounts (such as 200 mB) or run with a custom `pumps.drainPercent`. Instead of
  rounding up and throwing away the remainder every cycle, each machine keeps an exact rational millibucket credit
  ledger so no water is duplicated and none is lost.
* **Finishing thin puddles (`Fluid-Only BFS` and ring sweep):** Flowing Fluids stops spreading water sideways at level 1
  (125 mB), leaving thin sheets stranded once source blocks are gone. Fluid Compat walks only connected cells that
  actually hold the target fluid (skipping air cells) and falls back to a budgeted ring sweep (`PumpSweepHelper`) around
  the pump intake. A lag guard (`SweepGovernor`) pauses sweeping during server TPS spikes and resumes on its own once
  tick time settles.
* **No pipe water duplication (`Flowing Fluids` + `Fluidlogged`):** Fluid Compat supports both Flowing Fluids 1.0.6+
  (`waterLogFlowMode`) and 2.0.3+ (`waterLogFlowModeV2`), bridges removals into Fluidlogged's hidden chunk-section fluid
  storage, prevents double-storage water resurrection on Mekanism transmitters and leveled pipes, and runs an orphan pipe
  cleaner once nearby blocks dry out.
* **Optional HydroVoxel (off by default):** When enabled under `[hydro_voxel]`, inspects block `VoxelShape` openings so
  finite water can pass directly across pipes or tagged grates without storing any fluid inside those blocks, and lets
  pumps pull through them.
* **Fail-open hooks:** Every optional hook checks its target class when loading and turns itself off with a log line if
  another mod changes that code. Fluid Compat writes its own log to `logs/fluidcompat.log`.

## Architecture

```mermaid
flowchart LR
    subgraph Modules["Mod Compat Modules (Optional, Guarded)"]
        M1["Modern Industrialization / Mekanism / Mekanism Elements / MDG / Ad Astra"]
        M2["GTCEu Modern / Ender IO / Immersive Engineering / PneumaticCraft / Alex's Caves / Create"]
    end

    subgraph Core["Fluid Compat Core 3.0.0 (API v2)"]
        C1["FluidCreditLedger (Exact Rational mB Accounting)"]
        C2["ThinFluidPolicy (Source Normalization and LiquidBlock Gate)"]
        C3["FiniteFluidService and PumpSweepHelper (Fluid-Only BFS and Ring Sweep)"]
        C4["SweepGovernor and AutoBalance (Lag Guard with Auto-Recovery)"]
        C5["CompatCircuitBreaker and PumpProbeRegistry (Fail-Open and Jade HUD)"]
    end

    subgraph PipeLayer["Flowing Fluids and Fluidlogged Bridge"]
        B1["FlowingFluidsPipeRules (waterLogFlowMode / waterLogFlowModeV2)"]
        B2["RemovalGuard and FluidloggedSyncBridge (Hidden-Layer Cleanup)"]
        B3["OrphanPipeWaterJanitor (Waterlogged, Mekanism, and Fluidlogged Pipes)"]
        B4["HydroVoxel (Opt-In: VoxelShape Porous Tunneling)"]
    end

    M1 --> C1
    M1 --> C2
    M1 --> C3
    M1 --> C5
    M2 --> C1
    M2 --> C2
    M2 --> C3
    M2 --> C5
    C3 --> C4
    C3 --> B2
    B1 --> FF["Flowing Fluids (1.0.6+ / 2.0.3+)"]
    B2 --> FF
    B3 --> FF
    B4 --> FF
```

## Supported mods

| Mod | What Fluid Compat covers |
| --- | --- |
| **Modern Industrialization** | Bronze, Steel, and Electric Water Pumps drain thin water, diagonal corner cells, and nearby leftovers through a ring sweep and rational credit ledger |
| **Mekanism** | Electric Pump drains finite sources, thin layers, and leftovers (with Filter Upgrade Heavy Water scaling); Fluidic Plenisher refunds thin layers replaced when placing sources |
| **Mekanism Elements** | Seawater Pump uses a rational credit ledger for 200 mB cycles (no 20% water loss), sweeps thin water, and probes before draining under `ShortfallBehavior.STOP` |
| **Mekanism Diesel Generators** | Shaft, Inline, and End-Suction Pumps drain thin water and sweep leftovers; Offshore Seawater Lift Pump (`OFS_LIFT_PUMP`) charges real world water; MDG pipes registered |
| **Ad Astra** | Water Pump drains thin water, sweeps leftovers, uses the credit ledger, avoids wasting idle energy on dry or waterlogged cells; Ad Astra pipes registered |
| **GregTech CEu Modern** | LV-EV Electric Pumps sweep thin water around the pump head even after the head cell empties, with proportional EU cost |
| **Ender IO** | Drain (8.2.15+) takes thin layers and sweeps leftovers; Niard refunds replaced thin levels without duplicating on failed placement; Conduit Bundle registered as a pipe |
| **Immersive Engineering** | Fluid Pump drains finite sources, thin layers, and tagged finite fluids without placing cobblestone on finite fluids |
| **PneumaticCraft: Repressurized** | Liquid Hopper handles finite pickup, thin water/lava/managed fluids, sweeping, and a per-hopper GUI toggle; Gas Lift sweeps thin layers before digging down |
| **Alex's Caves** (`2.0.4`) | Drain moves finite fluids using live world state when filling below, sweeps thin layers above the drain, and works with Copper Valves |
| **Create** | Checks Flowing Fluids' Create settings at startup, keeps Create blocks out of pipe rules, and offers an off-by-default Open-Ended Pipe thin-water pull (`create.allowOpenPipeThinWater`) |
| **Immersive Petroleum** | Nothing needed: its pumpjacks draw from underground reservoirs |
| **Flowing Fluids (`1.0.6+` & `2.0.3+`) & Fluidlogged** | Dual `waterLogFlowMode` / `waterLogFlowModeV2` handling, FF <-> Fluidlogged sync bridge stopping hidden-layer pipe duplication and Mekanism double-storage resurrection, updated orphan pipe cleaner, Fluid-Only BFS draining, bugfix/performance patches, and optional **HydroVoxel** (off by default: `VoxelShape` zero-storage porous tunneling and pump suction) |
| **Jade, JEI, YACL** | Finite-pump Jade tooltips across all supported pumps (`PumpProbeRegistry`), JEI pump info page, and YACL config screen |

Pipes and cables (Modern Industrialization, Modern Dynamics, XNet, Refined Storage, Mekanism transmitters, MDG pipes,
Ad Astra pipes, Ender IO conduit bundles, GTCEu pipes, PneumaticCraft pressure tubes) never generate world fluid on
their own, so once the pumps feeding them are finite the whole line stays finite. Lava, which Flowing Fluids does not
flow by default, falls back to a built-in vanilla source drain.

## Configuration highlights

Fluid Compat writes two config files (both editable in-game through YACL):

* `config/fluidcompat-common.toml`: master finite-fluid switch (`general.enableFiniteFluids`), fluid toggles
  (`fluids.finiteWater`, `fluids.finiteLava`, `fluids.finiteTaggedFluids`), and shared pump rate controls
  (`pumps.drainPercent`, `pumps.minTicksBetweenIntakes`).
* `config/fluidcompat-compat.toml`: master compat switch (`general.compatEnabled`), per-mod sections, leftover sweep
  limits (`sweep.*`), pipe and Fluidlogged sync settings (`flowing_fluids_pipes.*`, `fluidlogged_pipes.syncBridge`),
  Flowing Fluids patches (`flowing_fluid_patches.*`), opt-in Create thin-water pull (`create.allowOpenPipeThinWater`,
  default `false`), and opt-in HydroVoxel (`hydro_voxel.enabled`, default `false`, safe default mode `PIPES_AND_TAGGED`).

## Requirements

* NeoForge 21.1.x, Minecraft 1.21.1
* **Flowing Fluids 1.0.6+ or 2.0.3+ (required)**
* Optional: any of the mods in the table above

## Addon API (`me.thanhtnt2.fluidcompat.api`, API v2)

* `FluidCompatApi`: `API_VERSION = 2`, `service().requestIntake(...)`, `sweeps().sweep(...)`, `isReady()`
* `FluidCreditLedger` (`api.accounting`): exact rational mB-to-level accounting with `drainPercent` and non-voiding
  `ShortfallBehavior.STOP`
* `PumpProbeRegistry` (`api.compat`): register pump block entities so Jade displays finite-pump tooltips automatically
* `FluidSweepService` (`api.sweep`): `FluidSweepRequest` and `FluidSweepResult` for budgeted leftover sweeps, including
  optional fluid auto-discovery when the intake cell is already empty
* `DrainBackend` (`supportsThinLayers()`, `probeAvailable(...)`) and `DrainBackendRegistry.register(...)`
* `FluidIntakeEvent.Pre / Post` on `NeoForge.EVENT_BUS` to cancel or adjust intakes
* `CompatModule` (`registerModBus`, `registerClient`, `contributePipes`, `initialize`) and
  `CompatModuleRegistry.register(...)`
* Tags: `fluidcompat:managed_fluids`, `fluidcompat:finite_pumps`, `fluidcompat:compat_finite_pumps`,
  `fluidcompat:fluid_passable_blocks`, plus HydroVoxel block tags `fluidcompat:porous_blocks`,
  `fluidcompat:impermeable_blocks`, `fluidcompat:permeable_grates`

## Reporting bugs

Report Fluid Compat bugs to me (thanhttn1) through GitHub issues or Discord (thanhnhnh), **never to the authors of
Flowing Fluids or the other mods**. Please attach `logs/fluidcompat.log`.

## Credits and license

Fluid Compat is MIT licensed. Flowing Fluids (Traben, GNU LGPL 3.0) and every other mod it works with are credited in
[CREDITS.md](CREDITS.md).
