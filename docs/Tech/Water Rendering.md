# Water Rendering

How bent water looks in the game. Applies to all [[Water Abilities]]. Ice comes later.

**Status:** decided, not built yet. Until it is built, the game still uses particles and water blocks.

## The look
- **Blocky, but close to the series.** Bent water is not particles and not full water blocks. It is built from small water cubes, a **quarter block** each (4 x 4 = 16 on one face of a block, 64 in a full block).
- The cubes use the **vanilla animated water texture**, see-through and tinted by the biome like normal water.
- **The texture connects across cubes.** Each cube face shows the part of the water texture that belongs at that spot in the world, and faces between two water cubes are not drawn. A group of cubes reads as one body of water with a blocky outline.
- All bent water sits on one shared world grid, so a stream, a wall and a ball that touch merge into one shape.
- Streams (pulling water, [[Water Whip]], [[Push & Pull]]) are **one solid, unbroken tube**.

## Look preview
- A 3D preview page was made to try the look before building it: an interactive page that shows the stream, the water ball, the held wall, the whip and the spill wave. It has sliders for cube size, how see-through the water is, wobble and stream thickness.
- The values chosen there become the values in the mod. Not decided yet.

## How it is built (plan)
- Client side, the water is drawn as a custom mesh each frame, using Fabric's `LevelRenderEvents.COLLECT_SUBMITS` and `submitCustomGeometry`.
- Short effects (the stream from a source, whip, push/pull, splashes, drips) are sent from the server to nearby players as one message each. The client plays the animation.
- Things that last (the water ball, the held [[Water Wall]], the spill wave) are entities, so players who come close later still see them.
- See [[Code Overview]] for where the code lives once it is built.
