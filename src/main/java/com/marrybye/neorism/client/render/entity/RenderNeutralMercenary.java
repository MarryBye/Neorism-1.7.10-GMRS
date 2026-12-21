package com.marrybye.neorism.client.render.entity;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.client.model.ModelVillagerWithArms;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;

/**
 * Renderer for neutral village mercenaries using the villager-with-arms model and a custom
 * villager-fitted armor model so helmets and chestplates never clip through the tall head or robe.
 */
public class RenderNeutralMercenary extends RenderBiped {

    private static final ResourceLocation MERCENARY_TEXTURE = new ResourceLocation(
        "neorism",
        "textures/entity/neutral/mercenary.png");

    public RenderNeutralMercenary() {
        super(new ModelVillagerWithArms(0.0F), 0.5F);
    }

    @Override
    protected void func_82421_b() {
        this.field_82423_g = createVillagerArmorModel(1.15F, true);
        this.field_82425_h = createVillagerArmorModel(0.65F, false);
    }

    private static ModelBiped createVillagerArmorModel(float expand, boolean outerLayer) {
        ModelBiped armor = new ModelBiped(expand);
        // Keep exact vanilla 8x8x8 UV box (shifted up 2px) so helmet texture maps 1:1 with zero forehead clipping.
        armor.bipedHead = new ModelRenderer(armor, 0, 0);
        armor.bipedHead.addBox(-4.0F, -10.0F, -4.0F, 8, 8, 8, outerLayer ? 0.75F : 0.45F);
        armor.bipedHead.setRotationPoint(0.0F, 0.0F, 0.0F);
        armor.bipedHeadwear = new ModelRenderer(armor, 32, 0);
        armor.bipedHeadwear.addBox(-4.0F, -10.0F, -4.0F, 8, 8, 8, outerLayer ? 1.0F : 0.55F);
        armor.bipedHeadwear.setRotationPoint(0.0F, 0.0F, 0.0F);
        return armor;
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return MERCENARY_TEXTURE;
    }

    @Override
    protected void preRenderCallback(EntityLivingBase entity, float partialTickTime) {
        if (entity instanceof EntityNeutralMercenary) {
            float scale = 0.9375F;
            GL11.glScalef(scale, scale, scale);
        }
    }

    @Override
    protected void renderEquippedItems(EntityLivingBase entity, float partialTickTime) {
        // RenderBiped's held-item pass expects ModelBiped arm fields; ModelVillagerWithArms provides them.
        super.renderEquippedItems(entity, partialTickTime);
    }
}
