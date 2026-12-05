# Water Rendering

How bent water and ice look in the game. Applies to all [[Water Abilities]].

**Status:** built (2026-11-29). Ice: the [[Ice Wall]] is built (2026-11-29); [[Freeze]] and [[Ice Spikes]] still use their old look.

## The look
- **Blocky, but close to the series.** Bent water is not particles and not full water blocks. It is built from small water cubes, an **eighth of a block** each (2 pixels; 8 x 8 = 64 on one face of a block, 512 in a full block).
- The cubes use the **vanilla animated water texture**, see-through and tinted by the biome like normal water.
- **The texture connects across cubes.** Each cube face shows the part of the water texture that belongs at that spot in the world, and faces between two water cubes are not drawn. A group of cubes reads as one body of water with a blocky outline.
- All bent water sits on one shared world grid, so a stream, a wall and a ball that touch merge into one shape.
- Streams (pulling water, [[Water Whip]], [[Push & Pull]]) are **one solid, unbroken tube**.
- **Ice** ([[Ice Wall]], ice chips) uses the same 1/8 cubes and the same grid, with the **vanilla ice texture**, connected across cubes the same way. No biome tint, no wobble, flat faces. A frozen wall keeps exactly the shape the water had at that moment (not snapped to blocks).

## Earth
Earth uses the same renderer and grid: see [[Earth Rendering]].

## Look preview
- A 3D preview page was made to try the look before building it: an interactive page that shows the stream, the water ball, the held wall, the whip and the spill wave. It has sliders for cube size, how see-through the water is, wobble and stream thickness.
- The values chosen there are in [[#Look settings]] below. Preview: https://claude.ai/artifact/SpunHcp4uiiTonpNQ1Rgrj (private to the owner).

## Look settings
Chosen in the look preview on 2026-11-29. Change them here, and the mod is updated to match. They live as constants in the code (see [[Code Overview]]).

There are two groups. **Bent water** is used by [[Water Whip]], [[Water Ball]], [[Water Wall]], [[Push & Pull]] and the spill wave. **Pull from source** is the water that comes from a source to your hand before each ability.

| Setting | Bent water | Pull from source |
|---|---|---|
| Cube size | 1/8 block | 1/8 block |
| See-through | 30% clear (alpha 0.7) | 30% clear (alpha 0.7) |
| Wobble | 1.0 (normal) | 1.0 (normal) |
| Thickness (tube radius) | 0.5 blocks (whip is 1 block wide) | 0.25 blocks (stream is half a block wide) |
| Texture connects across cubes | yes | yes |

| Ice | 15% clear (alpha 0.85, on top of the ice texture's own see-through parts); freezing spreads from the middle to the edges in 4 ticks | |

Other sizes, not set in the preview: the [[Water Ball]] has a radius of 0.4 blocks; the [[Water Wall]] is 1 block thick and its top ripples by up to 0.375 blocks.

## How it is built
- Client side, the water is drawn as a custom mesh each frame, using Fabric's `LevelRenderEvents.COLLECT_SUBMITS` and `submitCustomGeometry`.
- Short effects (the stream from a source, whip, push/pull, splashes, drips) are sent from the server to nearby players as one message each. The client plays the animation.
- Things that last (the water ball, the held [[Water Wall]], the spill wave) are entities, so players who come close later still see them.
- Each frame, all water cubes go on one grid, faces between two cubes are skipped, and cubes inside solid blocks are left out. The mesh uses the vanilla water sprite, the biome water color and the light at each block.
- When left click is let go after firing, the client sends `ReleaseFire`, which drops the held wall.
- **Timing:** chi is used on the click, but the attack waits for the water. The server sends the stream with its travel time (distance at 20 blocks per second, 3 to 10 ticks) and runs the attack when it arrives (`PendingCasts`). The look direction is read when the attack happens.
- **Bending point:** `WaterSource.bendingPoint` is a bit below the eyes, 0.7 in front and 0.25 to the right. Water gathers there and the whip and ball start there.
- **Following:** `PlayWaterFx` carries the bender's entity id and an anchor (`WaterFxAnchor`: none, bending point, wall). The client moves the stream's end and the whip's start to the bender's current bending point or wall middle every frame.
- **Wall against blocks:** only the part of the wall reachable from its middle without crossing a block is drawn (a flood fill over the wall's cells), so nothing comes out on the other side of a floor, ceiling or side block. Where it pushes into a block, the cut-off water spreads as a thin layer along that block's surface (up to 5 cells around, 1-2 cells thick). Water faces against solid blocks are not drawn, so they don't flicker with the block. Only drawn, no gameplay effect.
- **Holding:** the server remembers who is still holding left click since firing (set on `FireAbility`, cleared on `ReleaseFire` or leaving). A wall raised after the water arrives only stays while that holds.
- **Wall pose:** the wall is held 2.5 blocks in front of the owner's eyes, facing them. Its axes come from the owner's view (side is always level, up tilts). The server updates it every tick for blocking projectiles; clients work it out from the owner's smooth view every frame, and freeze it when the wall drops. The shape is a rounded panel (a superellipse) that runs 0.4 past the 3-block mark.
- **Shared wall shape:** the wall's shape (`WallShape`, common code) is used by the client to draw it and, for a frozen wall, by both sides for its collision, so the solid ice is exactly what you see.
- **Ice Wall states:** the wall entity is held, frozen, returning, dropping or shattering (synced). When it freezes, the server stores its pose (middle, forward, up, as floats) and the game tick, so every client draws the same frozen shape with the ripples of that moment.
- **Solid ice:** a mixin on `Entity.collide` adds the frozen wall's cells (merged into one box per column) to what moving entities bump into, on both client and server. Next to ice the step-up height is 0.3 blocks (not 0.6), so the staircase of small cubes on a steep wall can't be climbed. Projectiles are left out: the wall stops them itself (and counts the hit).
- **Melting:** a frozen wall melts in its own state (2 seconds): each cube gets a turn from the top and edges inwards, is water for a moment, then gone; some drip. Melting Freeze blocks: the server melts them at staggered times (edges first), shows the block-breaking cracks for 2 seconds before, then sends a `MELT` effect: a chunk of ice cubes shrinking over a second on top of the water block, with drips.
- **Cracks:** each hit is stored as a spot on the wall (up to 6); cells around it on the hit side are left out, and a few loose ice cubes fly off (`ICE_CHIPS` effect).
- **Right click:** with your own wall up and the Ice Wall learned, right click sends `ToggleIce` instead of using an item. Holding left click while it flies back sends `CatchWall`.
- **Where the water comes from:** one route. The first typed key (`SequenceInput.press`) calls `WaterAbility.pullToHands`: a stream from the source to the bending point, and a `HeldWaterEntity` (a wobbling blob at the bending point, bigger with the bender level) that follows the bender. On fire, `WaterAbility` takes it and the attack starts at the bending point; without held water (fired in the same tick, or `/elementals cast`) the stream comes first. On a burn the held water drops and splashes. The bucket's stream starts at the hand holding it; the pouch's at the hip (`WaterSource.pouchPosition`), where `PouchRenderer` draws the worn pouch for every player (synced flag `WaterPouch.SHOWN`).
- **Freeze:** the held water is thrown at the target as a stream; on a mob an `ENCASE` effect draws solid ice around its legs while it is frozen, melting from the top at the end; on water the surface there freezes.
- **Push & Pull flow:** `SurgeFlow` splits the wave into lanes 0.25 blocks apart and steps each one forward over the terrain (down freely, 60% smaller per block up, stopped below 0.3 or 3 blocks up). Server (hits, puddles) and client (drawing, splash-back where a lane stops) work it out from the same blocks. The puddles are `WaterPuddleEntity`s, drawn as flat pools of water cubes.
- **Spill flow:** `SpillFlow` sends 192 rays out from the start in 1/4-block steps, up to 15 blocks. Each step drops to the floor below (up to 4 blocks); a solid block at the water level stops the ray and makes a bounce (splash up and back). A drop of a block or more makes a fall (a curtain pouring over the edge, then a splash where it lands). Each step gets an arrival time: 3.5 blocks per second on the flat near the start, slower further out, faster after going down. The wave gets lower further out. Server and client each work it out from the same blocks.
- See [[Code Overview]] for the files.

## Performance
All bending cubes (water, ice, earth, air, fire) are built again every frame on the render thread, so their cost grows with how many cubes are on screen (1 block = 512 cubes). Open F3 to see the cost at the bottom left (`VoxelStats`): cubes per kind, faces drawn, the time to build them (smoothed, and the peak of the last second), live fire billows and flames, and light blocks changed per second.
- **Merged faces:** the visible faces of cubes that lie in one block's side, face the same way and have the same tag are drawn as a few bigger quads (each block side is an 8 by 8 grid kept as the bits of a long and cut into rectangles). The texture runs across the block and light and tint are per block, so it looks the same. A full block side is 1 quad instead of 64.
- **Earth is solid:** earth is drawn with a solid render type, not the see-through one. See-through faces are sorted by distance every frame, which was more than half the frame time with many walls. Each earth cube is tagged with its block (one cube set, one texture per tag), so faces between cubes of different blocks are left out. Before, those hidden faces inside every wall were drawn.
- **Earth shapes are meshed by column:** walls, pillars and traps are columns of cubes. Their faces are worked out from the column heights (`meshColumns`): a side shows where the next column is lower or missing, a top or bottom only at the ends of a column. Each cube's material is picked once per shape (`shapeData`). Once risen (and not crumbling), a shape's faces are stored and drawn again every frame (`ShapeMesh`). They are worked out again only when its shape or materials change, or every 2 seconds or so (at most 2 shapes per frame). Shapes out of view are left out.
- **One set per material:** fire's flame colours share one cube set (smoke and steam another, the heat shimmer a third), and air's fade steps share one, each cube tagged with its colour (`WaterVoxels.view`). The faces between neighbouring cubes are left out even when their colours differ. Before, each colour was its own set, so nearly every fire cube drew all 6 faces. The first cube added to a cell keeps it.
- **Billows:** `billowShell` leaves out cells that can't be on the surface before doing the roll and lump math.
- **Stored shapes live on the graphics card:** a risen shape's faces are sent to the card once, when they are worked out (`GpuShapes`), and drawn from there every frame with a moved camera transform, in the game's solid render pass right after its own solid things (`LevelRendererShapesMixin`, hooked after `PreparedFrame.executeSolid` in `LevelRenderer.executeSolid`). Replaced buffers are freed 4 frames later. With 42 standing walls: 350 to about 1100 FPS. Off with `-Delementals.noGpuShapes=true` (or the `ELEMENTALS_NO_GPU_SHAPES` environment variable): then they are sent every frame as before. This uses the game's own GPU calls, so it is the part most likely to need fixing on a Minecraft update.
- **Frozen walls are stored:** once the ice of a frozen wall has spread to its corners, its cubes are worked out once (`FrozenIce`) and added again every frame, until it is hit. A frozen wall went from 4 ms a frame to 0.5. Rocks were measured at 0.3 ms for 16 and are left as they are.
- **Wall shape on a flat array:** `WallShape.squished` (the held wall every frame, the ice wall's collision on both sides) does its flood fill on a flat array over the panel's box instead of hash sets: 3 ms to 2 ms a frame for a held wall.
- **Less detail far away (`VoxelLod`):** loose bits (flames, billows, wisps, drops, earth pieces) spawn fewer the farther from the camera they start: all of them within 24 blocks, down to 30% at 64. Billows farther than 24 blocks are built from 2 by 2 by 2 blocks of cubes (8 times less to work out, and their faces merge).
- **Budgets:** loose billows are drawn nearest first. Once 2 ms of a frame are spent on them, or 40,000 cubes are on screen, the rest are left out of that frame (they keep moving). Entity shapes are built first and never left out. However many benders fight at once, one frame can't take much longer than that.
- **Fire light:** every light block placed or removed makes the game light the area again and rebuild nearby chunk meshes. `FireLight` keeps a light that is within a block of where it's wanted, has at most 16 spots, and changes at most 8 blocks per tick.
- **Collisions:** a standing earth shape gives its collision as a few merged boxes (neighbouring columns with the same bottom and top joined into rectangles, `EarthShapeEntity.standingBoxes`), worked out once, instead of one box per column on every call. With 80 cows among 42 walls the walls' share of the server tick went from 14% to 8%.
- **Memory:** meshes come from a pool reused every frame. Solid blocks, light and biome tints are looked up once per frame for all sets.
- **Measuring:** `ELEMENTALS_TEST=perf ./gradlew runClientGameTest` runs the scenarios in `PerfTests` (42 earth walls raised one by one and at once; a held fire stream; 8 fire benders around you, near and 40 blocks away; dancing dragons; tornadoes; air blasts; water balls; push and pull waves; thrown rocks). It prints `[perf] SUMMARY` lines with the frame rate, the worst frame and the most cubes and faces in a frame. `PERF_ONLY=walls,fire` runs only some. Add `ELEMENTALS_JFR=1` for a Java Flight Recorder profile in `build/perf.jfr` (`jfr print --events jdk.ExecutionSample build/perf.jfr`).
