# Water Abilities

The abilities of [[Water Bending]]. Every ability needs a water source (see [[Water Bending#Water sources]]).

## Cheat sheet: the correct sequences
With the default keys. Type the keys in this order, then **left click** to fire (see [[Controls]]).

| Ability | Keys | Learned from |
|---|---|---|
| Push & Pull | **Z X** | known from the start |
| Water Whip | **Z Z X** | known from the start |
| Water Ball | **X C** | known from the start |
| Water Wall | **C C Z** | known from the start |
| Freeze | **X Z C Z** | Freeze book |
| Ice Wall | **C Z C X** | Ice Wall book |
| Ice Spikes | **Z C X C** | Ice Spikes book |

If you changed the bending keys in Options > Controls: Z is bending key 1, X is key 2, C is key 3. The sequences are set in the code, in the ability classes under `ability/water/` (see [[Code Overview]]). Keep this table in sync when they change.

## Starter abilities
Every waterbender knows these from the start, no book needed.

| Ability | Sequence | Chi | Pouch uses | Effect |
|---|---|---|---|---|
| **Push & Pull** | 1, 2 | 15 | 1 | A wave 3 wide and about 6 blocks forward. Knocks mobs back, 1 heart of damage |
| **Water Whip** | 1, 1, 2 | 20 | 1 | Lashes the target in your crosshair, up to 8 blocks away, 2 hearts |
| **Water Ball** | 2, 3 | 15 | 1 | A thrown ball of water, 1.5 hearts. Puts out fire and burning mobs |
| **Water Wall** | 3, 3, 1 | 30 | 3 | A 3x3 wall of bent water in front of you that stops projectiles |

## Book abilities
Each one is learned from its own [[Skill Books|skill book]].

| Ability | Sequence | Chi | Pouch uses | Effect |
|---|---|---|---|---|
| **Freeze** | 2, 1, 3, 1 | 40 | 3 | Aimed at water: the water within about 3 blocks turns to ice. Aimed at a mob: it freezes in place for 3 seconds |
| **Ice Wall** | 3, 1, 3, 2 | 50 | 5 | A wall of ice, 3 wide and 3 high |
| **Ice Spikes** | 1, 3, 2, 3 | 35 | 2 | Shoots 3 ice shards, 2 hearts each |

Keys: 1, 2, 3 are the 3 bending keys (default Z, X, C, see [[Controls]]). Starter abilities have 2-3 keys. Book abilities have 4 keys, so the book's vague hint works (see [[Skill Books]]).

All numbers are a starting point to tune later. The book abilities may change after testing.

## How they work in game
- **Push & Pull:** the wave goes along the ground in the direction you look.
- **Water Whip and Freeze** hit the first mob in your crosshair (Freeze reaches 10 blocks).
- **Water Ball and Ice Spikes** are thrown projectiles. The ice shards spread a little.
- **Water Wall and Ice Wall** appear 2 blocks in front of you, facing the way you look. They only fill empty space (air, grass and so on), never replacing blocks. The water wall is bent water, so it flows down and goes away after about 3 seconds (see [[Water Bending#Bent water and ice]]). Arrows and other projectiles that fly into bent water are stopped.
- **Freeze on water** freezes only the top layer, so nothing gets trapped under the ice.
- **Freeze on a mob** slows it so much it can't move, for 3 seconds.
- The water flies from its source (the water block, or your hand for a bucket or pouch) to you, as particles.

## Wrong sequences
The [[Controls#Doing it wrong|failure outcomes]] for water abilities:
- **Backfire:** the effect hits you: 1 heart of damage and a splash. A Freeze backfire freezes you instead.
- **Miss:** a harmless splash.
- **Random direction:** the ability fires off in the random direction.
- **Element spills:** bent water appears around you (it goes away again, see [[Water Bending#Bent water and ice]]).
- **Weak version:** half the effect (half damage, a shorter wave, a 2-high wall).
- **Fizzle:** a few drops of water fall from your hand.

Pouch uses are taken whenever chi is used.

## Later
- **Water Spout:** ride a column of water. A later book.
