package com.huntersandgates.families.gate_of_babylon.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.gate_of_babylon.TreasuryModule;

public final class TreasuryClientModule implements FamilyClientModule {
    public String familyId(){return "gate_of_babylon";}
    public void register(Registrar registrar){registrar.renderer(TreasuryModule.TREASURY,TreasuryRenderer::new);}
}
