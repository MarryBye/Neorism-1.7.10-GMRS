# Neorism features

Backport of the modern Vampirism feature set to Minecraft 1.7.10. Every mechanic follows the upstream source; this file
lists what is available in game.

## Factions and skill trees

- **Vampires**
  - Levels 1-14 through the Altar of Inspiration and the Altar of Infusion.
  - Vampire Lord levels 1-5: rise above ordinary vampires by defeating Barons and obtaining Sovereign Blood from
    Dracula.
  - Blood thirst, fangs, biting NPCs and players, and vulnerability to sunlight, garlic, fire, and holy water.
  - Radial ability menu with active and passive skills: bat form, dash, vampire rage, vampire vision, freezing,
    teleportation, and a swarm of bats.
- **Vampire hunters**
  - Levels 1-14 through Hunter Trainers and Hunter Intel tasks.
  - Hunter Lord levels 1-5 for experienced hunters.
  - Garlic diffusers, holy water, crosses, stakes, crossbows, and bolt quivers.

## Velmorra pocket dimension

- **Dracula's realm (dimension -25):** eternal twilight, thick crimson-violet fog, a dark sky, and ancient stone
  monoliths.
- **Portal ruins** generate in the Vampire Forest of the Overworld. The portal is opened with the canonical ritual that
  fills a Blood Chalice with Pure Blood tier 5.
- **Return portal** opens after Dracula is defeated.

## Lord Dracula boss

Three phases:

1. Protective barrier, arrows reflected at 180 degrees, vampire retinue, 40% resistance to direct damage.
2. Swarms of blood bats, bat swarm dash with blindness, backstab teleport, volleys of dark blood projectiles.
3. Mist form when hit by explosion damage, radial blood siphon from nearby creatures, circular blood waves.

Phase transitions push and damage everything nearby. The canonical drop is 15-48 Sovereign Blood, required for the
final Lord level.

## Vampire Forest and world structures

- **Vampire Forest biome:** dense violet fog compatible with Angelica, dark spruce and cursed spruce trees with leaves,
  fruit, and saplings, cursed earth, ambient sounds, and vampire and bat spawns.
- **Vampire crypts:** underground brick halls with coffins and Baron mini-bosses.
- **Altar ruins:** ancient stone shrines on the surface.
- **Hunter camps:** tent spawners, campfires, supply chests, and Hunter Trainers.
- **Hunter outpost towers:** three-storey fortified towers with firing slits, loot chests (crossbows, bolts, garlic,
  holy water, hunter axes), and guard patrols.

## Vampire Barons and finders

- **Vampire Barons, levels 1-5:** procedural gothic names and titles above the head, spawn rarity that scales with
  level, unique combat abilities (bat swarm, blood siphon, shadow dash, vampire rage), and Pure Blood drops of the
  matching tier.
- **Blood Finder and Garlic Finder:** tiered radars for locating Barons and Trainers by level.

## Village capture and faction trading

- **Faction totems:** capture villages for vampires or hunters, with raids, defender waves, and attacker waves.
- **Trading rules:**
  - neutral villages trade with humans and hunters; vampires are refused;
  - vampire villages trade only with vampires (converted villagers);
  - hunter villages trade only with vampire hunters.
- **Villager Trades Backport:** custom trades and workstations keep the faction ownership of the settlement.

## Integration

| Mod | Integration |
| --- | --- |
| Et Futurum Requiem | modern items, blocks, crossbows, and entities; ranged weapons and effects |
| GTNHLib | math, rendering, and particle helpers for blood and ritual effects |
| Hodgepodge | engine fixes and day/night light handling |
| Angelica | Sodium/Iris/Optifine-style render pipeline, vampire vision overlays, biome fog |
| VillageNames | village structure, vampire and hunter settlement names, NPC names |
| lwjgl3ify | LWJGL 3 input and Java 17-25 runtime |
| UniMixins | mixin loader for entity and rendering hooks |
| Combat Backport | 1.9+ combat: cooldowns, weapon speed, shields, Sweeping Edge, offhand; vampire weapons and fangs |
| Villager Trades Backport | 1.14+ trading: villager levels, workstations, trade rebalance; vampire villages and hunter trades |
