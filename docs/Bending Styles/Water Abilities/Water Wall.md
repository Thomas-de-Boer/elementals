# Water Wall

A starter ability of [[Water Bending]]. Overview: [[Water Abilities]].

| Keys | Chi | Pouch uses | Learned from |
|---|---|---|---|
| 3, 3, 1 (**C C Z**) | 30 to raise, then 5 per second while held | 3 | known from the start |

## What it does
- A wall of water 3 wide and 3 high appears 2 blocks in front of you, facing the way you look. It only fills empty space (air, grass and so on), never replacing blocks.
- **You hold it up.** Fire it with left click as usual and keep the button held. The wall stays as long as you hold.
- It drops when:
  - you let go of left click,
  - you run out of chi (holding costs **5 chi per second**, and chi does **not regenerate while you hold** it),
  - you have held it for **10 seconds** (hard limit).
- When it drops, the water falls down, splashes and is gone. **No real water is left behind and nothing flows.**
- Arrows and other projectiles that fly into the wall are stopped.

## How it looks
- Built from small water cubes, an eighth of a block each (see [[Water Rendering]]).
- The top edge is wavy and keeps rippling, like a wave someone is holding up. The front and back ripple a little too.
- Dropping takes about half a second: the cubes fall to the ground and splash into loose cubes that disappear.

## Failures
- **Weak version:** a 2-high wall.
- Other failures: see [[Water Abilities#Wrong sequences]].

## Open points
- All numbers are a starting point to tune.
- The look values are in [[Water Rendering#Look settings]].
