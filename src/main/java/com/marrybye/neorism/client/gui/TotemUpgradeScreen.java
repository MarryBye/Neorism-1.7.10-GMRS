package com.marrybye.neorism.client.gui;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.common.faction.village.VillageUpgradeHelper;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.OpenTotemGuiPacket;
import com.marrybye.neorism.common.network.packets.UpgradeVillagePacket;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.retromcrenewed.common.ui.widget.UiBackground;
import com.marrybye.retromcrenewed.common.ui.widget.UiIcons;
import com.marrybye.retromcrenewed.common.ui.widget.UiMetricRow;
import com.marrybye.retromcrenewed.common.ui.widget.UiPanel;
import com.marrybye.retromcrenewed.common.ui.widget.UiText;
import com.marrybye.retromcrenewed.common.ui.widget.UiTextButton;
import com.marrybye.retromcrenewed.common.ui.widget.UiTheme;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * RetroMC Renewed-powered Village Totem Fortification & Upgrade screen.
 * Displays current village level (1..8), defender stats, and faction-specific upgrade costs.
 */
@SideOnly(Side.CLIENT)
public class TotemUpgradeScreen extends GuiScreen {

    private static volatile OpenTotemGuiPacket pendingPacket;

    public static void enqueuePacket(OpenTotemGuiPacket pkt) {
        pendingPacket = pkt;
    }

    public static void drainPendingOnClientThread() {
        OpenTotemGuiPacket pkt = pendingPacket;
        if (pkt == null) return;
        pendingPacket = null;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof TotemUpgradeScreen
            && ((TotemUpgradeScreen) mc.currentScreen).isSameTotem(pkt.getX(), pkt.getY(), pkt.getZ())) {
            ((TotemUpgradeScreen) mc.currentScreen).applyPacket(pkt);
        } else {
            mc.displayGuiScreen(new TotemUpgradeScreen(pkt));
        }
    }

    private int totemX;
    private int totemY;
    private int totemZ;
    private int controllingFactionId;
    private int villageLevel;
    private String villageName;

    private final UiBackground background = new UiBackground();
    private final UiPanel rootPanel = new UiPanel();
    private UiTextButton upgradeButton;
    private UiTextButton closeButton;

    public TotemUpgradeScreen(OpenTotemGuiPacket pkt) {
        applyPacket(pkt);
    }

    public void applyPacket(OpenTotemGuiPacket pkt) {
        if (pkt == null) return;
        this.totemX = pkt.getX();
        this.totemY = pkt.getY();
        this.totemZ = pkt.getZ();
        this.controllingFactionId = pkt.getControllingFactionId();
        this.villageLevel = VillageUpgradeHelper.clampLevel(pkt.getVillageLevel());
        this.villageName = pkt.getVillageName() != null ? pkt.getVillageName() : "Village";
        if (this.mc != null && this.width > 0 && this.height > 0) {
            rebuildUi();
        }
    }

    public boolean isSameTotem(int x, int y, int z) {
        return this.totemX == x && this.totemY == y && this.totemZ == z;
    }

    @Override
    public void initGui() {
        super.initGui();
        rebuildUi();
    }

    private void rebuildUi() {
        int panelW = Math.min(340, this.width - 16);
        int panelH = Math.min(252, this.height - 8);
        int panelX = (this.width - panelW) / 2;
        int panelY = (this.height - panelH) / 2;

        this.background.x = panelX;
        this.background.y = panelY;
        this.background.width = panelW;
        this.background.height = panelH;

        this.rootPanel.x = panelX;
        this.rootPanel.y = panelY;
        this.rootPanel.width = panelW;
        this.rootPanel.height = panelH;
        this.rootPanel.setFill(0x55000000)
            .setBorder(UiTheme.PANEL_BORDER)
            .setPadding(8);
        this.rootPanel.clearChildren();

        int cx = this.rootPanel.contentX();
        int cw = this.rootPanel.contentWidth();
        int cy = this.rootPanel.contentY();

        String factionName = getFactionDisplayName(this.controllingFactionId);
        UiText title = new UiText(I18n.format("gui.neorism.totem.title", this.villageName)).setColor(UiTheme.TEXT)
            .setShadow(true);
        title.x = cx;
        title.y = cy;
        title.width = cw;
        title.height = 11;
        this.rootPanel.add(title);
        cy += 12;

        UiText subtitle = new UiText(I18n.format("gui.neorism.totem.faction", factionName))
            .setColor(UiTheme.TEXT_MUTED);
        subtitle.x = cx;
        subtitle.y = cy;
        subtitle.width = cw;
        subtitle.height = 9;
        this.rootPanel.add(subtitle);
        cy += 12;

        // Level progress bar
        UiMetricRow levelBar = new UiMetricRow(I18n.format("gui.neorism.totem.level_label"))
            .setValue(this.villageLevel + " / " + VillageUpgradeHelper.MAX_LEVEL)
            .setFraction((double) this.villageLevel / (double) VillageUpgradeHelper.MAX_LEVEL)
            .setShowBar(true)
            .setHighIsBad(false);
        levelBar.x = cx;
        levelBar.y = cy;
        levelBar.width = cw;
        levelBar.height = 18;
        this.rootPanel.add(levelBar);
        cy += 21;

        // Current stats
        float waveSec = VillageUpgradeHelper.getWaveIntervalTicks(this.villageLevel) / 20.0F;
        int maxDef = VillageUpgradeHelper.getMaxAlive(this.villageLevel, Config.villageCaptureMaxAlivePerSide);
        int hpPct = Math.round((VillageUpgradeHelper.getHpMultiplier(this.villageLevel) - 1.0F) * 100.0F);
        int dmgPct = Math.round((VillageUpgradeHelper.getDamageMultiplier(this.villageLevel) - 1.0F) * 100.0F);

        UiText statsLine1 = new UiText(
            I18n.format(
                "gui.neorism.totem.stats_defenders",
                Integer.valueOf(maxDef),
                String.format("%.1f", Float.valueOf(waveSec)))).setColor(UiTheme.TEXT);
        statsLine1.x = cx;
        statsLine1.y = cy;
        statsLine1.width = cw;
        statsLine1.height = 10;
        this.rootPanel.add(statsLine1);
        cy += 10;

        UiText statsLine2 = new UiText(
            I18n.format("gui.neorism.totem.stats_strength", Integer.valueOf(hpPct), Integer.valueOf(dmgPct)))
                .setColor(UiTheme.TEXT_MUTED);
        statsLine2.x = cx;
        statsLine2.y = cy;
        statsLine2.width = cw;
        statsLine2.height = 10;
        this.rootPanel.add(statsLine2);
        cy += 13;

        UiText tierDesc = new UiText(getDefenderTierSummary(this.controllingFactionId, this.villageLevel))
            .setColor(UiTheme.TEXT_SELECTED)
            .setWrapWidth(cw);
        tierDesc.x = cx;
        tierDesc.y = cy;
        tierDesc.width = cw;
        tierDesc.height = Math.max(10, tierDesc.wrappedHeight());
        this.rootPanel.add(tierDesc);
        cy += tierDesc.height + 5;

        // Upgrade cost section
        boolean isMax = this.villageLevel >= VillageUpgradeHelper.MAX_LEVEL;
        boolean canAfford = !isMax && Minecraft.getMinecraft().thePlayer != null
            && VillageUpgradeHelper
                .canAffordUpgrade(Minecraft.getMinecraft().thePlayer, this.controllingFactionId, this.villageLevel);

        if (isMax) {
            UiText maxText = new UiText(I18n.format("gui.neorism.totem.max_level")).setColor(UiTheme.METRIC_OK)
                .setShadow(true);
            maxText.x = cx;
            maxText.y = cy;
            maxText.width = cw;
            maxText.height = 11;
            this.rootPanel.add(maxText);
        } else {
            UiText costHeader = new UiText(
                I18n.format("gui.neorism.totem.next_cost", Integer.valueOf(this.villageLevel + 1)))
                    .setColor(UiTheme.TEXT)
                    .setShadow(true);
            costHeader.x = cx;
            costHeader.y = cy;
            costHeader.width = cw;
            costHeader.height = 10;
            this.rootPanel.add(costHeader);
            cy += 12;

            List<ItemStack> cost = VillageUpgradeHelper.getUpgradeCost(this.controllingFactionId, this.villageLevel);
            for (ItemStack req : cost) {
                int have = Minecraft.getMinecraft().thePlayer != null
                    ? VillageUpgradeHelper.countMatchingItems(Minecraft.getMinecraft().thePlayer, req)
                    : 0;
                boolean enough = (Minecraft.getMinecraft().thePlayer != null
                    && Minecraft.getMinecraft().thePlayer.capabilities.isCreativeMode) || have >= req.stackSize;
                String line = " - " + req.getDisplayName() + ": " + have + " / " + req.stackSize;
                UiText row = new UiText(line).setColor(enough ? UiTheme.METRIC_OK : UiTheme.METRIC_CRIT);
                row.x = cx + 4;
                row.y = cy;
                row.width = cw - 4;
                row.height = 10;
                this.rootPanel.add(row);
                cy += 10;
            }
        }

        // Bottom buttons
        int btnH = 18;
        int btnY = panelY + panelH - 8 - btnH;
        int gap = 8;
        int btnW = (cw - gap) / 2;

        this.upgradeButton = new UiTextButton(
            isMax ? I18n.format("gui.neorism.totem.max_button") : I18n.format("gui.neorism.totem.upgrade_button"))
                .setIcon(UiIcons.STAR)
                .setOnPress(new Runnable() {

                    @Override
                    public void run() {
                        PacketHandler.sendToServer(
                            new UpgradeVillagePacket(
                                TotemUpgradeScreen.this.totemX,
                                TotemUpgradeScreen.this.totemY,
                                TotemUpgradeScreen.this.totemZ));
                    }
                });
        this.upgradeButton.x = cx;
        this.upgradeButton.y = btnY;
        this.upgradeButton.width = btnW;
        this.upgradeButton.height = btnH;
        this.upgradeButton.enabled = canAfford;
        this.rootPanel.add(this.upgradeButton);

        this.closeButton = new UiTextButton(I18n.format("gui.done")).setOnPress(new Runnable() {

            @Override
            public void run() {
                Minecraft.getMinecraft()
                    .displayGuiScreen(null);
            }
        });
        this.closeButton.x = cx + btnW + gap;
        this.closeButton.y = btnY;
        this.closeButton.width = cw - btnW - gap;
        this.closeButton.height = btnH;
        this.rootPanel.add(this.closeButton);
    }

    private String getFactionDisplayName(int factionId) {
        if (factionId == TileEntityTotem.FACTION_VAMPIRE) return I18n.format("faction.vampirism.vampire");
        if (factionId == TileEntityTotem.FACTION_HUNTER) return I18n.format("faction.vampirism.hunter");
        return I18n.format("faction.vampirism.neutral");
    }

    private String getDefenderTierSummary(int factionId, int level) {
        String key;
        if (factionId == TileEntityTotem.FACTION_VAMPIRE) {
            if (level <= 2) key = "gui.neorism.totem.tier.vampire.low";
            else if (level <= 5) key = "gui.neorism.totem.tier.vampire.mid";
            else key = "gui.neorism.totem.tier.vampire.high";
        } else if (factionId == TileEntityTotem.FACTION_HUNTER) {
            if (level <= 2) key = "gui.neorism.totem.tier.hunter.low";
            else if (level <= 5) key = "gui.neorism.totem.tier.hunter.mid";
            else key = "gui.neorism.totem.tier.hunter.high";
        } else {
            if (level <= 2) key = "gui.neorism.totem.tier.neutral.low";
            else if (level <= 5) key = "gui.neorism.totem.tier.neutral.mid";
            else key = "gui.neorism.totem.tier.neutral.high";
        }
        return I18n.format(key);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.background.render(mouseX, mouseY);
        this.rootPanel.render(mouseX, mouseY);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (this.rootPanel.mouseClicked(mouseX, mouseY, button)) {
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int state) {
        if (state >= 0) {
            this.rootPanel.mouseReleased(mouseX, mouseY, state);
        }
        super.mouseMovedOrUp(mouseX, mouseY, state);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
