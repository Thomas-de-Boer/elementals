# Push & Pull

A starter ability of [[Water Bending]]. Overview: [[Water Abilities]].

| Keys | Chi | Pouch uses | Learned from |
|---|---|---|---|
| 1, 2 (**Z X**) | 15 | 1 | known from the start |

## What it does
- A wave about **12 blocks** forward, along the ground in the direction you look. It is **3 wide** at you and **spreads to 5 wide** at the end (suggested). It hits everything inside that widening path.
- The wave moves forward at about 15 blocks per second. A mob is hit when the wave reaches it, so mobs further away are hit a little later.
- Knocks mobs back, 1 heart of damage.

## How it looks
- The water from the source comes to you first, then the attack starts from there (see [[Water Abilities#Shared look]]). The attack happens when the water arrives.
- A big wave of water cubes (see [[Water Rendering]]), as one solid body instead of particles (suggested values):
  - About **1.8 blocks high** at the crest, lower towards the back, with the crest leaning forward a little.
  - Rounded on the sides: it gets lower towards its edges instead of being cut off.
  - It follows the ground: it runs down slopes and steps instead of floating or cutting into the ground.
  - Spray flies off the crest while it runs, and it splashes down where it ends.

## Failures
- **Weak version:** a shorter wave.
- Other failures: see [[Water Abilities#Wrong sequences]].

## Open points
- All numbers are a starting point to tune.
- The wave's size and shape above are suggested; change them if they feel off. Look values: [[Water Rendering#Look settings]].
