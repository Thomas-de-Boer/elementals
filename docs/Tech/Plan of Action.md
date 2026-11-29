# Plan of Action

## Phase 1: General setup
Status: **built, needs testing in game.** See [[Code Overview]].

1. **Fabric project:** the user makes the general mod setup from the Fabric site, in the `elementals/` root (see [[Mod Setup]]). Done.
2. **Player bending data:** current style, level, learned skills, [[Chi]] and mastered styles. Saved on the player and synced to the client. Built.
3. **Networking:** client ↔ server messages. Must work in multiplayer, so the logic is server side. Built.
4. **Ability framework + chi:** a shared base for all abilities, the chi bar and the chi HUD. Uses the [[Controls]] (ability wheel + key sequences). Built.
5. **First-join screen:** choose your first bending style (see [[Progression]]). After choosing, you get the [[Bending Basics]] book. It can't be closed without choosing. Built.
6. **Debug commands:** set style, level and chi for testing. Built (see [[Code Overview#Debug commands]]).
7. **Test ability (temporary):** one debug ability to test the wheel, key sequences, chi use and the failure outcomes. Removed in Phase 2.
8. **[[Bending Basics]] book:** explains the controls, burning, chi and wrong sequences. Given once after choosing your first style. Built.

## Phase 2: Water bending
The first bending style to build, because it is the user's favorite. See [[Water Bending]] and [[Water Abilities]].
Status: **being built.**

0. **Test Phase 1 in game** and fix what's broken.
1. **Docs:** write down all Phase 2 decisions. Done.
2. **Remove the temporary Test Pulse ability.** Done.
3. **Learned abilities:** book abilities only show on the wheel after you learned them (see [[Skill Learning]]). Debug commands to learn and forget an ability. Built.
4. **Water sources and bent blocks:** world water, bucket and pouch, the range by level, and bent water/ice going away again (see [[Water Bending]]). Built.
5. **Starter abilities:** Push & Pull, Water Whip, Water Ball, Water Wall. Built.
6. **[[Water Pouch]]:** own inventory slot, 50 uses, refill, recipe. Built.
7. **[[Skill Books]]:** pages, random hint per copy, learn on the last page, vanilla loot, debug command for all books. Built.
8. **Ice abilities:** Freeze, Ice Wall, Ice Spikes. Built.
9. **Water tutorial** for the starter abilities in the [[Bending Basics]] book. Built.
10. **Automated test:** a test world checks the pouch slot, the Water Wall and learning from a book (see [[Code Overview#Tests (`src/gametest`)]]). It passes.

Still to do: play-test everything by hand and tune the numbers.

## Phase 3: Earth bending
See [[Earth Bending]] and [[Earth Abilities]].
Status: **being built.**

0. **Finish Phase 2:** play-test water and tune the numbers.
1. **Docs:** write down all Phase 3 decisions. Done (the numbers are suggested starting values).
2. **Earth blocks and range:** which blocks count as earth, and how close they must be (same as water: 5 / 7 / 10 blocks). Built.
3. **Earth look:** small voxel pieces scraped off the ground that gather into the attack, without changing the terrain (see [[Earth Bending#Bent earth]]). Built.
4. **Starter abilities:** [[Rock Throw]], [[Earth Wall]], [[Earth Pillar]], [[Shockwave]]. Built.
5. **Book abilities:** [[Earth Armor]], [[Earth Trap]], [[Tunnel]], each with its own [[Skill Books|skill book]]. Built.
6. **Wrong sequences:** the failure outcomes for earth. Built.
7. **Water Wall vs earth:** which earth attacks the [[Water Wall]] stops. Built (see [[Earth Abilities#Earth and walls]]).
8. **Earth tutorial** for the starter abilities in the [[Bending Basics]] book. Built.
9. **Automated tests** for the new parts. Built, they pass.

Still to do: play-test earth by hand and tune the numbers.

Not in Phase 3: [[Lava Bending]] and the earth lesser specials ([[Metal Bending]], [[Sand Bending]], [[Seismic Sense]]) come in a later phase.
