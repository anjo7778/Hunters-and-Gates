package com.huntersandgates.families.chakra.client;
import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.chakra.ChakraModule;
public final class ChakraClientModule implements FamilyClientModule {
    public String familyId() { return "chakra"; }
    public void register(Registrar registrar) { registrar.renderer(ChakraModule.WEAVE, ChakraWeaveRenderer::new); }
}
