package com.huntersandgates.families.sealing.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.sealing.SealingModule;

public final class SealingClientModule implements FamilyClientModule {
    public String familyId() { return "sealing"; }
    public void register(Registrar registrar) {
        registrar.renderer(SealingModule.ARRAY, SealArrayRenderer::new);
        registrar.renderer(SealingModule.READING, SealReadingRenderer::new);
    }
}
