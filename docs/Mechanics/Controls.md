# Controls

Key sequences. **There is no ability wheel** (changed 2026-12-04): you can always use any ability you know, as long as you type its sequence correctly. The sequence itself decides which ability it is. Only the [[Avatar]] has a wheel, to pick one of the 4 elements (decided 2026-12-11).

## 1. Type the sequence
- Type the sequence of moves for the ability you want. There is no need to choose the ability first.
- The sequences use **3 custom bending keys**, only used for bending. Defaults: **Z, X, C**. You can change them in the Controls settings.
- **Speed doesn't matter:** only the order counts.
- **Length:** stronger abilities have longer sequences, but they stay easy: **max 4 keys** (changed 2026-12-11, was 5). All sequences are in one table: [[Sequences]]. They are only unique inside one element.
- You can type up to 4 keys, even when the ability needs fewer. Extra keys make the sequence wrong. The HUD doesn't show how long the sequence should be, so you can't spot a typo by the length.
- This makes it take a lot more skill to actually do something.
- **Waterbenders:** the first key also pulls water from a source to your hands, whatever you type (see [[Pulling Water]]).

## 2. Fire it
- **Left click** fires the typed sequence. This is when the server checks it and the [[Chi]] is used.
- **Which ability:** the server compares what you typed with the sequences of the abilities you **know** in your current style. An exact match is that ability, done right.
- While a sequence is typed, left click only fires: it doesn't hit or mine, also not when holding the button. After firing, mining stays off until you let go of the button. With nothing typed, left click works as normal.
- So you can have an ability ready and fire it at the right moment.
- **Held abilities** (the [[Water Wall]]): keep holding left click after firing to keep the ability going. Letting go ends it.
- **Right click with a wall:** while you have a [[Water Wall]] up (held or frozen) and know [[Ice Wall]], right click freezes it or calls it back. It doesn't place blocks or use items then. Otherwise right click works as normal.

## Burning the sequence
A typed sequence that hasn't been fired yet is lost ("burned") when:
- **15 seconds** pass without a new key press (the HUD shows a countdown)
- you open any screen: Escape, inventory, chests, chat and so on
- you die

Burning costs no chi.

**Taking damage doesn't burn it** (decided 2026-12-11): getting hit keeps your typed sequence.

## Doing it right or wrong
If you do the sequence correctly, you always do the thing you want to do. If you do it wrong, something can go wrong: see [[Wrong Sequences]] (which ability goes wrong, and the chances).

Related: [[Chi]], [[Progression]]

## How it works in game
- **HUD:** the typed keys and the countdown show to the right of the hotbar. It doesn't show which ability you are typing.
- **Server side:** every key press goes to the server, which keeps the sequence, the 15-second timer and the burns, so this works the same in multiplayer.
- **Not enough chi when firing:** nothing happens and no chi is used.
