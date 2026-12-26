# Neorism 1.7.10 - Backport Roadmap

Backport of Vampirism: Become a Vampire and FactionAPI from the workspace `reference/vampirism/` sources to Forge
1.7.10.

## Completed phases

- [x] **Phase 0: Project setup and legal** - Gradle 9, RFG, Java 25 with Jabel, package `com.marrybye.neorism`,
  attribution to maxanier and TeamLapen.
- [x] **Phase 1: Core registries and network** - `ModItems`, `ModBlocks`, `ModEntities`, `ModPotions`, `ModAttributes`,
  `ModSounds`, `ModDamageSource`, `PacketHandler`, and creative tabs.
- [x] **Phase 2: Faction framework and IEEP** - `de.teamlapen.faction.api`, `FactionPlayerHandler`, factions, and
  disguises.
- [x] **Phase 3: Blood and feeding** - `BloodStats`, `NO_BLOOD`, `IBiteableEntity`, and feeding rules.
- [x] **Phase 4: Vampire progression, sun and garlic** - `VampireLeveling`, `SundamageRegistry`, `SUNSCREEN`,
  `GarlicHandler`, and Sanguinare Vampiris.
- [x] **Phase 5: Hunter progression and basics** - `HunterPlayer`, `HunterLeveling`, `HunterIntel`, and trainer trades.
- [x] **Phase 6: Actions and skill trees** - `ActionHandler`, skill tree DAG, `SkillsScreen`, radial action selection,
  and `FactionMenuScreen`.
- [x] **Phase 7: Arsenal, weapons and armors** - vampire and hunter weapons, crossbows, armors, cloaks, and tools.
- [x] **Phase 8: Blocks, altars and models** - modeled blocks through `JsonBlockModelRenderer`, tile entities,
  coffins, altars, totems, diffusers, and JSON block models.
- [x] **Phase 9: Entities, mobs and bosses** - vampires, hunters, converted villagers, Blood Bats, Dracula, and AI.
- [x] **Phase 10: Lordship and minions** - lord ranks, minion tasks, and the minion management screen.
- [x] **Phase 11: Worldgen, biome and structures** - Vampire Forest biome, crypts, altars, camps, towers, huts,
  dungeons, Mother Trees, and Velmorra.
- [x] **Phase 12: Client HUD, GUI and overlays** - HUD overlays, configuration screen, vanilla-styled gameplay controls, appearance screen,
  and Blood Vision.
- [x] **Phase 13: Villages and territory control** - faction villages, capture, raids, and territory rules.
- [x] **Phase 14: Optional integrations** - Et Futurum Requiem, Combat Backport, Villager Trades Backport,
  VillageNames, and Not Enough Items.
- [x] **Phase 15: Client testing audit and polish** - 64x64 NPC models, 2D and 3D item models, tooltips, and
  compatibility checks.

## Remaining work

- [ ] **Phase 16: Live gameplay verification and canonical parity fixes**
  - [x] Automated audit hardening pass for network validation, persistence, saving, combat, AI, GUI/rendering, worldgen and localisation.
  - [x] Automated formatting/build, client launch (`runClient`, `runClient25`) and dedicated server launch (`runServer25`) verification passed; VillageNames loads with the correct mod id.
  - [ ] Manual in-game gameplay verification on the current dependency set.
  - [ ] Compare remaining mechanics, models, and textures against `reference/vampirism/`.
