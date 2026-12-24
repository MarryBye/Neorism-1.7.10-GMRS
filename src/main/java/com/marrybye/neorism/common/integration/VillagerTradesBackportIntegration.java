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
import com.marrybye.neorism.common.util.ModLogger;
import com.marrybye.villagertradesbackport.api.VillageApi;
import com.marrybye.villagertradesbackport.api.VillagerPriceEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Uses the API of Villager Trades Backport: raids of the totem put the village under raid, hunters get a discount in
 * hunter villages, and converted villagers keep the trades of this mod. Only touch this class while
 * {@link IntegrationManager#isVillagerTradesLoaded()}.
 */
public final class VillagerTradesBackportIntegration {

    private static final double HUNTER_PRICE = 0.85D;

    private VillagerTradesBackportIntegration() {}

    static void init() {
        VillageApi.excludeVillagers(EntityConvertedVillager.class);
        MinecraftForge.EVENT_BUS.register(new VillagerTradesBackportIntegration());
        ModLogger.debug("Villager Trades Backport integration initialized");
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
