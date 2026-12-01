package com.huntersandgates.families.water.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.water.ReadyWaterModule;

public final class ReadyWaterClientModule implements FamilyClientModule {
    public String familyId(){return "water";}
    public void register(Registrar registrar){registrar.renderer(ReadyWaterModule.CELLS,ReadyWaterRenderer::new);}
}
