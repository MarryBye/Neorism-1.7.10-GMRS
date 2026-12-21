package com.marrybye.neorism.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.GL11;

import com.marrybye.neorism.common.entity.minion.ContainerMinion;
import com.marrybye.neorism.common.entity.minion.EntityMinionBase;
import com.marrybye.neorism.common.entity.minion.tasks.CollectResourcesTask;
import com.marrybye.neorism.common.entity.minion.tasks.ModMinionTasks;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.SelectMinionTaskPacket;
import com.marrybye.neorism.common.network.packets.ToggleMinionTaskLockPacket;
import com.marrybye.neorism.common.network.packets.UpgradeMinionStatPacket;

import de.teamlapen.faction.api.factions.lord.ILordPlayer;
import de.teamlapen.faction.api.world.entities.minion.IMinionTask;

public class GuiMinion extends GuiContainer {

    private static final ResourceLocation BACKGROUND = new ResourceLocation(
        "neorism",
        "textures/gui/container/minion/inventory.png");
    private static final ResourceLocation LOCKED_SPRITE = new ResourceLocation(
        "neorism",
        "textures/gui/sprites/container/minion_inventory/locked.png");

    private final EntityMinionBase minion;
    private final ContainerMinion minionContainer;
    private NeorismButton taskButton;
    private NeorismButton lockButton;
    private final List<NeorismButton> statButtons = new ArrayList<NeorismButton>();
    private final List<IMinionTask> availableTasks = new ArrayList<IMinionTask>();

    public GuiMinion(InventoryPlayer playerInv, EntityMinionBase minion) {
        super(new ContainerMinion(playerInv, minion));
        this.minion = minion;
        this.minionContainer = (ContainerMinion) this.inventorySlots;
        this.xSize = 214;
        this.ySize = 185;
        refreshAvailableTasks();
    }

    private void refreshAvailableTasks() {
        availableTasks.clear();
        ILordPlayer lord = minion.getLord();
        if (lord == null && mc != null && mc.thePlayer != null) {
            lord = FactionPlayerHandler.get(mc.thePlayer);
        }
        for (IMinionTask task : ModMinionTasks.getAllTasks()
            .values()) {
            if (task == null || !task.isAvailable(lord)) continue;
            if (task instanceof CollectResourcesTask && !((CollectResourcesTask) task).getFaction()
                .equals(minion.getFaction())) {
                continue;
            }
            availableTasks.add(task);
        }
    }

    private IMinionTask getSyncedCurrentTask() {
        return ModMinionTasks.getTask(minion.getCurrentTaskId());
    }

    @SuppressWarnings("unchecked")
    @Override
    public void initGui() {
        super.initGui();
        refreshAvailableTasks();

        String currentTaskName = "Task";
        IMinionTask syncedTask = getSyncedCurrentTask();
        if (syncedTask != null) {
            currentTaskName = syncedTask.getName()
                .getFormattedText();
        }

        // Task switch button
        this.taskButton = new NeorismButton(this.guiLeft + 118, this.guiTop + 22, 88, 20, currentTaskName)
            .setOnClick(new Runnable() {

                @Override
                public void run() {
                    if (availableTasks.isEmpty()) return;
                    IMinionTask current = getSyncedCurrentTask();
                    int currentIndex = current != null ? availableTasks.indexOf(current) : -1;
                    int nextIndex = (currentIndex + 1) % availableTasks.size();
                    IMinionTask nextTask = availableTasks.get(nextIndex);
                    taskButton.setLabel(
                        nextTask.getName()
                            .getFormattedText());
                    PacketHandler.sendToServer(new SelectMinionTaskPacket(minion.getEntityId(), nextTask.getId()));
                }
            });

        // Lock button
        String lockLabel = minion.isTaskLocked() ? "[X]" : "[O]";
        this.lockButton = new NeorismButton(this.guiLeft + 98, this.guiTop + 22, 18, 20, lockLabel)
            .setOnClick(new Runnable() {

                @Override
                public void run() {
                    boolean newLock = !minion.isTaskLocked();
                    lockButton.setLabel(newLock ? "[X]" : "[O]");
                    PacketHandler.sendToServer(new ToggleMinionTaskLockPacket(minion.getEntityId()));
                }
            });

        // Stat allocation buttons (spend minion level points)
        statButtons.clear();
        final String[] stats = { "health", "damage", "speed", "inventory" };
        final String[] labelKeys = { "gui.neorism.minion.stat.health", "gui.neorism.minion.stat.damage",
            "gui.neorism.minion.stat.speed", "gui.neorism.minion.stat.inventory" };
        for (int i = 0; i < stats.length; i++) {
            final String stat = stats[i];
            NeorismButton statButton = new NeorismButton(
                this.guiLeft + 118 + (i % 2) * 44,
                this.guiTop + 62 + (i / 2) * 20,
                42,
                18,
                StatCollector.translateToLocal(labelKeys[i])).setOnClick(new Runnable() {

                    @Override
                    public void run() {
                        PacketHandler.sendToServer(new UpgradeMinionStatPacket(minion.getEntityId(), stat));
                    }
                });
            statButtons.add(statButton);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (taskButton != null && taskButton.mouseClicked(mc, mouseX, mouseY, button)) {
            return;
        }
        if (lockButton != null && lockButton.mouseClicked(mc, mouseX, mouseY, button)) {
            return;
        }
        for (NeorismButton statButton : statButtons) {
            if (statButton.mouseClicked(mc, mouseX, mouseY, button)) {
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int button) {
        if (taskButton != null) taskButton.mouseReleased(mouseX, mouseY, button);
        if (lockButton != null) lockButton.mouseReleased(mouseX, mouseY, button);
        for (NeorismButton statButton : statButtons) {
            statButton.mouseReleased(mouseX, mouseY, button);
        }
        super.mouseMovedOrUp(mouseX, mouseY, button);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = minion.getCustomNameTag();
        if (title == null || title.isEmpty()) {
            title = minion.getCommandSenderName();
        }
        this.fontRendererObj.drawString(title, 5, 6, 0x404040);

        String taskLabel = StatCollector.translateToLocal("gui.factionapi.minion.active_task");
        if (taskLabel.startsWith("gui.")) taskLabel = "Active Task:";
        this.fontRendererObj.drawString(taskLabel, 118, 11, 0x404040);

        int points = minion.getRemainingSkillPoints();
        String pointsText = StatCollector.translateToLocal("gui.neorism.minion.points") + ": " + points;
        this.fontRendererObj.drawString(pointsText, 118, 50, points > 0 ? 0x228822 : 0x555555);

        // Draw buttons in the foreground layer so item tooltips stay on top of them.
        GL11.glPushMatrix();
        GL11.glTranslatef(-this.guiLeft, -this.guiTop, 0.0F);
        if (taskButton != null) {
            IMinionTask syncedTask = getSyncedCurrentTask();
            if (syncedTask != null) {
                taskButton.setLabel(
                    syncedTask.getName()
                        .getFormattedText());
            }
            taskButton.enabled = !availableTasks.isEmpty();
            taskButton.render(mc, mouseX, mouseY);
        }
        if (lockButton != null) {
            lockButton.setLabel(minion.isTaskLocked() ? "[X]" : "[O]");
            lockButton.render(mc, mouseX, mouseY);
        }
        boolean canSpend = points > 0;
        for (NeorismButton statButton : statButtons) {
            statButton.enabled = canSpend;
            statButton.render(mc, mouseX, mouseY);
        }
        GL11.glPopMatrix();
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        this.mc.getTextureManager()
            .bindTexture(BACKGROUND);
        this.drawTexturedModalRect(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize);

        // Draw locked overlay for locked extra slots
        GL11.glEnable(GL11.GL_BLEND);
        net.minecraft.client.renderer.OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        int extraSlots = minionContainer.getExtraSlots();
        for (int k = extraSlots; k < 15; k++) {
            int col = k / 3;
            int row = k % 3;
            int slotX = this.guiLeft + 27 + 18 * col;
            int slotY = this.guiTop + 42 + 18 * row;

            this.mc.getTextureManager()
                .bindTexture(LOCKED_SPRITE);
            net.minecraft.client.renderer.Tessellator tess = net.minecraft.client.renderer.Tessellator.instance;
            tess.startDrawingQuads();
            tess.addVertexWithUV(slotX + 1, slotY + 17, this.zLevel, 0.0D, 1.0D);
            tess.addVertexWithUV(slotX + 17, slotY + 17, this.zLevel, 1.0D, 1.0D);
            tess.addVertexWithUV(slotX + 17, slotY + 1, this.zLevel, 1.0D, 0.0D);
            tess.addVertexWithUV(slotX + 1, slotY + 1, this.zLevel, 0.0D, 0.0D);
            tess.draw();
        }
        GL11.glDisable(GL11.GL_BLEND);
    }
}
