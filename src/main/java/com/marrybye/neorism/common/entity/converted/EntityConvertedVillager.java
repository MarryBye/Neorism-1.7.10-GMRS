package com.marrybye.neorism.common.entity.converted;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;

import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.items.ItemBloodBottle;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Converted vampiric villager that can be peacefully fed upon by vampire masters and offers dark trading.
 */
public class EntityConvertedVillager extends EntityVillager implements IVampireEntity {

    private static final int TRADE_REFRESH_TICKS = 6000;

    private MerchantRecipeList convertedTrades;
    private int tradeRefreshTimer = TRADE_REFRESH_TICKS;

    public EntityConvertedVillager(World world) {
        super(world);
    }

    @Override
    public MerchantRecipeList getRecipes(EntityPlayer player) {
        if (this.convertedTrades == null) {
            this.convertedTrades = createConvertedTrades();
        }
        return this.convertedTrades;
    }

    /**
     * Canonical vampire villager trades: hearts for emeralds, emeralds for hearts, and blood bottles.
     */
    private MerchantRecipeList createConvertedTrades() {
        MerchantRecipeList list = new MerchantRecipeList();

        MerchantRecipe buyHearts = new MerchantRecipe(
            new ItemStack(Items.emerald, 1),
            new ItemStack(ModItems.humanHeart, 8));
        buyHearts.func_82783_a(5);
        list.add(buyHearts);

        MerchantRecipe sellHearts = new MerchantRecipe(
            new ItemStack(ModItems.humanHeart, 1),
            new ItemStack(Items.emerald, 3));
        sellHearts.func_82783_a(5);
        list.add(sellHearts);

        ItemStack blood = new ItemStack(ModItems.bloodBottle, 1);
        ItemBloodBottle.setBlood(blood, ItemBloodBottle.MAX_BLOOD);
        MerchantRecipe bloodBottle = new MerchantRecipe(new ItemStack(Items.emerald, 1), blood);
        bloodBottle.func_82783_a(5);
        list.add(bloodBottle);

        return list;
    }

    @Override
    public void useRecipe(MerchantRecipe recipe) {
        recipe.incrementToolUses();
        if (!this.worldObj.isRemote) {
            this.playSound("mob.villager.yes", this.getSoundVolume(), this.getSoundPitch());
        }
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!this.worldObj.isRemote && --this.tradeRefreshTimer <= 0) {
            this.tradeRefreshTimer = TRADE_REFRESH_TICKS;
            this.convertedTrades = null;
        }
    }

    @Override
    public IFaction getFaction() {
        return ModFactions.VAMPIRE;
    }

    @Override
    public EntityLivingBase asEntity() {
        return this;
    }

    @Override
    public boolean isGettingSundamage() {
        return false;
    }

    @Override
    public boolean isIgnoringSundamage() {
        return true;
    }

    @Override
    public boolean wantsBlood() {
        return false;
    }

    @Override
    public boolean interact(EntityPlayer player) {
        if (this.worldObj.isRemote) {
            return true;
        }

        if (!Helper.isVampire(player)) {
            if (Helper.isHunter(player)) {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.converted_villager_fear_hunter"));
            } else {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.converted_villager_refuse_human"));
            }
            return true;
        }

        // If vampire sneaks and right-clicks: peaceful feeding
        if (player.isSneaking() && Helper.isVampire(player)) {
            ExtendedCreature ext = ExtendedCreature.get(this);
            if (ext != null && ext.canBeBitten(null)) {
                com.marrybye.neorism.common.vampire.VampirePlayer vp = com.marrybye.neorism.common.vampire.VampirePlayer
                    .get(player);
                if (vp != null && vp.wantsBlood()) {
                    int drained = ext.onBite(null);
                    if (drained > 0) {
                        vp.drinkBlood(drained, 1.0F);
                        ModSounds.playAtEntity(player, ModSounds.VAMPIRE_BITE, 1.0F, 1.0F);
                        player.addChatMessage(new ChatComponentTranslation("chat.neorism.fed_on_converted_villager"));
                        ModLogger.combat(
                            "Vampire player %s fed peacefully on converted villager (+%d blood)",
                            player.getCommandSenderName(),
                            drained);
                        return true;
                    }
                }
            }
        }

        return super.interact(player);
    }

    @Override
    public EntityVillager createChild(EntityAgeable ageable) {
        return new EntityConvertedVillager(this.worldObj);
    }

    @Override
    protected void dropFewItems(boolean recentlyHit, int looting) {
        super.dropFewItems(recentlyHit, looting);
        if (this.rand.nextInt(2) == 0) {
            this.dropItem(ModItems.vampireFang, 1);
        }
    }
}
