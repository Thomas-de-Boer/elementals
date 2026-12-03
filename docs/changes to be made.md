## Water Wall: smooth arrival
- While the Water Wall flies towards you it is only an animation, and when it arrives it **snaps** into its real position. It should blend smoothly into place instead.
- You can't **Freeze** the wall while it is still on its way. That's probably fine, but not sure yet.

## Push & Pull: the wave doesn't look right yet
- **Puddles:** they stay too long. They are only for the look, so they should be gone in **less than a second**.
- **Diagonal steps:** when the wave goes up a block diagonally, strips of the wave go missing. It lowers correctly, but at the corners of the blocks it cuts the wave away completely instead of just lowering it.
- **Particles on top:** too many. Remove them.
- **Length:** the docs say 12 blocks, but in game it looks shorter. Make it **15 blocks**.

## Circling water: the ring needs more
- **Bigger with level:** the ring is a bit disappointing now. It should be more impressive, and grow with your level in the ability. At **level 50**: a **double ring, 3 blocks away from you**, the two rings crossing each other.
- **Ring to attack:** when you click right after the ring appears, it looks like it just shows up and disappears again. There should be an animation into the attack: the attack **starts at one end of the ring and uses up all the water** in the whole ring.
- This goes for **all water abilities, ice too**: each one needs an animation from the ring into the attack.

## Freeze: don't pick up water
- Freeze shouldn't pick up the water first. It should just freeze it where it is.

## Water abilities: where the water comes from
Ideas to make it more varied than always coming to you first:
- **Sometimes straight from the source:** a chance each cast that the water goes straight from the source to the target. For example, the whip lashes in from the side.
- **Or charged water circling you:** after a correct sequence you pick up the water and it circles around you. When you click, the attack comes from the circling water.
- Decided since: both, depending on your level in the ability. See [[Water Abilities#Where the water comes from]].

## Earth: remake
- Remake how earth bending looks and feels. The plan: [[Earth Abilities#Remake]].

## Earth: Tunnel changes
The [[Tunnel]] note has changed. Build it the way the note says now, for example:
- Looking up opens more blocks upwards than forwards, so you can always dig your way out of a hole.
- Voxel pieces fall from the earth in front of you while digging.
