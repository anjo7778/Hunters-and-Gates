package com.huntersandgates.families.gravity.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.gravity.GravityModule;

public final class GravityClientModule implements FamilyClientModule {
    @Override public String familyId() { return "gravity"; }
    @Override public void register(Registrar registrar) { registrar.renderer(GravityModule.FIELD, GravityRenderer::new); }
}
