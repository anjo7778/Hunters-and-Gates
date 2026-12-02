package com.huntersandgates.families.mind_manipulation.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.world.entity.Mob;

public final class CognitionClientProbe implements FamilyClientProbe {
    @Override public String familyId() { return "mind_manipulation"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step -> step.text("handler","").equals("mind_manipulation:attention_links")); }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability) {
        host.serverAction("Prepare genuine hostile mob combat intent",player -> {
            for(var target:PowerTargets.hostiles(player,16,3)) if(target instanceof Mob mob) { mob.setNoAi(false); mob.setTarget(player); }
        });
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("Observe production cognitive attention geometry",()->FamilyRenderAudit.inFrame(ability.id(),"cognition_attention_knots"));
        host.action("Assert actual native-intent geometry",()->host.check(FamilyRenderAudit.inFrame(ability.id(),"cognition_attention_knots"),
                "The production family renderer drew the bounded synchronized attention links"));
        host.capture("probe_"+ability.id()+"_attention",ability.id(),-1,0);
    }
}
