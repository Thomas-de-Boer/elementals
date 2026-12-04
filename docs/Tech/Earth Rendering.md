# Earth Rendering

How bent earth is drawn in the game. The look itself is in [[Earth Look]]. Earth shares its renderer and grid with water (see [[Water Rendering]]).

- [[Earth Abilities]] use the same renderer and grid as water: one set of cubes per block type, drawn with that block's texture (its particle texture, so grass shows as dirt), not see-through, without tint.
- Rocks, walls, pillars, traps and armor plates are entities; flying pieces, bursts and the shockwave rows are short effects (`PlayEarthFx`).
- Walls, pillars and traps are columns of cubes worked out the same way on server and client, so the drawn rock is exactly what is solid.
- See [[Code Overview]] for the files.
