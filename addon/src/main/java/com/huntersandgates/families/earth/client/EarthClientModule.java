package com.huntersandgates.families.earth.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.earth.EarthModule;

public final class EarthClientModule implements FamilyClientModule {
    public String familyId(){return "earth";}
    public void register(Registrar registrar){registrar.renderer(EarthModule.FIELDS,FaultRenderer::new);}
}
