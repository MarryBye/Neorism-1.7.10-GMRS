package com.marrybye.neorism.common.util;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.marrybye.neorism.api.entity.IFactionEntity;
import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.api.faction.IPlayableFaction;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;

/**
 * General utility and query helper for Neorism factions, entities, day-night cycles, and items.
 */
public class Helper {

    public static boolean isVampire(Entity entity) {
        if (entity instanceof EntityPlayer) {
            return isVampire((EntityPlayer) entity);
        }
        return entity instanceof IVampireEntity;
    }

    public static boolean isVampire(EntityPlayer player) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        return handler != null && handler.isVampire();
    }

    public static boolean isHunter(Entity entity) {
        if (entity instanceof EntityPlayer) {
            return isHunter((EntityPlayer) entity);
        }
        return entity instanceof IHunterEntity;
    }

    public static boolean isHunter(EntityPlayer player) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        return handler != null && handler.isHunter();
    }

    public static IFaction getFaction(Entity entity) {
        if (entity instanceof EntityPlayer) {
            return getFaction((EntityPlayer) entity);
        }
        if (entity instanceof IFactionEntity) {
            return ((IFactionEntity) entity).getFaction();
        }
        return ModFactions.NEUTRAL;
    }

    public static IPlayableFaction getFaction(EntityPlayer player) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        return handler != null ? handler.getFaction() : ModFactions.NEUTRAL;
    }

    public static int getLevel(EntityPlayer player) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        return handler != null ? handler.getCurrentLevel() : 0;
    }

    public static int getLordLevel(EntityPlayer player) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        return handler != null ? handler.getLordLevel() : 0;
    }

    public static boolean canBecomeVampire(EntityPlayer player) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        return handler != null && handler.canJoin(ModFactions.VAMPIRE);
    }

    public static boolean canBecomeHunter(EntityPlayer player) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        return handler != null && handler.canJoin(ModFactions.HUNTER);
    }

    /**
     * Verifies that a destination has two non-solid blocks for feet/head and a solid non-liquid floor below.
     */
    public static boolean isSafeTeleportSpot(net.minecraft.world.World world, int x, int y, int z) {
        if (world == null || y <= 1 || y >= world.getHeight() - 1) return false;
        if (!world.isRemote) {
            world.getChunkFromChunkCoords(x >> 4, z >> 4);
        }
        if (!world.blockExists(x, y, z)) return false;
        net.minecraft.block.Block feet = world.getBlock(x, y, z);
        net.minecraft.block.Block head = world.getBlock(x, y + 1, z);
        net.minecraft.block.Block floor = world.getBlock(x, y - 1, z);
        if (feet != null && feet.getMaterial()
            .isSolid()) return false;
        if (head != null && head.getMaterial()
            .isSolid()) return false;
        if (floor == null || !floor.getMaterial()
            .isSolid()) return false;
        return !floor.getMaterial()
            .isLiquid();
    }

    /**
     * Finds the nearest safe standing spot around the given position, never returning a spot
     * inside a Velmorra portal block.
     */
    public static int[] findSafeSpotNear(World world, int x, int y, int z, int horizontalRadius, int verticalRadius) {
        if (world == null) return null;
        int bestX = 0, bestY = 0, bestZ = 16777216; // deliberately outside the local search volume
        double bestDistSq = Double.MAX_VALUE;
        for (int dx = -horizontalRadius; dx <= horizontalRadius; dx++) {
            for (int dz = -horizontalRadius; dz <= horizontalRadius; dz++) {
                for (int dy = -verticalRadius; dy <= verticalRadius; dy++) {
                    int cx = x + dx;
                    int cy = y + dy;
                    int cz = z + dz;
                    if (!isSafeTeleportSpot(world, cx, cy, cz)) continue;
                    net.minecraft.block.Block feet = world.getBlock(cx, cy, cz);
                    net.minecraft.block.Block head = world.getBlock(cx, cy + 1, cz);
                    if (feet == com.marrybye.neorism.common.core.ModBlocks.velmorraPortal
                        || head == com.marrybye.neorism.common.core.ModBlocks.velmorraPortal) {
                        continue;
                    }
                    double distSq = dx * dx + dz * dz + dy * dy * 4.0D;
                    if (distSq < bestDistSq) {
                        bestDistSq = distSq;
                        bestX = cx;
                        bestY = cy;
                        bestZ = cz;
                    }
                }
            }
        }
        if (bestDistSq == Double.MAX_VALUE) return null;
        return new int[] { bestX, bestY, bestZ };
    }

    /**
     * Spawns particles from common code. World#spawnParticle is a no-op on the dedicated server in 1.7.10,
     * so server worlds must use WorldServer#func_147487_a.
     */
    public static void spawnParticles(net.minecraft.world.World world, String name, double x, double y, double z,
        int count, double dx, double dy, double dz, double speed) {
        if (world == null) return;
        if (world instanceof net.minecraft.world.WorldServer) {
            ((net.minecraft.world.WorldServer) world).func_147487_a(name, x, y, z, count, dx, dy, dz, speed);
        } else if (world.isRemote) {
            world.spawnParticle(name, x, y, z, dx, dy, dz);
        }
    }

    public static boolean appearsAsVampire(Entity entity, Entity viewer) {
        if (entity instanceof EntityPlayer) {
            return appearsAsVampire((EntityPlayer) entity, viewer);
        }
        return isVampire(entity);
    }

    public static boolean appearsAsVampire(EntityPlayer player, Entity viewer) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        if (handler == null) return false;
        if (handler.isDisguised()) {
            return false;
        }
        return handler.isVampire();
    }

    /**
     * Checks if the time of day corresponds to daylight (sun angle).
     * Exact 1:1 ported formula from modern Vampirism Helper.isDay().
     */
    public static boolean isDay(World world) {
        if (world == null || world.provider == null || !world.provider.isSurfaceWorld()) {
            return false;
        }
        float angle = world.getCelestialAngle(1.0F);
        return angle > 0.78F || angle < 0.24F;
    }

    /**
     * Checks if entity is located within a vampire biome.
     */
    public static boolean isEntityInVampireBiome(Entity entity) {
        if (entity == null || entity.worldObj == null) return false;
        return isVampireBiome(
            entity.worldObj.getBiomeGenForCoords(
                net.minecraft.util.MathHelper.floor_double(entity.posX),
                net.minecraft.util.MathHelper.floor_double(entity.posZ)));
    }

    /**
     * Checks if a biome is a vampiric biome.
     */
    public static boolean isVampireBiome(net.minecraft.world.biome.BiomeGenBase biome) {
        if (biome == null) return false;
        return biome == com.marrybye.neorism.common.core.ModBiomes.vampireForest
            || (biome.biomeName != null && biome.biomeName.toLowerCase()
                .contains("vampire"));
    }

    /**
     * Checks if position is exposed to direct sunlight.
     */
    public static boolean canSunBurn(World world, int x, int y, int z) {
        if (world == null || world.isRemote) return false;
        if (!isDay(world)) return false;
        if (world.isRaining()) return false;
        return world.canBlockSeeTheSky(x, y, z);
    }

    /**
     * Checks if entity can really see target within field of view (100 degrees cone).
     * Exact 1:1 ported formula from modern Vampirism UtilLib.canReallySee.
     */
    public static boolean canReallySee(EntityLivingBase entity, EntityLivingBase target, boolean alsoRaytrace) {
        if (entity == null || target == null) return false;
        if (alsoRaytrace && !entity.canEntityBeSeen(target)) {
            return false;
        }
        double lookX = -Math.sin(entity.rotationYawHead / 180.0F * (float) Math.PI);
        double lookZ = Math.cos(entity.rotationYawHead / 180.0F * (float) Math.PI);
        double lookLen = Math.sqrt(lookX * lookX + lookZ * lookZ);
        if (lookLen > 0) {
            lookX /= lookLen;
            lookZ /= lookLen;
        }
        double distX = target.posX - entity.posX;
        double distZ = target.posZ - entity.posZ;
        double distLen = Math.sqrt(distX * distX + distZ * distZ);
        if (distLen > 0) {
            distX /= distLen;
            distZ /= distLen;
        }
        double dot = lookX * distX + lookZ * distZ;
        dot = Math.max(-1.0D, Math.min(1.0D, dot));
        double alpha = Math.acos(dot);
        return alpha < Math.PI / 1.8D;
    }

    /**
     * If held by a vampire in hand, forces them to drop the item and inflicts toxicant effect.
     * Exact 1:1 ported from Helper.handleHeldNonVampireItem.
     */
    public static boolean handleHeldNonVampireItem(ItemStack stack, Entity entity, boolean isSelected) {
        if (entity instanceof net.minecraft.entity.EntityLivingBase && isSelected && entity.ticksExisted % 16 == 8) {
            if (Helper.isVampire(entity)) {
                ((net.minecraft.entity.EntityLivingBase) entity).addPotionEffect(
                    new net.minecraft.potion.PotionEffect(
                        com.marrybye.neorism.common.core.ModPotions.garlic.id,
                        20,
                        1));
                if (entity instanceof EntityPlayer && !entity.worldObj.isRemote) {
                    EntityPlayer player = (EntityPlayer) entity;
                    player.dropPlayerItemWithRandomChoice(stack, true);
                    player.destroyCurrentEquippedItem();
                }
                return true;
            }
        }
        return false;
    }

    private static final UUID[] ARMOR_SPEED_UUIDS = new UUID[] {
        UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410201"),
        UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410202"),
        UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410203"),
        UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410204") };

    /**
     * Recomputes movement speed modifiers from worn Hunter Coat / Armor of Swiftness pieces using
     * a unique UUID per armor slot so 1-4 pieces stack correctly and removal cleans up.
     */
    public static void updateArmorSpeedModifiers(EntityPlayer player) {
        if (player == null) return;
        net.minecraft.entity.ai.attributes.IAttributeInstance speed = player
            .getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.movementSpeed);
        if (speed == null) return;
        updateOffhandUmbrella(player, speed);
        boolean hunter = isHunter(player);
        for (int slot = 0; slot < 4; slot++) {
            UUID id = ARMOR_SPEED_UUIDS[slot];
            double bonus = 0.0D;
            ItemStack armor = player.getCurrentArmor(slot);
            if (hunter && armor != null && armor.getItem() != null) {
                if (armor.getItem() instanceof com.marrybye.neorism.common.items.ItemHunterArmor) {
                    int tier = Math.max(0, Math.min(2, armor.getItemDamage()));
                    bonus = (tier + 1) * 0.03D;
                } else if (armor.getItem() instanceof com.marrybye.neorism.common.items.ItemSwiftnessArmor) {
                    int tier = Math.max(0, Math.min(2, armor.getItemDamage()));
                    bonus = tier == 2 ? 0.10D : (tier == 1 ? 0.075D : 0.035D);
                }
            }
            net.minecraft.entity.ai.attributes.AttributeModifier old = speed.getModifier(id);
            if (bonus <= 0.0D) {
                if (old != null) speed.removeModifier(old);
            } else if (old == null || old.getOperation() != 1 || Math.abs(old.getAmount() - bonus) > 0.000001D) {
                if (old != null) speed.removeModifier(old);
                speed.applyModifier(
                    new net.minecraft.entity.ai.attributes.AttributeModifier(id, "Neorism Armor Speed", bonus, 1));
            }
        }
    }

    /** An umbrella slows down in either hand, but only once. */
    private static void updateOffhandUmbrella(EntityPlayer player,
        net.minecraft.entity.ai.attributes.IAttributeInstance speed) {
        ItemStack main = com.marrybye.retromcrenewed.common.entity.Offhand.getMainItem(player);
        ItemStack second = com.marrybye.retromcrenewed.common.entity.Offhand.getItem(player);
        boolean slow = second != null && second.getItem() instanceof com.marrybye.neorism.common.items.ItemUmbrella
            && !(main != null && main.getItem() instanceof com.marrybye.neorism.common.items.ItemUmbrella);
        net.minecraft.entity.ai.attributes.AttributeModifier old = speed
            .getModifier(com.marrybye.neorism.common.items.ItemUmbrella.OFFHAND_SPEED_UUID);
        if (slow == (old != null)) return;
        if (old != null) speed.removeModifier(old);
        else speed.applyModifier(
            new net.minecraft.entity.ai.attributes.AttributeModifier(
                com.marrybye.neorism.common.items.ItemUmbrella.OFFHAND_SPEED_UUID,
                "Umbrella in the second hand",
                com.marrybye.neorism.common.items.ItemUmbrella.SLOWDOWN,
                1));
    }

    public static void giveItemOrDrop(EntityPlayer player, ItemStack stack) {
        if (player == null || stack == null) return;
        if (!player.inventory.addItemStackToInventory(stack)) {
            player.entityDropItem(stack, 0.5F);
        }
        if (player.inventoryContainer != null) {
            player.inventoryContainer.detectAndSendChanges();
        }
    }

    /**
     * Shrinks item stack by 1 and places container/remainder item in player inventory.
     */
    public static ItemStack shrinkItemStack(ItemStack stack, EntityPlayer player) {
        if (stack == null) return null;
        ItemStack containerItem = stack.getItem()
            .hasContainerItem(stack)
                ? stack.getItem()
                    .getContainerItem(stack)
                : null;
        stack.stackSize--;
        if (containerItem != null) {
            if (stack.stackSize <= 0) {
                return containerItem;
            } else {
                if (!player.inventory.addItemStackToInventory(containerItem)) {
                    player.dropPlayerItemWithRandomChoice(containerItem, false);
                }
            }
        }
        return stack.stackSize > 0 ? stack : null;
    }

    /**
     * Applies garlic effect and garlic burn damage to a vampire entity.
     */
    public static void applyGarlicBurn(EntityLivingBase entity, float multiplier) {
        if (entity != null && isVampire(entity)) {
            entity.addPotionEffect(
                new net.minecraft.potion.PotionEffect(
                    com.marrybye.neorism.common.core.ModPotions.garlic.id,
                    (int) (multiplier * 20),
                    1));
            entity.attackEntityFrom(com.marrybye.neorism.common.core.ModDamageSource.GARLIC, multiplier);
        }
    }

    private static java.lang.reflect.Method setSizeMethod;
    private static java.lang.reflect.Field flySpeedField;
    static {
        try {
            setSizeMethod = Entity.class.getDeclaredMethod("setSize", float.class, float.class);
            setSizeMethod.setAccessible(true);
        } catch (Exception e1) {
            try {
                setSizeMethod = Entity.class.getDeclaredMethod("func_70105_a", float.class, float.class);
                setSizeMethod.setAccessible(true);
            } catch (Exception e2) {
                setSizeMethod = null;
            }
        }
        try {
            flySpeedField = net.minecraft.entity.player.PlayerCapabilities.class.getDeclaredField("flySpeed");
            flySpeedField.setAccessible(true);
        } catch (Exception e1) {
            try {
                flySpeedField = net.minecraft.entity.player.PlayerCapabilities.class.getDeclaredField("field_75096_f");
                flySpeedField.setAccessible(true);
            } catch (Exception e2) {
                flySpeedField = null;
            }
        }
    }

    public static void setFlySpeed(EntityPlayer player, float speed) {
        if (player == null || player.capabilities == null) return;
        if (flySpeedField != null) {
            try {
                flySpeedField.setFloat(player.capabilities, speed);
                return;
            } catch (Exception ignored) {}
        }
        net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
        player.capabilities.writeCapabilitiesToNBT(tag);
        if (tag.hasKey("abilities")) {
            tag.getCompoundTag("abilities")
                .setFloat("flySpeed", speed);
            player.capabilities.readCapabilitiesFromNBT(tag);
        }
    }

    public static void setEntitySize(Entity entity, float width, float height) {
        if (entity == null) return;
        if (setSizeMethod != null) {
            try {
                setSizeMethod.invoke(entity, width, height);
                return;
            } catch (Exception ignored) {}
        }
        entity.width = width;
        entity.height = height;
        if (entity.boundingBox != null) {
            float f = width / 2.0F;
            entity.boundingBox.setBounds(
                entity.posX - (double) f,
                entity.posY - (double) entity.yOffset + (double) entity.ySize,
                entity.posZ - (double) f,
                entity.posX + (double) f,
                entity.posY - (double) entity.yOffset + (double) entity.ySize + (double) height,
                entity.posZ + (double) f);
        }
    }
}
