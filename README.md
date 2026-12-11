# Neorism

Backport of Vampirism: Become a Vampire to Minecraft 1.7.10 on the GT New Horizons stack.

Neorism brings the modern vampire and vampire hunter progression to 1.7.10: faction levels and skill trees, blood
thirst, the Velmorra dimension, a three-phase Dracula boss, vampire forests and world structures, village capture, and
faction-aware trading. It is an independent, unofficial backport, not the upstream mod. See `docs/FEATURES.md` for the
full feature list.

## Requirements

- Minecraft 1.7.10, Forge 10.13.4.1614
- lwjgl3ify, UniMixins, GTNHLib, Hodgepodge, Angelica
- Config UI for the in-game settings screen

## Build

```bash
./gradlew build
```

The jar is written to `build/libs/`. Dependencies are declared in `dependencies.gradle`. Assets are part of the
repository under `src/main/resources/assets/`; the build downloads nothing.

## Credits

Original mod: [Vampirism: Become a Vampire](https://github.com/TeamLapen/Vampirism) by
[maxanier](https://github.com/maxanier) and [TeamLapen](https://github.com/TeamLapen).

Backport: MarryBye. Do not report backport bugs, crashes, or compatibility problems to the original authors; they are
not involved with Neorism and do not support it.

## Licence

Code is LGPL-3.0. Textures, models, narrative content, and sounds keep the original Vampirism licences. Commercial use
is not allowed. See `LICENSE`, `licenses/CODE_LICENSE`, `licenses/ASSET_LICENSE`, and `licenses/NARRATIVE_LICENSE`.
