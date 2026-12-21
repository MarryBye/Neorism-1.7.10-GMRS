package com.marrybye.neorism.common.potion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Base class for all Neorism custom potion effects in 1.7.10.
 */
public class PotionVampirismBase extends Potion {

    private final String iconName;

    public PotionVampirismBase(int id, boolean isBadEffect, int liquidColor, String unlocalizedName) {
        super(id, isBadEffect, liquidColor);
        this.iconName = unlocalizedName;
        setPotionName("potion." + unlocalizedName);
    }

    /**
     * Helper to attach attribute modifiers using 1.7.10 SRG method func_111184_a.
     */
    public PotionVampirismBase registerModifier(IAttribute attribute, String uuid, double amount, int operation) {
        func_111184_a(attribute, uuid, amount, operation);
        return this;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderInventoryEffect(int x, int y, PotionEffect effect, Minecraft mc) {
        if (mc == null) return;
        mc.getTextureManager()
            .bindTexture(new ResourceLocation("neorism", "textures/mob_effect/" + iconName + ".png"));
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        Gui.func_146110_a(x + 6, y + 7, 0.0F, 0.0F, 18, 18, 18.0F, 18.0F);
        GL11.glDisable(GL11.GL_BLEND);
    }
}
