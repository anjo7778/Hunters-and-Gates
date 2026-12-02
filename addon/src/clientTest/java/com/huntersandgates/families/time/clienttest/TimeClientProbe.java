package com.huntersandgates.families.time.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.time.ChronalWindow;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

public final class TimeClientProbe implements FamilyClientProbe {
    private boolean rendered;
    private UUID prepared;
    private double remainingMana;
    @Override public String familyId() { return "time"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("time") && ability.steps().stream().anyMatch(step -> step.text("handler","").startsWith("time:"));
    }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability) {
        host.action("reset actual temporal renderer observation",()->rendered=false);
        if(ability.id().equals("time_reorder_moment")) {
            host.serverAction("prepare a real paid temporal event window",player -> {
                AbilityCooldowns.clear(player,"huntersgates","time_temporal_sovereignty");
                HunterAbilityRegistry.cast(player,PowerAbilities.byId("time_temporal_sovereignty").name());
                var fields=player.serverLevel().getEntitiesOfClass(ChronalWindow.class,player.getBoundingBox().inflate(32),field -> field.ownedBy(player));
                host.check(fields.size()==1 && AbilityCooldowns.isOnCooldown(player,"huntersgates","time_temporal_sovereignty"),"Temporal preparation is an actual paid native cast");
                prepared=fields.getFirst().getUUID(); remainingMana=HunterMana.current(player);
            });
            host.serverAwait("retain future moments and native cast readiness",player -> player.serverLevel().getEntity(prepared) instanceof ChronalWindow field
                    && field.reorderReady() && !com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
        }
        host.observeFrames(event -> {
            var level=Minecraft.getInstance().level; if(level==null) return;
            for(var entity:level.entitiesForRendering()) if(entity instanceof ChronalWindow field) {
                if(ability.id().equals("time_reorder_moment")) {
                    if(field.reorderActive() && FamilyRenderAudit.inFrame(ability.id(),"time_reordered_moments")) rendered=true;
                } else if(field.sourceAbility().equals(ability.id()) && FamilyRenderAudit.inFrame(ability.id(),"time_resolved_window")) rendered=true;
            }
        });
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("observe actual pending clocks and settled native moments",()->rendered);
        if(!ability.id().equals("time_reorder_moment")) host.serverAwait("observe actual delayed damage or native stasis",player -> player.serverLevel()
                .getEntitiesOfClass(ChronalWindow.class,player.getBoundingBox().inflate(32),field -> field.ownedBy(player)
                        && field.sourceAbility().equals(ability.id()) && (field.mode().equals("sphere")?field.controls()>0:field.hits()>0)).size()==1);
        host.serverAction("assert real finite temporal state and canonical source",player -> {
            var fields=player.serverLevel().getEntitiesOfClass(ChronalWindow.class,player.getBoundingBox().inflate(32),field -> field.ownedBy(player));
            host.check(fields.size()==1 && fields.getFirst().leaseValid(),"The production clock renderer belongs to one live native temporal allocation");
            var field=fields.getFirst();
            if(ability.id().equals("time_reorder_moment")) host.check(field.getUUID().equals(prepared) && field.reordered()
                    && HunterMana.current(player)<remainingMana,"A separately paid native input changes the original future ordering once");
            else host.check(field.resolved()>=1 && (field.mode().equals("sphere")?field.controls()>0:field.hits()>0),
                    "Actual confirmed native control or damage supports the clock presentation");
        });
        host.capture("probe_"+ability.id()+"_ordered_moments",ability.id(),-1,0);
    }
}
