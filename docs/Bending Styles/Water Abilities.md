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

## Shared look
**Status:** built (see [[Water Rendering]]), including the held [[Water Wall]] and the spill wave.

- All bent water is built from small water cubes, an eighth of a block each. The cubes use the vanilla water texture, which runs across the cubes so it reads as one body of water. See [[Water Rendering]].
- **Pulling water from a source:** before each ability, the water flies from its source (the water block, the bucket in your hand, or the pouch on your hip) as **one solid, unbroken tube** of water cubes.
  - **The water comes to your hands on the first key** and you hold it until you fire, see [[#Where the water comes from]]. If you fire before it arrived, the attack waits for it (at most about half a second).
- **The water sticks to you:** while it is on its way, the stream's end and the gathered water move with you (or with your wall). The whip starts from you too, also when you move.
- **Below your view:** water gathers at a point a bit below your eyes and in front of you, slightly to the right (the *bending point*). The whip and the ball start there, so they don't block your view.
- **Splashes** are loose water cubes that fall and disappear.
- **Ice:** the [[Ice Wall]] is drawn as ice cubes on the same grid (see [[Water Rendering]]). [[Freeze]] and [[Ice Spikes]] keep their current look for now.

## Where the water comes from
**One rule, always the same** (decided 2026-12-04): the water comes to your hands, and every attack leaves from your hands. There are no other routes (no "straight from the source", no circling ring): many ways to hold and fire water would make it impossible to control.
- **The first key pulls the water.** As soon as you type the first key of any sequence (right or wrong, so it tells you nothing), the water flies from the source to your hands and **floats there** as a wobbling blob of water cubes at the bending point (see [[#Shared look]]). There is no wheel, so the mod doesn't know yet which ability it will be (see [[Controls]]).
  - Pulling costs **no chi**. The pouch or bucket is only used up when you fire.
  - No water nearby: nothing comes. Firing then says "No water nearby" and uses no chi.
- **You hold it** while you type, and it follows your hands. If the sequence burns (see [[Controls#Burning the sequence]]) or you die, the water drops and splashes.
- **Fire: the attack leaves from your hands**, out of the held water (if you fire before it arrived, the attack waits for the rest of its flight):
  - [[Water Whip]]: the whip stretches out of the blob.
  - [[Water Ball]]: the blob itself flies off.
  - [[Ice Spikes]]: the blob freezes and splits into the shards.
  - [[Push & Pull]]: the blob slams down at your feet and becomes the wave.
  - [[Water Wall]]: the blob streams forward and rises into the wall.
  - [[Freeze]]: the blob is thrown at what you aim (a mob, or water) and freezes there.
  - Failed sequences: come out of the blob too.
- **Your level** (your **bender level**, see [[Ability Levels#Your bender level]], because the ability isn't known while you type) makes the held water **bigger** and pulls it in **faster** (suggested: the blob from about 0.25 blocks in radius at level 1 to 0.5 at level 50, and the pull from 0.8x to 1.4x the speed). How strong the attack is still comes from that ability's own level.
- **Not decided yet:** at a high level the water could also swirl around your arms. Directly on the arms looks bad, too far away looks bad too, so this needs trying out first. See [[Open Questions]].

## Wrong sequences
The [[Controls#Doing it wrong|failure outcomes]] for water abilities:
- **Backfire:** the effect hits you: 1 heart of damage and a splash. A Freeze backfire freezes you instead.
- **Miss:** a harmless splash.
- **Random direction:** the ability fires off in the random direction.
- **Element spills:** a **wave of water cubes** spreads out from you along the ground.
  - It moves at about **3.5 blocks per second** on flat ground and reaches up to **15 blocks** away, then falls apart. Going downhill it speeds up, so it is not a perfect circle.
  - It gets **thinner as it spreads**: about half a block high near you, much lower far out, with a wavy top.
  - It follows the ground: it **flows down** slopes and steps, but **never up**.
  - **Going down a step:** the water pours over the edge as a short falling curtain and splashes where it lands.
  - **Hitting a block** (a step up or a wall): that part of the wave stops and **splashes up and back** against the block as loose cubes.
  - Where it gets stuck it just splashes and disappears: **no puddles** are left behind.
  - Everyone touching the cubes is slowed (**Slowness II**), but only while they touch them. **You can be caught too.**
  - Nothing else happens, and no water blocks are placed.
  - All numbers are a starting point to tune.
- **Weak version:** half the effect (half damage, a shorter wave, a 2-high wall).
- **Fizzle:** a few drops (water cubes) fall from your hand.

Pouch uses are taken whenever chi is used.

## Later
- **Water Spout:** ride a column of water. A later book.
- **Ring attack (name not decided yet):** an attack made from the spill wave: the same ring of water spreading out from you, but a lot higher. It pushes people away and does a little damage. Unlike the spill, you do it on purpose and it doesn't hit you. Not decided yet: its name, sequence, chi cost, height, range, damage and push strength, and whether it is a starter or a book ability.
