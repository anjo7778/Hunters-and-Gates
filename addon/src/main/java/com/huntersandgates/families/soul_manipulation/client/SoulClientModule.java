package com.huntersandgates.families.soul_manipulation.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.soul_manipulation.SoulModule;

public final class SoulClientModule implements FamilyClientModule {
    @Override public String familyId() { return "soul_manipulation"; }
    @Override public void register(Registrar registrar) { registrar.renderer(SoulModule.LINKS,SoulLinkRenderer::new); }
}
