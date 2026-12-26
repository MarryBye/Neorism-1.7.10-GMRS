package com.marrybye.neorism.client;

import net.minecraft.client.gui.GuiScreen;

import com.marrybye.retromcrenewed.common.ui.screen.MbConfigScreen;

public class NeorismConfigScreen extends MbConfigScreen {

    public NeorismConfigScreen(GuiScreen parent) {
        super(parent, new NeorismConfigProvider());
    }
}
