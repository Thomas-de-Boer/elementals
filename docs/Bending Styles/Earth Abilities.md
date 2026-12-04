# Earth Abilities

The abilities of [[Earth Bending]]. Every ability needs earth blocks close by (see [[Earth Bending#Earth blocks]]). Each ability has its own note with the details.

**Numbers:** the chi costs, damage, sizes and times below are **suggested starting values** (2026-11-29). Change them here if they feel off when playing, and the mod is updated to match.

## Cheat sheet: the correct sequences
With the default keys. Type the keys in this order, then **left click** to fire (see [[Controls]]). None are the same as the water sequences.

| Ability | Keys | Learned from |
|---|---|---|
| [[Rock Throw]] | **Z C** | known from the start |
| [[Earth Wall]] | **C C X** | known from the start |
| [[Earth Pillar]] | **X X Z** | known from the start |
| [[Shockwave]] | **C X** | known from the start |
| [[Earth Armor]] | **X X C Z** | Earth Armor book |
| [[Earth Trap]] | **Z X Z C** | Earth Trap book |
| [[Tunnel]] | **C X Z X** | Tunnel book |

Z is bending key 1, X is key 2, C is key 3. The sequences are set in the code, in the ability classes under `ability/earth/` (see [[Code Overview]]). Keep this table in sync when they change.

## Starter abilities
Every earthbender knows these from the start, no book needed.

| Ability | Sequence | Chi | Effect |
|---|---|---|---|
| **[[Rock Throw]]** | 1, 3 | 15 | Lift a chunk of rock and throw it at the crosshair: 3 hearts |
| **[[Earth Wall]]** | 3, 3, 2 | 30 | A wall of rock 3 wide and 3 high rises from the ground, stays 8 seconds, then crumbles |
| **[[Earth Pillar]]** | 2, 2, 1 | 25 | A 3-high column shoots up under a mob (thrown up, fall damage) or under you (you stand on top) |
| **[[Shockwave]]** | 3, 2 | 20 | Stomp: rock bursts forward in a cone, 8 blocks, 1.5 hearts and a knockback |

## Book abilities
Each one is learned from its own [[Skill Books|skill book]].

| Ability | Sequence | Chi | Effect |
|---|---|---|---|
| **[[Earth Armor]]** | 2, 2, 3, 1 | 40 | Rock covers you for 30 seconds: +8 armor, 15% slower |
| **[[Earth Trap]]** | 1, 2, 1, 3 | 35 | Rock grabs a mob's feet: it can't move for 4 seconds |
| **[[Tunnel]]** | 3, 2, 1, 2 | 30, then 3 per second held | Hold left click to dig through earth; it closes again 3 blocks behind you |

## Shared look
**Remake:** built (2026-12-04), see [[Earth Abilities#Remake]]: it replaces the points below where they differ (the first version).

- **Pieces of rock, not particles.** Earth is drawn with small cubes on the same 1/8-block grid as water (see [[Water Rendering]]), but solid (not see-through) and with the **texture of the block they came from**: stone looks like stone, dirt like dirt, gravel like gravel.
- **Scraped off the ground:** when you bend, a few small chunks fly up from the earth blocks around you and gather into the attack. **The terrain doesn't change** (see [[Earth Bending#Bent earth]]).
- **Timing:** like water, chi is used on the click and the attack happens when the pieces arrive (about 20 blocks per second, 0.15 to 0.5 seconds).
- Rocks and walls are blocky but rough: the edges are a little uneven, not perfect boxes.

## Remake
The first version looks wrong: walls and pillars look like blocks with bits sticking out, the armor is just a few cubes around you, and the trap, Rock Throw and Shockwave don't feel like earth. The remake redoes the **look and the feel** of all 7 abilities. The abilities themselves stay.

- **Keep the voxels.** The small-cube look stays, for earth and for all other elements.
- **Rounded, with a strong base.** Earth shapes are a little rounded (not too round) and **wider at the bottom than at the top**: a strong base, a lighter top. No single cubes sticking out.
- **Gather from a wider area.** The pieces come from the ground **1 to 7 blocks around the spot where the earth is bent** (for example around the spot where the wall rises), not from one block.
- **Mixed materials.** Each shape takes its textures from the **actual blocks it gathers from**, mixed, not one pure texture. There should also be **some stone** in it.
- **Layers like the ground.** A shape looks like a slice cut out of the ground: the surface material (grass, dirt) on top and on the outside, **stone deeper down and at the base**. **The stone is ripped up from below:** benders don't just scrape the surface, they tear rock up from under it. The mod looks a few blocks below the gathering spots for the real stone there (stone, deepslate, granite and so on); plain stone if none is found. Pieces burst up through cracks in the ground.
- **A bit of grass on top.** In a grassy area, the top of a wall or a thrown rock shows a little grass, so the top isn't all dirt.
- **[[Earth Armor]]:** much bigger and more impressive than a few cubes around you. Heavy plates on your body; from level 25 to 30 in the ability, a growing chance that a few rocks also circle you; always from 30.
- **[[Earth Trap]]:** a **cone of rock around the feet and ankles**, like in the series.
- **[[Rock Throw]]:** when you click, a boulder **pops up out of the ground** in front of you and is thrown right after (a quick pop-and-punch). It gets **bigger at higher levels**.
- **[[Shockwave]]:** a **rolling ridge**: a bump of earth rolls through the ground in the cone, like a wave under the ground.
- **[[Tunnel]]:** looking up opens more blocks upwards than forwards, so you can always dig your way out of a hole. Voxel pieces fall from the earth in front of you while you dig. and the hole should be bigger (3 wide and 3 high, see below)
- **Weight.** Earth should feel heavy:
  - **Camera shake** on big casts (wall, pillar, shockwave), for you and the people nearby.
  - **Dust clouds** at the base when something rises or lands.
  - **Rise and settle:** shapes shoot up fast, overshoot a little and settle with a thud, instead of sliding up evenly.
  - **Heavy sounds:** deep rumbles and thuds instead of the normal block sounds.

### Remake: suggested details (2026-12-04)
Numbers and choices filled in for the remake, all **suggested**: change them if they feel off.
- **Materials:** the ground is sampled at about 24 spots 1 to 7 blocks around the bending spot. The most common surface block is the main material, the second most common is mixed in (about 30%). Grass counts as dirt on the sides; if at least a third of the spots are grass, the top of a wall, pillar or rock is **grass on top** (with the biome's grass colour). Stone is looked for 2 to 8 blocks below those spots (the most common stone type there, plain stone if none).
- **Layers:** the lowest **35% of a shape is stone** (a ragged line, not straight), and about **15% stone patches** in the dirt above it.
- **Shapes:**
  - [[Earth Wall]]: 3.4 blocks wide and 1.5 thick at the base, 2.7 wide and 0.7 thick at the top, with rounded top corners.
  - [[Earth Pillar]]: 1.5 blocks across at the base, 1 across at the top, rounded top edge.
  - The surface can be a cube lower in wide patches (2 by 2 cubes or more), never a single cube sticking out.
- **Gathering:** 6 bursts of pieces from ground spots 1 to 7 blocks around the bending spot. Each spot cracks (the block-breaking cracks, half a second) as the pieces burst up through it.
- **Rise and settle:** up in **0.2 s**, overshooting by **10%** of the height, then settling back over another 0.2 s, with the thud when it settles.
- **Dust:** a ring of dust and block bits around the base when it settles, and where a rock or the ridge lands.
- **Camera shake:** the wall and the Shockwave strong, the pillar medium, a Rock Throw pop light. It reaches people within **16 blocks**, weaker further away. Lasts about half a second.
- **Sounds:** a deep crunch when it starts rising, a heavy ground slam when it settles.
- **[[Rock Throw]]:** the boulder pops up out of the ground **2 blocks in front of you** (cracks and dust there), rises to chest height in **0.25 s**, then flies where you aim. Radius **0.3 blocks at level 1 to 0.55 at level 50**. Grass on top in grassy areas, stone underneath.
- **[[Shockwave]]:** the ridge is about **0.9 blocks high and 1 block wide**, lower towards the end of its range and towards the sides of the cone. It is made of the ground it passes through (grass on top on grass), and kicks up a few pieces at its crest.
- **[[Earth Armor]]:** plates 2 to 3 cubes thick: a chest plate and a back plate, shoulder pads, forearm guards and shin guards, moving with your arms and legs. Mostly stone, with the surface material mixed in. **Circling rocks:** 3 rocks, about 0.3 blocks across, circling at waist height 1.2 blocks out, once every 3 seconds.
- **[[Earth Trap]]:** a cone of rock about **0.65 blocks high**: 0.55 blocks out from the mob's sides at the ground, closing to just around its legs at the top.
- **[[Tunnel]]:** the hole is **3 wide and 3 high** (the first version only opened 1 wide and 2 high), up to 2 blocks ahead; **looking up (more than 30°) it reaches 3 blocks**, so the way up opens further than the way forward. Every few ticks while digging, pieces fall off the earth in front of you.

## Wrong sequences
The [[Controls#Doing it wrong|failure outcomes]] for earth abilities (suggested, the same idea as water):
- **Backfire:** a chunk of rock hits you: **1 heart**.
- **Miss:** the pieces fly up and fall back down in front of you. Nothing happens.
- **Random direction:** the ability fires off in a random direction.
- **Element spills:** a **rubble burst**: loose rock pieces burst up around you (4 blocks) and fall down. Everyone in it takes **1 heart**, **you too**.
- **Fizzle:** a bit of dust and a few pieces fall at your feet. Chi is used.
- **Weak version:** half the effect (half damage, a 2-high wall or pillar, half the time).

## Earth and walls
How the walls treat earth attacks (suggested):
- **[[Water Wall]]:** [[Rock Throw]] is hard, so it **breaks through at half damage**, like an ice shard.
- **[[Ice Wall]]:** a [[Rock Throw]] is a **big hit** (1 of the 3 hits it takes).
- **[[Earth Wall]]:** stops everything from both sides, like the Ice Wall.
- **[[Shockwave]]** runs through the ground: walls don't stop it.
- [[Earth Pillar]] and [[Earth Trap]] need to see their target: a wall in the way blocks the aim.
