# Plan of Action

## Phase 1: General setup
Status: **built, needs testing in game.** See [[Code Overview]].

1. **Fabric project:** the user makes the general mod setup from the Fabric site, in the `elementals/` root (see [[Mod Setup]]). Done.
2. **Player bending data:** current style, level, learned skills, [[Chi]] and mastered styles. Saved on the player and synced to the client. Built.
3. **Networking:** client ↔ server messages. Must work in multiplayer, so the logic is server side. Built.
4. **Ability framework + chi:** a shared base for all abilities, the chi bar and the chi HUD. Uses the [[Controls]] (ability wheel + key sequences). Built.
5. **First-join screen:** choose your first bending style (see [[Progression]]). After choosing, you get the [[Bending Basics]] book. It can't be closed without choosing. Built.
6. **Debug commands:** set style, level and chi for testing. Built (see [[Code Overview#Debug commands]]).
7. **Test ability (temporary):** one debug ability to test the wheel, key sequences, chi use and the failure outcomes. It gets removed in Phase 2, when the first water abilities arrive. Built.
8. **[[Bending Basics]] book:** explains the controls, burning, chi and wrong sequences. Given once after choosing your first style. Built.

## Phase 2: Water bending
The first bending style to build, because it is the user's favorite. See [[Water Bending]] and [[Water Abilities]].
Status: **planned.**

0. **Test Phase 1 in game** and fix what's broken.
1. **Docs:** write down all Phase 2 decisions. Done.
2. **Remove the temporary Test Pulse ability.**
3. **Learned abilities:** book abilities only show on the wheel after you learned them (see [[Skill Learning]]). Debug commands to learn and forget an ability.
4. **Water sources and bent blocks:** world water, bucket and pouch, the range by level, and bent water/ice going away again (see [[Water Bending]]).
5. **Starter abilities:** Push & Pull, Water Whip, Water Ball, Water Wall.
6. **[[Water Pouch]]:** own inventory slot, 50 uses, refill, recipe.
7. **[[Skill Books]]:** pages, random hint per copy, learn on the last page, vanilla loot, debug command.
8. **Ice abilities:** Freeze, Ice Wall, Ice Spikes.
9. **Water tutorial** for the starter abilities in the [[Bending Basics]] book.
