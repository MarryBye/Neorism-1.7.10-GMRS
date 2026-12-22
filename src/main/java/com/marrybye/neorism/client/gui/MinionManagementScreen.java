package com.marrybye.neorism.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Keyboard;

import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.ManageMinionPacket;
import com.marrybye.neorism.common.network.packets.RequestMinionListPacket;
import com.marrybye.neorism.common.network.packets.SyncMinionListPacket;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Lord minion management screen: summon, recall and free persistent minion slots.
 */
@SideOnly(Side.CLIENT)
public class MinionManagementScreen extends GuiScreen {

    private static final int WIDTH = 260;
    private static final int ROW_HEIGHT = 23;

    private int guiLeft;
    private int guiTop;
    private boolean requested;
    private SyncMinionListPacket data;
    private volatile SyncMinionListPacket pendingData;
    private final List<NeorismButton> buttons = new ArrayList<NeorismButton>();
    private NeorismButton btnClose;

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        super.initGui();
        applyPendingData();
        int rows = data != null ? Math.max(1, data.getMaxSlots()) : 5;
        int height = 46 + rows * ROW_HEIGHT;
        this.guiLeft = (this.width - WIDTH) / 2;
        this.guiTop = Math.max(8, (this.height - height) / 2);
        rebuildButtons();
        if (!requested) {
            requested = true;
            PacketHandler.sendToServer(new RequestMinionListPacket());
        }
    }

    public void setData(SyncMinionListPacket packet) {
        // Packets arrive on the Netty thread; defer widget mutation to the client tick/draw thread.
        this.pendingData = packet;
    }

    private void applyPendingData() {
        SyncMinionListPacket packet = this.pendingData;
        if (packet == null) return;
        this.pendingData = null;
        this.data = packet;
        int rows = Math.max(1, packet.getMaxSlots());
        int height = 46 + rows * ROW_HEIGHT;
        this.guiLeft = (this.width - WIDTH) / 2;
        this.guiTop = Math.max(8, (this.height - height) / 2);
        rebuildButtons();
    }

    private void rebuildButtons() {
        buttons.clear();
        int max = data != null ? data.getMaxSlots() : 0;
        for (int i = 0; i < max; i++) {
            final int slot = i;
            final SyncMinionListPacket.Entry entry = i < data.getEntries()
                .size() ? data.getEntries()
                    .get(i) : null;
            int rowY = guiTop + 24 + i * ROW_HEIGHT;
            NeorismButton summon = new NeorismButton(
                guiLeft + WIDTH - 150,
                rowY,
                46,
                16,
                StatCollector.translateToLocal("gui.neorism.minion.summon")).setOnClick(new Runnable() {

                    @Override
                    public void run() {
                        PacketHandler.sendToServer(new ManageMinionPacket(slot, ManageMinionPacket.ACTION_SUMMON));
                    }
                });
            summon.enabled = entry != null && entry.hasData && !entry.active;
            buttons.add(summon);

            NeorismButton recall = new NeorismButton(
                guiLeft + WIDTH - 101,
                rowY,
                46,
                16,
                StatCollector.translateToLocal("gui.neorism.minion.recall")).setOnClick(new Runnable() {

                    @Override
                    public void run() {
                        PacketHandler.sendToServer(new ManageMinionPacket(slot, ManageMinionPacket.ACTION_RECALL));
                    }
                });
            recall.enabled = entry != null && entry.active;
            buttons.add(recall);

            NeorismButton free = new NeorismButton(
                guiLeft + WIDTH - 52,
                rowY,
                46,
                16,
                StatCollector.translateToLocal("gui.neorism.minion.free")).setOnClick(new Runnable() {

                    @Override
                    public void run() {
                        PacketHandler.sendToServer(new ManageMinionPacket(slot, ManageMinionPacket.ACTION_FREE));
                    }
                });
            free.enabled = entry != null && entry.hasData;
            buttons.add(free);
        }
        int rows = Math.max(1, max);
        btnClose = new NeorismButton(
            guiLeft + WIDTH / 2 - 30,
            guiTop + 24 + rows * ROW_HEIGHT + 2,
            60,
            18,
            StatCollector.translateToLocal("gui.done")).setOnClick(new Runnable() {

                @Override
                public void run() {
                    mc.displayGuiScreen(null);
                }
            });
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        applyPendingData();
        drawDefaultBackground();
        int rows = data != null ? Math.max(1, data.getMaxSlots()) : Math.max(1, 5);
        int height = 46 + rows * ROW_HEIGHT;
        drawRect(guiLeft - 4, guiTop - 4, guiLeft + WIDTH + 4, guiTop + height, 0xC0101010);
        drawRect(guiLeft - 4, guiTop - 4, guiLeft + WIDTH + 4, guiTop, 0xFF404040);

        String title = StatCollector.translateToLocal("gui.neorism.minion.management");
        fontRendererObj.drawStringWithShadow(title, guiLeft + 4, guiTop + 6, 0xFFFFFF);

        if (data == null) {
            fontRendererObj.drawString(
                StatCollector.translateToLocal("gui.neorism.minion.loading"),
                guiLeft + 6,
                guiTop + 28,
                0xA0A0A0);
        } else if (data.getMaxSlots() <= 0) {
            fontRendererObj.drawString(
                StatCollector.translateToLocal("gui.neorism.minion.no_slots"),
                guiLeft + 6,
                guiTop + 28,
                0xA0A0A0);
        } else {
            for (int i = 0; i < data.getMaxSlots() && i < data.getEntries()
                .size(); i++) {
                SyncMinionListPacket.Entry e = data.getEntries()
                    .get(i);
                int rowY = guiTop + 24 + i * ROW_HEIGHT;
                String name;
                String status;
                if (e.hasData) {
                    name = EnumChatFormatting.WHITE + (e.name != null && !e.name.isEmpty() ? e.name
                        : StatCollector.translateToLocal("gui.neorism.minion.default_name"));
                    status = EnumChatFormatting.GRAY + StatCollector.translateToLocal("gui.neorism.minion.level_short")
                        + e.level
                        + " "
                        + MathHelper.ceiling_float_int(e.health)
                        + "/"
                        + MathHelper.ceiling_float_int(e.maxHealth)
                        + " "
                        + getStateText(e);
                } else {
                    name = EnumChatFormatting.DARK_GRAY
                        + StatCollector.translateToLocal("gui.neorism.minion.empty_slot");
                    status = EnumChatFormatting.DARK_GRAY
                        + StatCollector.translateToLocal("gui.neorism.minion.use_binding");
                }
                fontRendererObj.drawString(name, guiLeft + 4, rowY, 0xFFFFFF);
                fontRendererObj.drawString(status, guiLeft + 4, rowY + 9, 0xA0A0A0);
            }
        }

        for (NeorismButton b : buttons) b.render(mc, mouseX, mouseY);
        if (btnClose != null) btnClose.render(mc, mouseX, mouseY);
    }

    private static String getStateText(SyncMinionListPacket.Entry e) {
        if (e.active) return EnumChatFormatting.GREEN + StatCollector.translateToLocal("gui.neorism.minion.active");
        if (e.recovery > 0) return EnumChatFormatting.RED
            + StatCollector.translateToLocalFormatted("gui.neorism.minion.recovering", e.recovery);
        return EnumChatFormatting.YELLOW + StatCollector.translateToLocal("gui.neorism.minion.afk");
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        for (NeorismButton b : buttons) {
            if (b.mouseClicked(mc, mouseX, mouseY, button)) return;
        }
        if (btnClose != null && btnClose.mouseClicked(mc, mouseX, mouseY, button)) return;
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int button) {
        for (NeorismButton b : buttons) b.mouseReleased(mouseX, mouseY, button);
        if (btnClose != null) btnClose.mouseReleased(mouseX, mouseY, button);
        super.mouseMovedOrUp(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
}
