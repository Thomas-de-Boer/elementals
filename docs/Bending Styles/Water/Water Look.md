# Water Look

How bent water looks, for all [[Water Abilities]]. The technical side is in [[Water Rendering]].

**Status:** built (see [[Water Rendering]]), including the held [[Water Wall]] and the spill wave.

- All bent water is built from small water cubes, an eighth of a block each. The cubes use the vanilla water texture, which runs across the cubes so it reads as one body of water. See [[Water Rendering]].
- **Pulling water from a source:** before each ability, the water flies from its source (the water block, the bucket in your hand, or the pouch on your hip) as **one solid, unbroken tube** of water cubes.
  - **The water comes to your hands on the first key** and you hold it until you fire, see [[Pulling Water]]. If you fire before it arrived, the attack waits for it (at most about half a second).
- **The water sticks to you:** while it is on its way, the stream's end and the gathered water move with you (or with your wall). The whip starts from you too, also when you move.
- **Below your view:** water gathers at a point a bit below your eyes and in front of you, slightly to the right (the *bending point*). The whip and the ball start there, so they don't block your view.
- **Splashes** are loose water cubes that fall and disappear.
- **Ice:** the [[Ice Wall]] is drawn as ice cubes on the same grid (see [[Water Rendering]]). [[Freeze]] and [[Ice Spikes]] keep their current look for now.
