# Code Overview

How the mod code is organized. Package root: `com.elementals`. See [[Mod Setup]] and [[Plan of Action]].

## Common (`src/main`, runs on the server)
- `bending/`: `BendingStyle` (water, earth, fire, air), `BendingData` (style, level, learned skills, mastered styles), `BendingLevels` (level 1-50 and titles, see [[Progression]]), `BendingAttachments` (saves the data on the player and syncs it to that player only).
- `chi/`: `Chi` (max chi, use and refill rules, see [[Chi]]), `ChiData` (current chi, saved and synced), `ChiRegen` (refill over time and meditating).
- `ability/`: `Ability` (shared base for all abilities), `Abilities` (list of all abilities), `AbilityHandler` (checks the key sequence on the server), `FailureOutcome` (what happens on a wrong sequence, see [[Controls]]), `BendKey` (the 3 bending keys), `TestPulseAbility` (temporary, see below).
- `network/ModNetworking`: client ↔ server messages (choose style, perform ability, open style picker).
- `command/ElementalsCommands`: debug commands (see below).
- `mixin/`: `FoodPropertiesMixin` (chi boost from eating), `ServerLevelMixin` (sleeping refills chi).

## Client (`src/client`)
- `ModKeys`: the wheel key (R) and the 3 bending keys (Z, X, C).
- `ClientBending`: remembers the selected ability and the keys pressed so far.
- `ChiHud`: the chi bar and the selected ability display.
- `screen/AbilityWheelScreen`, `screen/StylePickerScreen`.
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

## Test ability (temporary)
**Test Pulse** works for every style. Costs 10 chi, sequence: key 1, key 2, key 3 (Z, X, C). It only shows a message for each outcome (backfire also does 1 heart of damage). Remove it in Phase 2.
