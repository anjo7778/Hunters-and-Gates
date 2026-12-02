package com.huntersandgates.families.probability;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Declared combat risks only; never changes loot, native resources, rewards or world saves. */
public final class ProbabilityModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<FateLedger>> LEDGER;
    @Override public String familyId() { return "probability"; }
    @Override public void register(Registrar registrar) {
        LEDGER=registrar.controller("outcomes",FateLedger::new,.25f,.25f);
        registrar.handler("window",new WindowHandler());
        registrar.handler("resolve",new ResolveHandler());
    }
    private static final class WindowHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("mode","node_count","duration_ticks","charge_ticks","range","damage","chance"); }
        @Override public Limits limits() { return new Limits(1,3,240,20); }
        @Override public void validate(PowerCatalog.Step step) {
            String mode=step.text("mode",""); if(!Set.of("declared","possibilities","ledger").contains(mode)) throw new IllegalArgumentException("Unknown fate window");
            int nodes=(int)number(step,"node_count",1,3,true);
            if(nodes!=(mode.equals("declared")?1:3)) throw new IllegalArgumentException("Incorrect fate allocation");
            double duration=number(step,"duration_ticks",60,240,true), charge=number(step,"charge_ticks",4,40,true);
            if(duration<charge+40) throw new IllegalArgumentException("Insufficient fate resolution window");
            number(step,"range",4,20,false); number(step,"chance",.05,.6,false);
            double damage=number(step,"damage",0,8,false);
            if(mode.equals("ledger") ? damage!=0 : damage<=0) throw new IllegalArgumentException("Wrong fate damage contract");
        }
        @Override public boolean execute(FamilyExecution execution) { return execution.spawn(new FateLedger(LEDGER.get(),execution.level())); }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) {
            double range=step.number("range",20); if(!threat(hunter,range)) return false;
            if(step.text("mode","").equals("declared")) return hunter.getTarget().getMaxHealth()>=hunter.getMaxHealth()
                    || hunter.distanceToSqr(hunter.getTarget())>16;
            return hunter.getHealth()>hunter.getMaxHealth()*.25f && (PowerTargets.hostiles(hunter,range,3).size()>=2
                    || hunter.getTarget().getMaxHealth()>=hunter.getMaxHealth());
        }
    }
    private static final class ResolveHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("range","damage"); }
        @Override public Limits limits() { return new Limits(0,0,40,20); }
        @Override public void validate(PowerCatalog.Step step) { number(step,"range",4,20,false); number(step,"damage",1,8,false); }
        @Override public boolean execute(FamilyExecution execution) {
            if(!execution.valid()) return false;
            var target=PowerTargets.aimed(execution.actor(),execution.step().number("range",20));
            if(target==null) return false;
            return execution.level().getEntitiesOfClass(FateLedger.class,execution.actor().getBoundingBox().inflate(20),
                    window -> window.ownedBy(execution.actor()) && window.manual() && window.pending(target.getUUID())).stream()
                    .min(java.util.Comparator.comparingDouble(window -> window.distanceToSqr(execution.actor())))
                    .map(window -> window.resolve(execution,target)).orElse(false);
        }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) {
            return threat(hunter,step.number("range",20)) && !hunter.level().getEntitiesOfClass(FateLedger.class,hunter.getBoundingBox().inflate(20),
                    window -> window.ownedBy(hunter) && window.manual() && window.pending(hunter.getTarget().getUUID())).isEmpty();
        }
    }
    private static boolean threat(HunterEntity hunter,double range) {
        var target=hunter.getTarget(); return target!=null && NativeHunterAccess.isValidTarget(hunter,target)
                && hunter.distanceToSqr(target)<=range*range && PowerCombat.hasLoadedLineOfSight(hunter,target);
    }
    private static double number(PowerCatalog.Step step,String key,double low,double high,boolean integer) {
        var value=step.parameters().get(key);
        if(value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Missing fate bound: "+key);
        double result=value.getAsDouble(); if(!Double.isFinite(result) || result<low || result>high || integer && result!=Math.rint(result))
            throw new IllegalArgumentException("Unsafe fate bound: "+key); return result;
    }
}
