package com.marrybye.neorism.client.gui.overlay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.action.ActionHandler;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.vampire.VampirePlayer;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Vampirism-style fang crosshair.
 * Replaces the crosshair with a red-to-white fang sprite while aiming at a biteable creature;
 * the red portion shows the target's remaining blood and shrinks as blood is drained.
 */
@SideOnly(Side.CLIENT)
public class FeedingOverlay {

    private static final ResourceLocation FANG_EMPTY = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/fang/fang_empty.png");
    private static final ResourceLocation FANG_FULL = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/fang/fang_full.png");
    private static final ResourceLocation FANG_POISON = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/fang/fang_poison.png");

    private static final int FANG_WIDTH = 16;
    private static final int FANG_HEIGHT = 8;

    private final Minecraft mc;

    public FeedingOverlay(Minecraft mc) {
        this.mc = mc;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onRenderCrosshair(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        if (mc.gameSettings.hideGUI) return;

        EntityPlayer player = mc.thePlayer;
        if (player == null || !player.isEntityAlive() || !Helper.isVampire(player)) return;
        VampirePlayer vampire = VampirePlayer.get(player);
        if (vampire == null) return;

        ScaledResolution res = event.resolution;
        int width = res.getScaledWidth();
        int height = res.getScaledHeight();

        MovingObjectPosition hit = mc.objectMouseOver;
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
            && hit.entityHit instanceof EntityLivingBase
            && !((EntityLivingBase) hit.entityHit).isInvisibleToPlayer(player)) {
            EntityLivingBase target = (EntityLivingBase) hit.entityHit;
            if (tryRenderFangCrosshair(player, vampire, target, width, height)) {
                event.setCanceled(true);
            }
        }
    }

    private boolean tryRenderFangCrosshair(EntityPlayer player, VampirePlayer vampire, EntityLivingBase target,
        int width, int height) {
        ActionHandler handler = ActionHandler.get(player);
        if (handler != null && handler.isBatFormActive()) return false;
        if (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode) return false;

        ExtendedCreature creature = ExtendedCreature.get(target);
        if (creature == null || !creature.canBeBitten(vampire)) return false;

        renderBloodCrosshair(width, height, creature.getBloodLevelRelative(), creature.hasPoisonousBlood());
        return true;
    }

    private void renderBloodCrosshair(int width, int height, float percent, boolean poisonous) {
        int x = (width - FANG_WIDTH) / 2;
        int y = (height - FANG_HEIGHT) / 2;
        float clamped = Math.max(0.0F, Math.min(1.0F, percent));

        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

        drawTextureRect(FANG_EMPTY, x, y, FANG_WIDTH, FANG_HEIGHT, 0.0D, 0.0D, 1.0D, 1.0D);

        int fillHeight = Math.round(FANG_HEIGHT * clamped);
        if (clamped > 0.0F && fillHeight == 0) fillHeight = 1;
        if (fillHeight > 0) {
            int vOffset = FANG_HEIGHT - fillHeight;
            double v0 = (double) vOffset / (double) FANG_HEIGHT;
            drawTextureRect(
                poisonous ? FANG_POISON : FANG_FULL,
                x,
                y + vOffset,
                FANG_WIDTH,
                fillHeight,
                0.0D,
                v0,
                1.0D,
                1.0D);
        }

        if (!prevBlend) GL11.glDisable(GL11.GL_BLEND);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        mc.getTextureManager()
            .bindTexture(Gui.icons);
    }

    private void drawTextureRect(ResourceLocation texture, int x, int y, int w, int h, double u0, double v0, double u1,
        double v1) {
        mc.getTextureManager()
            .bindTexture(texture);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertexWithUV(x, y + h, 0.0D, u0, v1);
        tess.addVertexWithUV(x + w, y + h, 0.0D, u1, v1);
        tess.addVertexWithUV(x + w, y, 0.0D, u1, v0);
        tess.addVertexWithUV(x, y, 0.0D, u0, v0);
        tess.draw();
    }
}
