package com.huntersandgates.families.super_strength.client;
import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.super_strength.SuperStrengthModule;
public final class SuperStrengthClientModule implements FamilyClientModule {
    public String familyId(){return "super_strength";}
    public void register(Registrar registrar){registrar.renderer(SuperStrengthModule.GRIP,GroundGripRenderer::new);}
}
