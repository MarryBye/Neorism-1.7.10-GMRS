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

    public RenderConvertedCow() {
        super(new ModelCow(), 0.7F);
        this.setRenderPassModel(new ModelCow());
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase entity, int pass, float partialTickTime) {
        if (pass == 0) {
            this.setRenderPassModel(this.mainModel);
            this.bindTexture(OVERLAY);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            return 1;
        }
        return -1;
    }
}
