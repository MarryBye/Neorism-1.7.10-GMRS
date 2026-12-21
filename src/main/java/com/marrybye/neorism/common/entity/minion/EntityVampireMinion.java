package com.marrybye.neorism.common.entity.minion;

import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.world.World;

import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModDamageSource;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.vampire.SundamageRegistry;

/**
 * Vampire minion entity serving Vampire Lords.
 */
public class EntityVampireMinion extends EntityMinionBase implements IVampireEntity {

    public EntityVampireMinion(World world) {
        super(world);
    }

    @Override
    public IFaction getFaction() {
        return ModFactions.VAMPIRE;
    }

    @Override
    public boolean isGettingSundamage() {
        return SundamageRegistry.instance()
            .isGettingSundamage(this);
    }

    @Override
    public boolean isIgnoringSundamage() {
        return false;
    }

    @Override
    public boolean wantsBlood() {
        return false;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!this.worldObj.isRemote && this.isEntityAlive()
            && this.ticksExisted % 40 == 24
            && SundamageRegistry.instance()
                .isGettingSundamage(this)) {
            this.attackEntityFrom(ModDamageSource.SUN_DAMAGE, 1.8F);
            this.setFire(8);
        }
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean flag = super.attackEntityAsMob(target);
        if (flag) {
            this.heal(1.0F);
        }
        return flag;
    }

    @Override
    protected Item getDropItem() {
        return ModItems.vampireFang;
    }
}
