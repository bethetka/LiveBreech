# livebreech

> CBC Addon: Cannons are Sable Sublevels not Create Contraptions

[![AI:X EXECUTE](https://img.shields.io/badge/AI-EXECUTE-grey?style=flat&logoSize=auto&labelColor=13171f)](https://0rwx.com)

A Mixin patch addon for **Create Big Cannons** (NeoForge 1.21.1) and **Sable** (with optional **CBC Neo Warfare** support) that converts assembled cannons from Create Contraption entities (`PitchOrientedContraptionEntity`) into physical **Sable SubLevels**.

## Features

1. **All Cannons as Physical Sable SubLevels**
   - Supports **Big Cannons** (`createbigcannons`), **Autocannons** (`createbigcannons`), and **Medium Cannons** (`cbcmodernwarfare` / CBC Neo Warfare, optional).
   - Supports **Cannon Mount** (`CannonMountBlockEntity`), **Fixed Cannon Mount** (`FixedCannonMountBlockEntity`), and **Compact Cannon Mount** (`CompactCannonMountBlockEntity` from CBC Neo Warfare).
   - Anchors the cannon SubLevel to the mount pivot using a 6-DOF `GenericConstraintHandle` (with mount/hull contacts disabled) and sub-step pose pinning — preventing gravity sag while working seamlessly on both static ground and moving Sable ships/vehicles, and cleanly re-attaching after world reloads.
   - Prevents nested/double assembly when a secondary mount (such as a Compact Cannon Mount) is placed onto an already-assembled cannon SubLevel.

2. **Live Reloading for Big Cannons (Without Disassembling) — Including Cross-World & Cross-SubLevel Loading**
   - Because Big Cannon blocks remain live blocks & block entities inside the Sable SubLevel, reloading works while assembled:
     - **World → Cannon SubLevel** and **Parent SubLevel → Child Cannon SubLevel** mechanical loading: a **Cannon Loader** (or Create piston) placed in the World or on a parent ship SubLevel can push munitions, Ram Heads, and Extension Poles directly into an aligned child cannon SubLevel — and retract poles/heads or extract shells with a Worm Head back out across the SubLevel boundary!
     - **Ram Rod** and **Worm** work directly on SubLevel blocks and across World/Parent-SubLevel ↔ Child-Cannon-SubLevel boundaries.
     - **Quick-Firing Breech** supports opening/closing, shell/casing ejection, breech smoke, handloading, and Mechanical Arm automation.
     - **Sliding Breech** and **Screw Breech** can be operated with Create kinetics directly on the SubLevel, accept handloaded munitions into open ends, and safely prevent firing while open.
     - **Drop Mortar** accepts mortar rounds while assembled.

3. **Manual Handle Autocannon Control**
   - Right-clicking an assembled Autocannon Breech with `HANDLE = true` mounts the player directly onto the physical Sable autocannon.
   - Supports weighted mouse aiming (both on static ground and on moving Sable ships/vehicles), left-click firing, right-click 2x zoom, and mouse-wheel fire-rate adjustment.

4. **Physical Barrel Destruction & Knockout**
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

Built JAR: `build/libs/livebreech-0.3.0+mc.1.21.1-neoforge.jar`
