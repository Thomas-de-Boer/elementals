# Earth Look

How bent earth looks and feels, for all [[Earth Abilities]]. The technical side is in [[Earth Rendering]].

**Status:** the remake is built (2026-12-04). It replaced the first look: walls and pillars looked like blocks with bits sticking out, the armor was just a few cubes around you, and the trap, Rock Throw and Shockwave didn't feel like earth. The remake redid the **look and the feel**; the abilities themselves stayed.

## Basics
- **Pieces of rock, not particles.** Earth is drawn with small cubes on the same 1/8-block grid as water (see [[Water Look]]), but solid (not see-through), with the **textures of the ground it came from**. The voxel look stays, for earth and for all other elements.
- **The terrain doesn't change** (see [[Earth Bending#Bent earth]]).
- **Timing:** like water, chi is used on the click and the attack happens when the pieces arrive (about 20 blocks per second, 0.15 to 0.5 seconds).

## Shapes
- **Rounded, with a strong base.** Earth shapes are a little rounded (not too round) and **wider at the bottom than at the top**: a strong base, a lighter top. No single cubes sticking out.

## Materials
- **Gather from a wider area.** The pieces come from the ground **1 to 7 blocks around the spot where the earth is bent** (for example around the spot where the wall rises), not from one block.
- **Mixed materials.** Each shape takes its textures from the **actual blocks it gathers from**, mixed, not one pure texture. There is also **some stone** in it.
- **Layers like the ground.** A shape looks like a slice cut out of the ground: the surface material (grass, dirt) on top and on the outside, **stone deeper down and at the base**. **The stone is ripped up from below:** benders don't just scrape the surface, they tear rock up from under it. The mod looks a few blocks below the gathering spots for the real stone there (stone, deepslate, granite and so on); plain stone if none is found. Pieces burst up through cracks in the ground.
- **A bit of grass on top.** In a grassy area, the top of a wall or a thrown rock shows a little grass, so the top isn't all dirt.

## Weight
Earth should feel heavy:
- **Camera shake** on big casts (wall, pillar, shockwave), for you and the people nearby.
- **Dust clouds** at the base when something rises or lands.
- **Rise and settle:** shapes shoot up fast, overshoot a little and settle with a thud, instead of sliding up evenly.
- **Heavy sounds:** deep rumbles and thuds instead of the normal block sounds.

## Per ability
- **[[Earth Armor]]:** much bigger and more impressive than a few cubes around you. Heavy plates on your body; from level 25 to 30 in the ability, a growing chance that a few rocks also circle you; always from 30.
- **[[Earth Trap]]:** a **cone of rock around the feet and ankles**, like in the series.
- **[[Rock Throw]]:** when you click, a boulder **pops up out of the ground** in front of you and is thrown right after (a quick pop-and-punch). It gets **bigger at higher levels**.
- **[[Shockwave]]:** a **rolling ridge**: a bump of earth rolls through the ground in the cone, like a wave under the ground.

## Suggested details (2026-12-04)
Numbers and choices filled in for the remake, all **suggested**: change them if they feel off.
- **Materials:** the ground is sampled at about 24 spots 1 to 7 blocks around the bending spot. The most common surface block is the main material, the second most common is mixed in (about 30%). Grass counts as dirt on the sides; if at least a third of the spots are grass, the top of a wall, pillar or rock is **grass on top** (with the biome's grass colour). Stone is looked for 2 to 8 blocks below those spots (the most common stone type there, plain stone if none).
- **Layers:** the lowest **35% of a shape is stone** (a ragged line, not straight), and about **15% stone patches** in the dirt above it. About **20% of the stone is cobblestone** (cobbled deepslate in deepslate), sprinkled in. **Grass only on the upper part** of a shape: never on the stone part, also not where a sloping side ends low.
- **Shapes:**
  - [[Earth Wall]]: 3.4 blocks wide and 1.5 thick at the base, 2.7 wide and 0.7 thick at the top, with rounded top corners.
  - [[Earth Pillar]]: **4 blocks high**, 1.5 blocks across at the base, 1 across at the top, rounded top edge.
  - The surface can be a cube lower in wide patches (2 by 2 cubes or more), never a single cube sticking out.
- **Gathering:** 6 bursts of pieces from ground spots 1 to 7 blocks around the bending spot. Each spot cracks (the block-breaking cracks, half a second) as the pieces burst up through it.
- **Rise and settle:** up in **0.2 s**, overshooting by **10%** of the height, then settling back over another 0.2 s, with the thud when it settles.
- **Dust:** a ring of dust and block bits around the base when it settles, and where a rock or the ridge lands.
- **Camera shake:** the wall and the Shockwave strong, the pillar medium, a Rock Throw pop light. It reaches people within **16 blocks**, weaker further away. Lasts about half a second.
- **Sounds:** a deep crunch when it starts rising, a heavy ground slam when it settles.
- **[[Rock Throw]]:** the boulder pops up out of the ground **2 blocks in front of you** (cracks and dust there), rises to chest height in **0.25 s**, then flies where you aim. Radius **0.45 blocks at level 1 to 0.85 at level 50** (made bigger 2026-12-04: about 0.9 to 1.7 blocks across), growing **fast at the first levels** and slower later (the same curve as the ability strength, see [[Ability Levels]]: about 0.6 at level 10, 0.76 at level 25). Grass on top in grassy areas, stone underneath.
- **[[Shockwave]]:** the ridge is about **0.9 blocks high and 1 block wide**, lower towards the end of its range and towards the sides of the cone. It is made of the ground it passes through (grass on top on grass), and kicks up a few pieces at its crest.
- **[[Earth Armor]]:** a **real armor model** on the player (like vanilla armor), so it moves exactly with the body: heavy, chunky rock plates, clearly thicker than vanilla armor: a chest plate and a back plate with a belt, shoulder pads, forearm guards and shin guards. No helmet. **One rock texture** (grey stone plates with cracks), not the ground's materials. **Circling rocks:** 3 rocks, about 0.3 blocks across, circling at waist height 1.2 blocks out, once every 3 seconds.
- **[[Earth Trap]]:** a cone of rock about **0.65 blocks high**: 0.55 blocks out from the mob's sides at the ground, closing to just around its legs at the top.
