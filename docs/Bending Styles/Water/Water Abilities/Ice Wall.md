# Ice Wall

A book ability of [[Water Bending]], learned from the Ice Wall [[Skill Books|skill book]]. Overview: [[Water Abilities]].

| Keys | Chi | Pouch uses | Learned from |
|---|---|---|---|
| no sequence: **right click** while you have a [[Water Wall]] | free | none (uses the Water Wall's water) | Ice Wall book |

## What it does
You don't cast it on its own: you freeze your [[Water Wall]].
- **Freeze:** while holding a Water Wall, **right click**. The water turns to ice right where it is.
- **It stays put:** the ice wall doesn't follow you. You can **let go of left click** and fire other abilities while it stands.
- **Free:** it costs no chi while frozen, and your chi refills again.
- **Melts after 30 seconds** if you don't call it back (see How it looks: it melts away over 2 seconds).
- **Call it back:** **right click again**. The ice melts (faster than when it melts on its own) and the water flies to you bit by bit, building the wall up again in front of you.
  - If you are **holding left click** when it arrives, you hold it again as a normal Water Wall (with its chi drain and 10-second limit).
  - If not, it drops.
- **One wall per player:** casting Water Wall while your ice wall still stands melts the ice wall.
- Without the Ice Wall book, right click does nothing to your Water Wall.
- **Level:** shares one level with the [[Water Wall]] (see [[Ability Levels]]).

## Blocking
- Ice blocks attacks from **both sides**, also yours and your teammates' (unlike the one-sided Water Wall).
- **Solid:** players and mobs can't walk through it, you included. You can step onto the thin ice on the ground and walk up gentle slopes, but you can't climb a steep ice wall.
- **It cracks:**
  - A **big attack** (an ice shard, a [[Rock Throw]]) counts as **1 hit**.
  - A **small attack** (an arrow, a water ball, the whip, Freeze) counts as **1/3 of a hit**.
  - **Fire melts it fast:** every fire hit counts as a big hit; a [[Fire Stream]] one big hit per second (see [[Fire Abilities#Fire and walls]]).
  - At **3 hits** it breaks: it shatters into falling ice cubes and attacks go through again.
  - Every hit chips some cubes out where it hit, and throws off a few ice cubes.
- **Repair:** call it back (turn it to water) and freeze it again. The cracks are gone.

## How it looks
- Ice cubes on the same 1/8-block grid as the water (see [[Water Rendering]]), with the vanilla ice texture connected across cubes. No wobble, flat faces, a bit less see-through than water.
- **Not snapped to blocks:** it freezes exactly where the water was and keeps its shape at that moment: the tilt, the rounded edges, the ripples and how it was squished against the ground or a ceiling.
- When it freezes, the ice spreads from the middle out over a few ticks.
- **Calling it back** (suggested): it melts like the timed melt (top and edges first) but in about **0.5 seconds**. Each melted cube flies over on its own (**0.3 to 0.7 seconds**, depending on how far) to its place in the wall in front of you, so the wall builds up from the flying bits. The whole build takes about **0.8 to 1.2 seconds**. You catch it (hold left click) when the last bits arrive.
  - The bits land straight into the Water Wall you are holding, already in its real shape (rippling, squished against blocks), so it blends into place without a jump when the last bits arrive.
  - You can freeze it again as soon as it is nearly built (the last 0.3 seconds of the build); it then finishes arriving right away and freezes. Before that, right click does nothing. Freezing it while it is still flying: not decided yet.
- **Melting** (suggested, 2 seconds): the ice melts from the top and the edges inwards. Melting cubes turn to water for a moment and then are gone, water drips off and falls to the ground. Once it starts melting it no longer blocks or is solid. The same when a new Water Wall melts the old one.

## Failures
Freezing has no sequence, so it can't go wrong. The Water Wall you freeze can (see [[Water Wall]]).

## Open points
- All numbers are a starting point to tune (30 seconds, 3 hits, 1/3 hit for small attacks).
- Which attacks of the other elements count as big: earth in [[Earth and Walls]], fire in [[Fire Abilities#Fire and walls]] (all fire hits are big).
