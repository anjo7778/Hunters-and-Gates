package com.huntersandgates.families.dragon.client;
import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.dragon.DragonModule;
public final class DragonClientModule implements FamilyClientModule {
    public String familyId() { return "dragon"; }
    public void register(Registrar registrar) { registrar.renderer(DragonModule.BREATH,BreathSweepRenderer::new); }
}
