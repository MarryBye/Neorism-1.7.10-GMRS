package com.marrybye.neorism.client.render.tileentity;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.tileentity.TileEntityVelmorraPortal;

/**
 * Renders the Velmorra portal as a full-bright translucent thin slab.
 * Ported from Vampirism's VelmorraPortalRenderer geometry: meta 0 is thin along Z,
 * meta 1 is thin along X, matching the block's collision bounds.
 */
public class TileEntityVelmorraPortalRenderer extends TileEntitySpecialRenderer {

    private static final ResourceLocation PORTAL_TEXTURE = new ResourceLocation(
        Neorism.MODID,
        "textures/entity/velmorra_portal.png");

    @Override
    public void renderTileEntityAt(TileEntity te, double x, double y, double z, float partialTick) {
        if (!(te instanceof TileEntityVelmorraPortal)) return;

        int meta = te.hasWorldObj() ? te.getBlockMetadata() : 0;
        float minX = 0.0F;
        float maxX = 1.0F;
        float minY = 0.0F;
        float maxY = 1.0F;
        float minZ = 0.0F;
        float maxZ = 1.0F;
        if ((meta & 1) == 0) {
            minZ = 7.0F / 16.0F;
            maxZ = 9.0F / 16.0F;
        } else {
            minX = 7.0F / 16.0F;
            maxX = 9.0F / 16.0F;
        }

        boolean prevLighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean prevAlphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);

        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE, 1, 0);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            bindTexture(PORTAL_TEXTURE);
            GL11.glTranslated(x, y, z);

            Tessellator tess = Tessellator.instance;
            tess.startDrawingQuads();
            addBox(tess, minX, minY, minZ, maxX, maxY, maxZ);
            tess.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            if (prevAlphaTest) GL11.glEnable(GL11.GL_ALPHA_TEST);
            else GL11.glDisable(GL11.GL_ALPHA_TEST);
            if (prevBlend) {
                GL11.glEnable(GL11.GL_BLEND);
                OpenGlHelper.glBlendFunc(770, 771, 1, 0);
            } else {
                GL11.glDisable(GL11.GL_BLEND);
            }
            if (prevCull) GL11.glEnable(GL11.GL_CULL_FACE);
            else GL11.glDisable(GL11.GL_CULL_FACE);
            if (prevLighting) GL11.glEnable(GL11.GL_LIGHTING);
            else GL11.glDisable(GL11.GL_LIGHTING);
        }
    }

    private static void addBox(Tessellator tess, float x1, float y1, float z1, float x2, float y2, float z2) {
        // North (-Z)
        addQuad(tess, x2, y2, z1, x2, y1, z1, x1, y1, z1, x1, y2, z1);
        // South (+Z)
        addQuad(tess, x1, y2, z2, x1, y1, z2, x2, y1, z2, x2, y2, z2);
        // West (-X)
        addQuad(tess, x1, y2, z1, x1, y1, z1, x1, y1, z2, x1, y2, z2);
        // East (+X)
        addQuad(tess, x2, y2, z2, x2, y1, z2, x2, y1, z1, x2, y2, z1);
        // Up (+Y)
        addQuad(tess, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1);
        // Down (-Y)
        addQuad(tess, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2);
    }

    private static void addQuad(Tessellator tess, float ax, float ay, float az, float bx, float by, float bz, float cx,
        float cy, float cz, float dx, float dy, float dz) {
        tess.addVertexWithUV(ax, ay, az, 1.0D, 0.0D);
        tess.addVertexWithUV(bx, by, bz, 1.0D, 1.0D);
        tess.addVertexWithUV(cx, cy, cz, 0.0D, 1.0D);
        tess.addVertexWithUV(dx, dy, dz, 0.0D, 0.0D);
    }
}
