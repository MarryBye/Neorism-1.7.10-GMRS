package com.marrybye.neorism.client.events;

import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.client.gui.overlay.SunOverlay;
import com.marrybye.neorism.common.action.ActionHandler;
import com.marrybye.neorism.common.action.ActionRegistry;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.util.Helper;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Client rendering handler for Blood Vision.
 * Canonical port of TeamLapen's BloodVision shader and creature highlighting.
 * Client-side post-processing handler compatible with shader pipelines.
 */
@SideOnly(Side.CLIENT)
public class BloodVisionHandler {

    private static final ResourceLocation AWARENESS_TEXTURE = new ResourceLocation(
        "neorism",
        "textures/gui/overlay/awareness.png");
    // Written from the Netty thread on packet receipt, read from the client render thread.
    // The array is published as an immutable snapshot behind a volatile field so no lock is needed.
    private static volatile int[] raidHighlightIds = new int[0];
    private static volatile int raidHighlightTicksLeft = 0;
    private static volatile float raidHighlightR = 1.0F;
    private static volatile float raidHighlightG = 0.33F;
    private static volatile float raidHighlightB = 0.13F;
    // Touched only on the client thread.
    private static net.minecraft.world.World raidHighlightWorld;

    private int visionDepth = 0;
    private boolean savedDepthTest = true;
    private boolean savedBlend = false;

    public static void setRaidHighlights(int[] entityIds, int durationTicks, int colorRgb) {
        if (entityIds == null || entityIds.length == 0 || durationTicks <= 0) {
            clearRaidHighlights();
            return;
        }
        raidHighlightIds = Arrays.copyOf(entityIds, entityIds.length);
        raidHighlightTicksLeft = durationTicks;
        raidHighlightR = ((colorRgb >> 16) & 0xFF) / 255.0F;
        raidHighlightG = ((colorRgb >> 8) & 0xFF) / 255.0F;
        raidHighlightB = (colorRgb & 0xFF) / 255.0F;
    }

    private static void clearRaidHighlights() {
        raidHighlightIds = new int[0];
        raidHighlightTicksLeft = 0;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) {
            raidHighlightWorld = null;
            clearRaidHighlights();
            return;
        }
        if (raidHighlightWorld != mc.theWorld) {
            raidHighlightWorld = mc.theWorld;
            clearRaidHighlights();
            return;
        }
        if (raidHighlightTicksLeft > 0 && --raidHighlightTicksLeft <= 0) {
            raidHighlightIds = new int[0];
        }
    }

    private boolean isRaidHighlighted(EntityLivingBase entity) {
        if (entity == null) return false;
        int[] ids = raidHighlightIds;
        if (ids.length == 0 || raidHighlightTicksLeft <= 0) return false;
        int entityId = entity.getEntityId();
        for (int id : ids) {
            if (id == entityId) return true;
        }
        return false;
    }

    private boolean isBloodVisionActive() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.gameSettings.hideGUI || !Helper.isVampire(mc.thePlayer)) {
            return false;
        }
        ActionHandler handler = ActionHandler.get(mc.thePlayer);
        return handler != null && handler.isActive(ActionRegistry.getAction("blood_vision"));
    }

    private boolean isWarmBlooded(EntityLivingBase entity) {
        if (entity == null || entity.isDead) return false;
        if (Helper.isVampire(entity)) return false;
        return entity instanceof EntityPlayer || entity instanceof EntityVillager
            || entity instanceof EntityAnimal
            || Helper.isHunter(entity)
            || entity instanceof EntityNeutralMercenary;
    }

    private boolean isGarlicHighlight(EntityLivingBase entity) {
        if (entity == null) return false;
        com.marrybye.neorism.common.entity.ExtendedCreature ec = com.marrybye.neorism.common.entity.ExtendedCreature
            .get(entity);
        if (ec != null && ec.hasPoisonousBlood()) return true;
        if (Helper.isHunter(entity)) return true;
        if (entity instanceof EntityPlayer) {
            EntityPlayer p = (EntityPlayer) entity;
            return com.marrybye.neorism.common.world.garlic.GarlicHandler.instance()
                .isHoldingGarlic(p)
                || com.marrybye.neorism.common.world.garlic.GarlicHandler.instance()
                    .hasGarlicInInventory(p);
        }
        return false;
    }

    @SubscribeEvent(priority = cpw.mods.fml.common.eventhandler.EventPriority.LOWEST)
    public void onRenderLivingPre(RenderLivingEvent.Pre event) {
        if (event.isCanceled()) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityLivingBase target = event.entity;
        if (mc.thePlayer == null || target == null || target == mc.thePlayer) return;

        boolean bloodVision = isBloodVisionActive();
        boolean raidHighlight = isRaidHighlighted(target);
        if (!bloodVision && !raidHighlight) return;

        boolean garlic = false;
        boolean warm = false;
        if (bloodVision) {
            boolean garlicVision = com.marrybye.neorism.common.skills.SkillHandler
                .hasSkill(mc.thePlayer, "garlic_blood_vision");
            warm = isWarmBlooded(target);
            garlic = garlicVision && isGarlicHighlight(target);
        }
        if (!warm && !garlic && !raidHighlight) return;

        if (visionDepth == 0) {
            savedDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            savedBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        }
        visionDepth++;
        // Keep depth testing enabled and squash entity depth into the near range so models
        // render through walls while preserving proper 3D self-occlusion (no inside-out faces).
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(true);
        GL11.glDepthRange(0.0D, 0.1D);
        GL11.glDisable(GL11.GL_BLEND);
        if (raidHighlight) {
            GL11.glColor4f(raidHighlightR, raidHighlightG, raidHighlightB, 1.0F);
        } else if (garlic) {
            GL11.glColor4f(0.35F, 1.0F, 0.35F, 1.0F);
        } else {
            GL11.glColor4f(1.0F, 0.25F, 0.25F, 1.0F);
        }
    }

    @SubscribeEvent
    public void onRenderLivingPost(RenderLivingEvent.Post event) {
        if (visionDepth > 0) {
            visionDepth--;
            if (visionDepth == 0) {
                GL11.glDepthRange(0.0D, 1.0D);
                if (savedDepthTest) GL11.glEnable(GL11.GL_DEPTH_TEST);
                else GL11.glDisable(GL11.GL_DEPTH_TEST);
                if (savedBlend) {
                    GL11.glEnable(GL11.GL_BLEND);
                    OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
                } else {
                    GL11.glDisable(GL11.GL_BLEND);
                }
                GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        if (!isBloodVisionActive()) return;

        int width = event.resolution.getScaledWidth();
        int height = event.resolution.getScaledHeight();

        // Subtle ambient crimson pulse vignette
        float pulse = 0.35F
            + (float) Math.sin((Minecraft.getMinecraft().thePlayer.ticksExisted + event.partialTicks) * 0.15F) * 0.1F;
        SunOverlay.renderVignette(AWARENESS_TEXTURE, width, height, pulse, 0.9F, 0.15F, 0.15F);
    }
}
