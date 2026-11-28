# ARCHITECTURA 0.2.0 — Smart Connections

Minecraft Java 1.21.1 / Fabric / Java 21.

## What's new
- 32 materials × 52 forms = 1664 architectural blocks.
- Smart thin walls, panels, thick walls, garden walls and parapets: automatic connections to adjacent smart walls of any supported material or full solid faces. Ends, corners, T and cross junctions update when placed or broken. Matching visual and collision geometry.
- Existing panel now centered; use Wall Cladding for the former face-mounted panel. Vertical slabs remain fixed shapes.
- Old saves retain all previous block IDs; existing smart walls may need a neighbor update, hammer click or replacement to refresh flags. Back up worlds before updating.
- New roof corners, Gothic arch components, ornamental columns, stairs, furniture, shutters, planters and more.
- 10 new vanilla-based materials including calcite, tuff, copper and bamboo.
- Hammer rotates fixed forms or refreshes smart connections; Material Brush (Creative only) preserves facing and recomputes joins.
- Stonecutter recipes, two creative tabs, loot tables, mining tags, Russian and English localization.

## Build
Requires JDK 21, Gradle 8.8 and Python 3 (set PYTHON=python on Windows if needed).
Run `gradle build`; distributable remapped JAR is in `build/libs/` (not the sources JAR).
Run `gradle runClient` to test; `gradle runServer` for dedicated server.

Install Fabric Loader 0.16.10 or compatible, Fabric API for 1.21.1 and the mod JAR on both client and server.

## Scope
Conventional registered blocks, generated data, vanilla textures and stepped curves/roofs. Wood uses the stonecutter. Furniture is decorative. Fixed panels, vertical slabs and manual corners do not auto-connect. No diagonal links, microblocks, custom stations, blueprints or parameter editing yet. In-game verification and compatibility tests are still required.
