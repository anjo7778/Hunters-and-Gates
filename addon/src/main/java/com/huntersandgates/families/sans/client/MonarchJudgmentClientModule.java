package com.huntersandgates.families.sans.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.sans.MonarchJudgmentRegistration;
import net.minecraft.client.renderer.entity.NoopRenderer;

/** Existing effect and bone renderers show the actual paid sovereign source. */
public final class MonarchJudgmentClientModule implements FamilyClientModule {
    public String familyId() { return "sans"; }
    public void register(Registrar registrar) { registrar.renderer(MonarchJudgmentRegistration.DOMAIN, NoopRenderer::new); }
}
