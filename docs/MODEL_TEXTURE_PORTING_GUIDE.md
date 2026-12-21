# Model and texture porting guide

Modern Vampirism block and item models are ported to Forge 1.7.10 as standard Minecraft JSON model files under
`src/main/resources/assets/neorism/models/block/` and `models/item/`. Blockstate files live under
`assets/neorism/blockstates/`. No external model library is used.

## Block model rendering

`com.marrybye.neorism.client.render.JsonBlockModelRenderer` implements `ISimpleBlockRenderingHandler` and
`IItemRenderer` and is registered in `ClientProxy.init`.

- Blocks extending `BlockModeled` use `JsonBlockModelRenderer.RENDER_ID` as their render type.
- `BlockTent` also returns the same render type.
- JSON files may use `parent`, `textures`, `elements`, `rotation`, `display`, `variants`, and `multipart`.
- Model references without a namespace first resolve in the `neorism` namespace and then in `minecraft`.
- Texture paths prefer `textures/block/<name>.png` or `textures/item/<name>.png`, then fall back to the legacy
  `textures/blocks/` and `textures/items/` folders.
- Material block names are resolved through `Block.blockRegistry`; unregistered development blocks fall back to the
  unlocalized name without the `tile.` prefix.

## Blockstates

Variant keys may be empty, `normal`, `meta=<n>`, or contain additional properties. The renderer selects variants in
this order:

1. `meta=<metadata>` and the low three bits variant for blocks that declare `meta=` variants.
2. The empty variant, then `normal`.
3. The first available variant.

Multipart states support `when` conditions with `meta`, `AND`, and `OR`. Variant `x` and `y` rotations are applied to
the model vertices. Multipart `when` keys for arbitrary block properties are ignored when the property is not
metadata.

## Particles and fallback rendering

`BlockParticleHelper` chooses a valid icon from `BlockNeorism.getFallbackParticleIcon()`, the block icon, or a safe
material fallback. It does not call any external model registry.

## Assets and provenance

- Keep the existing texture and model files unchanged unless replacing them with an upstream or Mojang asset.
- Never generate textures or models by hand.
- Keep the three asset domains separate: `neorism`, `factionapi`, and `neorismguide`.
- Blockstates and models must remain valid UTF-8 JSON. The loader tolerates a UTF-8 byte order mark.
