# Neorism

Backport of Vampirism: Become a Vampire to Minecraft 1.7.10 on the GT New Horizons stack.

Neorism brings the modern vampire and vampire hunter progression to 1.7.10: faction levels and skill trees, blood
thirst, the Velmorra dimension, a three-phase Dracula boss, vampire forests and world structures, village capture, and
faction-aware trading. It is an independent, unofficial backport, not the upstream mod. See `docs/FEATURES.md` for the
full feature list.

## Requirements

Neorism runs on Minecraft 1.7.10 with Forge 10.13.4.1614 and the GT New Horizons runtime stack. Every entry below is
mandatory: the mod does not work without it.

| Dependency | Minimum version | Manual download |
| --- | --- | --- |
| Minecraft Forge | 10.13.4.1614 | [Forge 1.7.10 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html) |
| lwjgl3ify | 3.1.1 | [Modrinth](https://modrinth.com/mod/lwjgl3ify) |
| UniMixins | 0.3.2-all | [Modrinth](https://modrinth.com/mod/unimixins) |
| GTNHLib | 0.12.17 | [Modrinth](https://modrinth.com/mod/gtnhlib) |
| Hodgepodge | 2.8.23 | [Modrinth](https://modrinth.com/mod/hodgepodge) |
| Angelica | 2.2.52 | [Modrinth](https://modrinth.com/mod/angelica) |
| MBUI | 2.0.0 | [GitHub releases](https://github.com/MarryBye/MBUI-1.7.10-GMRS/releases) |
| WorldClimateController | 0.1.0 | [GitHub releases](https://github.com/MarryBye/WorldClimateController-1.7.10-GMRS/releases) |

lwjgl3ify provides the Java 25 runtime and UniMixins provides Mixin; neither can be skipped. MBUI and WorldClimateController are our own
library, so download the release jar rather than adding it as a Gradle dependency.

Optional integrations: [Combat Backport](https://github.com/MarryBye/CombatBackport-1.7.10-GMRS/releases),
[Villager Trades Backport](https://github.com/MarryBye/VillagerTradesBackport-1.7.10-GMRS/releases), VillageNames,
Et Futurum Requiem, and Not Enough Items. They are detected at runtime and are not required to play.

## Installation

### From a release

1. Download `Neorism-<version>-1.7.10-GMRS.jar` from
   [Releases](https://github.com/MarryBye/Neorism-1.7.10-GMRS/releases). The plain jar is the playable one; the `-dev`
   and `-sources` jars are not.
2. Put it in the `mods/` folder of the instance.
3. Add every dependency from the table above to the same `mods/` folder.
4. Start the game with Forge 1.7.10.

### From source

1. Install JDK 25. The build pins it in `.java-version` and `gradle/gradle-daemon-jvm.properties`.
2. Build the mod:

   ```bash
   ./gradlew build
   ```

3. The playable jar is written to `build/libs/` as `Neorism-<version>-1.7.10-GMRS.jar`. Gradle resolves the
   dependencies from `dependencies.gradle`; assets are part of the repository, so the build downloads nothing else.
   Do not place dependency jars in `libs/`.
4. `./gradlew runClient` starts a development client with the dependencies already on the classpath.

## Credits

Original mod: [Vampirism: Become a Vampire](https://github.com/TeamLapen/Vampirism) by
[maxanier](https://github.com/maxanier) and [TeamLapen](https://github.com/TeamLapen).

Backport: MarryBye. Do not report backport bugs, crashes, or compatibility problems to the original authors; they are
not involved with Neorism and do not support it.

## Licence

Code is LGPL-3.0. Textures, models, narrative content, and sounds keep the original Vampirism licences. Commercial use
is not allowed. See `LICENSE`, `licenses/CODE_LICENSE`, `licenses/ASSET_LICENSE`, and `licenses/NARRATIVE_LICENSE`.
