package com.marrybye.neorism.common.integration;

import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;

/**
 * Master dispatcher for optional cross-mod integrations.
 */
public class IntegrationManager {

    private static boolean etFuturumLoaded = false;
    private static boolean villageNamesLoaded = false;
    private static boolean neiLoaded = false;

    public static void postInit(FMLPostInitializationEvent event) {
        ModLogger.debug("Initializing Neorism cross-mod integrations...");

        etFuturumLoaded = Loader.isModLoaded("etfuturum");
        villageNamesLoaded = Loader.isModLoaded("VillageNames");
        neiLoaded = Loader.isModLoaded("NotEnoughItems");

        if (etFuturumLoaded) {
            EtFuturumIntegration.init();
        }

        RetroMCIntegration.init();

        if (Loader.isModLoaded("Thaumcraft")) {
            ThaumcraftIntegration.init();
        }

        if (villageNamesLoaded) {
            VillageNamesIntegration.init();
        }
        ModLogger.info("VillageNames: %b", villageNamesLoaded);

        // NEI discovers NEIConfig via IConfigureNEI automatically on the client side;
        // never invoke NEIConfig from common postInit (prevents dedicated-server crashes and duplicate registration).

        ModLogger.debug(
            "Cross-mod integrations complete: [EtFuturum: %b, VillageNames: %b, NEI: %b]",
            etFuturumLoaded,
            villageNamesLoaded,
            neiLoaded);
    }

    public static boolean isEtFuturumLoaded() {
        return etFuturumLoaded;
    }

    public static boolean isVillageNamesLoaded() {
        return villageNamesLoaded;
    }

    public static boolean isNeiLoaded() {
        return neiLoaded;
    }
}
