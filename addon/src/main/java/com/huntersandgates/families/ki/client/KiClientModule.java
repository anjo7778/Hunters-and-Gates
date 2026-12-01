package com.huntersandgates.families.ki.client;
import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.ki.KiModule;
public final class KiClientModule implements FamilyClientModule {
    public String familyId() { return "ki"; }
    public void register(Registrar registrar) { registrar.renderer(KiModule.WAVE, KiWaveRenderer::new); }
}
