# Code Overview

How the mod code is organized. Package root: `com.elementals`. See [[Mod Setup]] and [[Plan of Action]].

## Common (`src/main`, runs on the server)
- `bending/`: `BendingStyle` (water, earth, fire, air), `BendingData` (style, level, learned skills, mastered styles, whether the Bending Basics book was given), `BendingLevels` (level 1-50 and titles, see [[Progression]]), `BendingAttachments` (saves the data on the player and syncs it to that player only).
- `chi/`: `Chi` (max chi, use and refill rules, see [[Chi]]), `ChiData` (current chi, saved and synced), `ChiRegen` (refill over time and meditating).
- `ability/`: `Ability` (shared base for all abilities), `Abilities` (list of all abilities), `SequenceInput` (the typed sequence per player, firing, the 15-second timer and burns), `AbilityHandler` (checks the fired sequence and runs the ability), `FailureOutcome` (what happens on a wrong sequence, see [[Controls]]), `BendKey` (the 3 bending keys), `TestPulseAbility` (temporary, see below).
- `network/ModNetworking`: client ↔ server messages (choose style, select ability, bending key press, fire, burn, open style picker).
- `item/`: `ModItems` (item registration, giving the [[Bending Basics]] book), `BendingBasicsItem`.
- `command/ElementalsCommands`: debug commands (see below).
- `mixin/`: `FoodPropertiesMixin` (chi boost from eating), `ServerLevelMixin` (sleeping refills chi).

## Client (`src/client`)
- `ModKeys`: the wheel key (R) and the 3 bending keys (Z, X, C).
- `ClientBending`: client copy of the selected ability and typed keys (for the HUD), left-click firing, burning when a screen opens.
- `ChiHud`: the chi bar and the selected ability display.
- `screen/AbilityWheelScreen`, `screen/StylePickerScreen`.
- `mixin/MinecraftAttackMixin`: while a sequence is typed, left click fires it instead of hitting or mining (also blocks holding to mine).
- `datagen/EnglishLanguageProvider`: English text. Run the `runDatagen` Gradle task after changing it. The output goes to `src/main/generated`.

## Data on the player
- Saved with the player and kept on death.
- Synced only to the player themselves.
- Chi is stored apart from the rest because it changes often. It is updated every half second.

## Debug commands
Needs cheats/op. `[players]` is optional and defaults to yourself.
- `/elementals info [player]`: show style, level, title and chi.
- `/elementals style <water|earth|fire|air|none> [players]`: set the style. `none` opens the first-join screen again.
- `/elementals level <1-50> [players]`: set the level.
- `/elementals chi <fill|amount> [players]`: set the chi.
- `/elementals guide [players]`: give the [[Bending Basics]] book.

## Test ability (temporary)
**Test Pulse** works for every style. Costs 10 chi, sequence: key 1, key 2, key 3 (type Z, X, C, then left click). It only shows a message for each outcome (backfire also does 1 heart of damage). Remove it in Phase 2.
