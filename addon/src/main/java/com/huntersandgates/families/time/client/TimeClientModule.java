package com.huntersandgates.families.time.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.time.TimeModule;

public final class TimeClientModule implements FamilyClientModule {
    @Override public String familyId() { return "time"; }
    @Override public void register(Registrar registrar) { registrar.renderer(TimeModule.WINDOW,TimeRenderer::new); }
}
