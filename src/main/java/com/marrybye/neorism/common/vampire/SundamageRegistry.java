package com.marrybye.neorism.common.vampire;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.retromcrenewed.common.entity.Offhand;

/**
 * Registry and evaluation engine for Vampire Sun Damage.
 * Ported 1:1 from modern Vampirism SundamageRegistry.
 */
public class SundamageRegistry {

    private static final SundamageRegistry INSTANCE = new SundamageRegistry();

    public static SundamageRegistry instance() {
        return INSTANCE;
    }

    public static boolean isEntityInSunlight(EntityLivingBase entity) {
        return INSTANCE.isGettingSundamage(entity);
    }

    /**
     * Checks if a world coordinate is vulnerable to sun damage.
     */
    public boolean hasSunDamage(World world, int x, int y, int z) {
        if (world == null || world.provider == null || !world.provider.isSurfaceWorld()) {
            return false;
        }
        if (world.provider.dimensionId != 0) {
            // By default, only overworld surface dimensions have sun damage
            return false;
        }
        // Biome check: Vampire Forest biome canopy shields from sunlight
        net.minecraft.world.biome.BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        if (biome != null && biome.biomeName != null
            && biome.biomeName.toLowerCase()
                .contains("vampire")) {
            return false;
        }
        return true;
    }

    /**
     * Checks if an entity is currently taking sun damage.
     */
    public boolean isGettingSundamage(EntityLivingBase entity) {
        if (entity == null || entity.worldObj == null || entity.isDead) return false;
        World world = entity.worldObj;

        int ex = net.minecraft.util.MathHelper.floor_double(entity.posX);
        int ey = net.minecraft.util.MathHelper.floor_double(entity.posY);
        int ez = net.minecraft.util.MathHelper.floor_double(entity.posZ);
        if (!hasSunDamage(world, ex, ey, ez)) {
            return false;
        }

        if (entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entity;
            if (player.capabilities.isCreativeMode || player.capabilities.disableDamage) {
                return false;
            }
            if (isHoldingUmbrella(player)) {
                return false;
            }
        }

        // Potion protection (Sunscreen)
        if (entity.isPotionActive(ModPotions.sunscreen)) {
            return false;
        }

        // Fog Diffuser artificial mist protection & Vampire Village territory
        if (com.marrybye.neorism.common.tileentity.TileEntityFogDiffuser.isEntityProtected(entity)
            || com.marrybye.neorism.common.tileentity.TileEntityTotem.isEntityProtectedByVampireVillage(entity)) {
            return false;
        }

        // Water and Rain protection
        if (entity.isInWater()) {
            return false;
        }
        if (world.isRaining() && world.canLightningStrikeAt(ex, ey, ez)) {
            return false;
        }

        // Daylight and Sky exposure
        if (!Helper.isDay(world)) {
            return false;
        }
        return world
            .canBlockSeeTheSky(ex, net.minecraft.util.MathHelper.floor_double(entity.posY + entity.getEyeHeight()), ez);
    }

    /**
     * Checks if player is holding an umbrella in one of the hands.
     */
    public boolean isHoldingUmbrella(EntityPlayer player) {
        if (player == null) return false;
        return isUmbrella(Offhand.getMainItem(player)) || isUmbrella(Offhand.getItem(player));
    }

    public static boolean isUmbrella(ItemStack held) {
        if (held == null || held.getItem() == null) return false;
        String unloc = held.getItem()
            .getUnlocalizedName();
        return unloc != null && unloc.toLowerCase()
            .contains("umbrella");
    }
}
