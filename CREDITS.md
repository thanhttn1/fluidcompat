# Credits and attribution

## Flowing Fluids (required)

**Fluid Compat is an unofficial, independent intermediary mod for Flowing Fluids.**
It is not made, endorsed or supported by Flowing Fluids' author.

* Mod: **Flowing Fluids**, by **Traben**
* License: **GNU Lesser General Public License 3.0 (LGPL-3.0)**
* Source: https://github.com/Traben-0/flowing_fluids
* Tested versions: **1.0.6** and **2.0.3**

What Fluid Compat does with it, stated plainly:

* Flowing Fluids is a **required dependency**. Fluid Compat does not work without it, the game stops with a
  "missing dependency" message, and the Flowing Fluids jar is **never bundled** inside the Fluid Compat jar.
* Fluid Compat **does not contain any code, assets or data from Flowing Fluids**. It calls the public
  Flowing Fluids API (`FlowingFluidsAPI`) at runtime and adapts to both 1.0.6+ (`waterLogFlowMode`) and 2.0.3+
  (`waterLogFlowModeV2`). The Flowing Fluids jar is used purely as a compile-time reference while building.
* The goal is the opposite of copying: Fluid Compat teaches Flowing Fluids' world about other mods' pumps and drains
  so those machines drain the world instead of creating fluid.
* All the fluid physics people enjoy are Traben's work. Support the original mod.
* Fluid Compat carries small **mixin patches**: three for bugs inside Flowing Fluids (water wheel flow updates,
  negative removal amounts, keeping blocks without fluid) and one performance patch on vanilla's liquid block (skipping
  NeoForge's fluid interaction check when only a fluid level changed). They contain none of Flowing Fluids', NeoForge's
  or Minecraft's code: each one guards its target before applying and can be disabled in `flowing_fluid_patches`.
* When **Fluidlogged** is also installed, Fluid Compat adds a guarded **Fluidlogged sync bridge** (`fluidlogged_pipes.syncBridge`)
  so Flowing Fluids removals also clear Fluidlogged's hidden chunk-section fluid storage and prevent pipe water
  duplication.
* Fluid Compat also includes an optional, off-by-default **HydroVoxel** module (`hydro_voxel.enabled = false`) that
  inspects vanilla/mod `VoxelShape` collision geometry at runtime to move finite fluid across pipes or tagged grates
  without storing fluid in those blocks.
* Report Fluid Compat issues to me (via GitHub or Discord), please do not flood the Flowing Fluids author page.

## Alex's Caves (Unofficial Port)

* Alex's Caves (Unofficial Port, GPL-3.0) by Alexthe668, Noonyeyz, Raguto and contributors, ports included.
* Fluid Compat contains no Alex's Caves code or assets. It references the Drain block by class name at runtime and only
  replaces what the Drain does when a finite fluid is involved; everything else (Copper Valve, redstone, sounds) stays original.

## Immersive Engineering and Immersive Petroleum

* Immersive Engineering by BluSunrize and Damien A.W. Hazard (Blu's License of Common Sense). Fluid Compat contains no
  Immersive Engineering code or assets. It references the Fluid Pump by class name at runtime to drain finite sources
  and thin layers and to skip cobblestone replacement on finite fluids.
* Immersive Petroleum 4.5.0 (All rights reserved). Fluid Compat reads nothing from it and adds no hook; the module only
  shows up in the compat list.

## Mekanism and Mekanism Elements

* Mekanism by Aidancbrady and contributors (MIT). Fluid Compat contains no Mekanism code or assets. It references the
  Electric Pump and Fluidic Plenisher by class name at runtime so the Electric Pump drains finite sources and thin
  layers and the Fluidic Plenisher refunds thin layers replaced by placed source blocks.
* Mekanism Elements by FixedDolphin927 and NadienDev (MIT). Fluid Compat references the Seawater Pump by class name at
  runtime to charge the world for pumped seawater and allow thin-water draining.

## Mekanism Diesel Generators

* Mekanism Diesel Generators by Noe (Apache-2.0; its port and construction textures derive from Mekanism, MIT).
  Fluid Compat contains no code or assets of it. It references the Shaft, Inline, and End-Suction Pumps and the
  Offshore Seawater Lift Pump (`OFS_LIFT_PUMP`) by class name at runtime so the world pays for the water they pump,
  and registers MDG pipes in the pipe block list.

## Ender IO

* Ender IO by CrazyPants, tterrag, HenryLoenwind, MatthiasM, CyanideX, EpicSquid, Rover656, HypherionSA, liliandev,
  Ferri_Arnus, dphaldes and contributors (CC0, public domain dedication). Fluid Compat contains no Ender IO code or
  assets. It references the Drain and Niard classes by name at runtime to handle thin layers of finite fluids cleanly;
  the conduit bundle is added to the pipe block list.

## GregTech CEu Modern

* GregTech CEu Modern by the GregTech CEu team and contributors (LGPL-3.0). Fluid Compat contains no GregTech code or
  assets. It references the Pump class by name at runtime and reads its tank and energy through guarded handles; thin
  water is drained through Flowing Fluids' API and GregTech pipes are added to the pipe block list.

## Ad Astra

* Ad Astra by Team Resourceful (Terrarium License). Fluid Compat contains no Ad Astra code or assets. It references
  the Water Pump class by name at runtime to charge the world for pumped water and drain thin layers, and adds Ad Astra
  pipes to the pipe block list.

## Create

* Create by simibubi and contributors (MIT). Fluid Compat contains no Create code or assets. By default it only checks
  Flowing Fluids' Create settings at startup and keeps Create blocks out of Fluid Compat's pipe rules. When the opt-in
  `create.allowOpenPipeThinWater` setting is enabled, a guarded hook lets Open-Ended Pipes pull leftover thin layers.

## Reporting bugs

**Report every Fluid Compat bug to me (thanhttn1), not to the author of Flowing Fluids or of any other mod.**
Problems that show up only when Fluid Compat is installed are very likely mine.

Please attach `logs/fluidcompat.log` (turn on `logging.debugMode` first if you can).

## Other mods Fluid Compat works with

None of these are bundled or modified. Fluid Compat references them by name or through their public API.
Licenses below are as declared in the mods' own metadata (versions tested against for 3.0.0).

| Mod | Author(s) | License |
| --- | --- | --- |
| Flowing Fluids 1.0.6 / 2.0.3 | Traben | LGPL-3.0 |
| Modern Industrialization 2.5.14 | Azerococo, Technici4n | MIT |
| Mekanism 10.7.19 | Aidancbrady and contributors | MIT |
| Mekanism Elements 3.0.30 | FixedDolphin927, NadienDev | MIT |
| Mekanism Diesel Generators 1.5.0 | Noe | Apache-2.0 |
| Ad Astra 1.16.26 | Team Resourceful | Terrarium License |
| GregTech CEu Modern 7.0.2 | GregTech CEu team | LGPL-3.0 |
| Ender IO 8.2.15-beta | CrazyPants, tterrag and contributors | CC0 |
| PneumaticCraft: Repressurized 8.2.24 | desht, MineMaarten | GPL-3.0 |
| Alex's Caves 2.0.4 | Alexthe668, Noonyeyz, Raguto and contributors | GPL-3.0 |
| Create 6.0.10 | simibubi and contributors | MIT |
| Fluidlogged 2.0.1-beta.8 | Leximon | MIT |
| Immersive Petroleum 4.5.0 | Immersive Petroleum authors | All rights reserved |
| Jade 15.x | Snownee | CC-BY-NC-SA-4.0 |
| Just Enough Items 19.x | mezz | MIT |
| YetAnotherConfigLib 3.8.x | isXander | LGPL-3.0-or-later |

PneumaticCraft addons checked (no fluid mechanics to hook): PNC Ocean Addons (desht, LGPL-3.0), PNC Electrostatic Fix (JuiceyBeans, LGPL-3.0).
Fluid Compat copies no PneumaticCraft code and does not link against PneumaticCraft classes at compile time. At runtime it
reads one setting of PneumaticCraft, hooks the Liquid Hopper and Gas Lift by name for thin-layer draining, and adds
a button to the Liquid Hopper screen through NeoForge's screen event. PneumaticCraft is GPL-3.0 (copyright MineMaarten and
desht); this project is MIT and ships none of its code or assets. If a PneumaticCraft author objects, please tell me and I will remove the hooks.

Also checked for compatibility (no changes needed): Modern Dynamics (Technici4n, LGPLv3), XNet (McJty, MIT),
Refined Storage (Refined Mods, MIT), Tesseract API (Swedz, MIT), Mekanism Generators (MIT), mekmm (MIT).

## Fluid Compat

Copyright (c) 2026 thanhtnt2, released under the MIT License (see `LICENSE.txt`).
Build scripts derive from the NeoForged MDK template (MIT, Copyright (c) 2023 NeoForged project).
