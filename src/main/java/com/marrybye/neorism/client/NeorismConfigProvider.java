package com.marrybye.neorism.client;

import com.marrybye.mbui.api.MbConfigCategory;
import com.marrybye.mbui.api.MbConfigScreenBuilder;
import com.marrybye.mbui.api.MbConfigScreenProvider;
import com.marrybye.mbui.ui.UiIcons;
import com.marrybye.neorism.Config;
import com.marrybye.neorism.Neorism;

public class NeorismConfigProvider implements MbConfigScreenProvider {

    @Override
    public String getModId() {
        return Neorism.MODID;
    }

    @Override
    public String getTitleKey() {
        return "config.neorism.title";
    }

    @Override
    public void build(MbConfigScreenBuilder builder) {
        MbConfigCategory world = builder.category("world", "config.neorism.category.world", UiIcons.GRASS);
        MbConfigCategory generation = builder
            .category(world, "generation", "config.neorism.category.generation", UiIcons.SAPLING);
        builder.bool(
            generation,
            "config.neorism.generateVampireForest",
            "config.neorism.generateVampireForest.tooltip",
            () -> Config.generateVampireForest,
            value -> Config.generateVampireForest = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateVampireCrypt",
            "config.neorism.generateVampireCrypt.tooltip",
            () -> Config.generateVampireCrypt,
            value -> Config.generateVampireCrypt = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateHunterCamp",
            "config.neorism.generateHunterCamp.tooltip",
            () -> Config.generateHunterCamp,
            value -> Config.generateHunterCamp = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateHunterTower",
            "config.neorism.generateHunterTower.tooltip",
            () -> Config.generateHunterTower,
            value -> Config.generateHunterTower = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateAltarRuins",
            "config.neorism.generateAltarRuins.tooltip",
            () -> Config.generateAltarRuins,
            value -> Config.generateAltarRuins = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateDraculaCastle",
            "config.neorism.generateDraculaCastle.tooltip",
            () -> Config.generateDraculaCastle,
            value -> Config.generateDraculaCastle = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateVelmorraPortal",
            "config.neorism.generateVelmorraPortal.tooltip",
            () -> Config.generateVelmorraPortal,
            value -> Config.generateVelmorraPortal = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateVampireHut",
            "config.neorism.generateVampireHut.tooltip",
            () -> Config.generateVampireHut,
            value -> Config.generateVampireHut = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateVampireDungeon",
            "config.neorism.generateVampireDungeon.tooltip",
            () -> Config.generateVampireDungeon,
            value -> Config.generateVampireDungeon = value,
            true);
        builder.bool(
            generation,
            "config.neorism.generateMotherTree",
            "config.neorism.generateMotherTree.tooltip",
            () -> Config.generateMotherTree,
            value -> Config.generateMotherTree = value,
            true);

        MbConfigCategory ids = builder.category(world, "ids", "config.neorism.category.ids", UiIcons.MAP);
        builder.integer(
            ids,
            "config.neorism.biomeVampireForestId",
            "config.neorism.biomeVampireForestId.tooltip",
            () -> Config.biomeVampireForestId,
            value -> Config.biomeVampireForestId = value,
            115,
            40,
            255);
        builder.integer(
            ids,
            "config.neorism.dimensionVelmorraId",
            "config.neorism.dimensionVelmorraId.tooltip",
            () -> Config.dimensionVelmorraId,
            value -> Config.dimensionVelmorraId = value,
            -25,
            -1000,
            1000);

        MbConfigCategory garlic = builder.category("garlic", "config.neorism.category.garlic", UiIcons.NETHER_WART);
        builder.integer(
            garlic,
            "config.neorism.garlicDiffuserStartupTime",
            "config.neorism.garlicDiffuserStartupTime.tooltip",
            () -> Config.garlicDiffuserStartupTime,
            value -> Config.garlicDiffuserStartupTime = value,
            100,
            0,
            1000);
        builder.integer(
            garlic,
            "config.neorism.garlicDiffuserNormalDist",
            "config.neorism.garlicDiffuserNormalDist.tooltip",
            () -> Config.garlicDiffuserNormalDist,
            value -> Config.garlicDiffuserNormalDist = value,
            0,
            0,
            5);
        builder.integer(
            garlic,
            "config.neorism.garlicDiffuserEnhancedDist",
            "config.neorism.garlicDiffuserEnhancedDist.tooltip",
            () -> Config.garlicDiffuserEnhancedDist,
            value -> Config.garlicDiffuserEnhancedDist = value,
            1,
            0,
            5);
        builder.integer(
            garlic,
            "config.neorism.garlicDiffuserWeakDist",
            "config.neorism.garlicDiffuserWeakDist.tooltip",
            () -> Config.garlicDiffuserWeakDist,
            value -> Config.garlicDiffuserWeakDist = value,
            2,
            0,
            5);

        MbConfigCategory advanced = builder
            .category("advanced", "config.neorism.category.advanced", UiIcons.REDSTONE_TORCH);
        MbConfigCategory debug = builder
            .category(advanced, "debug", "config.neorism.category.debug", UiIcons.REDSTONE_TORCH);
        builder.bool(
            debug,
            "config.neorism.debugLogging",
            "config.neorism.debugLogging.tooltip",
            () -> Config.debugLogging,
            value -> Config.debugLogging = value,
            false);
        builder.bool(
            debug,
            "config.neorism.debugCombat",
            "config.neorism.debugCombat.tooltip",
            () -> Config.debugCombat,
            value -> Config.debugCombat = value,
            false);
        builder.bool(
            debug,
            "config.neorism.debugAI",
            "config.neorism.debugAI.tooltip",
            () -> Config.debugAI,
            value -> Config.debugAI = value,
            false);
        builder.bool(
            debug,
            "config.neorism.debugLeveling",
            "config.neorism.debugLeveling.tooltip",
            () -> Config.debugLeveling,
            value -> Config.debugLeveling = value,
            false);
        builder.bool(
            debug,
            "config.neorism.debugSpawning",
            "config.neorism.debugSpawning.tooltip",
            () -> Config.debugSpawning,
            value -> Config.debugSpawning = value,
            false);
        builder.bool(
            debug,
            "config.neorism.debugTrading",
            "config.neorism.debugTrading.tooltip",
            () -> Config.debugTrading,
            value -> Config.debugTrading = value,
            false);
        builder.bool(
            debug,
            "config.neorism.debugRituals",
            "config.neorism.debugRituals.tooltip",
            () -> Config.debugRituals,
            value -> Config.debugRituals = value,
            false);

        builder.onSave(Config::save);
    }
}
