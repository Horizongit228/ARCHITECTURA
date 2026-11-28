# ARCHITECTURA 0.8.1 — Surface & Junction Fix

Minecraft Java 1.21.1 / Fabric / Java 21.

## 0.8.1 — Surface & Junction Fix
- Only the frames creative tab is registered; old block IDs and recipes remain for saved worlds.
- Smooth polygon union for centered equal-height wall, border and beam junctions with supported even widths up to 8/16. Handles diagonal corners and mixed straight/diagonal connections; top/bottom are tessellated and exterior sides follow the polygon boundary. Preview and selection outline use the same neighbor-aware geometry instead of the voxel outline. Other profiles and collision remain voxel based.
- Material rendering retains directional baked-quad sprite layers and per-layer biome tint, including grass-side overlays. This projects sprites, not arbitrary source quad geometry/UV transforms. In-game verification still required.

## 0.8.0 — Frame Architecture
- Tablet retired, no active item, screen or networking; old item ID retained inert. 35 independent frame items in a new primary creative group, with an original wooden lattice texture before material is applied. Existing architecture blocks and recipes remain in two archive groups and saved worlds.
- Place a frame, then right-click it with a supported full-cube block item to apply its material. Shift-right-click with empty hand removes the material; survival consumes one block and refunds it when removed or broken. Creative painting is free, and does not create refundable materials. Eight wall frames crafted from eight sticks; stonecut into other types. R/P/G remain; legacy voxel editor only for old non-frame cells.
- Frame items share constructor storage and universal connections. A frame's geometry is independent of its cladding. Each face chooses the corresponding source baked-model sprite, with tint and translucent layer where applicable; multi-layer models, complete quad UV transforms, arbitrary block states and connected-texture mods not yet supported.
- Original implementation for Fabric; no FramedBlocks classes or assets imported. Smooth polygon extrusion for unshifted isolated or unchanged diagonal wall/panel/beam/border profiles and cardinal roof slopes (including thin roofs), and isolated 32-sided circular columns; preview shares the same mesh. Adaptive junctions and collision still use the voxel solver. Geometry is clipped to the block cell; arbitrary smooth junctions and round forms remain future work. Existing 0.7.0 geometry and connection tests retained, with added polygon normal and bounds checks. Visual validation and survival testing in Minecraft still required.

## 0.7.0 — Advanced Connections
- Fix 0.6.2 GUI compilation (narration callback and public slider renderer). Keep custom unblurred interface.
- Universal wall/border, beam and rail connections now use symmetric face-port contracts, including mismatched widths and heights, shifted endpoints, perpendicular turns and diagonal continuations. Parallel side-by-side pieces no longer automatically branch. Single-neighbor turns retain a native free end.
- Gutters gain open-channel corner and branch geometry; columns gain vertical cross-section transitions. Window connections check actual coplanarity. Auto-off remains authoritative.
- Tablet placement computes target and neighbor changes together; server checks permissions and newly occupied collision volumes and applies changed neighbors synchronously. Parameter edits and R rotation share the same transaction plan. Preview highlights only predicted changes and refreshes once per world tick. Deferred refresh checks only new collision volume and retries after obstruction; loaded chunks reconcile saved constructor neighbors.
- Fully covered same-material solid faces and same-color glass faces are omitted at render time. Geometry still uses 1/16 voxels. Compatible legacy walls, borders, beams, rails and gutters are read as fixed cardinal face profiles (including aligned blocks); the universal piece adapts to their collision geometry without modifying legacy pieces. Sloped roofs, stairs and elevation-changing rails do not yet auto-join. Collision and in-game visual verification required.
- Regression tests cover parallel isolation, straight and mixed turns, shared seams, gutter openings, vertical columns, disabled joins and order independence.

## 0.6.2 — Studio UI
- Override the vanilla background pass in both custom editors so it cannot blur already drawn panels, titles, item icons or previews.
- Compact graphite and teal custom controls, grouped rows, large selectable top/front/side projection, visible geometry count and search placeholder. Correct single-pixel projection cells.
- Searching filters the material list without changing the saved material until selected. Irrelevant depth/style/glass controls are disabled. The world-placement and saved project formats are unchanged.
- UI rendering has not yet been visually verified in a Minecraft client.

## 0.6.1 — Architect's Tablet
- The Creative catalog now offers the Architect's Tablet instead of the constructor block. The old block and item IDs remain for compatibility. K, right-click in air, or Shift+right-click while holding the tablet opens the portable studio. Save & build sets the active project; right-click an available face to place a universal block. R rotates the design 45 degrees; P changes its alignment. G cycles placement preview modes. Ctrl+K while targeting an existing constructor opens its old parameter editor; Shift+K without tablet opens the voxel editor.
- Original 32x32 pixel-art item texture, graphite/teal/brass interface, searchable material list (registered block items, excluding architecture internals), six per-item persistent project slots. Switching projects saves the old slot; Save & build saves the selected slot. Material selection no longer requires an offhand item. Existing construction code import/export retained.
- Tablet preview caches target geometry, generated faces and neighbor outlines, invalidating them when local geometry or links change. The editor compacts its control rows on smaller GUI scales. Actual placement validates permissions, Creative mode, world bounds, collision and available space server-side. No intermediate placed constructor cube is necessary.
- Five new parametric families (stair, gutter, buttress, lattice, arch ring), now 18. Homogeneous straight runs preserve their original profile rather than rounded arms, including diagonal walls. Geometry remains voxel based. Existing legacy joins and old saved constructions retained.
- Creative only; no survival material economy, full smooth curves, persistent multi-block blueprint files, or native legacy/universal hybrid connections yet. In-game verification still required.

## 0.6.0 — Universal Architecture
- The existing constructor block is now a universal block. K opens Studio 2.0; Shift+K opens the original voxel editor. Creative mode only. Choose 13 parametric families, dimensions, 45-degree rotation, side/top/bottom alignment, style, and automatic links. The offhand block provides the surface texture. Three live orthographic views show actual generated geometry. Parameters, material, and glass color persist in NBT.
- Universal walls/borders, beams, rails and outline windows have neighbor-aware geometry, independently of legacy preset IDs. Cardinal and compatible diagonal links, corners, branches, shifted endpoints, variable beam sections, and coplanar window borders. Links update when neighboring universal blocks are edited or removed. Diagonal joins require both pieces to point along the diagonal. Existing legacy blocks still use their original connection algorithms; no legacy/universal hybrid joins or new stair-height links.
- Round/square/diamond columns, quarter-curved walls, domes, vaults, arches, roof and decorative profiles. All generated geometry is voxel-based, not mathematically smooth. Five glass colors; fully covered shared glass faces are omitted between same-color universal windows. Copy/paste a portable single-block parameter code via the clipboard; material is chosen separately. B selects two corners of a construction and V pastes its universal cells into empty space (Creative, maximum 8 cells per axis and 64 copied cells). Multi-cell clipboard is server-session-local; non-constructor blocks and entities are not copied. No saved inventory designs yet.
- R rotates a placed universal block with an empty hand in Creative. Original voxel editor and legacy building controls retained. Grid bounds, parameter serialization, mixed links, window seams and beam transitions tested in CI. In-game verification still required.
 
## 0.5.4 — Catalog Cleanup
- Twelve redundant or specialized forms are retired from creative tabs and stonecutting recipes: wall_screen, wall_half, brace_long, corner, display_plinth, garden_pedestal, floor_molding, picture_rail, arcade_crown, roof_cap, sill_deep, roof_terrace.
- 117 active forms across 36 materials (4212 catalog variants), 21 legacy forms retained. Existing registered IDs, models, loot and saved structures are preserved. Replacement forms are not exact geometric substitutes in every case; no automatic conversion of existing blocks.
- Catalog regression checks and existing packaged-resource recipe checks cover the retirement.

## 0.5.3 — Clean Junctions
- Merlon and open stair are hidden from creative tabs and recipes; old IDs remain registered.
- Diagonal wall, panel and border junctions use rotated, nonoverlapping hub-and-arm models instead of visible voxel steps. Collision remains a voxel approximation.
- Neighbor selection checks native direction, compatible width and height; isolated perpendicular neighbors cannot force a bend. R rotation schedules nearby diagonal refreshes. Existing placements may need a neighbor update.
- Straight and diagonal stone borders share a 6/16 width and 4/16 height. Diagonal border length follows its diagonal cell.
- Geometry regression tests cover junction area, nonoverlap, border width, and false bends. Mixed cardinal/diagonal junctions are not added; actual in-game rendering remains unverified.

## 0.5.2 — Direct Building
- All six old architecture tools are retired: no behavior, recipes or creative entries. Inert IDs and icons remain so old inventories load. Existing multipart structures retain geometry and drops; no further tool editing.
- R rotates the held architectural block preview clockwise, Shift+R reverses, Ctrl+R restores automatic orientation. With an empty main hand, R rotates a targeted placed architectural or aligned block on the server (reach, permissions and collision checked).
- P cycles automatic, center, north edge, east edge, south edge, west edge. Shift+P reverses; Ctrl+P resets. Alignment is horizontal and based on physical outline bounds; full-width shapes cannot move in that direction.
- Shifted forms use a single generic block entity that stores source ID, facing and alignment. The renderer and collision use the same offset; ordinary blocks retain native auto joins. Explicitly shifted blocks use isolated geometry, not adaptive corner/connection states. Automatic joins can still determine orientation for connected native forms. The preview and placement use the same plan. Constructor editor K and preview G retained.
- Old IDs and saved parts preserved. Existing tools no longer act; back up worlds. In-game verification still required.

## 0.5.1 — Diagonal Precision
- Separate roof inner/outer corner blocks are legacy: hidden in creative tabs and no recipes, registered for existing saves.
- Diagonal wall, panel and border never flatten into a cardinal line just because a side neighbor is present. Connect along diagonal cell offsets; click a straight diagonal's end to snap placement to its next diagonal cell when free. Shift disables positional snapping. Both client preview and placement use the same context.
- Straight diagonal preview uses a rotated wireframe matching the visual panel; actual Minecraft collision remains voxel-based. Junctions still use voxel geometry. A cardinally adjacent diagonal is not a straight diagonal continuation; use a diagonal offset or other forms.
- Constructor can be rotated with the architect hammer and painted with the material brush in Creative without opening the editor. Painting no longer rebuilds unchanged geometry. Outline-only preview for destructive conversions; more placement permission checks.
- Added deterministic diagonal direction and endpoint tests. Previous IDs preserved. In-game verification still required.

## 0.5.0 — Block Studio
- Universal Constructor Block (creative tab): place it, aim at it and press K. Edit a 16×16×16 grid by layer: left mouse adds, right mouse removes. Fill/clear, copy lower layer, rotate, mirror, undo and session copy/paste. Keep at least one voxel and Apply.
- Hold a source block in the offhand before opening the editor; with texture selection enabled its particle sprite is projected over the custom geometry. Material and geometry are stored independently in a block entity; no registered block per design. Existing blocks and items retained.
- The constructor is a Creative-mode editing tool. It uses a single texture (particle sprite), not the source block's behavior, per-face textures, tint or animation logic. It does not create reusable inventory blueprints or preserve the edited design when broken. Copy/paste is session-local. Geometry is voxel-based, not arbitrary smooth meshes.
- G cycles off / outline / textured-model placement preview for existing architectural blocks and chisels. Preview shows target block/part only; neighboring shapes may change after placement. Server remains authoritative.
- 18 additional preset forms. Straight railing variants preserve their own post style. Multipart targeting uses actual geometry first and supports exact placement against translated slots.
- Constructor meshing/collision tests, existing resource checks, and Java build in CI. In-game verification still required; back up worlds.

## 0.4.3
- Chisels with an empty offhand convert an existing architectural block into an editable miniature. With a block in the offhand they place a new part in an adjacent reserved slot, not inside the selected part. Shift + scaler also converts a regular architectural block to half size. Positioner/scaler operate on the resulting parts; failed moves display a message.
- Gutter corners and branches use a dedicated open-channel geometry. Roof placement respects the player's facing so perpendicular stepped roofs can form corners.
- Diagonal wall/panel/border links prioritize face-neighbour joins over incidental diagonal neighbours. Diagonal V and multi-arm junctions have dedicated geometry; isolated and straight diagonal panels stay smooth. Junctions use voxel approximations. Mixed diagonal/cardinal branches are not fully supported.
- Smooth roof panels removed from recipes and creative tabs; old IDs remain registered for existing saves.
- In-game testing still required. Back up saves before installing.

## 0.4.2
- Shared vanilla model parents and compact generated JSON. Material variants reference the same geometry; all registered block identifiers and tools retained.
- Four rectangular window styles contain clear glass, with coplanar horizontal/vertical joins. Shift-right-click with architect hammer switches between automatic outer outline and original individual frame/mullions. Standard window frame defaults to outline; cross/tall/triple default to original.
- Smooth roof panels reach the horizontal cell edges; 45-degree matching panels can meet on one-block elevation transitions. 22.5-degree slopes cannot repeat one-block elevation changes exactly. Curved/complex joins remain approximated; visual verification is required.
- Rotated model UVs use physical face dimensions with tiled long faces; extended rail faces split at tile boundaries. The texture pattern may restart at block boundaries.
- Legacy arch keystone omitted from creative tabs and recipes, but kept registered for existing saves. Existing blocks and items remain loadable.
- Back up worlds. No in-game testing performed.

## 0.4.0
- New architectural catalog entries and materials.
- Micro Chisel: right-click with an architectural block in the offhand for 1/8-scale parts; sneak-right-click for 1/16.
- Precision Positioner: right-click an existing part's face to move it by 1/16 block along the face normal; sneak to reverse.
- Precision Scaler: right-click an existing part to double its size; sneak to halve it. Size is bounded between 1/16 and one block, and occupied slots are rejected.
- Up to 24 nonoverlapping parts per cell. Existing NBT and block identifiers retained. Back up worlds before updating; client and server require matching versions. No in-game testing performed.

## 0.3.3: Spatial Connections
- 92 forms, 32 materials, 2944 registered architectural blocks.
- Spatial links for rails, beams, braces and diagonal panels: same-level cardinal joins, diagonal continuation, rises and descents of one block along an axis. Mixed materials and compatible members of the same spatial family connect.
- Beam vertical links and junctions, automatic refresh of diagonal and vertical neighbours using scheduled ticks.
- Smooth corner-to-corner diagonal visual panels with bounded UVs; collision remains voxel-based. Sloped rail/beam transitions use 1/16 voxel geometry; some rails extend up to 1.5 blocks in height. No arbitrary angles or automatic filling of empty cells.
- Bench endpoints near a corner align the backrest to its outside edge. New rail, beam, moulding, arcade and facade forms.
- Existing IDs retained; old connection states may require a neighbour update, hammer click or replacement. Back up worlds. In-game verification still required.

## 0.3.2: Seamless Lines
- 76 forms × 32 materials = 2432 architectural blocks.
- Single-neighbour and opposite-neighbour runs keep a straight full-length profile. True perpendicular junctions create corners. Frame hubs and bench outside backrests corrected.
- Diagonal walls/panels reach both diagonal corners with clipped voxel bands; matching diagonal neighbours guide placement. Cardinal neighbours produce straight or junction geometry. Diagonal wall surfaces are now stepped at 1/16-block resolution to avoid protrusion and corner gaps. Diagonal adjacency does not fill intermediate empty cells.
- New arch center, wide center, flat crown, Gothic center and springer, plus additional beams, rails, mouldings, furniture and bridge parts.
- Geometry regression tests in CI. Existing IDs retained. Refresh old blocks with the hammer or replace them. In-game verification still required.

## 0.3.1: Universal Connections
- 34 additional forms have generated join states across 32 materials. Frames, railings, lattice, benches, shelves, trim, beams and roofs update when matching neighboring forms are placed or removed.
- Tables suppress legs on shared edges; cabinets close side gaps. Full-width slabs already meet and keep their original silhouette.
- Roofs use stair-like inner/outer corners for perpendicular matching roof pieces. Smooth straight sections retain rotated panels, while automatically generated corners are voxel approximations.
- Exterior-only greedy meshing removes hidden/coplanar duplicate faces from box-based models, including older forms. Smooth panels use bounded UVs, no ambient occlusion and fitted dimensions.
- Join collision geometry is generated from the same shapes as the models. Existing IDs and miniature data remain supported; hammer or replace old blocks to refresh join states.
- Connections are same-shape (any material) for new profiles. Individual columns, arches, chairs and ornaments remain fixed; not every object should deform into an intersection. Multipart cells retain isolated miniature geometry. No in-game testing has been performed.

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
