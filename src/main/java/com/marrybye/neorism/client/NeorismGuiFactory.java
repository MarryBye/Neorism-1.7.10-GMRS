package com.marrybye.neorism.client;

import com.marrybye.configui.client.ConfigUiFactory;
import com.marrybye.neorism.Neorism;

public class NeorismGuiFactory extends ConfigUiFactory {

    public NeorismGuiFactory() {
        super(Neorism.MODID, NeorismConfigScreen.class);
    }
}
