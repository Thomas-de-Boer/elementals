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

## Controls change: no ability wheel
See [[Controls]]. Status: **being built** (decided 2026-12-04).

1. **Remove the ability wheel** and its key (R).
2. **The sequence picks the ability:** on left click, match the typed keys against the abilities you know in your current style.
3. **Wrong sequences:** a failure of the closest ability (fewest keys different, random on a tie). The correct sequence of an unlearned ability counts as wrong.
4. **Burning:** switching ability is no longer a reason. **HUD:** only the typed keys and the countdown.
5. **Water:** the first key pulls the water to your hands, whatever you type, and every attack leaves from your hands (one rule, no other routes, no ring). The held water gets bigger and comes faster with your **bender level**.
6. Update the [[Bending Basics]] book text.

## Phase 3: Earth bending
See [[Earth Bending]] and [[Earth Abilities]].
Status: **being built.**

0. **Finish Phase 2:** play-test water and tune the numbers.
1. **Docs:** write down all Phase 3 decisions. Done (the numbers are suggested starting values).
2. **Earth blocks and range:** which blocks count as earth, and how close they must be (same as water: 5 / 7 / 10 blocks). Built.
3. **Earth look:** small voxel pieces scraped off the ground that gather into the attack, without changing the terrain (see [[Earth Bending#Bent earth]]). Built.
4. **Starter abilities:** [[Rock Throw]], [[Earth Wall]], [[Earth Pillar]], [[Shockwave]]. Built.
5. **Book abilities:** [[Earth Armor]], [[Earth Trap]] (the Tunnel was removed on 2026-12-04), each with its own [[Skill Books|skill book]]. Built.
6. **Wrong sequences:** the failure outcomes for earth. Built.
7. **Water Wall vs earth:** which earth attacks the [[Water Wall]] stops. Built (see [[Earth and Walls]]).
8. **Earth tutorial** for the starter abilities in the [[Bending Basics]] book. Built.
9. **Automated tests** for the new parts. Built, they pass.

Still to do: play-test earth by hand and tune the numbers.

### Earth remake
The first earth look is being redone: look and feel, the abilities stay. Decisions: [[Earth Look]].
Status: **built** (2026-12-04). Still to do: play-test it by hand and tune the suggested numbers.

1. **Shared earth shape:** one way to build rounded earth shapes from voxels: a little rounded, wider at the bottom than at the top, no cubes sticking out.
2. **Materials:** gather from the ground 1 to 7 blocks around the bending spot. Layers like the ground: surface material on top and outside, a little grass on top in grassy areas, stone at the base, ripped up from a few blocks below (plain stone if none is found).
3. **Weight:** rise and settle (overshoot and thud), dust clouds at the base, camera shake on big casts, heavy rumble and thud sounds. Shared by all earth abilities.
4. **[[Earth Wall]] and [[Earth Pillar]]** on the new shape.
5. **[[Rock Throw]]:** on click the boulder pops up out of the ground and is thrown right after, where you aim; it gets bigger with level and is used by the failures.
6. **[[Shockwave]]:** the rolling ridge.
7. **[[Earth Armor]]:** heavy plates, and the circling rocks from level 25 to 30.
8. **[[Earth Trap]]:** the cone of rock around the feet and ankles.
9. **Tunnel:** removed (2026-12-04): the user didn't like it. The failure effects got the new pieces and materials.
10. **Tests** for the new parts, then play-test.

Not in Phase 3: [[Lava Bending]] and the earth lesser specials ([[Metal Bending]], [[Sand Bending]], [[Seismic Sense]]) come in a later phase.

## Phase 4: Air bending
See [[Air Bending]], [[Air Abilities]] and [[Glider Staff]].
Status: **built** (2026-12-04). Still to do: play-test air by hand and tune the suggested numbers.

1. **Docs:** write down all Phase 4 decisions. Done (the numbers are suggested starting values).
2. **Air base and look:** no source, no bending underwater, the voxel wisps. Built.
3. **Starter abilities:** [[Air Blast]], [[Air Swipe]], [[Air Jump]]. Built.
4. **Book abilities:** [[Tornado]], [[Air Suction]], [[Tornado Shield]], each with its own [[Skill Books|skill book]] (desert pyramids and jungle temples). Built.
5. **[[Glider Staff]]:** given when you choose air, crafting recipe, gliding with the boost, the weapon. Built.
6. **Wrong sequences:** the failure outcomes for air (the gust ring spill). Built.
7. **Walls vs air:** walls stop air going through, air goes around (see [[Air Abilities#Air and walls]]). Built.
8. **Air tutorial** for the starter abilities in the [[Bending Basics]] book. Built.
9. **Automated tests** for the new parts. Built, they pass.

Not in Phase 4: [[Flight]] and [[Spiritual Projection]] come in a later phase.

## Phase 5: Fire bending
See [[Fire Bending]] and [[Fire Abilities]].
Status: **built** (2026-12-05). Still to do: play-test fire by hand and tune the suggested numbers.

1. **Docs:** write down all Phase 5 decisions. Done (the numbers and sequences are suggested starting values).
2. **Fire base:** no source, no bending underwater, the strength by day (100%), night (80%), Nether (120%) and rain (50%) on damage and range. Built.
3. **Fire look:** everything voxels on the 1/8-block grid, and the [[Fire Bending#Ground flames|ground flames]] (voxels, set mobs on fire, blocks never burn). Built.
4. **Starter abilities:** [[Fire Blast]], [[Fire Stream]], [[Fire Arc]], [[Fire Jet]]. Built.
5. **Book abilities:** [[Dancing Dragon]] (voxel dragons), [[Fire Daggers]] (4 darts, HUD icons near the crosshair), [[Fire Comet]], each with its own [[Skill Books|skill book]]. Built (books in Nether fortress and bastion chests).
6. **Wrong sequences:** the failure outcomes for fire (the ring of ground flames spill). Built.
7. **Walls vs fire:** Water and Earth Walls stop fire, fire melts the Ice Wall fast (see [[Fire Abilities#Fire and walls]]). Built.
8. **Fire tutorial** for the starter abilities in the [[Bending Basics]] book. Built.
9. **Automated tests** for the new parts, as their own part: `ELEMENTALS_TEST=fire`. Built, they pass.

Not in Phase 5: [[Lightning Bending]] and [[Combustion Bending]] come in a later phase. Blue fire bending was removed (2026-12-04).
