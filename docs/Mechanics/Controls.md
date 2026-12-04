# Controls

Key sequences. **There is no ability wheel** (changed 2026-12-04): you can always use any ability you know, as long as you type its sequence correctly. The sequence itself decides which ability it is.

## 1. Type the sequence
- Type the sequence of moves for the ability you want. There is no need to choose the ability first.
- The sequences use **3 custom bending keys**, only used for bending. Defaults: **Z, X, C**. You can change them in the Controls settings.
- **Speed doesn't matter:** only the order counts.
- **Length:** stronger abilities have longer sequences, but not too long: max 5 keys.
- You can type up to 5 keys, even when the ability needs fewer. Extra keys make the sequence wrong. The HUD doesn't show how long the sequence should be, so you can't spot a typo by the length.
- This makes it take a lot more skill to actually do something.
- **Waterbenders:** the first key also pulls water from a source to your hands, whatever you type (see [[Water Abilities#Where the water comes from]]).

## 2. Fire it
- **Left click** fires the typed sequence. This is when the server checks it and the [[Chi]] is used.
- **Which ability:** the server compares what you typed with the sequences of the abilities you **know** in your current style. An exact match is that ability, done right.
- While a sequence is typed, left click only fires: it doesn't hit or mine, also not when holding the button. After firing, mining stays off until you let go of the button. With nothing typed, left click works as normal.
- So you can have an ability ready and fire it at the right moment.
- **Held abilities** (the [[Water Wall]] and [[Tunnel]]): keep holding left click after firing to keep the ability going. Letting go ends it.
- **Right click with a wall:** while you have a [[Water Wall]] up (held or frozen) and know [[Ice Wall]], right click freezes it or calls it back. It doesn't place blocks or use items then. Otherwise right click works as normal.

## Burning the sequence
A typed sequence that hasn't been fired yet is lost ("burned") when:
- **15 seconds** pass without a new key press (the HUD shows a countdown)
- you open any screen: Escape, inventory, chests, chat and so on
- you take damage
- you die

Burning costs no chi.

## Doing it right
If you do the sequence correctly, you always do the thing you want to do.

## Doing it wrong
If you do the sequence wrong, something can go wrong.

**Which ability goes wrong:** when what you typed matches none of the abilities you know, it counts as a wrong try of the **closest** ability: the one whose sequence is most like what you typed (the fewest keys different; a random pick on a tie). A typo on [[Water Whip]] gives a failed Water Whip.

**Abilities you haven't learned:** typing the correct sequence of an ability you don't know yet (from a book you didn't read) counts as a wrong sequence, like any other.

The chances are always the same (they do not change with level):

| Outcome                                                                                                                                                         | Chance |
| --------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------ |
| **Backfire:** you hit yourself                                                                                                                                  | 20%    |
| **Miss:** you completely miss                                                                                                                                   | 10%    |
| **Random direction:** the ability fires off in a random direction, possibly hitting friends or blocks                                                           | 10%    |
| **Element spills:** the element goes wild around you: water floods the ground, fire sets the area on fire, earth pops up under you, a gust knocks things around | 10%    |
| **Fizzle:** nothing happens, but you still lose the [[Chi]]                                                                                                     | 10%    |
| **Weak version:** the ability works, but much weaker than normal                                                                                                | 10%    |
| **Nothing happens** (no chi used)                                                                                                                               | 30%    |

These chances are a starting point to tune later.

Related: [[Chi]], [[Progression]]

## How it works in game
- **HUD:** the typed keys and the countdown show to the right of the hotbar. It doesn't show which ability you are typing.
- **Server side:** every key press goes to the server, which keeps the sequence, the 15-second timer and the burns, so this works the same in multiplayer.
- **Not enough chi when firing:** nothing happens and no chi is used.
