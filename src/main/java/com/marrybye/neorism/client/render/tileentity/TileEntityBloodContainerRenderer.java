package com.marrybye.neorism.client.render.tileentity;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.common.core.ModFluids;
import com.marrybye.neorism.common.tileentity.TileEntityBloodContainer;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * TESR for the Blood Container.
 * Renders the stored blood volume inside the glass tank.
 */
@SideOnly(Side.CLIENT)
public class TileEntityBloodContainerRenderer extends TileEntitySpecialRenderer {

    private static final float MIN_X = 0.25F;
    private static final float MAX_X = 0.75F;
    private static final float MIN_Z = 0.25F;
    private static final float MAX_Z = 0.75F;
    private static final float MIN_Y = 0.14F;
    private static final float MAX_Y = 0.86F;

    @Override
    public void renderTileEntityAt(TileEntity te, double x, double y, double z, float partialTick) {
        if (!(te instanceof TileEntityBloodContainer)) return;
        TileEntityBloodContainer container = (TileEntityBloodContainer) te;

        int blood = container.getBloodAmount();
        if (blood <= 0) return;

        float ratio = Math.max(0.0F, Math.min(1.0F, (float) blood / (float) container.getCapacity()));
        float fluidTop = MIN_Y + (MAX_Y - MIN_Y) * ratio;

        this.bindTexture(TextureMap.locationBlocksTexture);
        IIcon icon = ModFluids.fluidBlood.getStillIcon();
        if (icon == null) return;

        float uMin = icon.getMinU();
        float uMax = icon.getMaxU();
        float vMin = icon.getMinV();
        float vMax = icon.getMaxV();

        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean prevLighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        float prevLX = OpenGlHelper.lastBrightnessX;
        float prevLY = OpenGlHelper.lastBrightnessY;

        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glDisable(GL11.GL_LIGHTING);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.setColorRGBA_F(0.75F, 0.03F, 0.03F, 0.90F);

        // Top surface
        tess.addVertexWithUV(MIN_X, fluidTop, MAX_Z, uMin, vMax);
        tess.addVertexWithUV(MAX_X, fluidTop, MAX_Z, uMax, vMax);
        tess.addVertexWithUV(MAX_X, fluidTop, MIN_Z, uMax, vMin);
        tess.addVertexWithUV(MIN_X, fluidTop, MIN_Z, uMin, vMin);

        // Side faces
        tess.addVertexWithUV(MIN_X, MIN_Y, MIN_Z, uMin, vMax);
        tess.addVertexWithUV(MAX_X, MIN_Y, MIN_Z, uMax, vMax);
        tess.addVertexWithUV(MAX_X, fluidTop, MIN_Z, uMax, vMin);
        tess.addVertexWithUV(MIN_X, fluidTop, MIN_Z, uMin, vMin);

        tess.addVertexWithUV(MAX_X, MIN_Y, MAX_Z, uMin, vMax);
        tess.addVertexWithUV(MIN_X, MIN_Y, MAX_Z, uMax, vMax);
        tess.addVertexWithUV(MIN_X, fluidTop, MAX_Z, uMax, vMin);
        tess.addVertexWithUV(MAX_X, fluidTop, MAX_Z, uMin, vMin);

        tess.addVertexWithUV(MIN_X, MIN_Y, MAX_Z, uMin, vMax);
        tess.addVertexWithUV(MIN_X, MIN_Y, MIN_Z, uMax, vMax);
        tess.addVertexWithUV(MIN_X, fluidTop, MIN_Z, uMax, vMin);
        tess.addVertexWithUV(MIN_X, fluidTop, MAX_Z, uMin, vMin);

        tess.addVertexWithUV(MAX_X, MIN_Y, MIN_Z, uMin, vMax);
        tess.addVertexWithUV(MAX_X, MIN_Y, MAX_Z, uMax, vMax);
        tess.addVertexWithUV(MAX_X, fluidTop, MAX_Z, uMax, vMin);
        tess.addVertexWithUV(MAX_X, fluidTop, MIN_Z, uMin, vMin);

        tess.draw();

        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLX, prevLY);
        if (prevLighting) GL11.glEnable(GL11.GL_LIGHTING);
        if (!prevBlend) GL11.glDisable(GL11.GL_BLEND);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glPopMatrix();
    }
}
