package com.huntersandgates.families.shrine.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.shrine.ShrineModule;

public final class ShrineClientModule implements FamilyClientModule {
    @Override public String familyId() { return "shrine"; }
    @Override public void register(Registrar registrar) { registrar.renderer(ShrineModule.CUTS, ShrineCutRenderer::new); }
}
