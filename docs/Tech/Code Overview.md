# Code Overview

How the mod code is organized. Package root: `com.elementals`. See [[Mod Setup]] and [[Plan of Action]].

## Common (`src/main`, runs on the server)
- `bending/`: `BendingStyle` (water, earth, fire, air), `BendingData` (style, ability XP, learned skills, mastered styles, whether the Bending Basics book was given), `BendingLevels` (level 1-50 and titles, see [[Progression]]), `AbilityLevels` (ability levels from XP, the strength curve, the bender level, XP rewards, see [[Ability Levels]]), `BendingAttachments` (saves the data on the player and syncs it to that player only).
- `chi/`: `Chi` (max chi, use and refill rules, see [[Chi]]), `ChiData` (current chi, saved and synced), `ChiRegen` (refill over time and meditating).
- `ability/`: `Ability` (shared base for all abilities: style, chi cost, sequence, whether it must be learned from a book, and a check before firing), `Abilities` (list of all abilities; checks at startup that no two sequences of one style are the same), `SequenceInput` (the typed sequence per player, firing, the 15-second timer and burns; the first key pulls water for waterbenders), `AbilityHandler` (finds the ability from the fired sequence: an exact match among the abilities you know, otherwise a failure of the closest one, and runs it), `FailureOutcome` (what happens on a wrong sequence, see [[Controls]]), `BendKey` (the 3 bending keys).
- `ability/PendingCasts`: runs ability effects a few ticks later (when the water has arrived).
- `ability/water/`: the [[Water Abilities]]. `WaterAbility` is their shared base: it needs a water source, takes pouch uses and handles the wrong-sequence outcomes. Every outcome that uses chi waits for the water to arrive. One class per ability (`PushPullAbility`, `WaterWhipAbility`, `WaterBallAbility`, `WaterWallAbility`, `FreezeAbility`, `IceWallAbility` (no sequence: it only unlocks freezing the Water Wall), `IceSpikesAbility`). `WaterFx` has the shared aiming, and sends the short water effects (stream, whip, surge, splash, drip, ice chips) to nearby players as `PlayWaterFx` messages. Freeze and Ice Spikes still use particles.
- `ability/earth/`: the [[Earth Abilities]]. `EarthAbility` is their shared base: it needs an earth block close by, sends the pieces from the ground and runs the attack when they arrive, and handles the earth wrong-sequence outcomes. One class per ability (`RockThrowAbility`, `EarthWallAbility`, `EarthPillarAbility`, `ShockwaveAbility`, `EarthArmorAbility`, `EarthTrapAbility`, `TunnelAbility`). `EarthFx` sends the short earth effects (gather, burst, crumble, shockwave, break) as `PlayEarthFx` messages, and does the weight: dust rings, rumbles, thuds and the camera shake (`EarthShake` message, drawn by `client/earth/CameraShake` through `GameRendererShakeMixin`).
- `earth/`: `EarthBlocks` (which blocks count as earth, see [[Earth Bending#Earth blocks]]), `EarthSource` (the nearest open earth block in range, and the ground under a spot), `EarthMaterials` (what a shape is made of: sampled from the ground 1 to 7 blocks around, grass on top, surface material, stone from below; picks the material of each cube), `Cracks` (short crack marks on the ground where earth bursts up), `EarthFxKind`, `Tunnels` (the [[Tunnel]]: digging while held, and the opened blocks, saved with the world and closed again behind you).
- `effect/ModEffects`: the Earth Armor effect (+8 armor, 15% slower).
- `water/`: `WaterSource` (finds world water in range, a bucket or the pouch, see [[Water Bending#Water sources]]), `BentBlocks` (tracks bent ice, and the water left when it melts, per dimension and makes them go away, saved with the world; also stops projectiles in bent water), `WaterFxKind` (the kinds of short water effects), `SpillFlow` (how a spill wave runs over the terrain), `SurgeFlow` (how a Push & Pull wave runs over the terrain), `WallShape` (the Water/Ice Wall shape as grid cells, shared by drawing and the ice collision), `WaterGrid` (the shared 1/8-block grid), `WaterSource.bendingPoint` (where water gathers, below your view), `WaterPouch` (the worn pouch, saved on the player), `PouchSlot` and `PouchContainer` (the extra inventory slot).
- `entity/`: `ModEntities`, `BendingProjectile` (base for thrown bending projectiles), `WaterBallEntity`, `IceShardEntity`, `WaterWallEntity` (the held [[Water Wall]]: follows the owner's view, chi drain, 10 s limit, drop, stops projectiles; and the [[Ice Wall]] it freezes into: frozen, returning, shattering, cracks, solid boxes), `SpillWaveEntity` (the slowing wave from a spilled water ability), `WaterPuddleEntity` (a slowing puddle left by Push & Pull), `HeldWaterEntity` (the water held at a waterbender's hands while they type), `RockEntity` (a thrown rock), `EarthShapeEntity` (rock that rises from the ground, stands and crumbles or sinks; columns of cubes, solid, lifts what stands on it) with `EarthWallEntity`, `EarthPillarEntity` and `EarthTrapEntity`, `EarthArmorEntity` (the rock plates on an Earth Armor wearer). Shared: `AttackBlocker` (walls that stop straight attacks), `SolidShape` (bending shapes you bump into), `WallCrossing`.
- `network/ModNetworking`: client ↔ server messages (choose style, select ability, bending key press, fire, burn, open style picker, read the last page of a skill book).
- `item/`: `ModItems` (item registration, skill book loot, giving books), `ModComponents` (pouch uses, skill book hint), `BendingBasicsItem`, `WaterPouchItem`, `SkillBookItem`.
- `command/ElementalsCommands`: debug commands (see below).
- `mixin/`: `FoodPropertiesMixin` (chi boost from eating), `ServerLevelMixin` (sleeping refills chi), `InventoryMenuMixin` (adds the [[Water Pouch]] slot), `EntityCollisionMixin` (solid bending shapes: frozen [[Ice Wall]]s, [[Earth Wall]]s and [[Earth Pillar]]s; less step-up next to them).

## Client (`src/client`)
- `PouchRenderer`: draws the worn [[Water Pouch]] on the right hip of every player wearing one.
- `ModKeys`: the 3 bending keys (Z, X, C). There is no ability wheel.
- `ClientBending`: client copy of the selected ability and typed keys (for the HUD), left-click firing, burning when a screen opens.
- `ChiHud`: the chi bar and the selected ability display.
- `screen/StylePickerScreen`, `screen/SkillBookScreen` (reads a skill book and tells the server when the last page is opened).
- `water/`: draws all bent water, ice and earth as cubes, see [[Water Rendering]]. `WaterLook` (the look settings, also for ice), `WaterVoxels` (the shared cube grid and shapes), `WaterEffects` (plays the short water effects the server sends), `EarthEffects` (plays the short earth effects), `WaterRenderer` (shapes of the water and earth entities; builds one mesh per frame for water, one for ice and one per earth block, and draws them).
- `ElementalsClient`: also opens the [[Bending Basics]] book (with the water or earth pages for your style) and registers the entity renderers.
- `mixin/MinecraftAttackMixin`: while a sequence is typed, left click fires it instead of hitting or mining (also blocks holding to mine). With your own wall up and the [[Ice Wall]] learned, right click freezes it or calls it back instead of using an item.
- `mixin/InventoryScreenMixin`, `mixin/CreativeModeInventoryScreenMixin`: draw the pouch slot, and place it in the creative inventory tab.
- `datagen/EnglishLanguageProvider`: English text. `datagen/ModRecipeProvider`: crafting recipes. Run the `runDatagen` Gradle task after changing them. The output goes to `src/main/generated`.

## Tests (`src/gametest`)
- `ElementalsClientGameTest`: opens a test world and checks the pouch slot, the held Water Wall (chi used and drained while held, no water blocks, gone after letting go), checks the attack waits for the water (wall and whip), the wall follows a turn and tilt, the spill wave stops at a step and reaches a trench, and takes screenshots of the water cube look and learning Freeze from its book. It also checks the Ice Wall (freeze, stays, solid, cracks, breaks, repair, call back, melt) and all earth abilities (Rock Throw hits, Earth Wall stops an arrow and is solid, Earth Pillar throws a cow up and lifts you, Shockwave hits only in front, Earth Armor gives armor, Earth Trap holds a cow, Tunnel opens a hill and puts it back). It saves screenshots to `build/run/clientGameTest/screenshots`.
- Run it with the `runClientGameTest` Gradle task.
- To run only the Push & Pull part, set the environment variable `ELEMENTALS_TEST=push_pull` first (much quicker when working on the wave). `ELEMENTALS_TEST=held` runs only the held-water part (pulled on the first key, dropped on a burn, firing from the hands, level 1 and 50 screenshots).

## Data on the player
- Saved with the player and kept on death.
- Synced only to the player themselves.
- Chi is stored apart from the rest because it changes often. It is updated every half second.
- The worn Water Pouch is saved on the player too, but drops on death (see [[Water Pouch]]).

## Debug commands
Needs cheats/op. `[players]` is optional and defaults to yourself.
- `/elementals info [player]`: show style, level, title and chi.
- `/elementals style <water|earth|fire|air|none> [players]`: set the style. `none` opens the first-join screen again.
- `/elementals level <1-50> [players]`: set every ability of your style to that level (your bender level follows, see [[Ability Levels]]).
- `/elementals level <ability> <1-50> [players]`: set one ability's level.
- `/elementals chi <fill|amount> [players]`: set the chi.
- `/elementals guide [players]`: give the [[Bending Basics]] book.
- `/elementals books [players]`: give every [[Skill Books|skill book]].
- `/elementals learn <ability> [players]`: learn a book ability without the book (e.g. `freeze`).
- `/elementals forget <ability> [players]`: forget a learned book ability again.
- `/elementals cast <ability> [players]`: fire an ability as if its sequence was typed right, without typing keys. Needs water and chi like a real cast.
- `/elementals chi infinite [players]`: turn free chi on or off (chi isn't used up). Not saved; it ends when the server restarts.
- `/elementals water [players]`: fill the worn [[Water Pouch]] (and put one on if none is worn), so abilities always have water.
- `/elementals dummy [players]`: spawn a target dummy 3 blocks in front of you. It stands still, shows the last hit and the total damage above its head, and never dies.
- `/elementals dummy turret <arrow|water_ball|ice_shard|whip> [players]`: spawn a turret dummy 8 blocks in front of you that fires that attack at you every 3 seconds, to test the [[Water Wall]]. Its attacks really hit you (knockback and their other effects, no bouncing off), but do no damage: the tiny hit is healed back right away and can never kill you.
- `/elementals dummy remove`: remove all dummies near you.
- `/elementals fail <ability> <backfire|miss|random_direction|spill|fizzle|weak|nothing> [players]`: run that wrong-sequence outcome on purpose (e.g. `/elementals fail water_whip spill`). It still needs water and uses chi like a real failure, but works without enough chi.
