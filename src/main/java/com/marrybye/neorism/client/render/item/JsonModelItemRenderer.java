package com.marrybye.neorism.client.render.item;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * 3D JSON Model Item Renderer for Forge 1.7.10.
 * Parses modern item models with parent inheritance and display transforms.
 * Faces are grouped by their per-face texture and each group is compiled into
 * a separate display list so models using multiple textures render correctly.
 */
public class JsonModelItemRenderer implements IItemRenderer, IResourceManagerReloadListener {

    public interface IModelResolver {

        String resolveModel(ItemStack stack);
    }

    public interface ITextureResolver {

        ResourceLocation resolveTexture(ItemStack stack);
    }

    public static class Transform {

        public float rx, ry, rz;
        public float tx, ty, tz;
        public float sx = 1.0F, sy = 1.0F, sz = 1.0F;

        public void apply() {
            // Modern translation is in 1/16ths of a block
            GL11.glTranslatef(tx / 16.0F, ty / 16.0F, tz / 16.0F);
            if (rx != 0.0F) GL11.glRotatef(rx, 1.0F, 0.0F, 0.0F);
            if (ry != 0.0F) GL11.glRotatef(ry, 0.0F, 1.0F, 0.0F);
            if (rz != 0.0F) GL11.glRotatef(rz, 0.0F, 0.0F, 1.0F);
            GL11.glScalef(sx, sy, sz);
        }
    }

    private static final class FaceGroup {

        final ResourceLocation texture;
        final List<Quad> quads = new ArrayList<Quad>();
        int displayList = -1;

        FaceGroup(ResourceLocation texture) {
            this.texture = texture;
        }
    }

    private static final class Quad {

        final float[][] positions = new float[4][3];
        final float[] us = new float[4];
        final float[] vs = new float[4];
        int faceIndex;
    }

    private static class CompiledModel {

        final List<FaceGroup> groups = new ArrayList<FaceGroup>();
        Transform gui;
        Transform firstPerson;
        Transform thirdPerson;
        Transform ground;
        ResourceLocation defaultTexture;
    }

    private static final class ModelData {

        final Map<String, String> textures = new LinkedHashMap<String, String>();
        final Map<String, Transform> displays = new LinkedHashMap<String, Transform>();
        JsonArray elements;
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

    @Override
    public void onResourceManagerReload(IResourceManager resourceManager) {
        for (CompiledModel model : modelCache.values()) {
            deleteLists(model);
        }
        modelCache.clear();
    }

    private static void deleteLists(CompiledModel model) {
        if (model == null) return;
        for (FaceGroup group : model.groups) {
            if (group.displayList >= 0) {
                GL11.glDeleteLists(group.displayList, 1);
                group.displayList = -1;
            }
        }
    }

    private final IModelResolver modelResolver;
    private final ITextureResolver textureResolver;
    private final Map<String, CompiledModel> modelCache = new HashMap<String, CompiledModel>();

    public JsonModelItemRenderer(final String modelResourcePath, final ResourceLocation defaultTexture) {
        this(new IModelResolver() {

            @Override
            public String resolveModel(ItemStack stack) {
                return modelResourcePath;
            }
        }, new ITextureResolver() {

            @Override
            public ResourceLocation resolveTexture(ItemStack stack) {
                return defaultTexture;
            }
        });
    }

    public JsonModelItemRenderer(final String modelResourcePath, final ResourceLocation[] tierTextures) {
        this(new IModelResolver() {

            @Override
            public String resolveModel(ItemStack stack) {
                return modelResourcePath;
            }
        }, new ITextureResolver() {

            @Override
            public ResourceLocation resolveTexture(ItemStack stack) {
                int dmg = stack != null ? stack.getItemDamage() : 0;
                if (dmg < 0 || dmg >= tierTextures.length) dmg = 0;
                return tierTextures[dmg];
            }
        });
    }

    public JsonModelItemRenderer(IModelResolver modelResolver, ITextureResolver textureResolver) {
        this.modelResolver = modelResolver;
        this.textureResolver = textureResolver;
        try {
            net.minecraft.client.resources.IResourceManager rm = Minecraft.getMinecraft()
                .getResourceManager();
            if (rm instanceof net.minecraft.client.resources.IReloadableResourceManager) {
                ((net.minecraft.client.resources.IReloadableResourceManager) rm).registerReloadListener(this);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public boolean handleRenderType(ItemStack item, ItemRenderType type) {
        return true;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
        switch (helper) {
            case ENTITY_ROTATION:
            case ENTITY_BOBBING:
            case EQUIPPED_BLOCK:
                return true;
            default:
                return false;
        }
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
        String modelPath = modelResolver != null ? modelResolver.resolveModel(item) : null;
        if (modelPath == null) return;

        CompiledModel model = getOrCompile(modelPath);
        if (model == null || model.groups.isEmpty()) return;

        ResourceLocation overrideTexture = textureResolver != null ? textureResolver.resolveTexture(item) : null;
        if (overrideTexture == null) overrideTexture = model.defaultTexture;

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
                    if (model.gui != null) {
                        model.gui.apply();
                    } else {
                        GL11.glRotatef(30.0F, 1.0F, 0.0F, 0.0F);
                        GL11.glRotatef(225.0F, 0.0F, 1.0F, 0.0F);
                        GL11.glScalef(0.625F, 0.625F, 0.625F);
                    }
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
                    if (model.thirdPerson != null) {
                        model.thirdPerson.apply();
                    } else {
                        GL11.glScalef(0.5F, 0.5F, 0.5F);
                    }
                    GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
                    break;
                case EQUIPPED_FIRST_PERSON:
                    GL11.glTranslatef(0.5F, 0.5F, 0.5F);
                    GL11.glScalef(2.5F, 2.5F, 2.5F);
                    if (data != null && data.length > 1
                        && data[1] instanceof net.minecraft.entity.player.EntityPlayer) {
                        net.minecraft.entity.player.EntityPlayer player = (net.minecraft.entity.player.EntityPlayer) data[1];
                        if (player.getItemInUseCount() > 0 && item != null) {
                            net.minecraft.item.EnumAction action = item.getItemUseAction();
                            if (action == net.minecraft.item.EnumAction.block) {
                                GL11.glRotatef(-60.0F, 0.0F, 1.0F, 0.0F);
                                GL11.glRotatef(80.0F, 1.0F, 0.0F, 0.0F);
                                GL11.glRotatef(-30.0F, 0.0F, 1.0F, 0.0F);
                                GL11.glTranslatef(0.5F, -0.2F, 0.0F);
                                GL11.glRotatef(-45.0F, 0.0F, 1.0F, 0.0F);
                                GL11.glTranslatef(-0.2F, 0.1F, 0.0F);
                                GL11.glRotatef(20.0F, 0.0F, 1.0F, 0.0F);
                            } else if (action == net.minecraft.item.EnumAction.bow) {
                                GL11.glTranslatef(0.9F, -0.2F, 0.0F);
                                GL11.glRotatef(8.0F, 1.0F, 0.0F, 0.0F);
                                GL11.glRotatef(12.0F, 0.0F, 1.0F, 0.0F);
                                GL11.glRotatef(18.0F, 0.0F, 0.0F, 1.0F);
                                GL11.glRotatef(-45.0F, 0.0F, 1.0F, 0.0F);
                                GL11.glTranslatef(-0.25F, 0.05F, 0.0F);
                            } else {
                                GL11.glRotatef(-45.0F, 0.0F, 1.0F, 0.0F);
                            }
                        } else {
                            GL11.glRotatef(-45.0F, 0.0F, 1.0F, 0.0F);
                        }
                    } else {
                        GL11.glRotatef(-45.0F, 0.0F, 1.0F, 0.0F);
                    }
                    if (model.firstPerson != null) {
                        model.firstPerson.apply();
                    } else {
                        GL11.glScalef(0.4F, 0.4F, 0.4F);
                    }
                    GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
                    break;
                case ENTITY:
                    GL11.glTranslatef(0.0F, 0.2F, 0.0F);
                    if (model.ground != null) {
                        model.ground.apply();
                    } else {
                        GL11.glTranslatef(0.0F, 3.0F / 16.0F, 0.0F);
                        GL11.glScalef(0.25F, 0.25F, 0.25F);
                    }
                    GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
                    break;
                default:
                    break;
            }

            for (FaceGroup group : model.groups) {
                ResourceLocation texture = model.groups.size() == 1 && overrideTexture != null ? overrideTexture
                    : group.texture;
                if (texture != null) {
                    Minecraft.getMinecraft().renderEngine.bindTexture(texture);
                }
                GL11.glCallList(group.displayList);
            }
        } finally {
            GL11.glPopMatrix();
            // Restore the atlas expected by the calling item renderer.
            Minecraft.getMinecraft().renderEngine.bindTexture(
                item != null && item.getItemSpriteNumber() == 0 ? TextureMap.locationBlocksTexture
                    : TextureMap.locationItemsTexture);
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

    private JsonObject loadJson(String path) {
        try {
            InputStream stream = getClass().getResourceAsStream(path);
            if (stream == null && !path.startsWith("/")) {
                stream = getClass().getResourceAsStream("/" + path);
            }
            if (stream != null) {
                try (InputStream in = stream) {
                    JsonElement parsed = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8));
                    if (parsed != null && parsed.isJsonObject()) {
                        return parsed.getAsJsonObject();
                    }
                }
            }
        } catch (Throwable t) {
            ModLogger.debug("JsonModelItemRenderer: Failed to load json %s: %s", path, t.getMessage());
        }
        return null;
    }

    private String convertModelPath(String modelRef) {
        // e.g. "neorism:item/crucifix" -> "/assets/neorism/models/item/crucifix.json"
        String domain = "neorism";
        String path = modelRef;
        int colon = modelRef.indexOf(':');
        if (colon != -1) {
            domain = modelRef.substring(0, colon);
            path = modelRef.substring(colon + 1);
        }
        return "/assets/" + domain + "/models/" + path + ".json";
    }

    private ResourceLocation resolveResource(String rawTex) {
        if (rawTex == null || rawTex.isEmpty()) return null;
        String domain = "neorism";
        String path = rawTex;
        int colon = rawTex.indexOf(':');
        if (colon != -1) {
            domain = rawTex.substring(0, colon);
            path = rawTex.substring(colon + 1);
        }
        if (!path.startsWith("textures/")) {
            if (path.startsWith("item/")) {
                String sub = path.substring(5);
                if (getClass().getResource("/assets/" + domain + "/textures/items/" + sub + ".png") != null) {
                    path = "textures/items/" + sub;
                } else if (getClass().getResource("/assets/" + domain + "/textures/item/" + sub + ".png") != null) {
                    path = "textures/item/" + sub;
                } else {
                    path = "textures/items/" + sub;
                }
            } else if (path.startsWith("items/")) {
                path = "textures/items/" + path.substring(6);
            } else if (path.startsWith("block/")) {
                String sub = path.substring(6);
                if (getClass().getResource("/assets/" + domain + "/textures/blocks/" + sub + ".png") != null) {
                    path = "textures/blocks/" + sub;
                } else if (getClass().getResource("/assets/" + domain + "/textures/block/" + sub + ".png") != null) {
                    path = "textures/block/" + sub;
                } else {
                    path = "textures/blocks/" + sub;
                }
            } else if (path.startsWith("blocks/")) {
                path = "textures/blocks/" + path.substring(7);
            } else {
                path = "textures/" + path;
            }
        }
        if (!path.endsWith(".png")) {
            path = path + ".png";
        }
        return new ResourceLocation(domain, path);
    }

    private CompiledModel getOrCompile(String modelResourcePath) {
        CompiledModel model = modelCache.get(modelResourcePath);
        if (model != null) return model;

        model = new CompiledModel();
        modelCache.put(modelResourcePath, model);

        try {
            ModelData data = loadModelData(modelResourcePath);
            if (data == null) {
                ModLogger.debug("JsonModelItemRenderer: Could not find model resource: %s", modelResourcePath);
                return model;
            }

            Transform gui = data.displays.get("gui");
            Transform firstPerson = data.displays.get("firstperson_righthand");
            if (firstPerson == null) firstPerson = data.displays.get("firstperson");
            Transform thirdPerson = data.displays.get("thirdperson_righthand");
            if (thirdPerson == null) thirdPerson = data.displays.get("thirdperson");
            Transform ground = data.displays.get("ground");
            model.gui = gui;
            model.firstPerson = firstPerson;
            model.thirdPerson = thirdPerson;
            model.ground = ground;

            if (data.elements == null || data.elements.size() == 0) return model;

            Map<ResourceLocation, FaceGroup> groups = new LinkedHashMap<ResourceLocation, FaceGroup>();
            for (JsonElement element : data.elements) {
                if (!element.isJsonObject()) continue;
                JsonObject elem = element.getAsJsonObject();
                if (!elem.has("from") || !elem.has("to") || !elem.has("faces")) continue;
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

                Rotation rotation = null;
                if (elem.has("rotation")) {
                    JsonObject rot = elem.getAsJsonObject("rotation");
                    if (rot.has("axis") && rot.has("origin") && rot.has("angle")) {
                        JsonArray origin = rot.getAsJsonArray("origin");
                        rotation = new Rotation(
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

                JsonObject faces = elem.getAsJsonObject("faces");
                for (String faceName : new String[] { "north", "east", "south", "west", "up", "down" }) {
                    if (!faces.has(faceName) || !faces.get(faceName)
                        .isJsonObject()) continue;
                    JsonObject face = faces.getAsJsonObject(faceName);
                    String rawTexture = face.has("texture") ? face.get("texture")
                        .getAsString() : null;
                    ResourceLocation texture = resolveFaceTexture(rawTexture, data.textures);
                    if (texture == null) continue;
                    Quad quad = createQuad(faceName, face, x1, y1, z1, x2, y2, z2);
                    if (quad == null) continue;
                    if (rotation != null) {
                        for (int i = 0; i < 4; i++) {
                            rotation.apply(quad.positions[i]);
                        }
                    }
                    FaceGroup group = groups.get(texture);
                    if (group == null) {
                        group = new FaceGroup(texture);
                        groups.put(texture, group);
                    }
                    group.quads.add(quad);
                    if (model.defaultTexture == null) model.defaultTexture = texture;
                }
            }

            model.groups.addAll(groups.values());
            for (FaceGroup group : model.groups) {
                compileGroup(group);
            }
            ModLogger.debug("Compiled JSON model %s with %d texture groups", modelResourcePath, model.groups.size());
        } catch (Throwable t) {
            ModLogger.debug("Failed to compile 3D model for %s: %s", modelResourcePath, t.getMessage());
            deleteLists(model);
            model.groups.clear();
        }

        return model;
    }

    private ModelData loadModelData(String modelResourcePath) {
        List<JsonObject> chain = new ArrayList<JsonObject>();
        String currentPath = modelResourcePath;
        int guard = 0;
        while (currentPath != null && guard++ < 32) {
            JsonObject root = loadJson(currentPath);
            if (root == null) break;
            chain.add(root);
            if (!root.has("parent")) break;
            String parentRef = root.get("parent")
                .getAsString();
            if (parentRef.startsWith("builtin/")) break;
            currentPath = convertModelPath(parentRef);
        }
        if (chain.isEmpty()) return null;
        ModelData data = new ModelData();
        // Apply from oldest parent to child so child values override parent values.
        for (int i = chain.size() - 1; i >= 0; i--) {
            JsonObject root = chain.get(i);
            if (root.has("textures") && root.get("textures")
                .isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("textures")
                    .entrySet()) {
                    if (entry.getValue()
                        .isJsonPrimitive()) {
                        data.textures.put(
                            entry.getKey(),
                            entry.getValue()
                                .getAsString());
                    }
                }
            }
            if (root.has("display") && root.get("display")
                .isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("display")
                    .entrySet()) {
                    if (!entry.getValue()
                        .isJsonObject()) continue;
                    data.displays.put(
                        entry.getKey(),
                        parseTransform(
                            entry.getValue()
                                .getAsJsonObject()));
                }
            }
            if (root.has("elements") && root.get("elements")
                .isJsonArray()) {
                data.elements = root.getAsJsonArray("elements");
            }
        }
        return data;
    }

    private ResourceLocation resolveFaceTexture(String rawTexture, Map<String, String> textures) {
        String current = rawTexture;
        int guard = 0;
        while (current != null && current.startsWith("#") && guard++ < 16) {
            current = textures.get(current.substring(1));
        }
        if (current == null || current.isEmpty()) {
            current = textures.get("particle");
            while (current != null && current.startsWith("#") && guard++ < 16) {
                current = textures.get(current.substring(1));
            }
        }
        if (current == null || current.isEmpty()) return null;
        return resolveResource(current);
    }

    private void compileGroup(FaceGroup group) {
        if (group.quads.isEmpty()) return;
        group.displayList = GL11.glGenLists(1);
        GL11.glNewList(group.displayList, GL11.GL_COMPILE);
        Tessellator tess = Tessellator.instance;
        try {
            for (Quad quad : group.quads) {
                tess.startDrawingQuads();
                setNormal(tess, quad.faceIndex);
                tess.setColorOpaque_F(1.0F, 1.0F, 1.0F);
                for (int i = 0; i < 4; i++) {
                    float[] p = quad.positions[i];
                    tess.addVertexWithUV(p[0], p[1], p[2], quad.us[i], quad.vs[i]);
                }
                tess.draw();
            }
        } finally {
            GL11.glEndList();
        }
    }

    private static void setNormal(Tessellator tess, int face) {
        if (face == 1) tess.setNormal(0.0F, 1.0F, 0.0F);
        else if (face == 0) tess.setNormal(0.0F, -1.0F, 0.0F);
        else if (face == 2) tess.setNormal(0.0F, 0.0F, -1.0F);
        else if (face == 3) tess.setNormal(0.0F, 0.0F, 1.0F);
        else if (face == 4) tess.setNormal(-1.0F, 0.0F, 0.0F);
        else if (face == 5) tess.setNormal(1.0F, 0.0F, 0.0F);
    }

    private Transform parseTransform(JsonObject obj) {
        Transform t = new Transform();
        if (obj.has("rotation")) {
            JsonArray arr = obj.getAsJsonArray("rotation");
            t.rx = arr.get(0)
                .getAsFloat();
            t.ry = arr.get(1)
                .getAsFloat();
            t.rz = arr.get(2)
                .getAsFloat();
        }
        if (obj.has("translation")) {
            JsonArray arr = obj.getAsJsonArray("translation");
            t.tx = arr.get(0)
                .getAsFloat();
            t.ty = arr.get(1)
                .getAsFloat();
            t.tz = arr.get(2)
                .getAsFloat();
        }
        if (obj.has("scale")) {
            JsonArray arr = obj.getAsJsonArray("scale");
            t.sx = arr.get(0)
                .getAsFloat();
            t.sy = arr.get(1)
                .getAsFloat();
            t.sz = arr.get(2)
                .getAsFloat();
        }
        return t;
    }

    private Quad createQuad(String faceName, JsonObject face, float x1, float y1, float z1, float x2, float y2,
        float z2) {
        float u1, v1, u2, v2;
        if (face.has("uv")) {
            JsonArray uvArr = face.getAsJsonArray("uv");
            u1 = uvArr.get(0)
                .getAsFloat() / 16.0F;
            v1 = uvArr.get(1)
                .getAsFloat() / 16.0F;
            u2 = uvArr.get(2)
                .getAsFloat() / 16.0F;
            v2 = uvArr.get(3)
                .getAsFloat() / 16.0F;
        } else {
            float[] auto = autoUV(faceName, x1, y1, z1, x2, y2, z2);
            u1 = auto[0];
            v1 = auto[1];
            u2 = auto[2];
            v2 = auto[3];
        }

        float[] p0, p1, p2, p3;
        int faceIndex;
        switch (faceName) {
            case "down":
                faceIndex = 0;
                p0 = v(x1, y1, z2);
                p1 = v(x1, y1, z1);
                p2 = v(x2, y1, z1);
                p3 = v(x2, y1, z2);
                break;
            case "up":
                faceIndex = 1;
                p0 = v(x1, y2, z1);
                p1 = v(x1, y2, z2);
                p2 = v(x2, y2, z2);
                p3 = v(x2, y2, z1);
                break;
            case "north":
                faceIndex = 2;
                p0 = v(x2, y2, z1);
                p1 = v(x2, y1, z1);
                p2 = v(x1, y1, z1);
                p3 = v(x1, y2, z1);
                break;
            case "south":
                faceIndex = 3;
                p0 = v(x1, y2, z2);
                p1 = v(x1, y1, z2);
                p2 = v(x2, y1, z2);
                p3 = v(x2, y2, z2);
                break;
            case "west":
                faceIndex = 4;
                p0 = v(x1, y2, z1);
                p1 = v(x1, y1, z1);
                p2 = v(x1, y1, z2);
                p3 = v(x1, y2, z2);
                break;
            case "east":
                faceIndex = 5;
                p0 = v(x2, y2, z2);
                p1 = v(x2, y1, z2);
                p2 = v(x2, y1, z1);
                p3 = v(x2, y2, z1);
                break;
            default:
                return null;
        }

        Quad quad = new Quad();
        quad.faceIndex = faceIndex;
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
}
