# ARCHITECTURA 0.3.0 — Precision Architecture

Minecraft Java 1.21.1 / Fabric / Java 21.

## 0.3.0: Precision Architecture
- 8 smooth rotated-element forms (256 material variants): roof panels at 45° and 22.5°, reversed slopes, diagonal walls/panels/beams/braces. True planar visual slopes with voxel-approximated collision; not solid wedge blocks.
- Precision Chisel: hold a fixed architectural block in offhand and the chisel in main hand. Right-click a face to place a half-size part; sneak-right-click for quarter size. Target the exposed face of another part to add into the same cell. Up to 8 parts per cell, nonoverlapping reserved grid slots. One source block per part in Survival; returned on extraction or cell destruction. Connected walls are not valid miniature sources.
- Hammer: right-click a miniature to rotate, sneak-right-click to extract it. Creative brush paints individual miniatures. Breaking the cell drops its parts (including in Creative). No piston movement. Multipart uses block entity rendering; large builds may be slower than ordinary blocks.
- Normal block placement copies nearby matching form/roof orientation or attaches face-mounted shapes to clicked walls. Sneak to override normal-block snapping. Multipart copies matching clicked part orientation. No continuous repositioning after placement.
- Parts are persisted in NBT with bounded coordinates and synchronized to clients. Old IDs preserved; back up worlds.
- No arbitrary free rotation, resizing, full-block conversion, dynamic mesh renderer, waterlogging or blueprint support. In-game verification still required.

## 0.2.0 features
- 32 materials × 60 forms = 1920 architectural blocks.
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
