package com.marrybye.neorism.client.model;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Villager model with separate animated arms capable of holding weapons.
 * Ported from the original Vampirism VillagerWithArmsModel and the raw villagerWithArms.tcn model.
 */
@SideOnly(Side.CLIENT)
public class ModelVillagerWithArms extends ModelBiped {

    public ModelRenderer villagerNose;
    public ModelRenderer villagerOvercoat;

    public ModelVillagerWithArms(float modelSize) {
        super(modelSize, 0.0F, 64, 64);
        this.boxList.clear();

        this.bipedHead = new ModelRenderer(this);
        this.bipedHead.setTextureSize(64, 64);
        this.bipedHead.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.bipedHead.setTextureOffset(0, 0)
            .addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8, modelSize);

        this.villagerNose = new ModelRenderer(this);
        this.villagerNose.setTextureSize(64, 64);
        this.villagerNose.setRotationPoint(0.0F, -2.0F, 0.0F);
        this.villagerNose.setTextureOffset(24, 0)
            .addBox(-1.0F, -1.0F, -6.0F, 2, 4, 2, modelSize);
        this.bipedHead.addChild(this.villagerNose);

        this.bipedBody = new ModelRenderer(this);
        this.bipedBody.setTextureSize(64, 64);
        this.bipedBody.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.bipedBody.setTextureOffset(16, 20)
            .addBox(-4.0F, 0.0F, -3.0F, 8, 12, 6, modelSize);

        this.villagerOvercoat = new ModelRenderer(this);
        this.villagerOvercoat.setTextureSize(64, 64);
        this.villagerOvercoat.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.villagerOvercoat.setTextureOffset(0, 38)
            .addBox(-4.0F, 0.0F, -3.0F, 8, 18, 6, modelSize + 0.5F);

        this.bipedRightLeg = new ModelRenderer(this, 0, 22);
        this.bipedRightLeg.setTextureSize(64, 64);
        this.bipedRightLeg.setRotationPoint(-2.0F, 12.0F, 0.0F);
        this.bipedRightLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, modelSize);

        this.bipedLeftLeg = new ModelRenderer(this, 0, 22);
        this.bipedLeftLeg.setTextureSize(64, 64);
        this.bipedLeftLeg.setRotationPoint(2.0F, 12.0F, 0.0F);
        this.bipedLeftLeg.mirror = true;
        this.bipedLeftLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, modelSize);

        this.bipedRightArm = new ModelRenderer(this, 44, 22);
        this.bipedRightArm.setTextureSize(64, 64);
        this.bipedRightArm.setRotationPoint(-5.0F, 2.0F, 0.0F);
        this.bipedRightArm.addBox(-3.0F, -2.0F, -2.0F, 4, 8, 4, modelSize);
        this.bipedRightArm.setTextureOffset(40, 38)
            .addBox(-3.0F, 6.0F, -2.0F, 4, 4, 4, modelSize);

        this.bipedLeftArm = new ModelRenderer(this, 44, 22);
        this.bipedLeftArm.setTextureSize(64, 64);
        this.bipedLeftArm.setRotationPoint(5.0F, 2.0F, 0.0F);
        this.bipedLeftArm.mirror = true;
        this.bipedLeftArm.addBox(-1.0F, -2.0F, -2.0F, 4, 8, 4, modelSize);
        this.bipedLeftArm.setTextureOffset(40, 38)
            .addBox(-1.0F, 6.0F, -2.0F, 4, 4, 4, modelSize);

        this.bipedHeadwear = null;

        this.boxList.add(this.bipedHead);
        this.boxList.add(this.bipedBody);
        this.boxList.add(this.villagerOvercoat);
        this.boxList.add(this.bipedRightLeg);
        this.boxList.add(this.bipedLeftLeg);
        this.boxList.add(this.bipedRightArm);
        this.boxList.add(this.bipedLeftArm);
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch,
        float scale) {
        this.setRotationAngles(limbSwing, limbSwingAmount, age, headYaw, headPitch, scale, entity);
        this.bipedHead.render(scale);
        this.bipedBody.render(scale);
        boolean wearingTorsoOrLegsArmor = entity instanceof EntityLivingBase
            && (((EntityLivingBase) entity).getEquipmentInSlot(3) != null
                || ((EntityLivingBase) entity).getEquipmentInSlot(2) != null);
        if (!wearingTorsoOrLegsArmor) {
            this.villagerOvercoat.render(scale);
        }
        this.bipedRightLeg.render(scale);
        this.bipedLeftLeg.render(scale);
        this.bipedRightArm.render(scale);
        this.bipedLeftArm.render(scale);
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch,
        float scale, Entity entity) {
        this.bipedHead.rotateAngleY = headYaw / (180F / (float) Math.PI);
        this.bipedHead.rotateAngleX = headPitch / (180F / (float) Math.PI);

        // Match vanilla ModelBiped stride amplitude (1.4F) so leg armor moves in exact lockstep with legs.
        this.bipedRightLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;
        this.bipedLeftLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
        this.bipedRightLeg.rotateAngleY = 0.0F;
        this.bipedLeftLeg.rotateAngleY = 0.0F;

        // Natural biped arm swing synchronized with walking + subtle idle breathing sway.
        this.bipedRightArm.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F
            * limbSwingAmount
            * 0.5F;
        this.bipedLeftArm.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount * 0.5F;
        this.bipedRightArm.rotateAngleY = 0.0F;
        this.bipedLeftArm.rotateAngleY = 0.0F;
        this.bipedRightArm.rotateAngleZ = MathHelper.cos(age * 0.09F) * 0.05F + 0.05F;
        this.bipedLeftArm.rotateAngleZ = -(MathHelper.cos(age * 0.09F) * 0.05F + 0.05F);
        this.bipedRightArm.rotateAngleX += MathHelper.sin(age * 0.067F) * 0.05F;
        this.bipedLeftArm.rotateAngleX -= MathHelper.sin(age * 0.067F) * 0.05F;

        if (this.heldItemRight != 0) {
            this.bipedRightArm.rotateAngleX = this.bipedRightArm.rotateAngleX * 0.5F - ((float) Math.PI / 10F);
        }

        if (entity instanceof EntityLivingBase) {
            float swing = ((EntityLivingBase) entity).swingProgress;
            if (swing > 0.0F) {
                float f = MathHelper.sin(swing * (float) Math.PI);
                float f1 = MathHelper.sin(swing * (float) Math.PI) * -(this.bipedHead.rotateAngleX - 0.7F) * 0.75F;
                this.bipedRightArm.rotateAngleX = (float) (this.bipedRightArm.rotateAngleX - (f * 1.6D + f1));
                this.bipedRightArm.rotateAngleY += MathHelper.sin(swing * (float) Math.PI * 2.0F) * 0.5F;
                this.bipedRightArm.rotateAngleZ = MathHelper.sin(swing * (float) Math.PI) * -0.5F;
            }
        }
    }
}
