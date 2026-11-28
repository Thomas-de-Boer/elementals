# Code Overview

How the mod code is organized. Package root: `com.elementals`. See [[Mod Setup]] and [[Plan of Action]].

## Common (`src/main`, runs on the server)
- `bending/`: `BendingStyle` (water, earth, fire, air), `BendingData` (style, level, learned skills, mastered styles, whether the Bending Basics book was given), `BendingLevels` (level 1-50 and titles, see [[Progression]]), `BendingAttachments` (saves the data on the player and syncs it to that player only).
- `chi/`: `Chi` (max chi, use and refill rules, see [[Chi]]), `ChiData` (current chi, saved and synced), `ChiRegen` (refill over time and meditating).
- `ability/`: `Ability` (shared base for all abilities: style, chi cost, sequence, whether it must be learned from a book, and a check before firing), `Abilities` (list of all abilities, in wheel order), `SequenceInput` (the typed sequence per player, firing, the 15-second timer and burns), `AbilityHandler` (checks the fired sequence and runs the ability), `FailureOutcome` (what happens on a wrong sequence, see [[Controls]]), `BendKey` (the 3 bending keys).
- `ability/water/`: the [[Water Abilities]]. `WaterAbility` is their shared base: it needs a water source, takes pouch uses and handles the wrong-sequence outcomes. One class per ability (`PushPullAbility`, `WaterWhipAbility`, `WaterBallAbility`, `WaterWallAbility`, `FreezeAbility`, `IceWallAbility`, `IceSpikesAbility`). `WaterFx` has the shared particles and aiming.
- `water/`: `WaterSource` (finds world water in range, a bucket or the pouch, see [[Water Bending#Water sources]]), `BentBlocks` (tracks bent water and ice per dimension and makes them go away, saved with the world), `WaterPouch` (the worn pouch, saved on the player), `PouchSlot` and `PouchContainer` (the extra inventory slot).
- `entity/`: `ModEntities`, `BendingProjectile` (base for thrown bending projectiles), `WaterBallEntity`, `IceShardEntity`.
- `network/ModNetworking`: client ↔ server messages (choose style, select ability, bending key press, fire, burn, open style picker, read the last page of a skill book).
- `item/`: `ModItems` (item registration, skill book loot, giving books), `ModComponents` (pouch uses, skill book hint), `BendingBasicsItem`, `WaterPouchItem`, `SkillBookItem`.
- `command/ElementalsCommands`: debug commands (see below).
- `mixin/`: `FoodPropertiesMixin` (chi boost from eating), `ServerLevelMixin` (sleeping refills chi), `InventoryMenuMixin` (adds the [[Water Pouch]] slot).

## Client (`src/client`)
- `ModKeys`: the wheel key (R) and the 3 bending keys (Z, X, C).
- `ClientBending`: client copy of the selected ability and typed keys (for the HUD), left-click firing, burning when a screen opens.
- `ChiHud`: the chi bar and the selected ability display.
- `screen/AbilityWheelScreen`, `screen/StylePickerScreen`, `screen/SkillBookScreen` (reads a skill book and tells the server when the last page is opened).
- `ElementalsClient`: also opens the [[Bending Basics]] book (with the water pages for waterbenders) and registers the projectile renderers.
- `mixin/MinecraftAttackMixin`: while a sequence is typed, left click fires it instead of hitting or mining (also blocks holding to mine).
- `mixin/InventoryScreenMixin`, `mixin/CreativeModeInventoryScreenMixin`: draw the pouch slot, and place it in the creative inventory tab.
- `datagen/EnglishLanguageProvider`: English text. `datagen/ModRecipeProvider`: crafting recipes. Run the `runDatagen` Gradle task after changing them. The output goes to `src/main/generated`.

## Tests (`src/gametest`)
- `ElementalsClientGameTest`: opens a test world and checks the pouch slot, the Water Wall (chi used, wall placed, water gone again) and learning Freeze from its book. It saves screenshots to `build/run/clientGameTest/screenshots`.
- Run it with the `runClientGameTest` Gradle task.

## Data on the player
- Saved with the player and kept on death.
- Synced only to the player themselves.
- Chi is stored apart from the rest because it changes often. It is updated every half second.
- The worn Water Pouch is saved on the player too, but drops on death (see [[Water Pouch]]).

## Debug commands
Needs cheats/op. `[players]` is optional and defaults to yourself.
- `/elementals info [player]`: show style, level, title and chi.
- `/elementals style <water|earth|fire|air|none> [players]`: set the style. `none` opens the first-join screen again.
- `/elementals level <1-50> [players]`: set the level.
- `/elementals chi <fill|amount> [players]`: set the chi.
- `/elementals guide [players]`: give the [[Bending Basics]] book.
- `/elementals books [players]`: give every [[Skill Books|skill book]].
- `/elementals learn <ability> [players]`: learn a book ability without the book (e.g. `freeze`).
- `/elementals forget <ability> [players]`: forget a learned book ability again.
