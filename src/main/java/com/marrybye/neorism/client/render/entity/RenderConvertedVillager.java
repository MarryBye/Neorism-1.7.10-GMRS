package com.marrybye.neorism.client.render.entity;

import net.minecraft.client.renderer.entity.RenderVillager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.Neorism;

/**
 * Renderer for converted villagers with glowing red vampiric eye overlay pass.
 */
public class RenderConvertedVillager extends RenderVillager {

    private static final ResourceLocation OVERLAY = new ResourceLocation(
        Neorism.MODID,
        "textures/entity/overlay/converted_villager.png");

    public RenderConvertedVillager() {
        super();
        this.setRenderPassModel(new net.minecraft.client.model.ModelVillager(0.01F));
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
