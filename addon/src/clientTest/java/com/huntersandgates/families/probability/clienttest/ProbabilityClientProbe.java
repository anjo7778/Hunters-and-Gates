package com.huntersandgates.families.probability.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.probability.FateLedger;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

public final class ProbabilityClientProbe implements FamilyClientProbe {
    private boolean rendered;
    private UUID prepared;
    private double remainingMana;
    @Override public String familyId() { return "probability"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("probability") && ability.steps().stream().anyMatch(step -> step.text("handler","").startsWith("probability:"));
    }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability) {
        host.action("reset actual declared-outcome renderer observation",()->rendered=false);
        if(ability.id().equals("probability_resolve_outcome")) {
            host.serverAction("prepare a real paid Causal Ledger before dependent native input",player -> {
                AbilityCooldowns.clear(player,"huntersgates","probability_causal_ledger");
                HunterAbilityRegistry.cast(player,PowerAbilities.byId("probability_causal_ledger").name());
                var fields=player.serverLevel().getEntitiesOfClass(FateLedger.class,player.getBoundingBox().inflate(24),field -> field.ownedBy(player));
                host.check(fields.size()==1 && AbilityCooldowns.isOnCooldown(player,"huntersgates","probability_causal_ledger"),
                        "Ledger preparation is an actual paid native skill");
                prepared=fields.getFirst().getUUID(); remainingMana=HunterMana.current(player);
            });
            host.serverAwait("retain charged declaration and native action readiness",player -> player.serverLevel().getEntity(prepared) instanceof FateLedger field
                    && field.declaredTargets().stream().anyMatch(field::pending)
                    && !com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
        }
        host.observeFrames(event -> {
            var level=Minecraft.getInstance().level; if(level==null) return;
            for(var entity:level.entitiesForRendering()) if(entity instanceof FateLedger field) {
                if(ability.id().equals("probability_resolve_outcome")) {
                    if(field.resolveActive() && FamilyRenderAudit.inFrame(ability.id(),"probability_resolved_outcome")) rendered=true;
                } else if(field.sourceAbility().equals(ability.id()) && field.charged()
                        && FamilyRenderAudit.inFrame(ability.id(),field.manual()?"probability_charged_window":"probability_settled_window")) rendered=true;
            }
        });
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("observe real pending or resolved alternatives",()->rendered);
        host.serverAction("assert actual conserved fate resolution",player -> {
            var fields=player.serverLevel().getEntitiesOfClass(FateLedger.class,player.getBoundingBox().inflate(24),field -> field.ownedBy(player));
            host.check(fields.size()==1 && fields.getFirst().leaseValid(),"Actual production coin geometry belongs to one live canonical window");
            var field=fields.getFirst();
            if(ability.id().equals("probability_resolve_outcome")) host.check(field.getUUID().equals(prepared) && field.attempts()==1
                    && HunterMana.current(player)<remainingMana,"Dependent native input separately pays for one real irreversible draw");
            else host.check(field.manual()?field.attempts()==0:field.attempts()>=1,
                    "A manual declaration remains unrolled; an automatic window displays a real native random draw");
        });
        host.capture("probe_"+ability.id()+"_declared_branches",ability.id(),-1,0);
    }
}
