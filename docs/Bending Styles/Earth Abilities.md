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
- **Pieces of rock, not particles.** Earth is drawn with small cubes on the same 1/8-block grid as water (see [[Water Rendering]]), but solid (not see-through) and with the **texture of the block they came from**: stone looks like stone, dirt like dirt, gravel like gravel.
- **Scraped off the ground:** when you bend, a few small chunks fly up from the earth blocks around you and gather into the attack. **The terrain doesn't change** (see [[Earth Bending#Bent earth]]).
- **Timing:** like water, chi is used on the click and the attack happens when the pieces arrive (about 20 blocks per second, 0.15 to 0.5 seconds).
- Rocks and walls are blocky but rough: the edges are a little uneven, not perfect boxes.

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
