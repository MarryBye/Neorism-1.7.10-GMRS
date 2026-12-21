package com.marrybye.neorism.client.gui.radial;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

import com.marrybye.neorism.api.action.IAction;
import com.marrybye.neorism.common.action.ActionHandler;
import com.marrybye.neorism.common.action.ActionRegistry;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.ToggleActionPacket;
import com.marrybye.neorism.common.skills.SkillHandler;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Dedicated radial screen for selecting and activating faction actions (Vampire / Hunter abilities).
 */
@SideOnly(Side.CLIENT)
public class SelectActionRadialScreen extends GuiRadialMenu {

    private final EntityPlayer player;

    public SelectActionRadialScreen(List<IAction> actions, KeyBinding triggerKey) {
        this(actions, triggerKey, false);
    }

    public SelectActionRadialScreen(List<IAction> actions, KeyBinding triggerKey, boolean toggleMode) {
        super(createRadialMenu(actions), triggerKey, toggleMode);
        this.player = Minecraft.getMinecraft().thePlayer;
    }

    public static void show(KeyBinding triggerKey) {
        show(triggerKey, false);
    }

    public static void show(KeyBinding triggerKey, boolean toggleMode) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;

        SkillHandler sh = SkillHandler.get(mc.thePlayer);
        if (sh == null) return;

        List<IAction> available = new ArrayList<IAction>();
        for (IAction action : ActionRegistry.getAllActions()) {
            if (action instanceof com.marrybye.neorism.common.action.ActionBase) {
                com.marrybye.neorism.common.action.ActionBase ab = (com.marrybye.neorism.common.action.ActionBase) action;
                if (ab.isVampireAction() && !com.marrybye.neorism.common.util.Helper.isVampire(mc.thePlayer)) continue;
                if (ab.isHunterAction() && !com.marrybye.neorism.common.util.Helper.isHunter(mc.thePlayer)) continue;
            }
            if (sh.isActionUnlocked(action.getId())) {
                available.add(action);
            }
        }

        if (available.isEmpty()) {
            mc.thePlayer.addChatMessage(new ChatComponentTranslation("gui.factionapi.action_radial.no_actions"));
            return;
        }

        mc.displayGuiScreen(new SelectActionRadialScreen(available, triggerKey, toggleMode));
    }

    private IAction getHoveredAction() {
        if (selectedItem == -1 || slots.isEmpty()) return null;
        int numberOfSlices = slots.size();
        int slotIndex = (selectedItem + numberOfSlices / 2) % numberOfSlices;
        if (slotIndex < 0 || slotIndex >= slots.size()) return null;
        return slots.get(slotIndex)
            .getAction();
    }

    private void bindHoveredAction(int slot) {
        IAction action = getHoveredAction();
        if (action == null) return;
        PacketHandler
            .sendToServer(new com.marrybye.neorism.common.network.packets.SelectActionPacket(slot, action.getId()));
        mc.thePlayer.addChatMessage(
            new ChatComponentTranslation(
                slot == 1 ? "chat.neorism.action_slot_primary" : "chat.neorism.action_slot_secondary",
                StatCollector.translateToLocal(action.getUnlocalizedName())));
        mc.displayGuiScreen(null);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button == 1 && selectedItem != -1) {
            bindHoveredAction(1);
            return;
        }
        if (button == 2 && selectedItem != -1) {
            bindHoveredAction(2);
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (typedChar == '1' && selectedItem != -1) {
            bindHoveredAction(1);
            return;
        }
        if (typedChar == '2' && selectedItem != -1) {
            bindHoveredAction(2);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private static RadialMenu createRadialMenu(final List<IAction> actions) {
        List<IRadialMenuSlot> slots = new ArrayList<IRadialMenuSlot>();
        for (IAction action : actions) {
            String name = StatCollector.translateToLocal(action.getUnlocalizedName());
            ResourceLocation icon = action.getIcon();
            if (icon == null) {
                icon = new ResourceLocation("neorism", "textures/actions/" + action.getId() + ".png");
            }
            slots.add(new RadialMenuSlot(name, action, icon));
        }

        return new RadialMenu(new RadialMenu.SlotConsumer() {

            @Override
            public void accept(int slotIndex) {
                if (slotIndex >= 0 && slotIndex < actions.size()) {
                    IAction action = actions.get(slotIndex);
                    PacketHandler.sendToServer(new ToggleActionPacket(action.getId()));
                }
            }
        }, slots);
    }

    @Override
    protected void drawSlotDecorations(int centerX, int centerY, float radiusIn, float radiusOut, int numberOfSlices) {
        ActionHandler ah = ActionHandler.get(player);
        if (ah == null) return;

        for (int i = 0; i < numberOfSlices; i++) {
            // Same slice -> slot mapping as GuiRadialMenu#drawScreen (slot 0 is drawn at the top)
            IRadialMenuSlot slot = slots.get((i + numberOfSlices / 2) % numberOfSlices);
            IAction action = slot.getAction();
            if (action == null) continue;

            float sliceLeft = (((i - 0.5f) / (float) numberOfSlices) + 0.25f) * 360.0f;
            float sliceRight = (((i + 0.5f) / (float) numberOfSlices) + 0.25f) * 360.0f;

            if (ah.isActive(action)) {
                // Active action highlight (golden/green active aura)
                drawSlice(centerX, centerY, 0, radiusIn, radiusOut, sliceLeft, sliceRight, 80, 220, 100, 90);
            } else if (ah.isOnCooldown(action)) {
                int cdRemain = ah.getCooldownRemaining(action);
                int cdTotal = action.getCooldown(player);
                float fraction = cdTotal > 0 ? Math.min(1.0f, (float) cdRemain / cdTotal) : 0.5f;
                float cooldownRadius = radiusIn + (radiusOut - radiusIn) * fraction;
                // Red/dark cooldown shade
                drawSlice(centerX, centerY, 0, radiusIn, cooldownRadius, sliceLeft, sliceRight, 200, 50, 50, 110);
            }
        }
    }
}
