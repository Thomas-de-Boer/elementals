# Water Wall

A starter ability of [[Water Bending]]. Overview: [[Water Abilities]].

| Keys | Chi | Pouch uses | Learned from |
|---|---|---|---|
| 3, 3, 1 (**C C Z**) | 30 to raise, then 5 per second while held | 3 | known from the start |

## What it does
- The water flies straight from its source to where the wall rises. The wall appears when the water arrives.
- A wall of water 3 wide and 3 high, **2.5 blocks in front of your eyes**, facing you. When a block is closer than that, the wall comes closer and presses flat against it. It only fills empty space (air, grass and so on), never replacing blocks.
- **It follows where you look:** it turns left and right and tilts up and down with your view, also while you walk. Look down to hold it in front of your feet, or up to hold it above you.
- **It squishes against blocks:** where the wall hits a block (the ground, a ceiling, or a block at the side), it is cut off there and nothing comes out on the other side. The water that would be inside the block spreads out as a thin layer along that block's surface: a puddle on the ground, hanging under a ceiling, or against a block at the side. The deeper you push it, the wider it spreads.
- **You hold it up.** Fire it with left click as usual and keep the button held. The wall stays as long as you hold.
- If you let go before the water has arrived, the wall rises and falls right away.
- It drops when:
  - you let go of left click,
  - you run out of chi (holding costs **5 chi per second**, and chi does **not regenerate while you hold** it),
  - you have held it for **10 seconds** (hard limit).
- When it drops, the water falls down, splashes and is gone. **No real water is left behind and nothing flows.**
- **Freezing:** with the [[Ice Wall]] book, right click while holding it to turn it to ice. It then stays where it is, even when you let go. Right click again to call it back. See [[Ice Wall]].
- **One wall per player:** raising a new Water Wall melts your ice wall if it still stands.
- **Level:** shares one level with the [[Ice Wall]] (see [[Ability Levels]]).
- **It is one-sided.** Attacks coming at the front (from outside) are blocked; attacks from behind it, yours or a teammate's, go through.
- What it stops from the front, per attack:
  - **Arrows and other thrown things:** stopped.
  - **Water attacks** ([[Water Ball]], [[Water Whip]], [[Freeze]]): stopped. The whip and Freeze end at the wall.
  - **Hard attacks** ([[Ice Spikes]] shards, a [[Rock Throw]]): break through, but do **half damage**.
  - [[Shockwave]] runs through the ground and isn't stopped (see [[Earth Abilities#Earth and walls]]).
  - Air attacks are stopped, but air can go around the wall (see [[Air Abilities#Air and walls]]).
  - Each attack of fire gets the same choice (stopped, or through with less damage) when they are added.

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
