# LiveBreech

> CBC Addon: Cannons are Sable Sublevels not Create Contraptions

[![AI:X EXECUTE](https://img.shields.io/badge/AI-EXECUTE-grey?style=flat&logoSize=auto&labelColor=13171f)](https://0rwx.com)

A Mixin patch addon for **Create Big Cannons** (NeoForge 1.21.1) and **Sable** (with optional **CBC Neo Warfare** support) that converts assembled cannons from Create Contraption entities (`PitchOrientedContraptionEntity`) into physical **Sable SubLevels**.

## Features

1. **All Cannons as Physical Sable SubLevels**
   - Supports **Big Cannons** (`createbigcannons`), **Autocannons** (`createbigcannons`), and **Medium Cannons** (`cbcmodernwarfare` / CBC Neo Warfare, optional).
   - Supports **Cannon Mount** (`CannonMountBlockEntity`), **Fixed Cannon Mount** (`FixedCannonMountBlockEntity`), and **Compact Cannon Mount** (`CompactCannonMountBlockEntity` from CBC Neo Warfare).
   - Anchors the cannon SubLevel to the mount pivot using a 6-DOF `GenericConstraintHandle` (with mount/hull contacts disabled) and sub-step pose pinning — preventing gravity sag while working seamlessly on both static ground and moving Sable ships/vehicles.

2. **Live Reloading for Big Cannons (Without Disassembling)**
   - Because Big Cannon blocks remain live blocks & block entities inside the Sable SubLevel, reloading works while assembled:
     - **Ram Rod** and **Worm** work directly on the SubLevel blocks.
     - **Cannon Loader** and Create pistons/mechanical loaders work natively on the live barrel blocks.
     - **Quick-Firing Breech** supports opening/closing, shell/casing ejection, breech smoke, handloading, and Mechanical Arm automation.
     - **Sliding Breech** and **Screw Breech** can be operated with Create kinetics directly on the SubLevel, accept handloaded munitions into open ends, and safely prevent firing while open.
     - **Drop Mortar** accepts mortar rounds while assembled.
   - Autocannon and Medium Cannon assembled reloading (magazines, breech loading, item handlers, and Mechanical Arms) is fully preserved.

3. **Physical Barrel Destruction & Knockout**
   - Because assembled cannons are live Sable SubLevels, cannon projectiles (`AbstractCannonProjectile` — Big, Auto, and Medium) and explosions naturally raycast against (`Level.clip`) and destroy barrel blocks.
   - Destroying a barrel block mid-barrel splits the severed front section into a falling physics debris SubLevel via Sable (`SubLevelHeatMapManager`), while the remaining shortened barrel continues firing with reduced length.
   - Destroying the pivot/trunnion block (`plotAnchor`) detaches the constraint so the knocked-out cannon physically falls off the mount.
   - Fired projectiles ignore their own cannon SubLevel for the first 2 ticks (`ClipContextExtension.sable$setIgnoredSubLevel`) to prevent self-hits at the muzzle.

## Requirements (Minecraft 1.21.1, NeoForge)

- **NeoForge** `21.1.228+`
- **Create** `6.0.7 – 6.0.x`
- **Ritchie's Projectile Library** `2.1.2+`
- **Create Big Cannons** `5.11.6+`
- **Sable** `2.0.0+`
- **CBC Neo Warfare** (`cbcmodernwarfare`, optional — for Medium Cannons and Compact Cannon Mount)

## Building

```bash
./gradlew build
```

Built JAR: `build/libs/cannontosable-0.1.0+mc.1.21.1-neoforge.jar`
