package com.huntersandgates.families.teleportation.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.teleportation.TeleportationModule;

public final class TeleportationClientModule implements FamilyClientModule {
    @Override public String familyId() { return "teleportation"; }
    @Override public void register(Registrar registrar) { registrar.renderer(TeleportationModule.FRAMES,ArrivalRenderer::new); }
}
