# Fire Abilities

The abilities of [[Fire Bending]]. Fire needs no source, but **can't be bent underwater**, and its strength changes with day, night, rain and the Nether (see [[Fire Bending#Where fire works]]). Each ability has its own note with the details.

**Numbers:** the chi costs, damage, sizes, times and key sequences below are **suggested starting values** (2026-12-04), unless a note says decided. Change them here if they feel off when playing, and the mod is updated to match.

## Cheat sheet: the correct sequences
With the default keys. Type the keys in this order, then **left click** to fire (see [[Controls]]). None are the same as the water, earth or air sequences.

| Ability | Keys | Learned from |
|---|---|---|
| [[Fire Blast]] | **Z Z** | known from the start |
| [[Fire Stream]] | **X C C** | known from the start |
| [[Fire Arc]] | **C Z C** | known from the start |
| [[Fire Jet]] | **Z X C** | known from the start |
| [[Dancing Dragon]] | **C Z C X** | Dancing Dragon book |
| [[Fire Daggers]] | **X C X Z** | Fire Daggers book |
| [[Fire Comet]] | **Z Z C X** | Fire Comet book |

Z is bending key 1, X is key 2, C is key 3. The sequences are set in the code, in the ability classes under `ability/fire/` (see [[Code Overview]]). Keep this table in sync when they change.

## Starter abilities
Every firebender knows these from the start, no book needed.

| Ability | Sequence | Chi | Effect |
|---|---|---|---|
| **[[Fire Blast]]** | 1, 1 | 15 | A punch throws a cone of fire at the crosshair (12 to 17 blocks): 1.5 hearts and sets the mob on fire; a small explosion at max range |
| **[[Fire Stream]]** | 2, 3, 3 | 20, then 6 per second held | A flamethrower while you hold left click (4 to 6 blocks): burns everything in it |
| **[[Fire Arc]]** | 3, 1, 3 | 20 | A spinning low kick: a ring of fire all around you, 4 to 6 blocks: 1.5 hearts and fire to every mob in it |
| **[[Fire Jet]]** | 1, 2, 3 | 20 | Fire from your feet pushes you up and forward: 3 high at level 1, 6 high at level 50 (decided). No fall damage on that landing |

## Book abilities
Each one is learned from its own [[Skill Books|skill book]]. They are advanced moves from the show.

| Ability | Sequence | Chi | Effect |
|---|---|---|---|
| **[[Dancing Dragon]]** | 3, 1, 3, 2 | 50 | Two voxel flame dragons spiral up out of your hands, then guard you: they lash out at anything that comes within 10 blocks (decided). At the end they spiral up and explode 20 blocks above you |
| **[[Fire Daggers]]** | 2, 3, 2, 1 | 30 | Gives 4 fire darts, shown as icons near the crosshair (decided). Every left click throws one: 1 heart and fire |
| **[[Fire Comet]]** | 1, 1, 3, 2 | 50 | Ozai's move: a huge ball of fire thrown in a high arc onto the spot you look at, explodes where it lands |

## Growing with level
Everything grows with the ability level (see [[Ability Levels]]), the same as air: fast at the first levels and slower later. The numbers in the tables are level 1 to level 50. Damage grows from about 37% to 100%; ranges and sizes as written per ability.

On top of that, every fire ability is stronger or weaker with the time and place (day, night, rain, Nether), see [[Fire Bending#Where fire works]].

## Shared look
**Status:** built (2026-12-05): white-yellow core, yellow, orange and red cubes that glow (full brightness) and turn into grey smoke; steam where fire hits water.
Decided 2026-12-04: **everything is voxels**, on the same 1/8-block grid as water, earth and air (see [[Water Rendering]]). That includes the [[Fire Bending#Ground flames|ground flames]] and the dragons.
- Suggested: flickering cubes, a white-yellow core, orange and red on the outside, turning into a few grey smoke cubes as they fade.
- Like air: nothing shows at your hands while typing. The fire comes out of your hands (or feet) when you click.

### Look remake
The first look isn't good enough next to [[Earth Look|earth]] (2026-12-05). Decided to add:
- **Flame shapes:** not round blobs of cubes. Decided by type:
  - **Still fire** (ground flames, the dragons' bodies): **tongues** that flicker and lick upward, wider and brighter at the base.
  - **Thrown fire** ([[Fire Blast]], [[Fire Stream]], [[Fire Comet]]): **rolling billows** that churn outward and curl at the edges, like the show's fire blasts.
- **Real light:** fire lights up the area around it, like a torch moving with it. **Built into the mod** (decided 2026-12-05): invisible light blocks are placed for a moment where the fire is, so it works without other mods (the light moves in small steps).
- **Weight and sound:** whoosh and roar sounds, a camera shake on big moves (like [[Fire Comet]] and the explosions), and heat shimmer.

**Status:** built (2026-12-05). Suggested details:
- **Tongues** narrow from their base to a point, sway, and lick faster at the tip. Ground flames are tongues 0.2 to 0.7 blocks high.
- **Billows** are balls with a closed skin of cubes that roll about their side, swell and sink in lumps, and curl back at the sides as they fly. They cool from white-yellow through orange and red, and break up into lumps as they go out.
- **Light:** the light blocks are placed **only in each player's own game** (the client's copy of the world), never in the real world, so nothing is saved and blocks are never changed. They go only in air and go out 3 ticks after the fire moves on. Light levels: comet and explosions 15, Fire Blast and dragons' heads 13, Fire Stream 12 to 13, ground flames 10 to 12, Fire Arc 11, darts 9.
- **Sounds:** vanilla sounds mixed (blaze, breeze, ghast and fire charge sounds, explosions), no new sound files.
- **Camera shake:** comet explosion strong, the dragons' end medium, a Fire Blast explosion light (same shake as [[Earth Look|earth]]).
- **Heat shimmer:** Minecraft can't bend the picture behind it without a shader, so the shimmer is **faint, see-through wisps** that rise and waver above the fire.

## Wrong sequences
The [[Wrong Sequences|failure outcomes]] for fire abilities (suggested, the same idea as the other elements):
- **Backfire:** the fire hits you: **1 heart** and you catch fire for 3 seconds.
- **Miss:** a harmless puff of smoke.
- **Random direction:** the ability fires off in a random direction.
- **Element spills:** a **ring of ground flames** bursts out around you (3 blocks); everyone in it catches fire, you too.
- **Fizzle:** a few sparks and smoke from your hands. Chi is used.
- **Weak version:** half the effect.

## Fire and walls
How the walls treat fire attacks (decided 2026-12-04):
- **[[Water Wall]]:** stops fire and puts it out (a puff of steam).
- **[[Earth Wall]]:** stops fire.
- **[[Ice Wall]]:** fire **melts it fast**: every fire hit counts as a **big hit** (1 of the 3 hits it takes). Suggested: [[Fire Stream]] counts one big hit per second it plays on the wall.
