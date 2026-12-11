# Push & Pull

A starter ability of [[Water Bending]]. Overview: [[Water Abilities]].

| Chi | Pouch uses | Learned from |
|---|---|---|
| 15 | 1 | known from the start |

## What it does
- A wave about **15 blocks** forward (at ability level 50; shorter at lower levels, see [[Ability Levels]]), along the ground in the direction you look. It is **3 wide** at you and **spreads to 5 wide** at the end (suggested). It hits everything inside that widening path.
- The wave moves forward at about 15 blocks per second. A mob is hit when the wave reaches it, so mobs further away are hit a little later.
- Knocks mobs back, **1.5 hearts** of damage (was 1, see [[Water Abilities#Water buff]]). The wave is about 1.3 times as fast, long and wide as the numbers above (suggested).
- **It flows down, not up** (suggested):
  - Going down slopes and steps is no problem.
  - **Every block up makes it a lot smaller** (it loses 60% of its size per block). A smaller wave hits and pushes less hard. Only climbing higher than it has already been costs: if it dips down and comes back up to the same height (like crossing block corners diagonally), that is free.
  - When it gets too low, that part of the wave **stops** and **splashes back** a little against the step, like the spill wave. Mobs past that point are not hit. So one block up is fine but weaker, two blocks up stops it.
- **Puddles:** it leaves a few **small puddles** behind in its trail (about 7, half a block to 1.5 blocks wide). They are **only for the look**: they don't slow anyone, and they are gone in **less than a second** (0.75 s).

## How it looks
- The water from the source comes to you first, then the attack starts from there (see [[Water Look]]). The attack happens when the water arrives.
- A real wave of water cubes (see [[Water Rendering]]), as one solid body instead of particles (suggested values):
  - **The arch at the front:** about **1.9 blocks high** at the crest, with the top curling forward over the front like a breaking wave.
  - **A long trail behind:** the body stretches out about **5.5 blocks** behind the crest, getting lower and thinner towards the back.
  - **The front is curved:** the middle runs ahead and the sides lag a little behind. The sides get lower towards the edges and are a bit ragged and foamy, not a clean cut.
  - It follows the ground, running down slopes and steps. **Going up a step** the water rises and shrinks **gradually**, like water running up a ledge: its surface is smoothed over about 1 block along and half a block sideways, so it never spikes up in places or gets cut away in strips (also diagonally over block corners). On top of the step it keeps most of its own thickness, smaller by the climb.
  - No spray on top. It splashes down where it ends.
- Puddles: thin, flat round pools of water cubes on the ground that shrink away at the end.

## Failures
- **Weak version:** a shorter wave.
- Other failures: see [[Water Failures]].

## Open points
- All numbers are a starting point to tune; the wave's size, shape, how much it shrinks going up and the puddles are suggested. Change them if they feel off. Look values: [[Water Rendering#Look settings]].
