# Mod Setup

- **Loader:** Fabric (favorite loader, built things with it before)
- **Minecraft version:** 26.3 (newest)
  - Minecraft is unobfuscated since 26.1, so the official Mojang names are used.
  - Check that Fabric API supports 26.3 before starting to code.
- **Project location:** the `elementals/` root folder, with `docs/` (this vault) inside it.
- **Template:** the user makes the general mod setup from the Fabric site (this sets the mod ID and package).
- **Language:** Java
- **Template options:**
  - Kotlin Programming Language: off
  - Data Generation: on (recipes, loot tables for skill books, tags, translations)
  - Split client and common sources: on (keeps client-only code out of the server)
  - Kotlin Build Script: off (Groovy build script)
- **Multiplayer:** the mod must work in multiplayer, so the logic is server side.

See [[Plan of Action]].
