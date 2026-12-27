package com.marrybye.neorism.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.client.gui.radial.SelectActionRadialScreen;
import com.marrybye.neorism.client.gui.skills.SkillsScreen;
import com.marrybye.neorism.client.input.KeyBindings;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.inventory.ContainerFactionMenu;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.OpenFactionMenuPacket;
import com.marrybye.neorism.common.util.Helper;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Full Faction Dashboard & Character Sheet (opened with [P]).
 * 100% faithful backport of TeamLapen's FactionMenuScreen.
 * Features:
 * - 3D player avatar rendering
 * - Level and Altar of Inspiration level progress bar
 * - 3 Canonical Accessory Refinement slots (Amulet, Ring, Obi Belt)
 * - Skills tree launcher button
 * - Appearance customization launcher button
 * - Action Rose configuration button
 * - Right panel: Faction objectives, lord rank, and stats
 */
@SideOnly(Side.CLIENT)
public class FactionMenuScreen extends GuiContainer {

    public static final int MENU_WIDTH = 234;
    public static final int MENU_HEIGHT = 205;

    private static final ResourceLocation BACKGROUND_REFINEMENTS = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/container/faction_menu_refinements.png");
    private static final ResourceLocation SKILLS_ICON = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/widget/skills.png");
    private static final ResourceLocation SKILLS_ICON_HOVERED = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/widget/skills_highlighted.png");
    private static final ResourceLocation APPEARANCE_ICON = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/widget/appearance.png");
    private static final ResourceLocation APPEARANCE_ICON_HOVERED = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/widget/appearance_highlighted.png");
    private static final ResourceLocation SETTINGS_ICON = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/widget/settings.png");
    private static final ResourceLocation SETTINGS_ICON_HOVERED = new ResourceLocation(
        Neorism.MODID,
        "textures/gui/sprites/widget/settings_highlighted.png");

    private static final String[] SLOT_NAMES = { "gui.neorism.faction_menu.slot_amulet",
        "gui.neorism.faction_menu.slot_ring", "gui.neorism.faction_menu.slot_obi_belt" };

    private final EntityPlayer player;
    private final FactionPlayerHandler factionPlayer;

    private NeorismButton btnSkills;
    private NeorismButton btnAppearance;
    private NeorismButton btnSettings;

    public FactionMenuScreen(EntityPlayer player) {
        super(new ContainerFactionMenu(player));
        this.player = player;
        this.factionPlayer = FactionPlayerHandler.get(player);
        this.xSize = MENU_WIDTH;
        this.ySize = MENU_HEIGHT;
    }

    /** The menu has slots, so the server has to open it. */
    public static void open() {
        PacketHandler.sendToServer(new OpenFactionMenuPacket());
    }

    /** From a screen that was opened out of another one. */
    public static void goBack(GuiScreen previous) {
        Minecraft mc = Minecraft.getMinecraft();
        if (previous instanceof FactionMenuScreen) {
            mc.displayGuiScreen(null);
            open();
        } else {
            mc.displayGuiScreen(previous);
        }
    }

    /** The server closes the slots before another screen covers them. */
    private void leaveTo(GuiScreen screen) {
        Minecraft client = this.mc;
        client.thePlayer.closeScreen();
        client.displayGuiScreen(screen);
    }

    @Override
    public void initGui() {
        super.initGui();

        // 1. Skills button (20x20 at guiLeft + 7, guiTop + 90)
        btnSkills = NeorismButton.iconButton(guiLeft + 7, guiTop + 90, 20, 20, SKILLS_ICON, SKILLS_ICON_HOVERED)
            .setOnClick(new Runnable() {

                @Override
                public void run() {
                    leaveTo(new SkillsScreen(player, FactionMenuScreen.this));
                }
            });

        // 2. Appearance button (only for vampires)
        if (Helper.isVampire(player)) {
            btnAppearance = NeorismButton
                .iconButton(guiLeft + 29, guiTop + 90, 20, 20, APPEARANCE_ICON, APPEARANCE_ICON_HOVERED)
                .setOnClick(new Runnable() {

                    @Override
                    public void run() {
                        leaveTo(new VampirePlayerAppearanceScreen(player, FactionMenuScreen.this));
                    }
                });
        } else {
            btnAppearance = null;
        }

        // 3. Action radial configuration button (20x20 at guiLeft + 7, guiTop + 115)
        btnSettings = NeorismButton.iconButton(guiLeft + 7, guiTop + 115, 20, 20, SETTINGS_ICON, SETTINGS_ICON_HOVERED)
            .setOnClick(new Runnable() {

                @Override
                public void run() {
                    leaveTo(null);
                    SelectActionRadialScreen.show(null, true);
                }
            });
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        // 1. Draw Menu Background (with refinement accessory slots)
        mc.getTextureManager()
            .bindTexture(BACKGROUND_REFINEMENTS);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
        func_146110_a(guiLeft, guiTop, 0, 0, MENU_WIDTH, MENU_HEIGHT, 256, 256);

        // 2. Draw 3D Player Avatar
        int modelX = guiLeft + 31;
        int modelY = guiTop + 72;
        GuiInventory
            .func_147046_a(modelX, modelY, 28, (float) (modelX) - mouseX, (float) (modelY - 45) - mouseY, player);

        // 3. Draw Level Label under Player Avatar (canonical FactionMenuScreen.extractLabels: centered at x=31, y=80)
        String factionName = factionPlayer != null ? StatCollector.translateToLocal(
            factionPlayer.getCurrentFaction()
                .getTranslationKey())
            : StatCollector.translateToLocal("gui.neorism.faction_menu.neutral");
        int curLevel = factionPlayer != null ? factionPlayer.getCurrentLevel() : 0;
        int maxLevel = 14;

        String lvlWord = StatCollector.translateToLocal("text.vampirism.level");
        String shortLvl = StatCollector.translateToLocal("text.neorism.short_level");
        if (fontRendererObj.getStringWidth(lvlWord + " " + curLevel) > 42) {
            lvlWord = shortLvl;
        }
        String levelText = lvlWord + " " + curLevel;
        int lvlW = fontRendererObj.getStringWidth(levelText);
        if (lvlW > 44) {
            levelText = shortLvl + " " + curLevel;
            lvlW = fontRendererObj.getStringWidth(levelText);
        }
        int lvlX = guiLeft + 31 - lvlW / 2;
        if (lvlX < guiLeft + 8) lvlX = guiLeft + 8;
        if (lvlX + lvlW > guiLeft + 54) lvlX = guiLeft + 54 - lvlW;
        int lvlColor = Helper.isVampire(player) ? 0xC02030 : (Helper.isHunter(player) ? 0x3060D0 : 0x404040);
        fontRendererObj.drawString(levelText, lvlX, guiTop + 80, lvlColor);

        // Progress bar inside bottom of avatar box (width 46, height 2 at guiLeft + 8, guiTop + 75)
        int barX = guiLeft + 8;
        int barY = guiTop + 75;
        int barW = 46;
        int barH = 2;
        drawRect(barX, barY, barX + barW, barY + barH, 0xFF333333);
        int fillW = (int) (barW * Math.min(1.0f, (float) curLevel / (float) maxLevel));
        if (fillW > 0) {
            int barColor = Helper.isVampire(player) ? 0xFFA01020 : (Helper.isHunter(player) ? 0xFF2060C0 : 0xFF20A030);
            drawRect(barX, barY, barX + fillW, barY + barH, barColor);
        }

        // 5. Draw Right Panel: Faction Status & Objectives (strictly bounded within x=86..218, width=132, y=10..98)
        int rightX = guiLeft + 86;
        int rightY = guiTop + 10;
        int maxRightW = 132;
        int maxRightY = guiTop + 96;

        String headerText = EnumChatFormatting.DARK_RED + EnumChatFormatting.BOLD.toString()
            + fontRendererObj.trimStringToWidth(factionName + " (" + curLevel + "/" + maxLevel + ")", maxRightW);
        fontRendererObj.drawString(headerText, rightX, rightY, 0x440000);

        int lineY = rightY + 13;
        int lordLvl = factionPlayer != null ? factionPlayer.getLordLevel() : 0;
        String rankValue = lordLvl > 0
            ? StatCollector.translateToLocalFormatted("gui.neorism.faction_menu.rank_value", lordLvl)
            : StatCollector.translateToLocal("gui.neorism.faction_menu.none");
        lineY = drawBoundedLine(
            EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.lord_rank")
                + ": "
                + EnumChatFormatting.BLACK
                + rankValue,
            rightX,
            lineY,
            maxRightW,
            maxRightY,
            0x222222);

        if (Helper.isVampire(player)) {
            com.marrybye.neorism.common.vampire.VampirePlayer vp = com.marrybye.neorism.common.vampire.VampirePlayer
                .get(player);
            int blood = vp != null ? vp.getBloodStats()
                .getBloodLevel() : 0;
            int maxBlood = vp != null ? vp.getBloodStats()
                .getMaxBlood() : 20;
            lineY = drawBoundedLine(
                EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocalFormatted(
                    "gui.neorism.faction_menu.blood",
                    EnumChatFormatting.RED + String.valueOf(blood) + "/" + maxBlood),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x222222);

            String nextAltarKey = curLevel < 4 ? "gui.neorism.faction_menu.altar_inspiration"
                : (curLevel < 14 ? "gui.neorism.faction_menu.altar_infusion" : "gui.neorism.faction_menu.max_level");
            lineY = drawBoundedLine(
                EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.next")
                    + ": "
                    + EnumChatFormatting.DARK_PURPLE
                    + StatCollector.translateToLocal(nextAltarKey),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x222222);
            lineY += 3;

            lineY = drawBoundedLine(
                EnumChatFormatting.GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.vampire_line_bite"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x555555);
            lineY = drawBoundedLine(
                EnumChatFormatting.GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.vampire_line_sun"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x555555);
            lineY = drawBoundedLine(
                EnumChatFormatting.GRAY
                    + StatCollector.translateToLocal("gui.neorism.faction_menu.vampire_line_infuse"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x555555);
        } else if (Helper.isHunter(player)) {
            String nextTierKey = curLevel < 4 ? "gui.neorism.faction_menu.basic_hunter"
                : (curLevel < 14 ? "gui.neorism.faction_menu.hunter_table" : "gui.neorism.faction_menu.max_level");
            lineY = drawBoundedLine(
                EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.next")
                    + ": "
                    + EnumChatFormatting.BLUE
                    + StatCollector.translateToLocal(nextTierKey),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x222222);
            lineY += 3;

            lineY = drawBoundedLine(
                EnumChatFormatting.GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.hunter_line_slay"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x555555);
            lineY = drawBoundedLine(
                EnumChatFormatting.GRAY
                    + StatCollector.translateToLocal("gui.neorism.faction_menu.hunter_line_research"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x555555);
            lineY = drawBoundedLine(
                EnumChatFormatting.GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.hunter_line_craft"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x555555);
        } else {
            lineY = drawBoundedLine(
                EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.faction")
                    + ": "
                    + EnumChatFormatting.DARK_GREEN
                    + StatCollector.translateToLocal("gui.neorism.faction_menu.neutral"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x222222);
            lineY += 3;
            lineY = drawBoundedLine(
                EnumChatFormatting.GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.neutral_line_bite"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x555555);
            lineY = drawBoundedLine(
                EnumChatFormatting.GRAY + StatCollector.translateToLocal("gui.neorism.faction_menu.neutral_line_train"),
                rightX,
                lineY,
                maxRightW,
                maxRightY,
                0x555555);
        }

        // 6. Draw Buttons
        btnSkills.render(mc, mouseX, mouseY);
        if (btnAppearance != null) btnAppearance.render(mc, mouseX, mouseY);
        btnSettings.render(mc, mouseX, mouseY);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (player.inventory.getItemStack() != null) return;

        // 7. Draw Tooltips
        if (btnSkills.isHovered(mouseX, mouseY)) {
            drawCreativeTabHoveringText(
                StatCollector.translateToLocal("gui.neorism.faction_menu.skill_tooltip"),
                mouseX,
                mouseY);
        } else if (btnAppearance != null && btnAppearance.isHovered(mouseX, mouseY)) {
            drawCreativeTabHoveringText(
                StatCollector.translateToLocal("gui.factionapi.faction_menu.appearance_menu"),
                mouseX,
                mouseY);
        } else if (btnSettings.isHovered(mouseX, mouseY)) {
            drawCreativeTabHoveringText(
                StatCollector.translateToLocal("gui.neorism.faction_menu.edit_actions_tooltip"),
                mouseX,
                mouseY);
        }

        // 8. Names of the empty accessory slots
        for (int slot = 0; slot < ContainerFactionMenu.REFINEMENTS; slot++) {
            int slotX = guiLeft + ContainerFactionMenu.REFINEMENT_X;
            int slotY = guiTop + ContainerFactionMenu.REFINEMENT_Y + slot * 18;
            if (mouseX < slotX || mouseX >= slotX + 16 || mouseY < slotY || mouseY >= slotY + 16) continue;
            if (!inventorySlots.getSlot(slot)
                .getHasStack())
                drawCreativeTabHoveringText(StatCollector.translateToLocal(SLOT_NAMES[slot]), mouseX, mouseY);
        }
    }

    private int drawBoundedLine(String text, int x, int y, int maxWidth, int maxY, int color) {
        if (y + 9 > maxY) return y;
        String clipped = fontRendererObj.trimStringToWidth(text, maxWidth);
        fontRendererObj.drawString(clipped, x, y, color);
        return y + 11;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (btnSkills.mouseClicked(mc, mouseX, mouseY, button)
            || (btnAppearance != null && btnAppearance.mouseClicked(mc, mouseX, mouseY, button))
            || btnSettings.mouseClicked(mc, mouseX, mouseY, button)) {
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int button) {
        btnSkills.mouseReleased(mouseX, mouseY, button);
        if (btnAppearance != null) btnAppearance.mouseReleased(mouseX, mouseY, button);
        btnSettings.mouseReleased(mouseX, mouseY, button);
        super.mouseMovedOrUp(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE
            || (KeyBindings.keyFactionMenu != null && keyCode == KeyBindings.keyFactionMenu.getKeyCode())) {
            mc.thePlayer.closeScreen();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
}
