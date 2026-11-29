# Water Abilities

The abilities of [[Water Bending]]. Every ability needs a water source (see [[Water Bending#Water sources]]). Each ability has its own note with the details: what it does, how it looks and its open points.

## Cheat sheet: the correct sequences
With the default keys. Type the keys in this order, then **left click** to fire (see [[Controls]]).

| Ability | Keys | Learned from |
|---|---|---|
| [[Push & Pull]] | **Z X** | known from the start |
| [[Water Whip]] | **Z Z X** | known from the start |
| [[Water Ball]] | **X C** | known from the start |
| [[Water Wall]] | **C C Z** | known from the start |
| [[Freeze]] | **X Z C Z** | Freeze book |
| [[Ice Wall]] | **C Z C X** | Ice Wall book |
| [[Ice Spikes]] | **Z C X C** | Ice Spikes book |

If you changed the bending keys in Options > Controls: Z is bending key 1, X is key 2, C is key 3. The sequences are set in the code, in the ability classes under `ability/water/` (see [[Code Overview]]). Keep this table in sync when they change.

## Starter abilities
Every waterbender knows these from the start, no book needed.

| Ability | Sequence | Chi | Pouch uses | Effect |
|---|---|---|---|---|
| **[[Push & Pull]]** | 1, 2 | 15 | 1 | A wave 3 wide and about 6 blocks forward. Knocks mobs back, 1 heart of damage |
| **[[Water Whip]]** | 1, 1, 2 | 20 | 1 | Lashes the target in your crosshair, up to 8 blocks away, 2 hearts |
| **[[Water Ball]]** | 2, 3 | 15 | 1 | A thrown ball of water, 1.5 hearts. Puts out fire and burning mobs |
| **[[Water Wall]]** | 3, 3, 1 | 30, then 5 per second held | 3 | A 3x3 wall of water you hold up by holding left click. Stops projectiles |

## Book abilities
Each one is learned from its own [[Skill Books|skill book]].

| Ability | Sequence | Chi | Pouch uses | Effect |
|---|---|---|---|---|
| **[[Freeze]]** | 2, 1, 3, 1 | 40 | 3 | Aimed at water: the water within about 3 blocks turns to ice. Aimed at a mob: it freezes in place for 3 seconds |
| **[[Ice Wall]]** | 3, 1, 3, 2 | 50 | 5 | A wall of ice, 3 wide and 3 high |
| **[[Ice Spikes]]** | 1, 3, 2, 3 | 35 | 2 | Shoots 3 ice shards, 2 hearts each |

Keys: 1, 2, 3 are the 3 bending keys (default Z, X, C, see [[Controls]]). Starter abilities have 2-3 keys. Book abilities have 4 keys, so the book's vague hint works (see [[Skill Books]]).

All numbers are a starting point to tune later. The book abilities may change after testing.

## Shared look
**Status:** decided, not built yet (see [[Water Rendering]]). This also goes for the held [[Water Wall]] and the spill wave.

- All bent water is built from small water cubes, an eighth of a block each. The cubes use the vanilla water texture, which runs across the cubes so it reads as one body of water. See [[Water Rendering]].
- **Pulling water from a source:** before each ability, the water comes from its source (the water block, or your hand for a bucket or pouch) to you as **one solid, unbroken tube** of water cubes, and gathers at your hand.
- **Splashes** are loose water cubes that fall and disappear.
- **Ice** ([[Freeze]], [[Ice Wall]], [[Ice Spikes]]) keeps its current look for now. It gets its new look after the water look is done.

## Wrong sequences
The [[Controls#Doing it wrong|failure outcomes]] for water abilities:
- **Backfire:** the effect hits you: 1 heart of damage and a splash. A Freeze backfire freezes you instead.
- **Miss:** a harmless splash.
- **Random direction:** the ability fires off in the random direction.
- **Element spills:** a **wave of water cubes** spreads out from you along the ground.
  - It moves at about **3.5 blocks per second**, up to **5 blocks** away, then falls apart.
  - It is about half a block high, with a wavy top.
  - Everyone touching the cubes is slowed (**Slowness II**), but only while they touch them. **You can be caught too.**
  - Nothing else happens, and no water blocks are placed.
  - All numbers are a starting point to tune.
- **Weak version:** half the effect (half damage, a shorter wave, a 2-high wall).
- **Fizzle:** a few drops (water cubes) fall from your hand.

Pouch uses are taken whenever chi is used.

## Later
- **Water Spout:** ride a column of water. A later book.
