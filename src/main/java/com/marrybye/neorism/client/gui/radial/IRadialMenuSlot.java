package com.marrybye.neorism.client.gui.radial;

import net.minecraft.util.ResourceLocation;

import com.marrybye.neorism.api.action.IAction;

/**
 * Interface representing a slot/slice in the Radial Menu.
 */
public interface IRadialMenuSlot {

    String getSlotName();

    IAction getAction();

    ResourceLocation getIcon();
}
