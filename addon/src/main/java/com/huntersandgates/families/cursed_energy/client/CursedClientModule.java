package com.huntersandgates.families.cursed_energy.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.cursed_energy.CursedEnergyModule;

public final class CursedClientModule implements FamilyClientModule {
    @Override public String familyId() { return "cursed_energy"; }
    @Override public void register(Registrar registrar) { registrar.renderer(CursedEnergyModule.EXPRESSIONS,CursedExpressionRenderer::new); }
}
