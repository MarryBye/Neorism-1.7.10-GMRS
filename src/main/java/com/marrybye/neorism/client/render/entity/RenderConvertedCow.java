package com.marrybye.neorism.client.render.entity;

import net.minecraft.client.model.ModelCow;
import net.minecraft.client.renderer.entity.RenderCow;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.Neorism;

/**
 * Renderer for converted cows featuring the glowing red vampiric eye overlay pass.
 */
public class RenderConvertedCow extends RenderCow {

    private static final ResourceLocation OVERLAY = new ResourceLocation(
        Neorism.MODID,
        "textures/entity/overlay/converted_cow.png");

    private static final class InflatedCow extends ModelCow {

        @Override
        public void render(net.minecraft.entity.Entity entity, float limbSwing, float limbSwingAmount, float age,
            float yaw, float headPitch, float scale) {
            GL11.glPushMatrix();
            GL11.glScalef(1.015F, 1.015F, 1.015F);
            super.render(entity, limbSwing, limbSwingAmount, age, yaw, headPitch, scale);
            GL11.glPopMatrix();
        }
    }

    public RenderConvertedCow() {
        super(new ModelCow(), 0.7F);
        this.setRenderPassModel(new InflatedCow());
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase entity, int pass, float partialTickTime) {
        if (pass == 0) {
            this.bindTexture(OVERLAY);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(-1.0F, -1.0F);
            return 1;
        }
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
        return -1;
    }
}
