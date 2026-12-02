package com.huntersandgates.families.probability.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.probability.ProbabilityModule;

public final class ProbabilityClientModule implements FamilyClientModule {
    @Override public String familyId() { return "probability"; }
    @Override public void register(Registrar registrar) { registrar.renderer(ProbabilityModule.LEDGER,ProbabilityRenderer::new); }
}
