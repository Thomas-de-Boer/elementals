# Ability Levels

Every ability has its **own level, 1 to 50**, that grows by using it. If you train one ability a lot you get really good at it, while the others stay behind. Your bender level comes from your ability levels (see [[#Your bender level]]). This is how "using abilities" from [[Skill Learning]] works.

**Numbers:** everything below marked "suggested" is a starting value (2026-12-03). Change it here if it feels off.

## Getting XP
- Each **correct cast** gives that ability **10 XP** (suggested). If it hits something (a mob or a player), it gets **5 more** (once per cast).
- **Wrong sequences give nothing**, also when they work weakly.
- **The other abilities grow too, slower:** the other abilities of the **same style** that you know get **20%** of that XP (suggested). Other styles get nothing.
- **[[Water Wall]] and [[Ice Wall]] share one level**: they are the same water, so XP for either goes to both, and they count as one ability for your bender level. Freezing your Water Wall gives that shared level its XP.
- When an ability levels up, a short message says so: "Water Whip reached level 6".

## Levels
- XP needed for the next level: **10 + 2 × level^1.5** (suggested). The first levels take one or two casts, level 10 about 8 casts, level 25 about 26 and the last levels about 70 casts each. Training only one ability, level 50 takes roughly 1500 casts.
- **Level 1 is really bad**, it gets better quickly at first, then harder and harder:

| Level | Damage / strength | Range / size |
|---|---|---|
| 1 | about 37% | about 61% |
| 10 | about 60% | about 75% |
| 25 | about 86% | about 91% |
| 50 | 100% | 100% |

- Formula (suggested): curve = 1 − (1 − level / 50)^2.2. Damage and strength = 0.35 + 0.65 × curve. Range and size = 0.6 + 0.4 × curve.
- **The numbers in the ability notes are the level-50 values.** At lower levels they are scaled down like this. This goes for all abilities ([[Water Abilities]] and [[Earth Abilities]]).
- What scales per ability: damage, knockback and slowing get the damage factor; reach, wave length, radius and how long things last get the range/size factor. Wall heights stay the same.

## Your bender level
- Your bender level (1 to 50, with the titles in [[Progression#Levels and mastery]]) is the **average of your best 5 ability levels** of your current style. If you know fewer than 5, the missing ones count as level 1. So specialising pays off, but knowing and training more abilities is still better.
- It is still what sets your max [[Chi]] and how far away your water or earth can be.

## Water: where the water comes from
Your **bender level** (not the level of one ability, which isn't known yet while you type) changes where the water comes from (see [[Water Abilities#Where the water comes from]]):
- Below level 25: 50/50 via you or straight from the source.
- Level 25 to 30: a growing chance (0% at 25, 100% at 30, suggested) that the water circles you instead.
- From level 30: it always circles you.

## Debug commands
- `/elementals level <1-50> [players]`: sets every ability of your style to that level.
- `/elementals level <ability> <1-50> [players]`: sets one ability.
- `/elementals info [player]` also shows the ability levels.
