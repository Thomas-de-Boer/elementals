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
   - Use the folders: Bending Styles, Paths, Dimensions, Items, Mechanics, Structures, Tech.
   - Link every new note from `Home.md`, except single abilities: link those only from their style's abilities note (like `Water Abilities.md`).
   - Also link a new note from its topic note (its bending style, [[Specials]], [[Temples]], etc.), so it joins the right cluster in the graph.
   - **Graph view:** Home, Summary, Open Questions, Plan of Action, Code Overview and Mod Setup are hidden from the graph (the filter in `.obsidian/graph.json`), so they don't tie everything together. Notes get their element's color from their name or folder (Water, Earth, Fire or Air in the path), so give element notes a name or folder with their element in it, or add them to the color groups.
   - Mark undecided things as "Not decided yet" in the note and list them in `Open Questions.md`.
4. **Code: ask before extras.** When coding the mod, don't add features, items or mechanics that aren't in the docs without asking first.
5. **Ask questions with the question tool.** Always ask questions with the multiple-choice question tool (AskUserQuestion, like in plan mode), never as plain text in a normal message.
6. **Update docs as you go.** Every decision the user makes (in chat or through the question tool) and every piece of code you build goes into the matching note right away, in the same step. Don't save it up for the end.
7. **Commit as you go.** Make small git commits throughout the work, one per finished, working step (for example: docs decisions, then each system once it compiles). Don't save one big commit for the end.
