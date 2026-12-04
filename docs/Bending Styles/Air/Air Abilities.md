# Air Abilities

The abilities of [[Air Bending]]. Air needs no source: it is everywhere. The only rule is that you **can't bend underwater** (see [[Air Bending#Where air works]]). Each ability has its own note with the details.

**Numbers:** the chi costs, damage, sizes and times below are **suggested starting values** (2026-12-04). Change them here if they feel off when playing, and the mod is updated to match.

## Cheat sheet: the correct sequences
With the default keys. Type the keys in this order, then **left click** to fire (see [[Controls]]). None are the same as the water or earth sequences.

| Ability | Keys | Learned from |
|---|---|---|
| [[Air Blast]] | **X Z** | known from the start |
| [[Air Swipe]] | **C Z** | known from the start |
| [[Air Jump]] | **X X C** | known from the start |
| [[Tornado]] | **C X Z X** | Tornado book |
| [[Air Suction]] | **Z C Z X** | Air Suction book |
| [[Tornado Shield]] | **C Z X Z** | Tornado Shield book |

Z is bending key 1, X is key 2, C is key 3. The sequences are set in the code, in the ability classes under `ability/air/` (see [[Code Overview]]). Keep this table in sync when they change.

## Starter abilities
Every airbender knows these from the start, no book needed.

| Ability | Sequence | Chi | Effect |
|---|---|---|---|
| **[[Air Blast]]** | 2, 1 | 15 | A fast gust at the crosshair (10 to 16 blocks): 1 heart and a strong knockback |
| **[[Air Swipe]]** | 3, 1 | 20 | A slicing arc, 90 degrees and 3.5 to 6 blocks: 1.5 hearts to every mob in it |
| **[[Air Jump]]** | 2, 2, 3 | 20 | Leap up and forward (4 up and 5 forward at level 1, 10 up and 9 forward at level 50), no fall damage on that landing |

## Book abilities
Each one is learned from its own [[Skill Books|skill book]].

| Ability | Sequence | Chi | Effect |
|---|---|---|---|
| **[[Tornado]]** | 3, 2, 1, 2 | 40 | A tornado that follows your crosshair (no holding), picks up mobs, spins them and flings them out: 1 heart. 6 seconds and 4 high at level 1, 12 seconds and 4 times as big at level 50 |
| **[[Air Suction]]** | 1, 3, 1, 2 | 25 | Pulls the mob or item in your crosshair (15 to 23 blocks) to you, taking about 1.5 seconds from its furthest reach |
| **[[Tornado Shield]]** | 3, 1, 2, 1 | 35, then 5 per second held | A tornado around you while you hold left click: at most 8 seconds at level 1, 20 at level 50; twice as big at level 50. Projectiles and mobs spin up to the top and are flung out |

## Growing with level
Decided 2026-12-04: **everything grows with the ability level** (see [[Ability Levels]]), fast at the first levels and slower later (the same curve as the strength). The numbers in the tables are level 1 to level 50. Damage and push grow from about 37% to 100%; ranges and sizes as written per ability.

## Shared look
**Remake (decided 2026-12-04):** the first look was underwhelming ("everything just looks kinda meh", earth looks better). The redo is **bigger and brighter**:
- **More wisps, longer trails, brighter and less see-through** than the first version. The tornadoes stay **fairly see-through**.
- **Impact bursts:** a visible burst of dense air (a ring or puff) where an attack hits.
- **Dust and leaves:** where air passes low over the ground it kicks up bits of that ground (dust, grass, leaves).
- Each ability's own look is in its note.

The first version (still the base):
- **Voxel wisps.** Air is drawn with small cubes on the same 1/8-block grid as water and earth (see [[Water Rendering]]), but **faint, pale and see-through**, in streaks and spirals, and they **fade out quickly**.
- **Nothing at your hands while typing.** Unlike water, nothing shows when you type the first key. The attack comes out of your hands when you click.

## Wrong sequences
The [[Wrong Sequences|failure outcomes]] for air abilities (suggested, the same idea as water and earth):
- **Backfire:** the gust hits you: **1 heart** and a knockback.
- **Miss:** a harmless puff of wisps.
- **Random direction:** the ability fires off in a random direction.
- **Element spills:** a **gust ring**: air bursts out from you, everyone nearby is knocked back, and **you are knocked up and off your feet too**.
- **Fizzle:** a few wisps drift from your hands. Chi is used.
- **Weak version:** half the effect.

## Air and walls
How the walls ([[Water Wall]], [[Ice Wall]], [[Earth Wall]]) treat air attacks:
- **Walls stop air going through them, but air can go around or over them.**
- [[Air Blast]] and [[Air Suction]] go in a straight line, so a wall in the way stops them.
- [[Air Swipe]]: the part of the arc that hits the wall stops, the rest goes on past its sides.
- [[Tornado]]: it can't pass through a wall, but goes **over or around** it.
