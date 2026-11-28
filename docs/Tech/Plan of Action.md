# Plan of Action

## Phase 1: General setup
1. **Fabric project:** the user makes the general mod setup from the Fabric site, in the `elementals/` root (see [[Mod Setup]]).
2. **Player bending data:** current style, level, learned skills, [[Chi]] and mastered styles. Saved on the player and synced to the client.
3. **Networking:** client ↔ server messages. Must work in multiplayer, so the logic is server side.
4. **Ability framework + chi:** a shared base for all abilities, the chi bar and the chi HUD. Uses the [[Controls]] (ability wheel + key sequences).
5. **First-join screen:** choose your first bending style (see [[Progression]]).
6. **Debug commands:** set style, level and chi for testing.
7. **Test ability (temporary):** one debug ability to test the wheel, key sequences, chi use and the failure outcomes. It gets removed in Phase 2, when the first water abilities arrive.

## Phase 2: Water bending
The first bending style to build, because it is the user's favorite. See [[Water Bending]].
