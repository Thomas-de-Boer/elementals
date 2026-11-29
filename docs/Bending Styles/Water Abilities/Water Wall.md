# Water Wall

A starter ability of [[Water Bending]]. Overview: [[Water Abilities]].

| Keys | Chi | Pouch uses | Learned from |
|---|---|---|---|
| 3, 3, 1 (**C C Z**) | 30 to raise, then 5 per second while held | 3 | known from the start |

## What it does
- The water flies straight from its source to where the wall rises. The wall appears when the water arrives.
- A wall of water 3 wide and 3 high, **2.5 blocks in front of your eyes**, facing you. It only fills empty space (air, grass and so on), never replacing blocks.
- **It follows where you look:** it turns left and right and tilts up and down with your view, also while you walk. Look down to hold it in front of your feet, or up to hold it above you.
- Pushed into the ground, the wall doesn't vanish into the blocks: that water spreads out as a thin puddle over the ground, wider the deeper you push it.
- **You hold it up.** Fire it with left click as usual and keep the button held. The wall stays as long as you hold.
- If you let go before the water has arrived, the wall rises and falls right away.
- It drops when:
  - you let go of left click,
  - you run out of chi (holding costs **5 chi per second**, and chi does **not regenerate while you hold** it),
  - you have held it for **10 seconds** (hard limit).
- When it drops, the water falls down, splashes and is gone. **No real water is left behind and nothing flows.**
- Arrows and other projectiles that fly into the wall are stopped.

## How it looks
- Built from small water cubes, an eighth of a block each (see [[Water Rendering]]).
- The edges are soft and rounded: the water runs about 0.4 blocks past the 3-block mark and thins out, so there are no hard cut-offs. The edges keep rippling, like a wave someone is holding up. The front and back ripple a little too.
- Dropping takes about half a second: the wall stops following you, the cubes fall to the ground and splash into loose cubes that disappear.

## Failures
- **Weak version:** a 2-high wall.
- Other failures: see [[Water Abilities#Wrong sequences]].

## Open points
- All numbers are a starting point to tune.
- The look values are in [[Water Rendering#Look settings]].
