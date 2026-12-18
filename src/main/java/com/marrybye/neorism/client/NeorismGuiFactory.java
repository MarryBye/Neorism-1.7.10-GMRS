package com.marrybye.neorism.client;

import com.marrybye.mbui.client.MbUiFactory;
import com.marrybye.neorism.Neorism;

public class NeorismGuiFactory extends MbUiFactory {

    public NeorismGuiFactory() {
        super(Neorism.MODID, NeorismConfigScreen.class);
    }
}
