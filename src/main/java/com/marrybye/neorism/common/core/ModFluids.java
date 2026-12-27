package com.marrybye.neorism.common.core;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.marrybye.neorism.common.blocks.BlockFluidBlood;
import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Fluid registry for Neorism blood fluid mechanics.
 */
public class ModFluids {

    public static Fluid fluidBlood;
    public static BlockFluidBlood blockBlood;
    public static Item bloodBucket;

    /**
     * Another mod can have a fluid of the same name, and every world remembers whose is the default. Then a stack of
     * our
     * fluid turns into theirs, so only the name is compared.
     */
    public static boolean isBlood(Fluid fluid) {
        return fluid != null && fluidBlood != null
            && fluidBlood.getName()
                .equals(fluid.getName());
    }

    public static void init() {
        fluidBlood = new Fluid("blood").setDensity(1100)
            .setViscosity(1500)
            .setLuminosity(0);

        if (!FluidRegistry.registerFluid(fluidBlood)) {
            fluidBlood = FluidRegistry.getFluid("blood");
        }

        blockBlood = new BlockFluidBlood(fluidBlood);
        GameRegistry.registerBlock(blockBlood, "blood_fluid");
        fluidBlood.setBlock(blockBlood);

        bloodBucket = new ItemBucket(blockBlood) {

            // The base method translates the bare key, which the language files contain as well.
            @Override
            public String getUnlocalizedNameInefficiently(ItemStack stack) {
                return this.getUnlocalizedName(stack);
            }
        }.setUnlocalizedName("neorism.blood_bucket")
            .setTextureName(com.marrybye.neorism.Neorism.MODID + ":blood_bucket")
            .setContainerItem(Items.bucket)
            .setMaxStackSize(1);
        GameRegistry.registerItem(bloodBucket, "blood_bucket");

        FluidContainerRegistry.registerFluidContainer(
            new FluidStack(fluidBlood, FluidContainerRegistry.BUCKET_VOLUME),
            new ItemStack(bloodBucket),
            new ItemStack(Items.bucket));

        ModLogger.debug("Initialized Neorism blood fluid and bucket container");
    }
}
