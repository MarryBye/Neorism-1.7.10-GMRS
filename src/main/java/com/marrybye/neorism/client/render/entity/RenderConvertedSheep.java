package com.marrybye.neorism.client.render.entity;

import net.minecraft.client.model.ModelSheep1;
import net.minecraft.client.model.ModelSheep2;
import net.minecraft.client.renderer.entity.RenderSheep;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.Neorism;

/**
 * Renderer for converted sheep with wool layer and glowing red eye overlay pass.
 */
public class RenderConvertedSheep extends RenderSheep {

    private static final ResourceLocation OVERLAY = new ResourceLocation(
        Neorism.MODID,
        "textures/entity/overlay/converted_sheep.png");

    private final ModelSheep1 skinModel = new ModelSheep1();

    private static final class InflatedSheep extends ModelSheep2 {

        @Override
        public void render(net.minecraft.entity.Entity entity, float limbSwing, float limbSwingAmount, float age,
            float yaw, float headPitch, float scale) {
            GL11.glPushMatrix();
            GL11.glScalef(1.015F, 1.015F, 1.015F);
            super.render(entity, limbSwing, limbSwingAmount, age, yaw, headPitch, scale);
            GL11.glPopMatrix();
        }
    }

    public RenderConvertedSheep() {
        super(new InflatedSheep(), new ModelSheep1(), 0.7F);
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase entity, int pass, float partialTickTime) {
        EntitySheep sheep = (EntitySheep) entity;
        if (pass == 0) {
            if (!sheep.getSheared()) {
                this.setRenderPassModel(this.skinModel);
                int base = super.shouldRenderPass(sheep, 0, partialTickTime);
                if (base > 0) return base;
            }
            this.setRenderPassModel(this.mainModel);
            return renderOverlay();
        }
        if (pass == 1 && !sheep.getSheared()) {
            this.setRenderPassModel(this.mainModel);
            return renderOverlay();
        }
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
        return -1;
    }

    private int renderOverlay() {
        this.bindTexture(OVERLAY);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(-1.0F, -1.0F);
        return 1;
    }
}
