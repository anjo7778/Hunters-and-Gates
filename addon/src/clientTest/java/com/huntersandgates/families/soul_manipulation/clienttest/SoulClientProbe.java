package com.huntersandgates.families.soul_manipulation.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;

public final class SoulClientProbe implements FamilyClientProbe {
    @Override public String familyId() { return "soul_manipulation"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step->step.text("handler","").equals("soul_manipulation:soul_links")); }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("Observe actual soul identity geometry",()->FamilyRenderAudit.inFrame(ability.id(),"soul_identity_links"));
        host.action("Check source-owned soul geometry",()->host.check(FamilyRenderAudit.inFrame(ability.id(),"soul_identity_links"),"The production soul link renderer drew native synchronized subjects"));
        host.capture("probe_"+ability.id()+"_links",ability.id(),-1,0);
    }
}
