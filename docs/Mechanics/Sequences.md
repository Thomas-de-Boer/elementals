# Sequences

**Every ability's key sequence, in one place** (decided 2026-12-11). Change a sequence here and the mod is updated to match. How typing and firing work is in [[Controls]]; what a wrong sequence does is in [[Wrong Sequences]].

- **Max 3 keys** (decided 2026-12-11, was max 5): sequences should be easy. Starter abilities have 2 or 3 keys, book abilities 3.
- Z is bending key 1, X is key 2, C is key 3 (the defaults; you can change them in Options > Controls).
- **No two abilities share a sequence**, also not across elements.
- The new book sequences (2026-12-11) are suggested: the old 4-key sequence cut to 3 keys, changed where it clashed with another one. The starter sequences didn't change.

## Water
| Ability | Keys | Learned from |
|---|---|---|
| Push & Pull | **Z X** | known from the start |
| Water Whip | **Z Z X** | known from the start |
| Water Ball | **X C** | known from the start |
| Water Wall | **C C Z** | known from the start |
| Freeze | **X Z C** | Freeze book (was X Z C Z) |
| Ice Wall | no sequence: **right click** while holding a Water Wall | Ice Wall book |
| Ice Spikes | **Z C X** | Ice Spikes book (was Z C X C) |

## Earth
| Ability | Keys | Learned from |
|---|---|---|
| Rock Throw | **Z C** | known from the start |
| Shockwave | **C X** | known from the start |
| Earth Wall | **C C X** | known from the start |
| Earth Pillar | **X X Z** | known from the start |
| Earth Armor | **X C Z** | Earth Armor book (was X X C Z) |
| Earth Trap | **Z X Z** | Earth Trap book (was Z X Z C) |

## Fire
| Ability | Keys | Learned from |
|---|---|---|
| Fire Blast | **Z Z** | known from the start |
| Fire Stream | **X C C** | known from the start |
| Fire Arc | **C Z C** | known from the start |
| Fire Jet | **Z X C** | known from the start |
| Dancing Dragon | **C X C** | Dancing Dragon book (was C Z C X) |
| Fire Daggers | **X C X** | Fire Daggers book (was X C X Z) |
| Fire Comet | **Z Z C** | Fire Comet book (was Z Z C X) |

## Air
| Ability | Keys | Learned from |
|---|---|---|
| Air Blast | **X Z** | known from the start |
| Air Swipe | **C Z** | known from the start |
| Air Jump | **X X C** | known from the start |
| Tornado | **C X Z** | Tornado book (was C X Z X) |
| Air Suction | **Z C Z** | Air Suction book (was Z C Z X) |
| Tornado Shield | **C Z X** | Tornado Shield book (was C Z X Z) |

## Free sequences
Still unused, for new abilities: **X X**, **C C** and the 3-key ones not in the tables above.

## In the code
The sequences are set in the ability classes under `ability/water/`, `ability/earth/`, `ability/fire/` and `ability/air/` (see [[Code Overview]]). Keep this note in sync when they change.
