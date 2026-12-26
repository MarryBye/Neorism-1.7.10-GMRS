package com.marrybye.neorism.client.gui;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.IChatComponent;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.DownedChoicePacket;
import com.marrybye.neorism.common.vampire.VampirePlayer;

/** DBNOScreen of the original: a downed vampire gives up or waits until they can resurrect. */
public class GuiDowned extends GuiScreen {

    private static final int GIVE_UP = 0;
    private static final int RESURRECT = 1;

    private final IChatComponent cause;
    private int ticks;
    private GuiButton giveUp;
    private GuiButton resurrect;

    public GuiDowned(IChatComponent cause) {
        this.cause = cause;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        ticks = 0;
        buttonList.clear();
        giveUp = new GuiButton(GIVE_UP, width / 2 - 100, height / 4 + 72, I18n.format("gui.neorism.dbno.die"));
        resurrect = new GuiButton(RESURRECT, width / 2 - 100, height / 4 + 96, "");
        giveUp.enabled = false;
        buttonList.add(giveUp);
        buttonList.add(resurrect);
        updateResurrect();
    }

    private void updateResurrect() {
        VampirePlayer vampire = VampirePlayer.get(mc.thePlayer);
        int timer = vampire == null ? 0 : vampire.getDownedTimer();
        resurrect.enabled = timer == 0;
        String text = I18n.format("gui.neorism.dbno.resurrect");
        resurrect.displayString = timer > 0 ? text + " (" + (timer + 19) / 20 + ")" : text;
    }

    @Override
    public void updateScreen() {
        if (++ticks == 20) giveUp.enabled = true;
        updateResurrect();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        PacketHandler.sendToServer(new DownedChoicePacket(button.id == RESURRECT));
        button.enabled = false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {}

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawGradientRect(0, 0, width, height, 0x60500000, 0xA0803030);
        GL11.glPushMatrix();
        GL11.glScalef(2.0F, 2.0F, 2.0F);
        drawCenteredString(fontRendererObj, I18n.format("gui.neorism.dbno.title"), width / 4, 30, 0xFFFFFF);
        GL11.glPopMatrix();
        if (cause != null) drawCenteredString(fontRendererObj, cause.getFormattedText(), width / 2, 85, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
