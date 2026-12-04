# Elementals

An Avatar: The Last Airbender mod for Minecraft (Fabric, Minecraft 26.3).
This folder is the Obsidian design vault for the mod. Start at `Home.md`.

## Rules
These apply whenever editing the docs or the actual mod.

1. **Ask, don't invent.** Only write down or build what the user has said. If unsure, ask.
2. **Docs are the source of truth.** The vault describes the mod. When the mod code changes, update the matching note, and the other way round.
3. **Vault conventions.**
   - One topic per note.
   - Link notes with `[[wikilinks]]`.
   - Use the folders: Bending Styles, Paths, Dimensions, Items, Mechanics, Structures, Tech. Inside Bending Styles, each element has its own folder (Water, Earth, Fire, Air) with its style note, abilities note, shared notes (look, failures) and a subfolder for the single abilities (like `Bending Styles/Water/Water Abilities/`).
   - Link every new note from `Home.md`, except single abilities: link those only from their style's abilities note (like `Water Abilities.md`).
   - Mark undecided things as "Not decided yet" in the note and list them in `Open Questions.md`.
   - Keep the graph looking the way it does now (see rule 8).
4. **Code: ask before extras.** When coding the mod, don't add features, items or mechanics that aren't in the docs without asking first.
5. **Ask questions with the question tool.** Always ask questions with the multiple-choice question tool (AskUserQuestion, like in plan mode), never as plain text in a normal message.
6. **Update docs as you go.** Every decision the user makes (in chat or through the question tool) and every piece of code you build goes into the matching note right away, in the same step. Don't save it up for the end.
7. **Commit as you go.** Make small git commits throughout the work, one per finished, working step (for example: docs decisions, then each system once it compiles). Don't save one big commit for the end.
8. **Keep the graph view clean.** The Obsidian graph shows four element clusters (water blue, earth green, fire red, air gold) around a purple center (Avatar and Specials), with grey mechanics, stone-colored structures and gold items in between. Every note you write or change should keep it that way:
   - **Link inside your cluster.** A new note gets its links from its topic note: an ability from its style's abilities note, a special from its bending style and Specials, a temple from its style and Temples, and so on. Link down the chain (style → abilities note → ability), not from everything to everything.
   - **Few links across clusters.** Link to another element or a shared note (Progression, Chi, Controls, Skill Books) only when the text really talks about it. Don't add "related" lists that tie unrelated notes together.
   - **No orphans.** Every note needs at least one link from a note that shows in the graph, not only from Home.
   - **Navigation notes are hidden.** Home, Summary, Open Questions, Plan of Action, Code Overview, Mod Setup and CLAUDE are filtered out of the graph, so they may link to everything. If you make a new note like that (an index, overview, changelog or list of everything), add it to the filter in `.obsidian/graph.json`.
   - **Colors come from the path.** Element notes get their color because Water, Earth, Fire or Air is in their name or folder. Give a new element note such a name or folder (like `Earth Abilities/`). If that doesn't fit, or you add a new folder, add it to the matching color group in `.obsidian/graph.json`.
   - **Close Obsidian before changing `.obsidian`.** While it's open, Obsidian saves its own settings over the files. Ask the user to close it first (with the question tool). Normal notes can be edited while it's open.
   - Don't change the graph's look, colors or forces without asking.
9. **Test only what you changed.** The game tests are split by part: set `ELEMENTALS_TEST` to `water`, `earth`, `air`, `push_pull` or `held` before `runClientGameTest` (see [[Code Overview#Tests (`src/gametest`)]]). Working on air? Run only `air`. Run the whole suite only after changing shared code (ability base, chi, controls, rendering, networking) or before a big commit. When adding a new part (like fire), give it its own `ELEMENTALS_TEST` value.
10. **`Changes to be made.md` belongs to the user.** It's the user's own small to-do list. Read it, but only edit it when the user asks you to.
