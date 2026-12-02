package com.huntersandgates.families.illusions.client;
import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.illusions.IllusionModule;
public final class IllusionClientModule implements FamilyClientModule {
    @Override public String familyId() { return "illusions"; }
    @Override public void register(Registrar registrar) { registrar.renderer(IllusionModule.MIRRORS,MirrorRenderer::new); }
}
