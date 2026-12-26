package com.marrybye.neorism.common.items;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import com.marrybye.neorism.common.core.ModItems;

/** An umbrella of any other colour and a dye. It keeps its name. */
public class RecipeDyeUmbrella extends ShapelessOreRecipe {

    /** In the order of the damage values of dyes. */
    private static final String[] DYES = { "dyeBlack", "dyeRed", "dyeGreen", "dyeBrown", "dyeBlue", "dyePurple",
        "dyeCyan", "dyeLightGray", "dyeGray", "dyePink", "dyeLime", "dyeYellow", "dyeLightBlue", "dyeMagenta",
        "dyeOrange", "dyeWhite" };

    public RecipeDyeUmbrella(int color) {
        super(
            new ItemStack(ModItems.umbrella, 1, color),
            new ItemStack(ModItems.umbrella, 1, OreDictionary.WILDCARD_VALUE),
            DYES[color]);
    }

    private static ItemStack findUmbrella(InventoryCrafting inventory) {
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack != null && stack.getItem() == ModItems.umbrella) return stack;
        }
        return null;
    }

    @Override
    public boolean matches(InventoryCrafting inventory, World world) {
        return super.matches(inventory, world)
            && ItemUmbrella.getColor(findUmbrella(inventory)) != getRecipeOutput().getItemDamage();
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inventory) {
        ItemStack result = super.getCraftingResult(inventory);
        ItemStack umbrella = findUmbrella(inventory);
        if (umbrella != null && umbrella.hasTagCompound()) result.setTagCompound(
            (NBTTagCompound) umbrella.getTagCompound()
                .copy());
        return result;
    }
}
