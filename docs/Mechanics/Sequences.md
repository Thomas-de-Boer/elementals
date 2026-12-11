# Sequences

**Every ability's key sequence, in one place** (decided 2026-12-11). Change a sequence here and the mod is updated to match. How typing and firing work is in [[Controls]]; what a wrong sequence does is in [[Wrong Sequences]].

- **Max 4 keys** (decided 2026-12-11, was max 5): sequences should be easy. Most abilities have 2 or 3 keys; the biggest book abilities ([[Earth Armor]], [[Dancing Dragon]], [[Tornado]]) have 4.
- Z is bending key 1, X is key 2, C is key 3 (the defaults; you can change them in Options > Controls).
- **Unique per element** (decided 2026-12-11): no two abilities of the same element share a sequence. Different elements may share one (like **Z C**: [[Water Whip]] and [[Rock Throw]]), because only the abilities of your current style are checked. The [[Avatar]] picks the element with a wheel first.

## Water
| Ability     | Keys                                                    | Learned from         |
| ----------- | ------------------------------------------------------- | -------------------- |
| Push & Pull | **Z X**                                                 | known from the start |
| Water Whip  | **Z C**                                                 | known from the start |
| Water Ball  | **X C**                                                 | known from the start |
| Water Wall  | **C C Z**                                               | known from the start |
| Freeze      | **X Z C**                                               | Freeze book          |
| Ice Wall    | no sequence: **right click** while holding a Water Wall | Ice Wall book        |
| Ice Spikes  | **Z C X**                                               | Ice Spikes book      |

## Earth
| Ability      | Keys        | Learned from         |
| ------------ | ----------- | -------------------- |
| Rock Throw   | **Z C**     | known from the start |
| Shockwave    | **C X**     | known from the start |
| Earth Wall   | **C X C**   | known from the start |
| Earth Pillar | **X Z**     | known from the start |
| Earth Armor  | **X C Z Z** | Earth Armor book     |
| Earth Trap   | **Z X Z**   | Earth Trap book      |

## Fire
| Ability        | Keys        | Learned from         |
| -------------- | ----------- | -------------------- |
| Fire Blast     | **Z Z**     | known from the start |
| Fire Stream    | **X C C**   | known from the start |
| Fire Arc       | **C Z**     | known from the start |
| Fire Jet       | **Z X C**   | known from the start |
| Dancing Dragon | **C X C X** | Dancing Dragon book  |
| Fire Daggers   | **X C X**   | Fire Daggers book    |
| Fire Comet     | **Z Z C**   | Fire Comet book      |

## Air
| Ability        | Keys        | Learned from         |
| -------------- | ----------- | -------------------- |
| Air Blast      | **X Z**     | known from the start |
| Air Swipe      | **C Z**     | known from the start |
| Air Jump       | **X X**     | known from the start |
| Tornado        | **C X Z X** | Tornado book         |
| Air Suction    | **Z C Z**   | Air Suction book     |
| Tornado Shield | **C Z X**   | Tornado Shield book  |

## Free sequences
Still unused 2-key sequences, per element (the 3- and 4-key ones not in the tables are free too):
- Water: **Z Z**, **X Z**, **X X**, **C Z**, **C X**, **C C**
- Earth: **Z Z**, **Z X**, **X X**, **X C**, **C Z**, **C C**
- Fire: **Z X**, **Z C**, **X Z**, **X X**, **X C**, **C X**, **C C**
- Air: **Z Z**, **Z X**, **Z C**, **X C**, **C X**, **C C**

## In the code
The sequences are set in the ability classes under `ability/water/`, `ability/earth/`, `ability/fire/` and `ability/air/` (see [[Code Overview]]). Keep this note in sync when they change.
