package com.huntersandgates.families.portals.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.portals.PortalGraph;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

public final class PortalClientProbe implements FamilyClientProbe {
    private boolean rendered;
    private UUID prepared;
    private double remainingMana;
    @Override public String familyId() { return "portals"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("portals") && ability.steps().stream().anyMatch(step -> step.text("handler","").startsWith("portals:"));
    }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability) {
        host.action("reset actual portal-graph renderer observation",()->rendered=false);
        if(ability.id().equals("portals_relink_thresholds")) {
            host.serverAction("prepare six real paid thresholds before native relink input",player -> {
                AbilityCooldowns.clear(player,"huntersgates","portals_interlinked_thresholds");
                HunterAbilityRegistry.cast(player,PowerAbilities.byId("portals_interlinked_thresholds").name());
                var graphs=player.serverLevel().getEntitiesOfClass(PortalGraph.class,player.getBoundingBox().inflate(32),graph -> graph.ownedBy(player));
                host.check(graphs.size()==1 && AbilityCooldowns.isOnCooldown(player,"huntersgates","portals_interlinked_thresholds"),
                        "The six-node preparation is a paid native cast");
                prepared=graphs.getFirst().getUUID(); remainingMana=HunterMana.current(player);
            });
            host.serverAwait("retain charged live graph and native cast readiness",player -> player.serverLevel().getEntity(prepared) instanceof PortalGraph graph
                    && graph.relinkReady() && !com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
        }
        host.observeFrames(event -> {
            var level=Minecraft.getInstance().level; if(level==null) return;
            for(var entity:level.entitiesForRendering()) if(entity instanceof PortalGraph graph) {
                if(ability.id().equals("portals_relink_thresholds")) {
                    if(graph.relinkActive() && FamilyRenderAudit.inFrame(ability.id(),"portals_relinked_graph")) rendered=true;
                } else if(graph.sourceAbility().equals(ability.id()) && graph.charged()
                        && FamilyRenderAudit.inFrame(ability.id(),"portals_charged_"+graph.nodes().size())) rendered=true;
            }
        });
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("observe actual synchronized paired aperture geometry",()->rendered);
        host.serverAction("assert real graph transport or paid adjacency change",player -> {
            var graphs=player.serverLevel().getEntitiesOfClass(PortalGraph.class,player.getBoundingBox().inflate(32),graph -> graph.ownedBy(player));
            host.check(graphs.size()==1 && graphs.getFirst().leaseValid(),"Actual rendered apertures belong to one canonical live server allocation");
            var graph=graphs.getFirst();
            if(ability.id().equals("portals_relink_thresholds")) host.check(graph.getUUID().equals(prepared) && graph.relinks()==1
                    && HunterMana.current(player)<remainingMana,"Separate native input pays for one adjacency change on the retained graph");
            else host.check(graph.transits()==1 && graph.lastArrival().distanceToSqr(graph.lastDeparture())>=9,
                    "The production graph performed one actual safe native self teleport");
        });
        host.capture("probe_"+ability.id()+"_paired_routes",ability.id(),-1,0);
    }
}
