package com.marrybye.neorism.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Lightweight vanilla-styled button used by Neorism gameplay screens.
 * Draws the standard Minecraft widgets.png button or a 20x20 icon button.
 */
@SideOnly(Side.CLIENT)
public class NeorismButton {

    private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");

    public int x;
    public int y;
    public int width;
    public int height;
    public boolean enabled = true;
    public boolean visible = true;

    private String label;
    private final ResourceLocation icon;
    private final ResourceLocation iconHovered;
    private Runnable onClick;

    public NeorismButton(int x, int y, int width, int height, String label) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.label = label != null ? label : "";
        this.icon = null;
        this.iconHovered = null;
    }

    private NeorismButton(int x, int y, int width, int height, ResourceLocation icon, ResourceLocation iconHovered) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.label = "";
        this.icon = icon;
        this.iconHovered = iconHovered;
    }

    public static NeorismButton iconButton(int x, int y, int width, int height, ResourceLocation icon,
        ResourceLocation iconHovered) {
        return new NeorismButton(x, y, width, height, icon, iconHovered);
    }

    public NeorismButton setOnClick(Runnable onClick) {
        this.onClick = onClick;
        return this;
    }

    public NeorismButton setLabel(String label) {
        this.label = label != null ? label : "";
        return this;
    }

    public String getLabel() {
        return this.label;
    }

    public boolean isHovered(int mouseX, int mouseY) {
        return this.visible && mouseX >= this.x
            && mouseY >= this.y
            && mouseX < this.x + this.width
            && mouseY < this.y + this.height;
    }

    public void render(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible) return;
        boolean hovered = isHovered(mouseX, mouseY);

        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);

        if (this.icon != null) {
            ResourceLocation texture = hovered && this.iconHovered != null ? this.iconHovered : this.icon;
            mc.getTextureManager()
                .bindTexture(texture);
            if (!this.enabled) GL11.glColor4f(1.0F, 1.0F, 1.0F, 0.45F);
            else if (hovered) GL11.glColor4f(1.0F, 0.95F, 0.65F, 1.0F);
            else GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            drawTextureRegion(this.x, this.y, this.width, this.height, 0.0D, 0.0D, 1.0D, 1.0D);
        } else {
            mc.getTextureManager()
                .bindTexture(WIDGETS);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            int state = !this.enabled ? 0 : (hovered ? 2 : 1);
            int v = 46 + state * 20;
            drawNineSlice(this.x, this.y, this.width, this.height, 0, v, 200, 20, 3);

            int color = !this.enabled ? 10526880 : (hovered ? 16777120 : 14737632);
            int textWidth = mc.fontRenderer.getStringWidth(this.label);
            mc.fontRenderer.drawStringWithShadow(
                this.label,
                this.x + (this.width - textWidth) / 2,
                this.y + (this.height - 8) / 2,
                color);
        }

        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        if (!prevBlend) GL11.glDisable(GL11.GL_BLEND);
    }

    public boolean mouseClicked(Minecraft mc, int mouseX, int mouseY, int button) {
        if (button != 0 || !this.enabled || !isHovered(mouseX, mouseY)) return false;
        mc.getSoundHandler()
            .playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
        if (this.onClick != null) {
            this.onClick.run();
        }
        return true;
    }

    public void mouseReleased(int mouseX, int mouseY, int button) {}

    private static void drawNineSlice(int destX, int destY, int destW, int destH, int u, int v, int srcW, int srcH,
        int border) {
        int b = border;
        if (destW < b * 2 || destH < b * 2) {
            drawRegionPixels(destX, destY, destW, destH, u, v, srcW, srcH);
            return;
        }
        int[] srcX = { u, u + b, u + srcW - b };
        int[] srcSW = { b, srcW - b * 2, b };
        int[] dstX = { destX, destX + b, destX + destW - b };
        int[] dstDW = { b, destW - b * 2, b };
        int[] srcY = { v, v + b, v + srcH - b };
        int[] srcSH = { b, srcH - b * 2, b };
        int[] dstY = { destY, destY + b, destY + destH - b };
        int[] dstDH = { b, destH - b * 2, b };
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                drawRegionPixels(
                    dstX[col],
                    dstY[row],
                    dstDW[col],
                    dstDH[row],
                    srcX[col],
                    srcY[row],
                    srcSW[col],
                    srcSH[row]);
            }
        }
    }

    private static void drawRegionPixels(int x, int y, int w, int h, int u, int v, int srcW, int srcH) {
        if (w <= 0 || h <= 0) return;
        drawTextureRegion(
            x,
            y,
            w,
            h,
            (double) u / 256.0D,
            (double) v / 256.0D,
            (double) (u + srcW) / 256.0D,
            (double) (v + srcH) / 256.0D);
    }

    private static void drawTextureRegion(int x, int y, int w, int h, double u0, double v0, double u1, double v1) {
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertexWithUV(x, y + h, 0.0D, u0, v1);
        tess.addVertexWithUV(x + w, y + h, 0.0D, u1, v1);
        tess.addVertexWithUV(x + w, y, 0.0D, u1, v0);
        tess.addVertexWithUV(x, y, 0.0D, u0, v0);
        tess.draw();
    }
}
