package com.huntersandgates.families.mind_manipulation.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.mind_manipulation.CognitionModule;

public final class CognitionClientModule implements FamilyClientModule {
    @Override public String familyId() { return "mind_manipulation"; }
    @Override public void register(Registrar registrar) { registrar.renderer(CognitionModule.LINKS,CognitionRenderer::new); }
}
