package com.marrybye.neorism.client.gui;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Keyboard;

import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.AppearanceUpdatePacket;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Vampire Player Appearance Customization Screen.
 * Faithful 1.7.10 backport of TeamLapen's VampirePlayerAppearanceScreen.
 * Configures fangs (0-6), eyes (0-18), glowing eyes toggle, and wings toggle & style.
 */
@SideOnly(Side.CLIENT)
public class VampirePlayerAppearanceScreen extends GuiScreen {

    private final EntityPlayer player;
    private final GuiScreen parentScreen;
    private final FactionPlayerHandler fph;

    private int fangType;
    private int eyeType;
    private boolean glowingEyes;
    private boolean wings;
    private int wingsType;

    private NeorismButton fangButton;
    private NeorismButton eyeButton;
    private NeorismButton glowingButton;
    private NeorismButton wingsButton;
    private NeorismButton wingsStyleButton;
    private NeorismButton doneButton;

    private static final String[] WING_STYLE_KEYS = { "gui.neorism.appearance.wings_style.default",
        "gui.neorism.appearance.wings_style.castle_contest", "gui.neorism.appearance.wings_style.developer" };

    public VampirePlayerAppearanceScreen(EntityPlayer player, GuiScreen parentScreen) {
        this.player = player;
        this.parentScreen = parentScreen;
        this.fph = FactionPlayerHandler.get(player);
        if (fph != null) {
            this.fangType = fph.getFangType();
            this.eyeType = fph.getEyeType();
            this.glowingEyes = fph.hasGlowingEyes();
            this.wings = fph.hasWings();
            this.wingsType = fph.getWingsType();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        super.initGui();

        int centerX = width / 2;
        int centerY = height / 2;

        // Fang Selection Button
        fangButton = new NeorismButton(centerX + 10, centerY - 60, 140, 20, getFangText()).setOnClick(new Runnable() {

            @Override
            public void run() {
                fangType = (fangType + 1) % 7;
                if (fph != null) fph.setFangType(fangType);
                fangButton.setLabel(getFangText());
            }
        });

        // Eye Selection Button
        eyeButton = new NeorismButton(centerX + 10, centerY - 35, 140, 20, getEyeText()).setOnClick(new Runnable() {

            @Override
            public void run() {
                eyeType = (eyeType + 1) % 19;
                if (fph != null) fph.setEyeType(eyeType);
                eyeButton.setLabel(getEyeText());
            }
        });

        // Glowing Eyes Button
        glowingButton = new NeorismButton(centerX + 10, centerY - 10, 140, 20, getGlowingText())
            .setOnClick(new Runnable() {

                @Override
                public void run() {
                    glowingEyes = !glowingEyes;
                    if (fph != null) fph.setGlowingEyes(glowingEyes);
                    glowingButton.setLabel(getGlowingText());
                }
            });

        // Wings Toggle Button
        wingsButton = new NeorismButton(centerX + 10, centerY + 15, 140, 20, getWingsText()).setOnClick(new Runnable() {

            @Override
            public void run() {
                wings = !wings;
                if (fph != null) fph.setWings(wings);
                wingsButton.setLabel(getWingsText());
            }
        });

        // Wings Style Button
        wingsStyleButton = new NeorismButton(centerX + 10, centerY + 40, 140, 20, getWingsStyleText())
            .setOnClick(new Runnable() {

                @Override
                public void run() {
                    wingsType = (wingsType + 1) % WING_STYLE_KEYS.length;
                    if (fph != null) fph.setWingsType(wingsType);
                    wingsStyleButton.setLabel(getWingsStyleText());
                }
            });

        // Done / Save Button
        doneButton = new NeorismButton(centerX - 60, centerY + 75, 120, 20, StatCollector.translateToLocal("gui.done"))
            .setOnClick(new Runnable() {

                @Override
                public void run() {
                    saveAndClose();
                }
            });
    }

    private String getFangText() {
        return StatCollector.translateToLocalFormatted("gui.neorism.appearance.fangs", fangType);
    }

    private String getEyeText() {
        return StatCollector.translateToLocalFormatted("gui.neorism.appearance.eyes", eyeType);
    }

    private String getGlowingText() {
        return StatCollector.translateToLocalFormatted(
            "gui.neorism.appearance.glowing_eyes",
            (glowingEyes ? EnumChatFormatting.GREEN : EnumChatFormatting.RED) + StatCollector
                .translateToLocal(glowingEyes ? "gui.neorism.appearance.on" : "gui.neorism.appearance.off"));
    }

    private String getWingsText() {
        return StatCollector.translateToLocalFormatted(
            "gui.neorism.appearance.wings",
            (wings ? EnumChatFormatting.GREEN : EnumChatFormatting.RED)
                + StatCollector.translateToLocal(wings ? "gui.neorism.appearance.on" : "gui.neorism.appearance.off"));
    }

    private String getWingsStyleText() {
        int idx = Math.max(0, Math.min(WING_STYLE_KEYS.length - 1, wingsType));
        return StatCollector.translateToLocalFormatted(
            "gui.neorism.appearance.wings_style",
            StatCollector.translateToLocal(WING_STYLE_KEYS[idx]));
    }

    private void saveAndClose() {
        if (fph != null) {
            fph.setFangType(fangType);
            fph.setEyeType(eyeType);
            fph.setGlowingEyes(glowingEyes);
            fph.setWings(wings);
            fph.setWingsType(wingsType);
        }
        PacketHandler.sendToServer(new AppearanceUpdatePacket(fangType, eyeType, glowingEyes, wings, wingsType));
        FactionMenuScreen.goBack(parentScreen);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        int centerX = width / 2;
        int centerY = height / 2;

        // Title
        String title = StatCollector.translateToLocal("gui.neorism.appearance.title");
        drawCenteredString(
            fontRendererObj,
            EnumChatFormatting.GOLD + EnumChatFormatting.BOLD.toString() + title,
            centerX,
            centerY - 85,
            0xFFFFFF);

        // 3D Player Model on Left
        int modelX = centerX - 80;
        int modelY = centerY + 55;
        GuiInventory
            .func_147046_a(modelX, modelY, 45, (float) (modelX) - mouseX, (float) (modelY - 70) - mouseY, player);

        fangButton.render(mc, mouseX, mouseY);
        eyeButton.render(mc, mouseX, mouseY);
        glowingButton.render(mc, mouseX, mouseY);
        wingsButton.render(mc, mouseX, mouseY);
        wingsStyleButton.render(mc, mouseX, mouseY);
        doneButton.render(mc, mouseX, mouseY);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (fangButton.mouseClicked(mc, mouseX, mouseY, button) || eyeButton.mouseClicked(mc, mouseX, mouseY, button)
            || glowingButton.mouseClicked(mc, mouseX, mouseY, button)
            || wingsButton.mouseClicked(mc, mouseX, mouseY, button)
            || wingsStyleButton.mouseClicked(mc, mouseX, mouseY, button)
            || doneButton.mouseClicked(mc, mouseX, mouseY, button)) {
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int button) {
        fangButton.mouseReleased(mouseX, mouseY, button);
        eyeButton.mouseReleased(mouseX, mouseY, button);
        glowingButton.mouseReleased(mouseX, mouseY, button);
        wingsButton.mouseReleased(mouseX, mouseY, button);
        wingsStyleButton.mouseReleased(mouseX, mouseY, button);
        doneButton.mouseReleased(mouseX, mouseY, button);
        super.mouseMovedOrUp(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            saveAndClose();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
}
