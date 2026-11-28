# ARCHITECTURA 0.1.0 — Foundation

Minecraft Java 1.21.1 / Fabric / Java 21.

## Implemented in source

- 22 materials × 28 forms = 616 registered architectural blocks.
- Columns, capitals, arches (stepped), cornices, beams, panels, window frames, roofs (stepped), furniture and more.
- Four horizontal orientations, cuboid collision/selection shapes, vanilla textures and two creative tabs.
- Stonecutter recipes for all forms (including wood), loot tables and mining tags.
- Architect's Hammer: right-click to rotate; sneak-right-click to rotate in reverse.
- Material Brush: Creative only; hold a supported vanilla material in offhand, brush in main hand, right-click to recolor without changing shape or facing.
- English and Russian names.
- Shared JSON catalog and generated resources: no manual duplication of hundreds of assets.

## Build

Requires JDK 21, Gradle 8.8 and Python 3 (set PYTHON=python on Windows if needed).
Run `gradle build`; distributable remapped JAR is in `build/libs/` (not the sources JAR).
Run `gradle runClient` to test; `gradle runServer` for dedicated server.

Install Fabric Loader 0.16.10 or compatible, Fabric API for 1.21.1 and the mod JAR on both client and server.

## Scope and testing

Foundation uses conventional registered blocks with generated data, not a dynamic multipart/microblock engine. Curves and roofs are stepped cuboid approximations. Wood is currently cut using the vanilla stonecutter; no custom workstations. Furniture is decorative. Blueprints, true slopes, smart connections and parameter editing are future features. Compatibility with Sodium, Iris, WorldEdit and Axiom has not been tested.

This is the initial source version. Compilation and in-game validation are required before calling it a stable release.
