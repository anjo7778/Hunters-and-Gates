package com.huntersandgates.families.poison.client;
import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.poison.PoisonModule;
public final class PoisonClientModule implements FamilyClientModule {
    public String familyId(){return "poison";}
    public void register(Registrar registrar){registrar.renderer(PoisonModule.GLOB,CorrosiveGlobRenderer::new);registrar.renderer(PoisonModule.ADHESIVE,AdhesiveGlobRenderer::new);}
}
