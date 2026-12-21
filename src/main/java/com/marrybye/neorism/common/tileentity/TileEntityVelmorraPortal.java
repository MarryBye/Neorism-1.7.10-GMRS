package com.marrybye.neorism.common.tileentity;

import net.minecraft.tileentity.TileEntity;

/**
 * Marker tile entity for the Velmorra portal block so the client can render the portal surface.
 */
public class TileEntityVelmorraPortal extends TileEntity {

    @Override
    public boolean canUpdate() {
        return false;
    }
}
