package com.marrybye.neorism.client.render;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.event.TextureStitchEvent;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Lightweight JSON block and item model renderer for Neorism.
 * Loads standard Minecraft blockstate/model JSON files from the mod resources
 * without requiring an external model library. Supports parent inheritance,
 * texture variables, element rotation, variant rotation and multipart states.
 *
 * Textures are stitched into the vanilla block atlas during TextureStitchEvent.Pre
 * and world rendering writes directly into the chunk renderer's Tessellator batch.
 */
public class JsonBlockModelRenderer
    implements ISimpleBlockRenderingHandler, IItemRenderer, IResourceManagerReloadListener {

    public static final int RENDER_ID = RenderingRegistry.getNextAvailableRenderId();
    public static final JsonBlockModelRenderer INSTANCE = new JsonBlockModelRenderer();

    private static final String[] FACES = { "north", "east", "south", "west", "up", "down" };

    private final Map<String, BlockstateDefinition> blockstateCache = new HashMap<String, BlockstateDefinition>();
    private final Map<String, ModelData> modelCache = new HashMap<String, ModelData>();
    private final Map<String, List<Quad>> selectionCache = new HashMap<String, List<Quad>>();
    private final Map<String, DisplayTransform> itemDisplayCache = new HashMap<String, DisplayTransform>();
    private final Map<String, IIcon> icons = new HashMap<String, IIcon>();

    private JsonBlockModelRenderer() {}

    @SubscribeEvent
    public void onTextureStitchPre(TextureStitchEvent.Pre event) {
        if (event == null || event.map == null || event.map.getTextureType() != 0) return;
        icons.clear();
        selectionCache.clear();
        itemDisplayCache.clear();
        Set<ResourceLocation> textures = new HashSet<ResourceLocation>();
        try {
            for (Object obj : Block.blockRegistry) {
                if (!(obj instanceof Block)) continue;
                Block block = (Block) obj;
                BlockstateDefinition definition = getBlockstate(blockKey(block));
                if (definition == null) continue;
                collectDefinitionTextures(definition, textures);
            }
        } catch (Throwable t) {
            ModLogger.debug("JsonBlockModelRenderer: Failed to gather model textures: %s", t.getMessage());
        }
        for (ResourceLocation texture : textures) {
            String iconName = iconNameFor(texture);
            if (iconName == null) continue;
            if (!assetExists(
                "assets/" + texture.getResourceDomain()
                    + "/textures/blocks/"
                    + iconName.substring(iconName.indexOf(':') + 1)
                    + ".png")) {
                ModLogger.debug("JsonBlockModelRenderer: Block atlas texture missing for %s", iconName);
                continue;
            }
            IIcon icon = event.map.registerIcon(iconName);
            if (icon != null) {
                icons.put(iconName, icon);
            }
        }
    }

    @Override
    public void onResourceManagerReload(IResourceManager resourceManager) {
        blockstateCache.clear();
        modelCache.clear();
        selectionCache.clear();
        itemDisplayCache.clear();
    }

    private void collectDefinitionTextures(BlockstateDefinition definition, Set<ResourceLocation> textures) {
        List<String> modelRefs = new ArrayList<String>();
        for (List<VariantEntry> entries : definition.variants.values()) {
            for (VariantEntry entry : entries) {
                if (entry.model != null) modelRefs.add(entry.model);
            }
        }
        for (MultipartCase part : definition.multipart) {
            for (VariantEntry entry : part.entries) {
                if (entry.model != null) modelRefs.add(entry.model);
            }
        }
        for (String ref : modelRefs) {
            ModelData data = getModelEntry(ref);
            if (data == null) continue;
            for (Quad quad : data.quads) {
                if (quad.texture != null) textures.add(quad.texture);
            }
        }
    }

    private static final class Quad {

        final float[][] positions = new float[4][3];
        final float[] us = new float[4];
        final float[] vs = new float[4];
        ResourceLocation texture;
        String iconName;
        String rawTexture;
        String cullface;
        int faceIndex;
        boolean noShade;
    }

    private static final class DisplayTransform {

        float rx, ry, rz;
        float tx, ty, tz;
        float sx = 1.0F, sy = 1.0F, sz = 1.0F;

        void apply() {
            GL11.glTranslatef(tx / 16.0F, ty / 16.0F, tz / 16.0F);
            if (rx != 0.0F) GL11.glRotatef(rx, 1.0F, 0.0F, 0.0F);
            if (ry != 0.0F) GL11.glRotatef(ry, 0.0F, 1.0F, 0.0F);
            if (rz != 0.0F) GL11.glRotatef(rz, 0.0F, 0.0F, 1.0F);
            GL11.glScalef(sx, sy, sz);
        }
    }

    private static final class ModelData {

        List<Quad> quads = Collections.emptyList();
        final Map<String, DisplayTransform> displays = new HashMap<String, DisplayTransform>();
        final Map<String, String> textures = new HashMap<String, String>();
    }

    private static final class VariantEntry {

        String model;
        float x;
        float y;
    }

    private static final class MultipartCase {

        JsonObject when;
        List<VariantEntry> entries = new ArrayList<VariantEntry>();
    }

    private static final class BlockstateDefinition {

        final Map<String, List<VariantEntry>> variants = new HashMap<String, List<VariantEntry>>();
        final List<MultipartCase> multipart = new ArrayList<MultipartCase>();
        boolean multipartState;
    }

    @Override
    public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
        if (block == null) return;
        renderItem(ItemRenderType.INVENTORY, new ItemStack(block, 1, metadata), renderer);
    }

    @Override
    public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId,
        RenderBlocks renderer) {
        int meta = world.getBlockMetadata(x, y, z);
        List<Quad> quads = getQuads(block, meta);
        if (quads.isEmpty()) {
            return renderer.renderStandardBlock(block, x, y, z);
        }

        Tessellator tess = Tessellator.instance;
        int brightness = block.getMixedBrightnessForBlock(world, x, y, z);
        int blockColor = block.colorMultiplier(world, x, y, z);
        float cr = (blockColor >> 16 & 255) / 255.0F;
        float cg = (blockColor >> 8 & 255) / 255.0F;
        float cb = (blockColor & 255) / 255.0F;

        for (Quad quad : quads) {
            if (quad.cullface != null && !renderer.renderAllFaces) {
                int face = faceIndex(quad.cullface);
                if (face >= 0 && !shouldSideBeRendered(world, x, y, z, face, block)) {
                    continue;
                }
            }
            IIcon icon = getIcon(quad);
            if (icon == null) continue;
            float shade = quad.noShade ? 1.0F : faceShade(quad.faceIndex);
            tess.setBrightness(brightness);
            tess.setColorOpaque_F(shade * cr, shade * cg, shade * cb);
            setNormal(tess, quad.faceIndex);
            for (int i = 0; i < 4; i++) {
                float[] p = quad.positions[i];
                tess.addVertexWithUV(
                    x + p[0],
                    y + p[1],
                    z + p[2],
                    icon.getInterpolatedU(quad.us[i] * 16.0F),
                    icon.getInterpolatedV(quad.vs[i] * 16.0F));
            }
        }
        return true;
    }

    private IIcon getIcon(Quad quad) {
        if (quad == null) return null;
        if (quad.iconName != null) {
            IIcon icon = icons.get(quad.iconName);
            if (icon != null) return icon;
        }
        return null;
    }

    private static String iconNameFor(ResourceLocation texture) {
        if (texture == null) return null;
        String path = texture.getResourcePath();
        String prefix = "textures/blocks/";
        if (!path.startsWith(prefix)) return null;
        String sub = path.substring(prefix.length());
        if (sub.endsWith(".png")) sub = sub.substring(0, sub.length() - 4);
        if (sub.isEmpty()) return null;
        return texture.getResourceDomain() + ":" + sub;
    }

    private static boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int face, Block block) {
        int stepX = faceStepX(face);
        int stepY = faceStepY(face);
        int stepZ = faceStepZ(face);
        return block.shouldSideBeRendered(world, x + stepX, y + stepY, z + stepZ, face);
    }

    private static int faceIndex(String name) {
        // Matches ForgeDirection ordinals used by block.shouldSideBeRendered.
        if ("down".equals(name)) return 0;
        if ("up".equals(name)) return 1;
        if ("north".equals(name)) return 2;
        if ("south".equals(name)) return 3;
        if ("west".equals(name)) return 4;
        if ("east".equals(name)) return 5;
        return -1;
    }

    private static int faceStepX(int face) {
        if (face == 5) return 1;
        if (face == 4) return -1;
        return 0;
    }

    private static int faceStepY(int face) {
        if (face == 1) return 1;
        if (face == 0) return -1;
        return 0;
    }

    private static int faceStepZ(int face) {
        if (face == 3) return 1;
        if (face == 2) return -1;
        return 0;
    }

    private static float faceShade(int face) {
        if (face == 1) return 1.0F;
        if (face == 0) return 0.5F;
        if (face == 4 || face == 5) return 0.6F;
        return 0.8F;
    }

    private static void setNormal(Tessellator tess, int face) {
        if (face == 1) tess.setNormal(0.0F, 1.0F, 0.0F);
        else if (face == 0) tess.setNormal(0.0F, -1.0F, 0.0F);
        else if (face == 2) tess.setNormal(0.0F, 0.0F, -1.0F);
        else if (face == 3) tess.setNormal(0.0F, 0.0F, 1.0F);
        else if (face == 4) tess.setNormal(-1.0F, 0.0F, 0.0F);
        else if (face == 5) tess.setNormal(1.0F, 0.0F, 0.0F);
    }

    @Override
    public boolean shouldRender3DInInventory(int modelId) {
        return true;
    }

    @Override
    public int getRenderId() {
        return RENDER_ID;
    }

    @Override
    public boolean handleRenderType(ItemStack item, ItemRenderType type) {
        return true;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
        if (type == ItemRenderType.INVENTORY) return false;
        return helper == ItemRendererHelper.ENTITY_ROTATION || helper == ItemRendererHelper.ENTITY_BOBBING
            || helper == ItemRendererHelper.EQUIPPED_BLOCK;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
        if (item == null) return;
        Block block = Block.getBlockFromItem(item.getItem());
        if (block == null) return;
        int meta = item.getItemDamage();
        List<Quad> quads = getQuads(block, meta);
        if (quads.isEmpty()) return;

        DisplayTransform display = getDisplayTransform(item, block, meta, type);

        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean prevLighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean prevNormalize = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL);
        boolean prevAlpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean prevDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

            switch (type) {
                case INVENTORY:
                    GL11.glTranslatef(8.0F, 8.0F, 0.0F);
                    GL11.glScalef(16.0F, -16.0F, 16.0F);
                    display.apply();
                    GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
                    break;
                case EQUIPPED:
                    GL11.glTranslatef(0.5F, 0.5F, 0.5F);
                    GL11.glRotatef(-45.0F, 0.0F, 1.0F, 0.0F);
                    GL11.glRotatef(100.0F, 1.0F, 0.0F, 0.0F);
                    GL11.glScalef(1.6F, -1.6F, 1.6F);
                    GL11.glTranslatef(0.0625F, -0.625F, 0.125F);
                    GL11.glRotatef(-90.0F, 1.0F, 0.0F, 0.0F);
                    GL11.glRotatef(180.0F, 0.0F, 1.0F, 0.0F);
                    GL11.glTranslatef(1.0F / 16.0F, 0.125F, -0.625F);
                    display.apply();
                    GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
                    break;
                case EQUIPPED_FIRST_PERSON:
                    GL11.glTranslatef(0.5F, 0.5F, 0.5F);
                    GL11.glScalef(2.5F, 2.5F, 2.5F);
                    GL11.glRotatef(-45.0F, 0.0F, 1.0F, 0.0F);
                    display.apply();
                    GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
                    break;
                case ENTITY:
                    GL11.glTranslatef(0.0F, 0.2F, 0.0F);
                    display.apply();
                    GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
                    break;
                default:
                    break;
            }

            // All block model textures are stitched into the vanilla block atlas.
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(TextureMap.locationBlocksTexture);
            drawQuads(quads);
        } finally {
            GL11.glPopMatrix();
            if (prevBlend) GL11.glEnable(GL11.GL_BLEND);
            else GL11.glDisable(GL11.GL_BLEND);
            if (prevCull) GL11.glEnable(GL11.GL_CULL_FACE);
            else GL11.glDisable(GL11.GL_CULL_FACE);
            if (prevLighting) GL11.glEnable(GL11.GL_LIGHTING);
            else GL11.glDisable(GL11.GL_LIGHTING);
            if (prevNormalize) GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            else GL11.glDisable(GL12.GL_RESCALE_NORMAL);
            if (prevAlpha) GL11.glEnable(GL11.GL_ALPHA_TEST);
            else GL11.glDisable(GL11.GL_ALPHA_TEST);
            if (prevDepth) GL11.glEnable(GL11.GL_DEPTH_TEST);
            else GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
        }
    }

    private DisplayTransform getDisplayTransform(ItemStack item, Block block, int meta, ItemRenderType type) {
        String key = displayKey(type);
        DisplayTransform itemDisplay = getItemModelDisplay(item, key);
        if (itemDisplay != null) return itemDisplay;
        ModelData modelData = getModelData(block, meta);
        DisplayTransform display = modelData == null ? null : modelData.displays.get(key);
        if (display != null) return display;
        return defaultDisplay(type);
    }

    private DisplayTransform getItemModelDisplay(ItemStack item, String key) {
        if (item == null || item.getItem() == null) return null;
        String registryName = Item.itemRegistry.getNameForObject(item.getItem());
        if (registryName == null || registryName.isEmpty()) return null;
        String cacheKey = registryName + "#" + key;
        if (itemDisplayCache.containsKey(cacheKey)) return itemDisplayCache.get(cacheKey);
        DisplayTransform result = null;
        try {
            String ns = Neorism.MODID;
            String path = registryName;
            int colon = registryName.indexOf(':');
            if (colon != -1) {
                ns = registryName.substring(0, colon);
                path = registryName.substring(colon + 1);
            }
            ModelData itemModel = getModelEntry(ns + ":item/" + path);
            if (itemModel != null) {
                result = itemModel.displays.get(key);
            }
        } catch (Throwable t) {
            ModLogger
                .debug("JsonBlockModelRenderer: Failed to load item display for %s: %s", registryName, t.getMessage());
        }
        itemDisplayCache.put(cacheKey, result);
        return result;
    }

    private static DisplayTransform defaultDisplay(ItemRenderType type) {
        DisplayTransform transform = new DisplayTransform();
        switch (type) {
            case INVENTORY:
                transform.rx = 30.0F;
                transform.ry = 225.0F;
                transform.sx = transform.sy = transform.sz = 0.625F;
                break;
            case EQUIPPED:
                transform.sx = transform.sy = transform.sz = 0.5F;
                break;
            case EQUIPPED_FIRST_PERSON:
                transform.sx = transform.sy = transform.sz = 0.4F;
                break;
            case ENTITY:
                transform.ty = 3.0F;
                transform.sx = transform.sy = transform.sz = 0.25F;
                break;
            default:
                break;
        }
        return transform;
    }

    private static String displayKey(ItemRenderType type) {
        switch (type) {
            case INVENTORY:
                return "gui";
            case EQUIPPED:
                return "thirdperson_righthand";
            case EQUIPPED_FIRST_PERSON:
                return "firstperson_righthand";
            case ENTITY:
                return "ground";
            default:
                return "fixed";
        }
    }

    private void drawQuads(List<Quad> quads) {
        Tessellator tess = Tessellator.instance;
        for (Quad quad : quads) {
            IIcon icon = getIcon(quad);
            if (icon == null) continue;
            tess.startDrawingQuads();
            tess.setColorOpaque_F(1.0F, 1.0F, 1.0F);
            setNormal(tess, quad.faceIndex);
            for (int i = 0; i < 4; i++) {
                float[] p = quad.positions[i];
                tess.addVertexWithUV(
                    p[0],
                    p[1],
                    p[2],
                    icon.getInterpolatedU(quad.us[i] * 16.0F),
                    icon.getInterpolatedV(quad.vs[i] * 16.0F));
            }
            tess.draw();
        }
    }

    private List<Quad> getQuads(Block block, int meta) {
        String blockKey = blockKey(block);
        int metaMasked = meta & 15;
        String cacheKey = blockKey + "#" + metaMasked;
        List<Quad> cached = selectionCache.get(cacheKey);
        if (cached != null) return cached;

        BlockstateDefinition definition = getBlockstate(blockKey);
        List<Quad> result = new ArrayList<Quad>();
        if (definition == null) {
            selectionCache.put(cacheKey, result);
            return result;
        }
        for (VariantEntry entry : selectEntries(definition, meta)) {
            ModelData model = getModelEntry(entry.model);
            if (model == null) continue;
            result.addAll(rotateQuads(model.quads, entry.x, entry.y));
        }
        result = Collections.unmodifiableList(result);
        selectionCache.put(cacheKey, result);
        return result;
    }

    private ModelData getModelData(Block block, int meta) {
        BlockstateDefinition definition = getBlockstate(blockKey(block));
        if (definition == null) return null;
        List<VariantEntry> entries = selectEntries(definition, meta);
        if (entries.isEmpty()) return null;
        return getModelEntry(entries.get(0).model);
    }

    private List<VariantEntry> selectEntries(BlockstateDefinition definition, int meta) {
        if (definition.multipartState) {
            List<VariantEntry> result = new ArrayList<VariantEntry>();
            for (MultipartCase current : definition.multipart) {
                if (matchesWhen(current.when, meta)) {
                    result.addAll(current.entries);
                }
            }
            return result;
        }
        if (definition.variants.isEmpty()) return Collections.emptyList();

        boolean hasMetaVariants = false;
        for (String key : definition.variants.keySet()) {
            if (key.startsWith("meta=")) {
                hasMetaVariants = true;
                break;
            }
        }
        if (hasMetaVariants) {
            String[] metaKeys = { "meta=" + meta, "meta=" + (meta & 7), "meta=0" };
            for (String key : metaKeys) {
                List<VariantEntry> entry = definition.variants.get(key);
                if (entry != null && !entry.isEmpty()) {
                    return entry;
                }
            }
        }
        String[] keys = { "", "normal" };
        for (String key : keys) {
            List<VariantEntry> entry = definition.variants.get(key);
            if (entry != null && !entry.isEmpty()) {
                return entry;
            }
        }
        return definition.variants.values()
            .iterator()
            .next();
    }

    private boolean matchesWhen(JsonObject when, int meta) {
        if (when == null) return true;
        if (when.has("AND")) {
            for (JsonElement element : when.getAsJsonArray("AND")) {
                if (!matchesWhen(element.getAsJsonObject(), meta)) {
                    return false;
                }
            }
            return true;
        }
        if (when.has("OR")) {
            for (JsonElement element : when.getAsJsonArray("OR")) {
                if (matchesWhen(element.getAsJsonObject(), meta)) {
                    return true;
                }
            }
            return false;
        }
        for (Map.Entry<String, JsonElement> entry : when.entrySet()) {
            String key = entry.getKey();
            String expected = entry.getValue()
                .getAsString();
            if ("meta".equals(key)) {
                if (!matchesMeta(expected, meta)) {
                    return false;
                }
            } else {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesMeta(String expected, int meta) {
        for (String part : expected.split("\\|")) {
            if (part.trim()
                .equals(String.valueOf(meta))) {
                return true;
            }
        }
        return false;
    }

    private String blockKey(Block block) {
        String name = Block.blockRegistry.getNameForObject(block);
        if (name == null || name.isEmpty()) {
            name = block.getUnlocalizedName();
            if (name.startsWith("tile.")) {
                name = name.substring(5);
            }
            if (name.startsWith(Neorism.MODID + ".")) {
                name = name.substring(Neorism.MODID.length() + 1);
            }
            return Neorism.MODID + ":" + name;
        }
        return name;
    }

    private BlockstateDefinition getBlockstate(String blockKey) {
        if (blockstateCache.containsKey(blockKey)) return blockstateCache.get(blockKey);
        BlockstateDefinition definition = null;
        try {
            String ns = Neorism.MODID;
            String path = blockKey;
            int colon = blockKey.indexOf(':');
            if (colon != -1) {
                ns = blockKey.substring(0, colon);
                path = blockKey.substring(colon + 1);
            }
            JsonObject root = readJson("assets/" + ns + "/blockstates/" + path + ".json");
            if (root != null) {
                definition = parseBlockstate(root);
            }
        } catch (Throwable t) {
            ModLogger.debug("JsonBlockModelRenderer: Failed to load blockstate %s: %s", blockKey, t.getMessage());
        }
        blockstateCache.put(blockKey, definition);
        return definition;
    }

    private BlockstateDefinition parseBlockstate(JsonObject root) {
        BlockstateDefinition definition = new BlockstateDefinition();
        if (root.has("variants")) {
            JsonObject variants = root.getAsJsonObject("variants");
            for (Map.Entry<String, JsonElement> entry : variants.entrySet()) {
                List<VariantEntry> entries = parseVariantList(entry.getValue());
                if (!entries.isEmpty()) {
                    definition.variants.put(entry.getKey(), entries);
                }
            }
        }
        if (root.has("multipart")) {
            definition.multipartState = true;
            for (JsonElement element : root.getAsJsonArray("multipart")) {
                JsonObject caseObj = element.getAsJsonObject();
                MultipartCase part = new MultipartCase();
                if (caseObj.has("when")) {
                    part.when = caseObj.getAsJsonObject("when");
                }
                if (caseObj.has("apply")) {
                    part.entries.addAll(parseVariantList(caseObj.get("apply")));
                }
                if (!part.entries.isEmpty()) {
                    definition.multipart.add(part);
                }
            }
        }
        return definition;
    }

    private List<VariantEntry> parseVariantList(JsonElement value) {
        List<VariantEntry> entries = new ArrayList<VariantEntry>();
        if (value.isJsonArray()) {
            for (JsonElement element : value.getAsJsonArray()) {
                VariantEntry entry = parseVariant(element);
                if (entry != null) entries.add(entry);
            }
        } else {
            VariantEntry entry = parseVariant(value);
            if (entry != null) entries.add(entry);
        }
        return entries;
    }

    private VariantEntry parseVariant(JsonElement element) {
        if (element == null || !element.isJsonObject()) return null;
        JsonObject obj = element.getAsJsonObject();
        if (!obj.has("model")) return null;
        VariantEntry entry = new VariantEntry();
        entry.model = resolveModelRef(
            obj.get("model")
                .getAsString(),
            Neorism.MODID);
        if (obj.has("x")) entry.x = obj.get("x")
            .getAsFloat();
        if (obj.has("y")) entry.y = obj.get("y")
            .getAsFloat();
        return entry;
    }

    private ModelData getModelEntry(String normalizedRef) {
        if (modelCache.containsKey(normalizedRef)) return modelCache.get(normalizedRef);
        ModelData model = null;
        try {
            model = loadModel(normalizedRef, 0);
        } catch (Throwable t) {
            ModLogger.debug("JsonBlockModelRenderer: Failed to load model %s: %s", normalizedRef, t.getMessage());
        }
        modelCache.put(normalizedRef, model);
        return model;
    }

    private ModelData loadModel(String normalizedRef, int depth) {
        if (depth > 32) return null;
        String ns = Neorism.MODID;
        String path = normalizedRef;
        int colon = normalizedRef.indexOf(':');
        if (colon != -1) {
            ns = normalizedRef.substring(0, colon);
            path = normalizedRef.substring(colon + 1);
        }
        JsonObject root = readJson("assets/" + ns + "/models/" + path + ".json");
        if (root == null && ns.equals(Neorism.MODID)) {
            root = readJson("assets/minecraft/models/" + path + ".json");
            if (root != null) ns = "minecraft";
        }
        if (root == null) return null;

        ModelData parentData = null;
        String parentRaw = root.has("parent") ? root.get("parent")
            .getAsString() : null;
        if (parentRaw != null && !parentRaw.startsWith("builtin/")) {
            String parentRef = resolveModelRef(parentRaw, ns);
            parentData = loadModel(parentRef, depth + 1);
        }

        Map<String, String> rawTextures = new HashMap<String, String>();
        Map<String, DisplayTransform> displays = new HashMap<String, DisplayTransform>();
        if (parentData != null) {
            rawTextures.putAll(parentData.textures);
            for (Map.Entry<String, DisplayTransform> entry : parentData.displays.entrySet()) {
                displays.put(entry.getKey(), copyTransform(entry.getValue()));
            }
        }
        collectTextures(root, rawTextures);
        collectDisplays(root, displays);

        ModelData data = new ModelData();
        data.displays.putAll(displays);
        data.textures.putAll(rawTextures);

        JsonArray elements = root.has("elements") ? root.getAsJsonArray("elements") : null;
        if (elements == null && parentData != null) {
            data.quads = copyQuadsWithTextures(parentData.quads, rawTextures);
        } else if (elements != null) {
            data.quads = parseElements(elements, rawTextures);
        }
        return data;
    }

    private List<Quad> copyQuadsWithTextures(List<Quad> source, Map<String, String> rawTextures) {
        List<Quad> result = new ArrayList<Quad>(source.size());
        for (Quad original : source) {
            Quad copy = new Quad();
            copy.rawTexture = original.rawTexture;
            copy.cullface = original.cullface;
            copy.faceIndex = original.faceIndex;
            copy.noShade = original.noShade;
            System.arraycopy(original.us, 0, copy.us, 0, 4);
            System.arraycopy(original.vs, 0, copy.vs, 0, 4);
            for (int i = 0; i < 4; i++) {
                copy.positions[i][0] = original.positions[i][0];
                copy.positions[i][1] = original.positions[i][1];
                copy.positions[i][2] = original.positions[i][2];
            }
            copy.texture = resolveTexture(copy.rawTexture, rawTextures);
            copy.iconName = iconNameFor(copy.texture);
            result.add(copy);
        }
        return result;
    }

    private static DisplayTransform copyTransform(DisplayTransform source) {
        DisplayTransform copy = new DisplayTransform();
        copy.rx = source.rx;
        copy.ry = source.ry;
        copy.rz = source.rz;
        copy.tx = source.tx;
        copy.ty = source.ty;
        copy.tz = source.tz;
        copy.sx = source.sx;
        copy.sy = source.sy;
        copy.sz = source.sz;
        return copy;
    }

    private void collectTextures(JsonObject root, Map<String, String> textures) {
        if (!root.has("textures")) return;
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("textures")
            .entrySet()) {
            if (entry.getValue()
                .isJsonPrimitive()) {
                textures.put(
                    entry.getKey(),
                    entry.getValue()
                        .getAsString());
            }
        }
    }

    private void collectDisplays(JsonObject root, Map<String, DisplayTransform> displays) {
        if (!root.has("display")) return;
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("display")
            .entrySet()) {
            if (!entry.getValue()
                .isJsonObject()) continue;
            JsonObject obj = entry.getValue()
                .getAsJsonObject();
            DisplayTransform transform = displays.get(entry.getKey());
            if (transform == null) {
                transform = new DisplayTransform();
                displays.put(entry.getKey(), transform);
            }
            if (obj.has("rotation")) {
                JsonArray arr = obj.getAsJsonArray("rotation");
                transform.rx = arr.get(0)
                    .getAsFloat();
                transform.ry = arr.get(1)
                    .getAsFloat();
                transform.rz = arr.get(2)
                    .getAsFloat();
            }
            if (obj.has("translation")) {
                JsonArray arr = obj.getAsJsonArray("translation");
                transform.tx = arr.get(0)
                    .getAsFloat();
                transform.ty = arr.get(1)
                    .getAsFloat();
                transform.tz = arr.get(2)
                    .getAsFloat();
            }
            if (obj.has("scale")) {
                JsonArray arr = obj.getAsJsonArray("scale");
                transform.sx = arr.get(0)
                    .getAsFloat();
                transform.sy = arr.get(1)
                    .getAsFloat();
                transform.sz = arr.get(2)
                    .getAsFloat();
            }
        }
    }

    private List<Quad> parseElements(JsonArray elements, Map<String, String> rawTextures) {
        List<Quad> result = new ArrayList<Quad>();
        for (JsonElement element : elements) {
            if (!element.isJsonObject()) continue;
            JsonObject elem = element.getAsJsonObject();
            if (!elem.has("from") || !elem.has("to")) continue;
            JsonArray from = elem.getAsJsonArray("from");
            JsonArray to = elem.getAsJsonArray("to");
            float x1 = from.get(0)
                .getAsFloat() / 16.0F;
            float y1 = from.get(1)
                .getAsFloat() / 16.0F;
            float z1 = from.get(2)
                .getAsFloat() / 16.0F;
            float x2 = to.get(0)
                .getAsFloat() / 16.0F;
            float y2 = to.get(1)
                .getAsFloat() / 16.0F;
            float z2 = to.get(2)
                .getAsFloat() / 16.0F;

            boolean noShade = elem.has("shade") && !elem.get("shade")
                .getAsBoolean();
            Rotation elementRotation = null;
            if (elem.has("rotation")) {
                JsonObject rot = elem.getAsJsonObject("rotation");
                if (rot.has("axis") && rot.has("origin")) {
                    JsonArray origin = rot.getAsJsonArray("origin");
                    elementRotation = new Rotation(
                        rot.get("angle")
                            .getAsFloat(),
                        rot.get("axis")
                            .getAsString(),
                        origin.get(0)
                            .getAsFloat() / 16.0F,
                        origin.get(1)
                            .getAsFloat() / 16.0F,
                        origin.get(2)
                            .getAsFloat() / 16.0F,
                        rot.has("rescale") && rot.get("rescale")
                            .getAsBoolean());
                }
            }

            if (!elem.has("faces")) continue;
            JsonObject faces = elem.getAsJsonObject("faces");
            for (String faceName : FACES) {
                if (!faces.has(faceName)) continue;
                JsonObject face = faces.getAsJsonObject(faceName);
                Quad quad = createQuad(faceName, face, x1, y1, z1, x2, y2, z2, rawTextures);
                if (quad == null) continue;
                quad.noShade = noShade;
                if (elementRotation != null) {
                    for (int i = 0; i < 4; i++) {
                        elementRotation.apply(quad.positions[i]);
                    }
                }
                result.add(quad);
            }
        }
        return result;
    }

    private static final class Rotation {

        final float angle;
        final char axis;
        final float ox, oy, oz;
        final boolean rescale;

        Rotation(float angle, String axisName, float ox, float oy, float oz, boolean rescale) {
            this.angle = angle;
            this.axis = axisName.isEmpty() ? 'y' : Character.toLowerCase(axisName.charAt(0));
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.rescale = rescale;
        }

        void apply(float[] p) {
            float x = p[0] - ox;
            float y = p[1] - oy;
            float z = p[2] - oz;
            if (rescale) {
                double radians = Math.toRadians(angle);
                float cos = (float) Math.abs(Math.cos(radians));
                if (cos > 1.0E-4F) {
                    float scale = 1.0F / cos;
                    if (axis == 'x') {
                        y *= scale;
                        z *= scale;
                    } else if (axis == 'y') {
                        x *= scale;
                        z *= scale;
                    } else {
                        x *= scale;
                        y *= scale;
                    }
                }
            }
            p[0] = x + ox;
            p[1] = y + oy;
            p[2] = z + oz;
            rotate(p, angle, axis, ox, oy, oz);
        }
    }

    private Quad createQuad(String faceName, JsonObject face, float x1, float y1, float z1, float x2, float y2,
        float z2, Map<String, String> rawTextures) {
        float u1, v1, u2, v2;
        if (face.has("uv")) {
            JsonArray uv = face.getAsJsonArray("uv");
            u1 = uv.get(0)
                .getAsFloat() / 16.0F;
            v1 = uv.get(1)
                .getAsFloat() / 16.0F;
            u2 = uv.get(2)
                .getAsFloat() / 16.0F;
            v2 = uv.get(3)
                .getAsFloat() / 16.0F;
        } else {
            float[] auto = autoUV(faceName, x1, y1, z1, x2, y2, z2);
            u1 = auto[0];
            v1 = auto[1];
            u2 = auto[2];
            v2 = auto[3];
        }

        Quad quad = new Quad();
        quad.cullface = face.has("cullface") ? face.get("cullface")
            .getAsString() : null;
        quad.faceIndex = faceIndex(faceName);

        // Vertex order and UV corner assignment match vanilla's FaceInfo/FaceBakery,
        // with counter-clockwise outward winding for GL_CULL_FACE.
        float[] p0, p1, p2, p3;
        switch (faceName) {
            case "down":
                p0 = v(x1, y1, z2);
                p1 = v(x1, y1, z1);
                p2 = v(x2, y1, z1);
                p3 = v(x2, y1, z2);
                break;
            case "up":
                p0 = v(x1, y2, z1);
                p1 = v(x1, y2, z2);
                p2 = v(x2, y2, z2);
                p3 = v(x2, y2, z1);
                break;
            case "north":
                p0 = v(x2, y2, z1);
                p1 = v(x2, y1, z1);
                p2 = v(x1, y1, z1);
                p3 = v(x1, y2, z1);
                break;
            case "south":
                p0 = v(x1, y2, z2);
                p1 = v(x1, y1, z2);
                p2 = v(x2, y1, z2);
                p3 = v(x2, y2, z2);
                break;
            case "west":
                p0 = v(x1, y2, z1);
                p1 = v(x1, y1, z1);
                p2 = v(x1, y1, z2);
                p3 = v(x1, y2, z2);
                break;
            case "east":
                p0 = v(x2, y2, z2);
                p1 = v(x2, y1, z2);
                p2 = v(x2, y1, z1);
                p3 = v(x2, y2, z1);
                break;
            default:
                return null;
        }

        int rotation = 0;
        if (face.has("rotation")) {
            rotation = Math.round(
                face.get("rotation")
                    .getAsFloat() / 90.0F)
                & 3;
            if (rotation < 0) rotation += 4;
        }
        float[][] positions = { p0, p1, p2, p3 };

        for (int i = 0; i < 4; i++) {
            int corner = (i + rotation) & 3;
            quad.positions[i] = positions[i];
            quad.us[i] = corner == 0 || corner == 1 ? u1 : u2;
            quad.vs[i] = corner == 0 || corner == 3 ? v1 : v2;
        }
        quad.rawTexture = face.has("texture") ? face.get("texture")
            .getAsString() : null;
        quad.texture = resolveTexture(quad.rawTexture, rawTextures);
        quad.iconName = iconNameFor(quad.texture);
        return quad;
    }

    private static float[] autoUV(String faceName, float x1, float y1, float z1, float x2, float y2, float z2) {
        switch (faceName) {
            case "down":
                return new float[] { x1, 1.0F - z2, x2, 1.0F - z1 };
            case "up":
                return new float[] { x1, z1, x2, z2 };
            case "north":
                return new float[] { 1.0F - x2, 1.0F - y2, 1.0F - x1, 1.0F - y1 };
            case "south":
                return new float[] { x1, 1.0F - y2, x2, 1.0F - y1 };
            case "west":
                return new float[] { z1, 1.0F - y2, z2, 1.0F - y1 };
            case "east":
                return new float[] { 1.0F - z2, 1.0F - y2, 1.0F - z1, 1.0F - y1 };
            default:
                return new float[] { x1, z1, x2, z2 };
        }
    }

    private static float[] v(float x, float y, float z) {
        return new float[] { x, y, z };
    }

    private ResourceLocation resolveTexture(String raw, Map<String, String> rawTextures) {
        String current = raw;
        int guard = 0;
        while (current != null && current.startsWith("#") && guard++ < 16) {
            String key = current.substring(1);
            current = rawTextures.get(key);
        }
        if (current == null || current.isEmpty()) {
            current = rawTextures.get("particle");
            while (current != null && current.startsWith("#") && guard++ < 16) {
                current = rawTextures.get(current.substring(1));
            }
        }
        if (current == null || current.isEmpty()) return null;
        String ns = Neorism.MODID;
        String path = current;
        int colon = current.indexOf(':');
        if (colon != -1) {
            ns = current.substring(0, colon);
            path = current.substring(colon + 1);
        }
        if (path.startsWith("block/") || path.startsWith("blocks/")) {
            String sub = path.substring(path.indexOf('/') + 1);
            if (assetExists("assets/" + ns + "/textures/blocks/" + sub + ".png")) {
                return new ResourceLocation(ns, "textures/blocks/" + sub + ".png");
            }
            if (assetExists("assets/" + ns + "/textures/blocks/" + path + ".png")) {
                return new ResourceLocation(ns, "textures/blocks/" + path + ".png");
            }
            if (assetExists("assets/" + ns + "/textures/block/" + sub + ".png")) {
                return new ResourceLocation(ns, "textures/block/" + sub + ".png");
            }
            return new ResourceLocation(ns, "textures/blocks/" + sub + ".png");
        }
        if (path.startsWith("item/") || path.startsWith("items/")) {
            String sub = path.substring(path.indexOf('/') + 1);
            if (assetExists("assets/" + ns + "/textures/items/" + sub + ".png")) {
                return new ResourceLocation(ns, "textures/items/" + sub + ".png");
            }
            if (assetExists("assets/" + ns + "/textures/item/" + sub + ".png")) {
                return new ResourceLocation(ns, "textures/item/" + sub + ".png");
            }
            return new ResourceLocation(ns, "textures/items/" + sub + ".png");
        }
        String texPath = path.startsWith("textures/") ? path : "textures/" + path;
        if (!texPath.endsWith(".png")) {
            texPath = texPath + ".png";
        }
        return new ResourceLocation(ns, texPath);
    }

    private List<Quad> rotateQuads(List<Quad> source, float xDeg, float yDeg) {
        if ((xDeg == 0.0F && yDeg == 0.0F) || source.isEmpty()) {
            return source;
        }
        int xQuarter = Math.round(xDeg / 90.0F) & 3;
        int yQuarter = Math.round(yDeg / 90.0F) & 3;
        List<Quad> result = new ArrayList<Quad>(source.size());
        for (Quad original : source) {
            Quad copy = new Quad();
            copy.texture = original.texture;
            copy.iconName = original.iconName;
            copy.rawTexture = original.rawTexture;
            copy.cullface = null;
            copy.noShade = original.noShade;
            int rotatedFace = original.faceIndex;
            for (int q = 0; q < xQuarter; q++) rotatedFace = rotateFaceX(rotatedFace);
            for (int q = 0; q < yQuarter; q++) rotatedFace = rotateFaceY(rotatedFace);
            copy.faceIndex = rotatedFace;
            System.arraycopy(original.us, 0, copy.us, 0, 4);
            System.arraycopy(original.vs, 0, copy.vs, 0, 4);
            for (int i = 0; i < 4; i++) {
                copy.positions[i][0] = original.positions[i][0];
                copy.positions[i][1] = original.positions[i][1];
                copy.positions[i][2] = original.positions[i][2];
                // Blockstate x/y rotations match vanilla's negative right-hand rotations.
                if (xDeg != 0.0F) rotate(copy.positions[i], -xDeg, 'x', 0.5F, 0.5F, 0.5F);
                if (yDeg != 0.0F) rotate(copy.positions[i], -yDeg, 'y', 0.5F, 0.5F, 0.5F);
            }
            result.add(copy);
        }
        return result;
    }

    private static int rotateFaceY(int face) {
        if (face == 2) return 5; // north -> east
        if (face == 5) return 3; // east -> south
        if (face == 3) return 4; // south -> west
        if (face == 4) return 2; // west -> north
        return face;
    }

    private static int rotateFaceX(int face) {
        if (face == 1) return 2; // up -> north
        if (face == 2) return 0; // north -> down
        if (face == 0) return 3; // down -> south
        if (face == 3) return 1; // south -> up
        return face;
    }

    private static void rotate(float[] p, float degrees, char axis, float ox, float oy, float oz) {
        double radians = Math.toRadians(degrees);
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        float x = p[0] - ox;
        float y = p[1] - oy;
        float z = p[2] - oz;
        if (axis == 'x') {
            float ny = y * cos - z * sin;
            float nz = y * sin + z * cos;
            y = ny;
            z = nz;
        } else if (axis == 'y') {
            float nx = x * cos + z * sin;
            float nz = -x * sin + z * cos;
            x = nx;
            z = nz;
        } else if (axis == 'z') {
            float nx = x * cos - y * sin;
            float ny = x * sin + y * cos;
            x = nx;
            y = ny;
        }
        p[0] = x + ox;
        p[1] = y + oy;
        p[2] = z + oz;
    }

    private String resolveModelRef(String ref, String defaultNs) {
        if (ref.contains(":")) return ref;
        if (defaultNs == null || defaultNs.isEmpty()) defaultNs = Neorism.MODID;
        // Neorism assets use namespace-less block/ references for their own models.
        if (assetExists("assets/" + defaultNs + "/models/" + ref + ".json")) {
            return defaultNs + ":" + ref;
        }
        if (assetExists("assets/minecraft/models/" + ref + ".json")) {
            return "minecraft:" + ref;
        }
        return defaultNs + ":" + ref;
    }

    private boolean assetExists(String path) {
        return getClass().getClassLoader()
            .getResource(path) != null;
    }

    private JsonObject readJson(String path) {
        InputStream stream = getClass().getClassLoader()
            .getResourceAsStream(path);
        if (stream == null) {
            return null;
        }
        try {
            Reader rawReader = new InputStreamReader(stream, StandardCharsets.UTF_8);
            PushbackReader reader = new PushbackReader(rawReader, 1);
            try {
                int first = reader.read();
                if (first != -1 && first != '\uFEFF') {
                    reader.unread(first);
                }
                JsonElement parsed = new JsonParser().parse(reader);
                if (parsed != null && parsed.isJsonObject()) {
                    return parsed.getAsJsonObject();
                }
            } finally {
                reader.close();
            }
        } catch (Throwable t) {
            ModLogger.debug("JsonBlockModelRenderer: Failed to parse %s: %s", path, t.getMessage());
            try {
                stream.close();
            } catch (IOException ignored) {}
        }
        return null;
    }
}
