package com.marrybye.neorism.common.integration;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.util.ModLogger;

/** Aspects for Thaumcraft 4. Through reflection, so that the mod does not depend on it. */
final class ThaumcraftIntegration {

    private static final String PREFIX = Neorism.MODID + ":";

    private final Class<?> aspectClass = Class.forName("thaumcraft.api.aspects.Aspect");
    private final Class<?> listClass = Class.forName("thaumcraft.api.aspects.AspectList");
    private final Class<?> apiClass = Class.forName("thaumcraft.api.ThaumcraftApi");
    private final Object noTags = Array.newInstance(Class.forName("thaumcraft.api.ThaumcraftApi$EntityTagsNBT"), 0);

    private ThaumcraftIntegration() throws ReflectiveOperationException {}

    static void init() {
        try {
            new ThaumcraftIntegration().register();
        } catch (ReflectiveOperationException | LinkageError e) {
            ModLogger.warn("Thaumcraft has another API than expected, so Neorism has no aspects: %s", e);
        }
    }

    private void register() throws ReflectiveOperationException {
        Method registerItem = apiClass.getMethod("registerObjectTag", ItemStack.class, listClass);
        Method registerEntity = apiClass.getMethod("registerEntityTag", String.class, listClass, noTags.getClass());
        int items = 0;
        for (Object key : Item.itemRegistry.getKeys()) {
            String name = String.valueOf(key);
            Item item = (Item) Item.itemRegistry.getObject(name);
            if (!name.startsWith(PREFIX) || item == null) continue;
            registerItem.invoke(
                null,
                new ItemStack(item, 1, OreDictionary.WILDCARD_VALUE),
                toList(AspectTable.forItem(name.substring(PREFIX.length()))));
            items++;
        }
        for (String name : AspectTable.getEntities())
            registerEntity.invoke(null, Neorism.MODID + "." + name, toList(AspectTable.forEntity(name)), noTags);
        ModLogger.info("Thaumcraft aspects for %d items", items);
    }

    private Object toList(Map<String, Integer> aspects) throws ReflectiveOperationException {
        Object list = listClass.getConstructor()
            .newInstance();
        Method add = listClass.getMethod("add", aspectClass, int.class);
        Method find = aspectClass.getMethod("getAspect", String.class);
        for (Map.Entry<String, Integer> entry : aspects.entrySet()) {
            Object aspect = find.invoke(null, entry.getKey());
            if (aspect == null) ModLogger.warn("Thaumcraft has no aspect %s", entry.getKey());
            else add.invoke(list, aspect, entry.getValue());
        }
        return list;
    }
}
