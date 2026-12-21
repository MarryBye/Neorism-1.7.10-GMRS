# Neorism

Backport of Vampirism: Become a Vampire to Minecraft 1.7.10 on Forge.

Neorism brings the modern vampire and vampire hunter progression to 1.7.10: faction levels and skill trees, blood
thirst, the Velmorra dimension, a three-phase Dracula boss, vampire forests and world structures, village capture,
faction-aware trading, accessory refinements, and Lord minion management. All bundled UI, guide, and faction language
domains ship as native 1.7.10 `.lang` files in English and Russian. It is an independent, unofficial backport, not the
upstream mod. See `docs/FEATURES.md` for the full feature list.

## Requirements

| Dependency | Minimum version | Manual download |
| --- | --- | --- |
| Minecraft | 1.7.10 | [Minecraft download](https://www.minecraft.net/en-us/download) |
| Minecraft Forge | 10.13.4.1614 | [Forge downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html) |
| MBUI | 2.1.0 | [GitHub releases](https://github.com/MarryBye/MBUI-1.7.10-GMRS/releases) |
| UniMixins | 0.3.2 | [GitHub releases](https://github.com/LegacyModdingMC/UniMixins/releases) |

MBUI provides the configuration screen. UniMixins provides the Mixin loader.

Optional integrations are detected at runtime: [Combat Backport](https://github.com/MarryBye/CombatBackport-1.7.10-GMRS/releases), [Villager Trades Backport](https://github.com/MarryBye/VillagerTradesBackport-1.7.10-GMRS/releases), [VillageNames](https://github.com/GTNewHorizons/VillageNames), [Et Futurum Requiem](https://github.com/GTNewHorizons/Et-Futurum-Requiem), and [Not Enough Items](https://github.com/GTNewHorizons/NotEnoughItems).

## Compatible mods

Tested with Combat Backport, Villager Trades Backport, VillageNames, Et Futurum Requiem, and Not Enough Items. The mod
also loads and runs without any optional integration installed.

## Installation

### From a release

1. Download `Neorism-<version>-1.7.10-GMRS.jar` from
   [Releases](https://github.com/MarryBye/Neorism-1.7.10-GMRS/releases). The plain jar is the playable one; the `-dev`
   and `-sources` jars are not playable.
2. Put it in the `mods/` folder of the instance.
3. Add every dependency from the Requirements table to the same `mods/` folder.
4. Start the game with Forge 1.7.10.

### From source

1. Install JDK 25. The build pins it in `.java-version` and `gradle/gradle-daemon-jvm.properties`.
2. Build the mod:

   ```bash
   ./gradlew build
   ```

3. The playable jar is written to `build/libs/` as `Neorism-<version>-1.7.10-GMRS.jar`. Gradle resolves the
   dependencies from `dependencies.gradle` through remote Maven and JitPack repositories, and assets are part of the
   repository. Do not place dependency jars in `libs/`.
4. `./gradlew runClient` starts a development client with the dependencies already on the classpath.

## Credits

Original mod: Vampirism: Become a Vampire by maxanier and TeamLapen, available at
https://github.com/TeamLapen/Vampirism.

Backport: MarryBye. Do not report backport bugs, crashes, or compatibility problems to the original authors; they are
not involved with Neorism and do not support it.

## Licence

Code is LGPL-3.0. Textures, models, narrative content, and sounds keep the original Vampirism licences. Commercial use
is not allowed. See [LICENSE](LICENSE), `licenses/CODE_LICENSE`, `licenses/ASSET_LICENSE`, and `licenses/NARRATIVE_LICENSE`.
