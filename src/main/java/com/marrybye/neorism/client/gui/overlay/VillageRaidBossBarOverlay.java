package com.marrybye.neorism.client.gui.overlay;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.common.network.packets.SyncVillageRaidPacket;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Boss-bar style raid timer HUD. Shows the nearest active village raid timer (5 minute countdown)
 * and capture progress above the hotbar, using vanilla boss bar textures.
 */
@SideOnly(Side.CLIENT)
public class VillageRaidBossBarOverlay {

    private static final int STALE_MS = 4000;
    private static final int MAX_DISTANCE_SQ = 192 * 192;
    private static final Map<String, RaidHudState> STATES = new HashMap<String, RaidHudState>();

    private final Minecraft mc;

    public VillageRaidBossBarOverlay(Minecraft mc) {
        this.mc = mc;
    }

    public static void handlePacket(SyncVillageRaidPacket packet) {
        String key = packet.getDimension() + ":" + packet.getX() + ":" + packet.getY() + ":" + packet.getZ();
        if (!packet.isActive()) {
            STATES.remove(key);
            return;
        }
        RaidHudState state = new RaidHudState();
        state.x = packet.getX();
        state.y = packet.getY();
        state.z = packet.getZ();
        state.dimension = packet.getDimension();
        state.ticksRemaining = packet.getTicksRemaining();
        state.totalTicks = Math.max(1, packet.getTotalTicks());
        state.captureProgress = packet.getCaptureProgress();
        state.attackingFactionId = packet.getAttackingFactionId();
        state.defendingFactionId = packet.getDefendingFactionId();
        state.villageName = packet.getVillageName();
        state.lastUpdate = System.currentTimeMillis();
        STATES.put(key, state);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.BOSSHEALTH) return;
        if (this.mc.gameSettings.hideGUI) return;
        EntityPlayer player = this.mc.thePlayer;
        if (player == null || player.worldObj == null) return;

        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, RaidHudState>> iterator = STATES.entrySet()
            .iterator();
        RaidHudState nearest = null;
        double nearestDistSq = MAX_DISTANCE_SQ;
        while (iterator.hasNext()) {
            RaidHudState state = iterator.next()
                .getValue();
            if (now - state.lastUpdate > STALE_MS || state.dimension != player.dimension) {
                iterator.remove();
                continue;
            }
            double dx = state.x + 0.5D - player.posX;
            double dy = state.y + 0.5D - player.posY;
            double dz = state.z + 0.5D - player.posZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq <= nearestDistSq) {
                nearestDistSq = distSq;
                nearest = state;
            }
        }
        if (nearest != null) {
            renderBar(event.resolution, nearest);
        }
    }

    private void renderBar(ScaledResolution resolution, RaidHudState state) {
        int width = resolution.getScaledWidth();
        int barWidth = 182;
        int left = width / 2 - barWidth / 2;
        int top = 12;
        if (BossStatus.bossName != null && BossStatus.statusBarTime > 0) {
            top = 32;
        }

        float remainingFraction = Math
            .max(0.0F, Math.min(1.0F, (float) state.ticksRemaining / (float) state.totalTicks));
        int filled = (int) (remainingFraction * (float) (barWidth + 1));
        if (filled > barWidth) filled = barWidth;

        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        this.mc.getTextureManager()
            .bindTexture(Gui.icons);
        drawBarQuad(left, top, 0, 74, barWidth, 5);
        drawBarQuad(left, top, 0, 74, barWidth, 5);
        if (filled > 0) {
            drawBarQuad(left, top, 0, 79, filled, 5);
        }

        int totalSeconds = Math.max(0, (state.ticksRemaining + 19) / 20);
        String time = String.format("%d:%02d", totalSeconds / 60, totalSeconds % 60);
        int capturePercent = Math.round(Math.max(0.0F, Math.min(1.0F, state.captureProgress)) * 100.0F);
        String title = StatCollector.translateToLocalFormatted(
            "hud.neorism.village_raid.title",
            state.villageName != null && !state.villageName.isEmpty() ? state.villageName : "Village",
            time,
            capturePercent);
        net.minecraft.client.gui.FontRenderer font = this.mc.fontRenderer;
        if (font != null) {
            font.drawStringWithShadow(title, width / 2 - font.getStringWidth(title) / 2, top - 10, 0xFFFFFF);
        }
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        this.mc.getTextureManager()
            .bindTexture(Gui.icons);
    }

    private static void drawBarQuad(int x, int y, int u, int v, int width, int height) {
        int texWidth = 256;
        int texHeight = 256;
        float u0 = (float) u / (float) texWidth;
        float u1 = (float) (u + width) / (float) texWidth;
        float v0 = (float) v / (float) texHeight;
        float v1 = (float) (v + height) / (float) texHeight;
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertexWithUV(x, y + height, 0.0D, u0, v1);
        tess.addVertexWithUV(x + width, y + height, 0.0D, u1, v1);
        tess.addVertexWithUV(x + width, y, 0.0D, u1, v0);
        tess.addVertexWithUV(x, y, 0.0D, u0, v0);
        tess.draw();
    }

    private static class RaidHudState {

        int x;
        int y;
        int z;
        int dimension;
        int ticksRemaining;
        int totalTicks;
        float captureProgress;
        int attackingFactionId;
        int defendingFactionId;
        String villageName;
        long lastUpdate;
    }
}
