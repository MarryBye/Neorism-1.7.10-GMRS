# Neorism features

Backport of the modern Vampirism feature set to Minecraft 1.7.10. Every mechanic follows the upstream source; this file
lists what is available in game.

## Factions and skill trees

- **Vampires**
  - Levels 1-14 through the Altar of Inspiration and the Altar of Infusion.
  - Vampire Lord levels 1-5: advance through the Vampire Taskmaster with Pure Blood (Tier 5) and gold ingots; Barons
    drop Pure Blood matching their level.
  - Blood thirst, fangs, biting NPCs and players, and vulnerability to sunlight, garlic, fire, and holy water. A fang
    crosshair replaces the crosshair over a valid bite target and drains from red to white as the target loses blood.
  - Radial ability menu with active and passive skills: bat form, dash, vampire rage, vampire vision, freezing,
    teleportation, and a swarm of bats.
  - Down but not out: a vampire of level 4 or higher goes down instead of dying, unless a hunter, a stake or a damage
    that is not on the list of the original kills them. After 60 seconds (30 with Swift Resurrection) they can resurrect
    for all but one of their blood points. Leaving the game while down is death.
  - Neonatal weakness: a resurrected vampire has Slowness I and Weakness I for 2 minutes, 1 minute with the matching
    skill, and dies normally meanwhile.
  - The sun weakens from level 2, causes nausea from level 3 and hurts from level 4, as in the original.
  - Vampires do not breathe. Water weakens them: running water as in the original; deviation: also any water over the
    head, where they dig slowly too. Water Resistance removes both.
  - Blood by victim: animals have the values of the original. Deviation: people (villagers, traders, hunters,
    mercenaries, illagers, witches, players) have 24 and give 4 with a bite, a cow 1. Mobs of RetroMC Renewed have
    blood as well; undead, golems and machines have none.
  - Blood that does not fit goes into bottles and flasks: started ones first, then empty ones, in the main hand, the
    second hand, the inventory and bags.
  - Undead mobs leave vampires alone until they are hit. Deviations: in the original zombies, skeletons and
    creepers do, here all undead but the Wither, and no creepers. Vampires and Barons do not attack vampires either, and Barons do not
    duel each other. Dracula and the Vampire Mother fight everybody.
  - Umbrellas shield from the sun in either hand. Deviations: they can be dyed in all 16 colours (the one
    of the original is black) and do not slow down.
  - Bats can place blocks. Deviation: in the original they cannot. Other items still cannot be used in bat form.
  - A Garlic Injection, by hand or in the Injection Chair, cures a vampire of any level; a second one makes a hunter.
  - Blood exhaustion has the factor 0.7 of the original. Deviation: it falls with the level, down to half, while it
    rises in the original. RetroMC Renewed makes jumps, attacks and broken blocks cost as little as in modern versions.
- **Vampire hunters**
  - Levels 1-14 through Hunter Trainers and Hunter Intel tasks.
  - Hunter Lord levels 1-5 for experienced hunters.
  - Garlic diffusers, holy water, crosses, stakes, crossbows, and bolt quivers.
- **Workstations:** the Hunter Weapon Table is a crafting table, because the recipes of the original weapon table are
  ordinary ones here; the Hunter Table needs no other blocks around it. The Vapor Still, Alchemy Table, Blood Grinder,
  Blood Sieve, Blood Infuser and Fabric Filter have no function yet: they cannot be crafted and are not listed, but
  remain in worlds that have them.
- **Accessory refinements:** Amulet, Ring and Obi Belt slots in the faction menu, which shows the inventory too, are server-validated, synchronised on
  login and clone, and apply duration, cooldown, blood and ability bonuses with wear.
- **Lord minions:** `[M]` opens a server-validated minion container when looking at a minion, or the minion management
  screen otherwise. Lords can summon, recall, free slots, allocate level stats and cycle tasks (follow, stay, defend
  area, protect, collect resources) while equipment and inventory persist across restarts. A fallen minion keeps its
  slot, level, stats and items and can be summoned again after 220 seconds, 176 with the Minion Recovery skill.

## Velmorra pocket dimension

- **Dracula's realm (dimension -25):** eternal twilight, thick crimson-violet fog, a dark sky, and ancient stone
  monoliths.
- **Portal ruins** generate in any land biome of the Overworld, on a grid of 125 chunks, with a 3 wide by 4 high gothic
  frame. The portal is opened at the Velmorra Altar with an Infused Ritual Knife by a Vampire Lord Rank 5. Pure Blood
  veil whispers point to known ruins or to the place where the closest ones will generate. Velmorra is a Vampire Lord
  endgame dimension, so Hunter Lords cannot ignite the altar.
- **Return portal** opens after Dracula is defeated inside a matching 3 wide by 4 high frame. Players return next to the
  portal they entered through, or to their bed or the world spawn if it is blocked. If the castle is disabled, a return
  portal generates near the entry point.
- **Collapse:** Dracula's death starts a 10 minute countdown with warnings, tremors and a closing red fog. At the end
  everybody still inside is thrown out, all opened portals close and the dimension is deleted. The next visitor enters
  a new Velmorra with different terrain, a fresh castle and a new Dracula. Players who logged out inside the old realm
  are returned to the Overworld.
- Velmorra has no iron, redstone or obsidian deposits.

## Lord Dracula boss

Three phases:

1. Protective barrier, arrows reflected at 180 degrees, vampire retinue, 40% resistance to direct damage.
2. Swarms of blood bats, bat swarm dash with blindness, backstab teleport, volleys of dark blood projectiles.
3. Mist form when hit by explosion damage, radial blood siphon from nearby creatures, circular blood waves.

Phase transitions push and damage everything nearby. The canonical drop is 15-48 Sovereign Blood, used for
Blood-Infused Netherite, enhanced and refined Blood-Infused Iron Blocks, and Blood Chalices.

## Vampire Forest and world structures

- **Vampire Forest biome:** dense violet fog, dark spruce and cursed spruce trees with leaves,
  fruit, and saplings, cursed earth, ambient sounds, and vampire and bat spawns.
- **Vampire crypts:** underground brick halls with coffins and Baron mini-bosses, entered through a ladder shaft.
- **Altar ruins:** ancient stone shrines on the surface.
- **Hunter camps:** (deviation: 56% fewer than in the original) tent spawners, campfires, supply chests, and Hunter Trainers. A tent sends at most 4 hunters and 1 advanced hunter
  before a day passes without a new one. Tents inside of villages send none.
- **Hunter outpost towers:** three-storey fortified towers with firing slits, loot chests (crossbows, bolts, garlic,
  holy water, hunter axes), and guard patrols.

## Vampire Barons and finders

- **Vampire Barons, levels 1-5:** procedural gothic names and titles above the head in the active game language, spawn
  rarity that scales with level, unique combat abilities (bat swarm, blood siphon, shadow dash, vampire rage), and Pure
  Blood drops of the matching tier.
- **Blood Finder:** dowsing instrument locating the nearest Vampire Baron, with a shift-use level filter.
- **Garlic Finder:** right-click detector for garlic diffusers and garlic plants within 16 blocks.

## Village capture and faction trading

- **Faction totems:** capture villages for vampires or hunters through a timed 5 minute Tug-of-War battle.
  Killing enemy defenders fills the capture bar by a fixed step while killing attackers rolls it back; reaching full
  capture wins immediately, otherwise the defenders win when time expires. Escalating reinforcement waves spawn from
  both sides just outside the village boundary on valid surface ground. The totem beam shows defender color from the
  bottom and attacker color from the top, with the split moving smoothly with capture progress. Capture duration,
  kills needed to fill the bar, and per-side live NPC cap are configurable. A boss-bar HUD shows the remaining time
  and capture percentage while near an active raid.
- **Neutral mercenaries:** neutral villages maintain a garrison of Neutral Mercenaries with a villager-with-arms
  model and their own weapons. Basic mercenaries carry pitchforks and veterans carry iron swords; both vampires and
  hunters can raid neutral villages. Neutral mercenaries defend neutral villages during raids and in peacetime.
- **Village golems:** golems adapt to the controlling faction. Hunter-commanded golems are tougher, faster, hit
  harder and prioritise enemies attacking hunters; vampire-controlled golems are faster, slightly tougher, fight
  hunters, neutral mercenaries and non-vampire players, and prioritise enemies attacking vampires; neutral villages
  keep default golem stats and behaviour. Golems never open doors, trapdoors or gates and never build or fly. A fixed
  melee attack goal replaces the vanilla animation-breaking cooldown bug.
- **Faction NPC traversal:** hunters, neutral mercenaries and vampires open wooden doors, trapdoors and fence gates
  and close them behind when the doorway is clear. Hunters and mercenaries place temporary ladders, step blocks and
  bridges only in empty air or water; the blocks vanish after 25 seconds or when their owner dies, with no drops.
  Vampires transform into a bat leap to fly over walls, fences and trenches. Golems use stepped pathfinding only.
- **Raid AI:** garrison fighters of every defending faction and village golems are mobilized with an extended home
  radius. NPCs scan a 32-block radius for raid targets, prefer directly reachable enemies, use their traversal
  abilities for hard-to-reach enemies and advance by stepped waypoints toward the totem or distant fights. Enemies
  that cannot be reached for about four seconds are ignored for 15 seconds and dropped; golems use a 60-tick timeout.
- **NPC strength:** vampires, hunters and neutral mercenaries share one health and one damage factor (`NpcBalance`), so
  early equipment is enough against them and neither side gains from it. In the wild they are also slower, so a vampire
  is a bit faster than a zombie but a walking player gets away from it, and only a quarter of the weapon bonus counts.
  Village troops keep full speed and weapons. Vampires have no permanent Resistance. Barons in the wild, Dracula and the Vampire Mother keep their full strength; a Baron that fights in a raid does not. Blood
  bats have 3 health, so one good hit with any weapon kills them.
  Deviation: troops of villages, garrisons and raiders alike, hit 22% weaker, and crossbows of NPCs and the blood
  projectiles of Barons are shot 27% less often.
- **Infection:** a hit of a Baron, Dracula or the Vampire Mother infects a player without a faction with Sanguinare Vampiris in one case of seven. The
  victim is 15% slower until cured. Hits of ordinary vampires, blood bats, minions and hunters leave no effects.
  Deviations: the original also takes 4 attack damage, and there ordinary vampires infect with a bite that the player
  does not see. Without Barons a player becomes a vampire with a Vampire Fang or a Sanguinare Injection.
- **Natural spawning:** only in the overworld and in Velmorra, never in the Nether, the End or dimensions of other mods.
  Vampires, blood bats and hunters are in the monster list of the biomes and share the monster cap,
  so animals and ordinary bats keep their own. Blood bats are rare in the overworld (weight 10 of about 570) and more
  common in the Vampire Forest and Velmorra. They despawn like every other monster. Hunters spawn on the surface at any
  time, two at most in one area. In the Mystic Grove, Ominous Woods and Tainted Land, where other monsters are few,
  vampires (weight 2 instead of 25), blood bats (1 instead of 10) and hunters (1 instead of 7) are
  rarer, and the advanced ones do not spawn.
- **Raid balance:** vampires, hunters and neutral mercenaries of the same level are equally strong. Vampires spawn at most
  one Baron. Reinforcements of either side come every 18 seconds at level 1 and every 10 seconds at level 8, as long as
  the side is below its cap of living fighters: 3 at level 1, 7 at level 8. The capture bar never asks for more kills
  than half of the defenders who can come. The attackers arrive as a war party that matches the garrison, so a
  raid of equal level usually holds for the defenders and a player on either side decides it.
- **Totem in every village:** the plaza is part of the village layout. A village whose layout has no room for it, however
  small, gets one on free ground next to its centre once a player comes near. This also covers existing worlds.
- **Garrison:** 2 guards at village level 1 up to 5 at level 8. Losses are replaced one at a time. After a fighter of the
  village falls or a new one arrives, neither guards nor patrols follow for 40 seconds. A village upgrade
  replaces the whole garrison with recruits of the new level. After a raid the winners stay as garrison, while beaten
  attackers leave the village and despawn like wild mobs.
- **Raid self-defence:** faction NPCs prioritize active raid participants, but fall back to retaliating against
  ordinary attackers when no raid target is available, even outside their home radius. Outside raids, hostile
  factions engage visible enemies or enemies within 14 blocks on the same level, without aggro through deep stone.
- **Starting raids:** only players start faction raids, with their totem click or the command; villages are never raided
  on their own. A global chat message names the village, coordinates, and attacking faction. Players of either faction can
  join and contribute kills to their side. Several villages can be under raid at the same time, and a raid pauses while no
  player is within 96 blocks.
- **Level of generated villages:** a new village gets a random defense level from 1 to 8. Levels 3 and 4 make up half of
  the villages, levels 7 and 8 together 8%.
- **Villagers in raids:** villagers can be hurt in a raid like at any other time. A raid
  puts the village under raid: villagers hide in their houses until it is over and celebrate when the defenders win. No
  faction raid can start while another raid, for example one of illagers, is running in the village. When defenders win the villagers remain unchanged; a vampire victory converts the villagers into
  vampire-controlled villagers with vampire trades; a hunter victory cures them and applies hunter protection with a
  hunter trainer.
- **Trading rules:**
  - neutral villages trade with humans and hunters; vampires are refused, except by
    converted villagers;
  - vampire villages trade only with vampires, disguised ones included;
  - hunter villages trade only with vampire hunters.
- **Village names:** the VillageNames integration loads with the correct mod id, generates settlement names, and stores
  the chosen name on the totem so it survives restarts.
- **Trading:** custom trades and workstations keep the faction ownership of the settlement.

## Integration

| Mod | Integration |
| --- | --- |
| RetroMC Renewed | required, configuration screen |
| UniMixins | required Mixin loader |
| Et Futurum Requiem | not possible at the moment: RetroMC Renewed 1.5.0 does not start with it |
| VillageNames | village structure, vampire and hunter settlement names, NPC names |
| Not Enough Items | recipe and information handlers for cauldron, altars, tables, and structures |
| Thaumcraft 4 | aspects for all items, blocks and mobs |
| RetroMC Renewed, combat | 1.9+ combat: cooldowns, weapon speed, shields, Sweeping Edge, offhand; vampire weapons and fangs |
| RetroMC Renewed, villages | 1.14+ trading: villager levels, workstations, trade rebalance; villagers hide during raids, one raid at a time, 15% off emerald prices for hunters in hunter villages, converted villagers keep their own trades; the village totem and the hunter trainer house appear in its modern villages |

## Interface and configuration

- Every option in `Config` is available from the RetroMC Renewed configuration screen, including `enableDebugLogging`, which is off
  by default, and both biome IDs. Diagnostic log categories write only when the master switch and their category are
  enabled.
- Gameplay screens and container controls use the base Minecraft widget style and the ported Vampirism textures; RetroMC Renewed
  is used only for the configuration screen. The action radial supports binding the primary and secondary action
  slots; rebindable shortcuts cover the radial menu, faction menu, minion menu, skills, ammo selection, biting, vision
  and wings.
- JSON block and item models are rendered by the built-in `JsonBlockModelRenderer`.
- All text is localised in English and Russian through native `.lang` files shared across the `neorism`, `factionapi`
  and `neorismguide` asset domains.
