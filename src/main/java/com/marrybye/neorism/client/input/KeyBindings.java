package com.marrybye.neorism.client.input;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MovingObjectPosition;

import org.lwjgl.input.Keyboard;

import com.marrybye.neorism.client.gui.FactionMenuScreen;
import com.marrybye.neorism.client.gui.radial.SelectActionRadialScreen;
import com.marrybye.neorism.client.gui.radial.SelectAmmoScreen;
import com.marrybye.neorism.client.gui.skills.SkillsScreen;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.BiteRequestPacket;
import com.marrybye.neorism.common.util.Helper;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * 8 Canonical Keybindings for Neorism (100% TeamLapen parity):
 * 1. Open Action Radial Menu ([R])
 * 2. Open Faction Menu ([P])
 * 3. Open Minion Radial Menu ([M])
 * 4. Open Skill Screen ([K])
 * 5. Select Quarrel Type ([C])
 * 6. Suck Blood ([V])
 * 7. Toggle Vampire Vision ([N])
 * 8. Toggle Wings ([COMMA])
 */
@SideOnly(Side.CLIENT)
public class KeyBindings {

    public static final String CATEGORY = "key.category.neorism.main";

    public static KeyBinding keyAction;
    public static KeyBinding keyFactionMenu;
    public static KeyBinding keyMinion;
    public static KeyBinding keySkills;
    public static KeyBinding keySelectAmmo;
    public static KeyBinding keyBite;
    public static KeyBinding keyVision;
    public static KeyBinding keyWings;

    // Backwards-compatible aliases
    public static KeyBinding keyAction1;
    public static KeyBinding keyAction2;

    private static boolean wasBiteKeyDown = false;
    private static boolean wasActionKeyDown = false;
    private static boolean wasFactionMenuKeyDown = false;
    private static boolean wasMinionKeyDown = false;
    private static boolean wasSkillsKeyDown = false;
    private static boolean wasSelectAmmoKeyDown = false;
    private static boolean wasVisionKeyDown = false;
    private static boolean wasWingsKeyDown = false;
    private static boolean wasAction1Down = false;
    private static boolean wasAction2Down = false;

    public static void init() {
        keyAction = new KeyBinding("key.neorism.action", Keyboard.KEY_R, CATEGORY);
        ClientRegistry.registerKeyBinding(keyAction);

        keyAction1 = new KeyBinding("key.neorism.action_primary", Keyboard.KEY_NONE, CATEGORY);
        ClientRegistry.registerKeyBinding(keyAction1);

        keyFactionMenu = new KeyBinding("key.neorism.faction_menu", Keyboard.KEY_P, CATEGORY);
        ClientRegistry.registerKeyBinding(keyFactionMenu);

        keyMinion = new KeyBinding("key.neorism.minion", Keyboard.KEY_M, CATEGORY);
        ClientRegistry.registerKeyBinding(keyMinion);

        keySkills = new KeyBinding("key.neorism.skills", Keyboard.KEY_K, CATEGORY);
        ClientRegistry.registerKeyBinding(keySkills);

        keySelectAmmo = new KeyBinding("key.neorism.select_ammo", Keyboard.KEY_C, CATEGORY);
        ClientRegistry.registerKeyBinding(keySelectAmmo);

        keyBite = new KeyBinding("key.neorism.suck_blood", Keyboard.KEY_V, CATEGORY);
        ClientRegistry.registerKeyBinding(keyBite);

        keyVision = new KeyBinding("key.neorism.toggle_vision", Keyboard.KEY_N, CATEGORY);
        ClientRegistry.registerKeyBinding(keyVision);

        keyWings = new KeyBinding("key.neorism.toggle_wings", Keyboard.KEY_COMMA, CATEGORY);
        ClientRegistry.registerKeyBinding(keyWings);

        // Secondary action shortcut ([Z])
        keyAction2 = new KeyBinding("key.neorism.action2", Keyboard.KEY_Z, CATEGORY);
        ClientRegistry.registerKeyBinding(keyAction2);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) {
            wasBiteKeyDown = false;
            wasActionKeyDown = false;
            wasFactionMenuKeyDown = false;
            wasMinionKeyDown = false;
            wasSkillsKeyDown = false;
            wasSelectAmmoKeyDown = false;
            wasVisionKeyDown = false;
            wasWingsKeyDown = false;
            wasAction1Down = false;
            wasAction2Down = false;
            return;
        }

        boolean inGame = mc.currentScreen == null;

        // 1. Suck Blood ([V])
        boolean isBiteDown = keyBite.getIsKeyPressed();
        if (isBiteDown && !wasBiteKeyDown && inGame) {
            if (Helper.isVampire(mc.thePlayer)) {
                if (mc.objectMouseOver != null
                    && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) {
                    if (mc.objectMouseOver.entityHit instanceof EntityLivingBase) {
                        PacketHandler.sendToServer(
                            new BiteRequestPacket(
                                mc.objectMouseOver.entityHit.getEntityId(),
                                BiteRequestPacket.ACTION_START));
                    }
                }
            }
        } else if (!isBiteDown && wasBiteKeyDown) {
            if (Helper.isVampire(mc.thePlayer)) {
                PacketHandler.sendToServer(new BiteRequestPacket(0, BiteRequestPacket.ACTION_STOP));
            }
        }
        wasBiteKeyDown = isBiteDown;

        // 2. Open Action Radial Menu ([R])
        boolean isActionDown = keyAction.getIsKeyPressed();
        if (isActionDown && !wasActionKeyDown && inGame) {
            SelectActionRadialScreen.show(keyAction);
        }
        wasActionKeyDown = isActionDown;

        // 3. Open Faction Menu ([P])
        boolean isFactionMenuDown = keyFactionMenu.getIsKeyPressed();
        if (isFactionMenuDown && !wasFactionMenuKeyDown && inGame) {
            mc.displayGuiScreen(new FactionMenuScreen(mc.thePlayer));
        }
        wasFactionMenuKeyDown = isFactionMenuDown;

        // 4. Open Minion menu ([M]) via server-validated container packet
        boolean isMinionDown = keyMinion.getIsKeyPressed();
        if (isMinionDown && !wasMinionKeyDown && inGame) {
            MovingObjectPosition mop = mc.objectMouseOver;
            if (mop != null && mop.entityHit instanceof com.marrybye.neorism.common.entity.minion.EntityMinionBase) {
                PacketHandler.sendToServer(
                    new com.marrybye.neorism.common.network.packets.OpenMinionGuiPacket(mop.entityHit.getEntityId()));
            } else {
                mc.displayGuiScreen(new com.marrybye.neorism.client.gui.MinionManagementScreen());
            }
        }
        wasMinionKeyDown = isMinionDown;

        // 5. Open Skill Screen ([K])
        boolean isSkillsDown = keySkills.getIsKeyPressed();
        if (isSkillsDown && !wasSkillsKeyDown && inGame) {
            mc.displayGuiScreen(new SkillsScreen(mc.thePlayer));
        }
        wasSkillsKeyDown = isSkillsDown;

        // 6. Select Quarrel Type ([C])
        boolean isSelectAmmoDown = keySelectAmmo.getIsKeyPressed();
        if (isSelectAmmoDown && !wasSelectAmmoKeyDown && inGame) {
            SelectAmmoScreen.show(keySelectAmmo);
        }
        wasSelectAmmoKeyDown = isSelectAmmoDown;

        // 7. Toggle Vampire Vision ([N])
        boolean isVisionDown = keyVision.getIsKeyPressed();
        if (isVisionDown && !wasVisionKeyDown && inGame) {
            if (Helper.isVampire(mc.thePlayer)) {
                PacketHandler
                    .sendToServer(new com.marrybye.neorism.common.network.packets.ToggleActionPacket("night_vision"));
            }
        }
        wasVisionKeyDown = isVisionDown;

        // 8. Toggle Wings ([COMMA])
        boolean isWingsDown = keyWings.getIsKeyPressed();
        if (isWingsDown && !wasWingsKeyDown && inGame) {
            if (Helper.isVampire(mc.thePlayer)) {
                PacketHandler.sendToServer(new com.marrybye.neorism.common.network.packets.ToggleWingsPacket());
            }
        }
        wasWingsKeyDown = isWingsDown;

        // Primary Action (separate hotkey, bound from the radial menu)
        boolean isAction1Down = keyAction1 != null && keyAction1.getIsKeyPressed();
        if (isAction1Down && !wasAction1Down && inGame) {
            PacketHandler.sendToServer(new com.marrybye.neorism.common.network.packets.ActionKeyPacket(0));
        }
        wasAction1Down = isAction1Down;

        // Secondary Action ([Z])
        boolean isAction2Down = keyAction2 != null && keyAction2.getIsKeyPressed();
        if (isAction2Down && !wasAction2Down && inGame) {
            PacketHandler.sendToServer(new com.marrybye.neorism.common.network.packets.ActionKeyPacket(1));
        }
        wasAction2Down = isAction2Down;
    }
}
