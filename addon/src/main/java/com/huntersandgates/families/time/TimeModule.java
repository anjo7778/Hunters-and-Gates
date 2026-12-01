package com.huntersandgates.families.time;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Finite delayed native interactions. Never rewinds settled costs, health, rewards or world time. */
public final class TimeModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<ChronalWindow>> WINDOW;
    @Override public String familyId() { return "time"; }
    @Override public void register(Registrar registrar) {
        WINDOW=registrar.controller("moments",ChronalWindow::new,.25f,.25f);
        registrar.handler("window",new WindowHandler()); registrar.handler("reorder",new ReorderHandler());
    }
    private static final class WindowHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("mode","node_count","duration_ticks","charge_ticks","range","damage"); }
        @Override public Limits limits() { return new Limits(1,3,200,24); }
        @Override public Set<String> controls() { return Set.of("stasis"); }
        @Override public void validate(PowerCatalog.Step step) {
            String mode=step.text("mode",""); if(!Set.of("strike","sphere","sovereign").contains(mode)) throw new IllegalArgumentException("Unknown local time mode");
            int nodes=(int)number(step,"node_count",1,3,true);
            if(nodes!=(mode.equals("strike")?1:3)) throw new IllegalArgumentException("Wrong temporal event allocation");
            double duration=number(step,"duration_ticks",80,200,true),charge=number(step,"charge_ticks",4,40,true);
            if(duration<charge+(mode.equals("sovereign")?160:mode.equals("sphere")?80:30)) throw new IllegalArgumentException("Temporal lifetime cannot contain its events");
            number(step,"range",4,24,false); double damage=number(step,"damage",0,8,false);
            if(mode.equals("sphere")?damage!=0:damage<=0) throw new IllegalArgumentException("Incorrect temporal damage capability");
        }
        @Override public boolean execute(FamilyExecution execution) { return execution.spawn(new ChronalWindow(WINDOW.get(),execution.level())); }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) {
            if(!threat(hunter,step.number("range",24))) return false;
            return step.text("mode","").equals("strike") || PowerTargets.hostiles(hunter,step.number("range",24),3).size()>=2
                    || hunter.getTarget().getMaxHealth()>=hunter.getMaxHealth();
        }
    }
    private static final class ReorderHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("range"); }
        @Override public Limits limits() { return new Limits(0,0,40,24); }
        @Override public void validate(PowerCatalog.Step step) { number(step,"range",4,24,false); }
        @Override public boolean execute(FamilyExecution execution) {
            if(!execution.valid()) return false;
            return execution.level().getEntitiesOfClass(ChronalWindow.class,execution.actor().getBoundingBox().inflate(24),
                    window -> window.ownedBy(execution.actor()) && window.reorderReady()).stream()
                    .min(java.util.Comparator.comparingDouble(window -> window.distanceToSqr(execution.actor())))
                    .map(window -> window.reorder(execution)).orElse(false);
        }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) {
            return threat(hunter,step.number("range",24)) && !hunter.level().getEntitiesOfClass(ChronalWindow.class,hunter.getBoundingBox().inflate(24),
                    window -> window.ownedBy(hunter) && window.reorderReady()).isEmpty();
        }
    }
    private static boolean threat(HunterEntity actor,double range) {
        var target=actor.getTarget(); return target!=null && NativeHunterAccess.isValidTarget(actor,target)
                && actor.distanceToSqr(target)<=range*range && PowerCombat.hasLoadedLineOfSight(actor,target);
    }
    private static double number(PowerCatalog.Step step,String key,double low,double high,boolean integer) {
        var value=step.parameters().get(key);
        if(value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Missing temporal bound: "+key);
        double result=value.getAsDouble(); if(!Double.isFinite(result) || result<low || result>high || integer && result!=Math.rint(result)) throw new IllegalArgumentException("Unsafe temporal bound: "+key);
        return result;
    }
}
