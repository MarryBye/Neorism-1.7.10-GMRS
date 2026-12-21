package com.marrybye.neorism.common.blocks;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModCreativeTabs;
import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.items.ItemInjection;

/**
 * Functional Injection Chair allowing safe injections and minor healing.
 */
public class BlockInjectionChair extends BlockNeorismDecor {

    public BlockInjectionChair() {
        super(
            "injection_chair",
            "coffin_base",
            Material.wood,
            ModCreativeTabs.tabHunter,
            0.1F,
            0.0F,
            0.1F,
            0.9F,
            0.9F,
            0.9F,
            true);
        setHardness(2.0F);
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (world.isRemote) return true;
        ItemStack held = player.getHeldItem();
        if (held != null && held.getItem() instanceof ItemInjection) {
            boolean injected = ((ItemInjection) held.getItem()).applyInjection(held, world, player);
            if (injected) {
                player.removePotionEffect(ModPotions.garlic.id);
                player.removePotionEffect(Potion.poison.id);
                player.removePotionEffect(Potion.confusion.id);
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.injection_chair_used"));
            }
        } else {
            long now = world.getTotalWorldTime();
            long lastHeal = player.getEntityData()
                .getLong("NeorismChairHealTick");
            if (lastHeal > 0L && now - lastHeal < 600L) {
                return true;
            }
            player.getEntityData()
                .setLong("NeorismChairHealTick", now);
            if (player.shouldHeal()) {
                player.heal(2.0F);
            }
            player.removePotionEffect(Potion.poison.id);
            player.removePotionEffect(Potion.wither.id);
            player.removePotionEffect(Potion.weakness.id);
            player.removePotionEffect(ModPotions.garlic.id);
            player.addPotionEffect(new PotionEffect(Potion.regeneration.id, 60, 0));
            player.addChatMessage(new ChatComponentTranslation("chat.neorism.injection_chair_healed"));
        }
        return true;
    }
}
