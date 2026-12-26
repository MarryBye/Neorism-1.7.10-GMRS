package com.marrybye.neorism.common.integration;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.entity.converted.EntityConvertedVillager;
import com.marrybye.neorism.common.events.VillageFactionHandler;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.retromcrenewed.api.combat.Weapons;
import com.marrybye.retromcrenewed.api.village.VillageApi;
import com.marrybye.retromcrenewed.api.village.VillagerPriceEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Uses the API of RetroMC Renewed: raids of the totem put the village under raid, hunters get a discount in hunter
 * villages, converted villagers keep the trades of this mod, and our weapons have their own speed and sweep.
 */
public final class RetroMCIntegration {

    private static final double HUNTER_PRICE = 0.85D;

    private RetroMCIntegration() {}

    static void init() {
        VillageApi.excludeVillagers(EntityConvertedVillager.class);
        MinecraftForge.EVENT_BUS.register(new RetroMCIntegration());
        Weapons.setAttackSpeed("neorism:heart_seeker", 1.6F);
        Weapons.setAttackSpeed("neorism:heart_striker", 1.6F);
        Weapons.setAttackSpeed("neorism:hunter_axe", 1.0F);
        Weapons.addSweeping("neorism:heart_seeker");
        Weapons.addSweeping("neorism:heart_striker");
    }

    /** @return false when another raid is running in the village */
    public static boolean declareRaid(World world, int x, int y, int z, int radius) {
        return VillageApi.raid(world, Neorism.MODID, x, y, z, radius, true);
    }

    /** @param won whether the defenders held the village */
    public static void endRaid(World world, int x, int y, int z, boolean won) {
        VillageApi.endRaid(world, Neorism.MODID, x, y, z, won);
    }

    @SubscribeEvent
    public void onVillagerPrices(VillagerPriceEvent event) {
        if (!Helper.isHunter(event.customer)) return;
        TileEntityTotem totem = VillageFactionHandler.getVillageTotem(event.villager);
        if (totem == null || totem.getControllingFactionId() != TileEntityTotem.FACTION_HUNTER) return;
        for (MerchantRecipe offer : event.offers) {
            ItemStack price = offer.getItemToBuy();
            if (price != null && price.getItem() == Items.emerald) {
                int base = event.getBasePrice(offer);
                event.addToPrice(offer, Math.max(1, (int) Math.round(base * HUNTER_PRICE)) - base);
            }
        }
    }
}
