package com.marrybye.neorism.common.items;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import com.marrybye.neorism.common.faction.FactionPlayerHandler;

import de.teamlapen.faction.api.factions.refinement.IRefinement;
import de.teamlapen.faction.api.factions.refinement.IRefinementSet;

/**
 * Registry and runtime resolver for vampire accessory refinements.
 */
public final class RefinementRegistry implements IRefinementSet {

    public static final Refinement BLOOD_CAPACITY = new Refinement("blood_capacity", "blood_capacity", "blood", 2.0D);
    public static final Refinement RAGE_DURATION = new Refinement(
        "rage_duration",
        "rage_duration",
        "duration:vampire_rage",
        0.25D);
    public static final Refinement TELEPORT_COOLDOWN = new Refinement(
        "teleport_cooldown",
        "teleport_cooldown",
        "cooldown:teleport",
        -0.20D);
    public static final Refinement BAT_DURATION = new Refinement("bat_duration", "bat_duration", "duration:bat", 0.25D);
    public static final Refinement SUNSCREEN_DURATION = new Refinement(
        "sunscreen_duration",
        "sunscreen_duration",
        "duration:sunscreen",
        0.25D);

    public static final Refinement[] ALL = { BLOOD_CAPACITY, RAGE_DURATION, TELEPORT_COOLDOWN, BAT_DURATION,
        SUNSCREEN_DURATION };

    private final Set<IRefinement> refinements = new HashSet<IRefinement>();

    public static Refinement byId(String id) {
        if (id == null) return null;
        for (Refinement r : ALL) {
            if (r.id.equals(id)) return r;
        }
        return null;
    }

    public static Refinement defaultFor(ItemRefinement.Type type) {
        if (type == ItemRefinement.Type.RING) return TELEPORT_COOLDOWN;
        if (type == ItemRefinement.Type.OBI_BELT) return RAGE_DURATION;
        return BLOOD_CAPACITY;
    }

    /**
     * Creates a random refinement accessory stack with a random refinement assigned, so every refinement in
     * {@link #ALL} can be obtained from loot and mob drops.
     */
    public static ItemStack createRandomRefinementStack(java.util.Random rand) {
        int pick = rand.nextInt(3);
        net.minecraft.item.Item item = pick == 0 ? com.marrybye.neorism.common.core.ModItems.amulet
            : (pick == 1 ? com.marrybye.neorism.common.core.ModItems.ring
                : com.marrybye.neorism.common.core.ModItems.obiBelt);
        ItemStack stack = new ItemStack(item);
        Refinement refinement = ALL[rand.nextInt(ALL.length)];
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
        }
        stack.getTagCompound()
            .setString("refinement", refinement.id);
        return stack;
    }

    public static Refinement getRefinement(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemRefinement)) return null;
        if (stack.hasTagCompound() && stack.getTagCompound()
            .hasKey("refinement")) {
            Refinement r = byId(
                stack.getTagCompound()
                    .getString("refinement"));
            if (r != null) return r;
        }
        return defaultFor(((ItemRefinement) stack.getItem()).getAccessoryType());
    }

    public static void ensureRefinement(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemRefinement)) return;
        String id = getRefinement(stack).id;
        if (!stack.hasTagCompound()) stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
        if (!stack.getTagCompound()
            .hasKey("refinement")) {
            stack.getTagCompound()
                .setString("refinement", id);
        }
    }

    public static RefinementRegistry forPlayer(EntityPlayer player) {
        RefinementRegistry set = new RefinementRegistry();
        FactionPlayerHandler fph = FactionPlayerHandler.get(player);
        if (fph != null) {
            for (int i = 0; i < 3; i++) {
                Refinement r = getRefinement(fph.getRefinement(i));
                if (r != null) set.refinements.add(r);
            }
        }
        return set;
    }

    public static double getValue(EntityPlayer player, String modifierType) {
        double total = 0.0D;
        FactionPlayerHandler fph = FactionPlayerHandler.get(player);
        if (fph == null) return 0.0D;
        for (int i = 0; i < 3; i++) {
            Refinement r = getRefinement(fph.getRefinement(i));
            if (r != null && r.getModifierType()
                .equals(modifierType)) {
                total += r.getValue();
            }
        }
        return total;
    }

    public static int modifyDuration(EntityPlayer player, String actionId, int duration) {
        if (duration <= 0) return duration;
        double bonus = Math.min(0.50D, getValue(player, "duration:" + actionId));
        if (bonus <= 0.0D) return duration;
        return Math.max(1, (int) Math.round(duration * (1.0D + bonus)));
    }

    public static int modifyCooldown(EntityPlayer player, String actionId, int cooldown) {
        if (cooldown <= 0) return cooldown;
        double bonus = Math.max(-0.40D, getValue(player, "cooldown:" + actionId));
        if (bonus >= 0.0D) return cooldown;
        return Math.max(1, (int) Math.round(cooldown * (1.0D + bonus)));
    }

    public static void wearActive(EntityPlayer player, String actionId) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) return;
        FactionPlayerHandler fph = FactionPlayerHandler.get(player);
        if (fph == null) return;
        boolean changed = false;
        for (int i = 0; i < 3; i++) {
            ItemStack stack = fph.getRefinement(i);
            Refinement r = getRefinement(stack);
            if (r != null && r.getModifierType()
                .endsWith(":" + actionId)) {
                // Skip dead duration modifier on infinite bat toggle.
                if ("duration:bat".equals(r.getModifierType())) {
                    continue;
                }
                stack.damageItem(1, player);
                changed = true;
                if (stack.stackSize <= 0 || stack.getItemDamage() >= stack.getMaxDamage()) {
                    fph.setRefinement(i, null);
                }
            }
        }
        if (changed) {
            fph.syncRefinements();
        }
    }

    @Override
    public Set<IRefinement> getRefinements() {
        return Collections.unmodifiableSet(refinements);
    }

    @Override
    public boolean hasRefinement(IRefinement refinement) {
        return refinements.contains(refinement);
    }

    @Override
    public void addRefinement(IRefinement refinement) {
        if (refinement != null) refinements.add(refinement);
    }

    @Override
    public void removeRefinement(IRefinement refinement) {
        refinements.remove(refinement);
    }

    public static class Refinement implements IRefinement {

        private final String id;
        private final String iconName;
        private final String modifierType;
        private final double value;

        Refinement(String id, String iconName, String modifierType, double value) {
            this.id = id;
            this.iconName = iconName;
            this.modifierType = modifierType;
            this.value = value;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public String getTranslationKey() {
            return "refinement.neorism." + id;
        }

        @Override
        public ResourceLocation getIcon() {
            return new ResourceLocation("neorism", "textures/mob_effect/" + iconName + ".png");
        }

        @Override
        public String getModifierType() {
            return modifierType;
        }

        @Override
        public double getValue() {
            return value;
        }
    }
}
