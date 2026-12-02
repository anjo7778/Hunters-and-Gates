package com.huntersandgates.families.teleportation;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

public final class TeleportationModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<ArrivalFrames>> FRAMES;
    @Override public String familyId() { return "teleportation"; }
    @Override public void register(Registrar registrar) {
        FRAMES=registrar.controller("arrival_frames",ArrivalFrames::new,.25f,.25f);
        registrar.handler("frames",new FramesHandler()); registrar.handler("arrive",new ArrivalHandler());
    }
    public static List<ArrivalFrames> books(net.minecraft.world.entity.LivingEntity actor) {
        return actor.level().getEntitiesOfClass(ArrivalFrames.class,actor.getBoundingBox().inflate(24),b->b.ownedBy(actor)&&!b.isRemoved()&&b.leaseValid());
    }
    private static boolean threat(HunterEntity hunter) {
        var target=hunter.getTarget(); return target!=null&&NativeHunterAccess.isValidTarget(hunter,target)&&hunter.distanceToSqr(target)<=24*24&&PowerCombat.hasLoadedLineOfSight(hunter,target);
    }
    private static final class FramesHandler implements Handler {
        // A paid arrival preparation also needs the managed movement fixture's
        // healthy approach context. This grants no runtime movement permission.
        @Override public boolean nativeMovement() { return true; }
        @Override public Set<String> parameters() { return Set.of("node_count","duration_ticks","range"); }
        @Override public Limits limits() { return new Limits(1,3,400,24); }
        @Override public void validate(PowerCatalog.Step step) { number(step,"node_count",1,3); number(step,"duration_ticks",80,400); number(step,"range",24,24); }
        @Override public boolean execute(FamilyExecution execution) { return execution.spawn(new ArrivalFrames(FRAMES.get(),execution.level())); }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) { return threat(hunter)&&books(hunter).isEmpty(); }
    }
    private static final class ArrivalHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("range","selection","damage"); }
        @Override public Limits limits() { return new Limits(0,0,40,24); }
        @Override public boolean nativeMovement() { return true; }
        @Override public void validate(PowerCatalog.Step step) {
            number(step,"range",24,24); number(step,"damage",0,6);
            if(!Set.of("next","origin").contains(step.text("selection",""))) throw new IllegalArgumentException("Unknown arrival selection");
        }
        @Override public boolean execute(FamilyExecution execution) {
            if(!execution.valid()) return false;
            return books(execution.actor()).stream().min(Comparator.comparingDouble(b->b.distanceToSqr(execution.actor())))
                    .map(book->book.arrive(execution,execution.step().text("selection","").equals("origin"))).orElse(false);
        }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) { return nativeDestination(hunter,step,false); }
        @Override public boolean npcMayMove(HunterEntity hunter,PowerCatalog.Step step) { return nativeDestination(hunter,step,true); }
        private boolean nativeDestination(HunterEntity hunter,PowerCatalog.Step step,boolean mutationBoundary) {
            if(!threat(hunter)||!SocietyPowerAccess.mayAdvance(hunter)) return false;
            boolean originOnly=step.text("selection","").equals("origin");
            return books(hunter).stream().anyMatch(book->{
                net.minecraft.world.phys.Vec3 destination;
                if(mutationBoundary) destination=book.inFlightDestination(hunter,step);
                else { int index=book.candidate(hunter,originOnly); destination=index<0?null:book.frames().get(index).feet(); }
                return destination!=null&&hunter.getTarget().position().distanceToSqr(destination)+1<hunter.distanceToSqr(hunter.getTarget());
            });
        }
    }
    private static void number(PowerCatalog.Step step,String key,int low,int high) {
        var value=step.parameters().get(key);
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Missing arrival bound: "+key);
        double number=value.getAsDouble(); if(!Double.isFinite(number)||number!=Math.rint(number)||number<low||number>high) throw new IllegalArgumentException("Unsafe arrival bound: "+key);
    }
}
