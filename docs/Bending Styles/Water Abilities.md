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
| [[Ice Wall]] | **right click** while holding a [[Water Wall]] | Ice Wall book |
| [[Ice Spikes]] | **Z C X C** | Ice Spikes book |

If you changed the bending keys in Options > Controls: Z is bending key 1, X is key 2, C is key 3. The sequences are set in the code, in the ability classes under `ability/water/` (see [[Code Overview]]). Keep this table in sync when they change.

## Starter abilities
Every waterbender knows these from the start, no book needed.

| Ability             | Sequence | Chi                        | Pouch uses | Effect                                                                         |
| ------------------- | -------- | -------------------------- | ---------- | ------------------------------------------------------------------------------ |
| **[[Push & Pull]]** | 1, 2     | 15                         | 1          | A big wave about 15 blocks forward, 3 wide spreading to 5. Knocks mobs back, 1 heart of damage |
| **[[Water Whip]]**  | 1, 1, 2  | 20                         | 1          | Lashes the target in your crosshair, up to 12 blocks away, 2 hearts            |
| **[[Water Ball]]**  | 2, 3     | 15                         | 1          | A thrown ball of water, 1.5 hearts. Puts out fire and burning mobs             |
| **[[Water Wall]]**  | 3, 3, 1  | 30, then 5 per second held | 3          | A 3x3 wall of water you hold up by holding left click. Stops projectiles       |

## Book abilities
Each one is learned from its own [[Skill Books|skill book]].

| Ability | Sequence | Chi | Pouch uses | Effect |
|---|---|---|---|---|
| **[[Freeze]]** | 2, 1, 3, 1 | 40 | 3 | Aimed at water: the water within about 3 blocks turns to ice where it is (no source needed). Aimed at a mob: water flies from a source and encases it in ice for 3 seconds |
| **[[Ice Wall]]** | right click while holding a Water Wall | free | none | Freezes your Water Wall in place. It stays when you let go, blocks from both sides, is solid, breaks after 3 big hits, melts after 30 s. Right click again to call it back |
| **[[Ice Spikes]]** | 1, 3, 2, 3 | 35 | 2 | Shoots 3 ice shards, 2 hearts each |

Keys: 1, 2, 3 are the 3 bending keys (default Z, X, C, see [[Controls]]). Starter abilities have 2-3 keys. Book abilities have 4 keys, so the book's vague hint works (see [[Skill Books]]). The exception is [[Ice Wall]], which has no sequence: you right click to freeze your Water Wall.

All numbers are a starting point to tune later. The book abilities may change after testing. The numbers are the values at ability level 50; lower levels are weaker (see [[Ability Levels]]).

## More about water abilities
- [[Water Look]]: how bent water and ice look.
- [[Pulling Water]]: the first key pulls water to your hands, and every attack leaves from there.
- [[Water Failures]]: what happens when a water sequence goes wrong, including the spill wave.

## Later
- **Water Spout:** ride a column of water. A later book.
- **Ring attack (name not decided yet):** an attack made from the spill wave: the same ring of water spreading out from you, but a lot higher. It pushes people away and does a little damage. Unlike the spill, you do it on purpose and it doesn't hit you. Not decided yet: its name, sequence, chi cost, height, range, damage and push strength, and whether it is a starter or a book ability.
