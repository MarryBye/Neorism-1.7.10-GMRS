package com.marrybye.neorism.common.action.vampire;

import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;

import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.common.action.ActionBase;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.entity.vampire.EntityBloodBat;
import com.marrybye.neorism.common.util.Helper;

/**
 * Vampire Summon Bats spell.
 * Canonical port of TeamLapen's SummonBatVampireAction:
 * Spawns an evasive swarm of bats that distract and blind nearby non-vampires.
 */
public class SummonBatsAction extends ActionBase {

    public SummonBatsAction() {
        super("summon_bats", 1200, 0, false, 7);
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        if (!player.worldObj.isRemote) {
            // Spawn radial combat swarm of blood bats that fan out before hunting individual enemies
            int count = 6;
            for (int i = 0; i < count; i++) {
                EntityBloodBat bat = new EntityBloodBat(player.worldObj);
                double angle = (Math.PI * 2.0D / count) * i + (player.worldObj.rand.nextDouble() - 0.5D) * 0.45D;
                bat.setPosition(
                    player.posX + Math.cos(angle) * 1.1D,
                    player.posY + 1.1D + player.worldObj.rand.nextDouble() * 0.8D,
                    player.posZ + Math.sin(angle) * 1.1D);
                bat.startSwarmScatter(
                    Math.cos(angle) * 0.44D,
                    0.18D + player.worldObj.rand.nextDouble() * 0.14D,
                    Math.sin(angle) * 0.44D,
                    16 + player.worldObj.rand.nextInt(10));
                bat.getEntityData()
                    .setLong("NeorismBatExpire", player.worldObj.getTotalWorldTime() + 20 * 20);
                player.worldObj.spawnEntityInWorld(bat);
            }

            // Blind nearby non-vampires
            double r = 10.0D;
            AxisAlignedBB aabb = AxisAlignedBB.getBoundingBox(
                player.posX - r,
                player.posY - r,
                player.posZ - r,
                player.posX + r,
                player.posY + r,
                player.posZ + r);
            List list = player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, aabb);

            for (Object obj : list) {
                if (obj instanceof EntityLivingBase && obj != player) {
                    EntityLivingBase living = (EntityLivingBase) obj;
                    boolean isVampire = Helper.isVampire(living) || (living instanceof IVampireEntity);
                    if (!isVampire) {
                        living.addPotionEffect(new PotionEffect(Potion.blindness.id, 100, 0));
                    }
                }
            }
        }

        ModSounds.playAtEntity(player, ModSounds.BAT_SWARM, 1.2F, 1.0F);
        return true;
    }
}
