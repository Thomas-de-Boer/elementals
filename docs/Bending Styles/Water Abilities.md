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
  - **The attack waits for the water.** Chi is used when you click, but the attack happens when the water arrives: quicker for a close source, at most about half a second. Where you look when it arrives is where it goes.
  - **Via you or straight from the source:** depends on your level in the ability, see [[#Where the water comes from]].
  - **Straight to the attack:** for the [[Water Wall]] the water flies straight to where the wall rises.
  - Failed sequences that use chi (backfire, miss, spill, weak, random direction) also wait for the water, which comes to you.
- **The water sticks to you:** while it is on its way, the stream's end and the gathered water move with you (or with your wall). The whip starts from you too, also when you move.
- **Below your view:** water gathers at a point a bit below your eyes and in front of you, slightly to the right (the *bending point*). The whip and the ball start there, so they don't block your view.
- **Splashes** are loose water cubes that fall and disappear.
- **Ice:** the [[Ice Wall]] is drawn as ice cubes on the same grid (see [[Water Rendering]]). [[Freeze]] and [[Ice Spikes]] keep their current look for now.

## Where the water comes from
It depends on your **bender level** (see [[Ability Levels#Your bender level]]). Not the level of one ability: there is no wheel, so while you type, the mod doesn't know yet which ability it is (see [[Controls]]).
- **Below level 25: 50/50 each cast.**
  - **Via you:** the water comes from the source to you, then the attack starts from you (as described above).
  - **Straight from the source:** the water rises out of the source in a short spout, and the attack starts right there. The [[Water Whip]] lashes from the source, so it can come in from the side. The [[Water Ball]] and the [[Ice Spikes]] shards fly from the source to what you aim at.
- **Level 25 to 30: a growing chance that the water circles you** (0% at 25, 100% at 30, suggested); otherwise the 50/50 above.
- **From level 30: it always circles you.**
  - **As soon as you type the first key** of the sequence, you pull the water from the source and it starts **circling around your waist**, ready to attack. This happens whether the sequence is right or wrong, so it doesn't tell you anything.
  - **The ring grows with that ability's level** (suggested): at level 30 one ring about **1.1 blocks** from you at your waist. It gets wider and thicker up to level 50: **3 blocks** away and about twice as thick. From level 40 a **second ring** fades in. The two rings are tilted the opposite way (about 20°) so they **cross each other** on two sides. At level 50 it is a full double ring, 3 blocks away, a little higher (about 1.3 blocks up) so it doesn't touch the ground.
  - **It moves on its own:** the rings don't follow where you look. They slowly **turn around you and twist** (the tilt rocks back and forth a little), also the single ring. They only follow your position.
  - **Into the ring** (suggested): the water from the source flies to the **nearest point of the ring**, not to you, and **spools into the ring** from there: the ring grows out of that point until it is full (about 0.35 s), the second ring filling from where the rings cross. It is the reverse of unspooling. The rings start turning once full.
  - **From the ring into the attack** (suggested, about 0.35 s): when you fire, the rings stop turning and the attack comes out of the **point of the ring closest to where you look** (the attack really starts there, not at you). The ring **opens at that point and unspools into the attack**: the water runs along the ring into it, the far end of the ring getting shorter until **all the water of the whole ring** is used up. With two rings, the second ring first runs into the nearest crossing point and from there along the first ring into the attack.
    - [[Water Whip]], [[Water Ball]] and the failures: the attack starts at that ring point, fed by the ring.
    - [[Ice Spikes]]: the same, and the water freezes into ice where it leaves the ring.
    - [[Water Wall]]: the ring unspools into the stream that flies from the ring to the wall.
    - [[Push & Pull]]: the ring doesn't unspool; the whole ring **drops down in front of you and spreads into the wave**.
    - [[Freeze]]: it doesn't use the circling water; if there is some, it just **drops and splashes**.
  - If the sequence burns (see [[Controls#Burning the sequence]]), or you die, the circling water falls down and splashes.
  - The pouch or bucket is still only used when you fire.
- **Always the same:** [[Push & Pull]] always comes via you (the wave starts at your feet). The [[Water Wall]] always goes straight to the wall (or from the circling water to the wall).
- This goes for all water abilities, also [[Ice Spikes]]. [[Freeze]] is the exception: on water it freezes where you aim without picking water up (circling water drops and splashes), and on a mob the water flies straight from the source to the mob, or from the circling water if there is any (see [[Freeze]]). Failed sequences come to you as before, or from the circling water if there is any.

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
