# Neorism 1.7.10 - Project Context

## 1. Platform and dependencies

- **Platform:** Minecraft 1.7.10 with Forge `10.13.4.1614`, Gradle 9 with `gtnhgradle`, Java 25 with `jabel`.
- **Required mod dependencies:** MBUI `2.1.0` for the configuration screen, UniMixins `0.3.2`
  for the Mixin loader. Both are resolved from JitPack through `dependencies.gradle`.
- **Optional integrations:** Et Futurum Requiem, VillageNames, Not Enough Items, Combat Backport, and Villager Trades
  Backport. They are guarded at runtime and are never required to load the mod.
- **Removed dependencies:** GTNHLib, Hodgepodge, Angelica, lwjgl3ify, and WorldClimateController are not required by
  Neorism. Block JSON models use the built-in `JsonBlockModelRenderer`.

## 2. Modern Vampirism to 1.7.10 mapping

- **Capabilities to IEEP:** `IExtendedEntityProperties` implementations `FactionPlayerHandler`, `VampirePlayer`, and
  `HunterPlayer`, copied through `PlayerEvent.Clone`.
- **Network:** `SimpleNetworkWrapper` on channel `"neorism"`, packets implement `IMessage` and `IMessageHandler`.
- **Blocks and models:** `ISimpleBlockRenderingHandler` and `IItemRenderer` in `JsonBlockModelRenderer` for JSON
  blockstates and models; `TileEntitySpecialRenderer` for tile entity effects; `IItemRenderer` for 3D item models.
- **AI:** modern `Brain` and `Goal` concepts map to `EntityAIBase` and `EntityAITasks`.
- **UI:** MBUI configuration provider and screen only. Gameplay screens and containers use vanilla-style Minecraft
  controls (`NeorismButton`) and the ported Vampirism textures.
- **Config:** every field in `Config` is exposed in `NeorismConfigProvider`, including `biomeVelmorraId`. Debug logging
  is gated by `Config.enableDebugLogging` and is off by default.
- **Audit hardening:** packets are registered once and validated server-side, player state survives clone and logout,
  static world registries are per-world and cleaned on unload, minion data/controllers mark storage dirty on mutation,
  and generated Velmorra portals persist in `VelmorraPortalWorldData`. Client rendering restores OpenGL state and
  display lists on resource reload.
- **Localization:** the `neorism`, `factionapi` and `neorismguide` domains ship native 1.7.10 `en_US.lang` and
  `ru_RU.lang` files with matching keys.

## 3. Resources and reference material

- **Reference source:** workspaces `docs/reference/vampirism/` contains the upstream `vampirism`, `vampirism-api`,
  `faction`, and `faction-api` sources, including data files and raw models.
- **Project assets:** committed under `src/main/resources/assets/neorism/`, `assets/factionapi/`, and
  `assets/neorismguide/`, with block and item JSON models under `assets/neorism/models/`.
- **Local reports:** workspace `docs/reports/neorism/` is local only and is never committed.
