package com.huntersandgates.families.portals;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Self-only same-level apertures. Native decisions, transport, payment and accounting remain shared. */
public final class PortalModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<PortalGraph>> GRAPH;
    @Override public String familyId() { return "portals"; }
    @Override public void register(Registrar registrar) {
        GRAPH=registrar.controller("thresholds",PortalGraph::new,.25f,.25f);
        registrar.handler("graph",new GraphHandler());
        registrar.handler("relink",new RelinkHandler());
    }
    public static boolean approach(HunterEntity hunter) {
        var target=hunter.getTarget();
        return target!=null && NativeHunterAccess.isValidTarget(hunter,target)
                && hunter.distanceToSqr(target)>9 && PowerCombat.hasLoadedLineOfSight(hunter,target)
                && SocietyPowerAccess.mayAdvance(hunter);
    }
    public static final class GraphHandler implements Handler {
        @Override public boolean nativeMovement() { return true; }
        @Override public Set<String> parameters() { return Set.of("node_count","duration_ticks","charge_ticks","range","span"); }
        @Override public Limits limits() { return new Limits(1,6,400,24); }
        @Override public void validate(PowerCatalog.Step step) {
            int nodes=(int)numeric(step,"node_count",2,6);
            if(nodes!=2 && nodes!=4 && nodes!=6) throw new IllegalArgumentException("Portal nodes must be two, four or six");
            double duration=numeric(step,"duration_ticks",40,400),charge=numeric(step,"charge_ticks",1,30);
            double range=numeric(step,"range",8,24),span=numeric(step,"span",3,10);
            if(duration<charge+20 || span+3>range) throw new IllegalArgumentException("Portal topology exceeds its active window or loaded range");
        }
        @Override public boolean execute(FamilyExecution execution) { return execution.spawn(new PortalGraph(GRAPH.get(),execution.level())); }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) { return approach(hunter); }
        @Override public boolean npcMayMove(HunterEntity hunter,PowerCatalog.Step step) {
            if(!approach(hunter))return false;
            return hunter.level().getEntitiesOfClass(PortalGraph.class,hunter.getBoundingBox().inflate(24),
                    graph->graph.ownedBy(hunter)&&graph.leaseValid()).stream().anyMatch(graph->{
                var destination=graph.inFlightDestination(hunter,step);
                return destination!=null&&destination.distanceToSqr(hunter.getTarget().position())+1<hunter.distanceToSqr(hunter.getTarget());
            });
        }
    }
    private static final class RelinkHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("range"); }
        @Override public Limits limits() { return new Limits(0,0,40,24); }
        @Override public void validate(PowerCatalog.Step step) { numeric(step,"range",8,24); }
        @Override public boolean execute(FamilyExecution execution) {
            if(!execution.valid()) return false;
            return execution.level().getEntitiesOfClass(PortalGraph.class,execution.actor().getBoundingBox().inflate(24),
                    graph -> graph.ownedBy(execution.actor()) && graph.relinkReady()).stream()
                    .min(java.util.Comparator.comparingDouble(graph -> graph.distanceToSqr(execution.actor())))
                    .map(graph -> graph.relink(execution)).orElse(false);
        }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) {
            var target=hunter.getTarget();
            return target!=null && NativeHunterAccess.isValidTarget(hunter,target) && hunter.distanceToSqr(target)<=24*24
                    && PowerCombat.hasLoadedLineOfSight(hunter,target)
                    && !hunter.level().getEntitiesOfClass(PortalGraph.class,hunter.getBoundingBox().inflate(24),
                    graph -> graph.ownedBy(hunter) && graph.relinkReady()).isEmpty();
        }
    }
    private static double numeric(PowerCatalog.Step step,String key,double low,double high) {
        var value=step.parameters().get(key);
        if(value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Missing portal bound: "+key);
        double number=value.getAsDouble();
        if(!Double.isFinite(number) || number<low || number>high || number!=Math.rint(number)) throw new IllegalArgumentException("Unsafe portal bound: "+key);
        return number;
    }
}
