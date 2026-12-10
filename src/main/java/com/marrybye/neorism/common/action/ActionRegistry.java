package com.marrybye.neorism.common.action;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

import com.marrybye.neorism.api.action.IAction;
import com.marrybye.neorism.common.action.hunter.HunterAwarenessAction;
import com.marrybye.neorism.common.action.hunter.PotionResistanceAction;
import com.marrybye.neorism.common.action.vampire.BatFormAction;
import com.marrybye.neorism.common.action.vampire.BloodVisionAction;
import com.marrybye.neorism.common.action.vampire.DarkBloodProjectileAction;
import com.marrybye.neorism.common.action.vampire.DarkStalkerAction;
import com.marrybye.neorism.common.action.vampire.FreezeAction;
import com.marrybye.neorism.common.action.vampire.HalfInvulnerableAction;
import com.marrybye.neorism.common.action.vampire.HissingAction;
import com.marrybye.neorism.common.action.vampire.InfectAction;
import com.marrybye.neorism.common.action.vampire.InvisibilityAction;
import com.marrybye.neorism.common.action.vampire.JumpBoostAction;
import com.marrybye.neorism.common.action.vampire.NightVisionAction;
import com.marrybye.neorism.common.action.vampire.SummonBatsAction;
import com.marrybye.neorism.common.action.vampire.SunscreenAction;
import com.marrybye.neorism.common.action.vampire.TeleportAction;
import com.marrybye.neorism.common.action.vampire.VampireRageAction;
import com.marrybye.neorism.common.action.vampire.VampireRegenAction;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Registry of all playable actions and abilities in Neorism.
 */
public class ActionRegistry {

    private static final Map<String, IAction> ACTIONS = new java.util.LinkedHashMap<String, IAction>();

    public static void init() {
        register(new NightVisionAction());
        register(new VampireRegenAction());
        register(new VampireRageAction());
        register(new BatFormAction());
        register(new InfectAction());
        register(new TeleportAction());
        register(new FreezeAction());
        register(new DarkBloodProjectileAction());
        register(new SunscreenAction());
        register(new InvisibilityAction());
        register(new SummonBatsAction());
        register(new BloodVisionAction());
        register(new HalfInvulnerableAction());
        register(new HissingAction());
        register(new JumpBoostAction());
        register(new DarkStalkerAction());
        register(new com.marrybye.neorism.common.action.lord.SpeedLordAction());
        register(new com.marrybye.neorism.common.action.lord.AttackSpeedLordAction());

        register(new HunterAwarenessAction());
        register(new PotionResistanceAction());
        register(new com.marrybye.neorism.common.action.hunter.DisguiseHunterAction());
        register(new com.marrybye.neorism.common.action.vampire.DisguiseVampireAction());

        ModLogger.debug("Registered %d core actions in ActionRegistry", ACTIONS.size());
    }

    public static void register(IAction action) {
        if (action != null) {
            ACTIONS.put(action.getId(), action);
        }
    }

    public static IAction getAction(String id) {
        if (id == null) return null;
        IAction action = ACTIONS.get(id);
        if (action != null) return action;

        if ("bat".equals(id) || "bat_form".equals(id)) return ACTIONS.get("bat");
        if ("regen".equals(id) || "vampire_regen".equals(id)) return ACTIONS.get("regen");
        if ("summon_bat".equals(id) || "summon_bats".equals(id)) return ACTIONS.get("summon_bats");
        if ("invisibility".equals(id) || "vampire_invisibility".equals(id)) return ACTIONS.get("vampire_invisibility");
        if ("awareness".equals(id) || "hunter_awareness".equals(id) || "awareness_hunter".equals(id))
            return ACTIONS.get("awareness_hunter");
        if ("potion_resistance".equals(id) || "potion_resistance_hunter".equals(id))
            return ACTIONS.get("potion_resistance_hunter");
        if ("disguise_hunter".equals(id) || "hunter_disguise".equals(id)) return ACTIONS.get("disguise_hunter");
        if ("disguise_vampire".equals(id) || "vampire_disguise".equals(id)) return ACTIONS.get("disguise_vampire");
        if ("rage".equals(id) || "vampire_rage".equals(id)) return ACTIONS.get("vampire_rage");
        return null;
    }

    public static Collection<IAction> getAllActions() {
        return Collections.unmodifiableCollection(ACTIONS.values());
    }
}
