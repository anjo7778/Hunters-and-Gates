package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerMasteryEvents;
import com.huntersandgates.platform.PowerTargets;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Native source-checked outcomes from the currently paid, equipped Osteoforge generation. */
public final class SansOsteoforgeEvidence {
    @FunctionalInterface public interface SourceValidator {
        boolean current(ServerPlayer owner,UUID source,long generation,String form);
    }
    private static SourceValidator validator;
    private SansOsteoforgeEvidence(){}
    /** Native weapon bootstrap binds once; absent or failed integration earns no evidence. */
    public static synchronized void bindValidator(SourceValidator value){
        Objects.requireNonNull(value);
        if(validator!=null)throw new IllegalStateException("Osteoforge evidence validator already bound");
        validator=value;
    }
    /** A one-use native pre-damage identity, preserving legitimate lethal outcomes without accepting arbitrary dead targets. */
    public static final class HitWitness {
        private final ServerPlayer owner;private final LivingEntity target;private final String form;
        private final UUID source;private final long generation,tick;private final boolean pressured;private boolean used;
        private HitWitness(ServerPlayer owner,LivingEntity target,String form,UUID source,long generation){
            this.owner=owner;this.target=target;this.form=form;this.source=source;this.generation=generation;
            tick=owner.serverLevel().getGameTime();pressured=!PowerTargets.hostiles(owner,24,1).isEmpty();
        }
    }
    public static HitWitness captureHit(ServerPlayer owner,LivingEntity target,String form,UUID source,long generation){
        return valid(owner,target,form,source,generation)&&target.isAlive()&&NativeHunterAccess.isValidTarget(owner,target)
                ?new HitWitness(owner,target,form,source,generation):null;
    }
    public static void paidHit(HitWitness witness,double actualDamage){
        if(witness==null||witness.used)return;
        witness.used=true;
        if(!Double.isFinite(actualDamage)||actualDamage<=0||!valid(witness.owner,witness.target,witness.form,witness.source,witness.generation)
                ||witness.owner.serverLevel().getGameTime()!=witness.tick)return;
        PowerMasteryEvents.nativeWeapon(witness.owner,witness.target,MasteryEvidence.Kind.HIT,
                Math.min(actualDamage,1_000_000),form(witness.form),witness.pressured);
    }
    public static void paidHit(ServerPlayer owner,LivingEntity target,String form,UUID source,long generation,double actualDamage){
        observe(owner,target,form,source,generation,actualDamage,MasteryEvidence.Kind.HIT);
    }
    public static void paidDefense(ServerPlayer owner,LivingEntity attacker,String form,UUID source,long generation,double actualBlocked){
        observe(owner,attacker,form,source,generation,actualBlocked,MasteryEvidence.Kind.GUARD);
    }
    public static void safeSwitch(ServerPlayer owner,LivingEntity threat,String from,String to,UUID source,long generation){
        if(form(from)==null||Objects.equals(from,to))return;
        observe(owner,threat,to,source,generation,1,MasteryEvidence.Kind.TRANSFORMATION);
    }
    private static MasteryEvidence.Tactic form(String form){
        if(form==null)return null;
        return switch(form){
            case "spear" -> MasteryEvidence.Tactic.OSTEOFORGE_SPEAR;
            case "staff" -> MasteryEvidence.Tactic.OSTEOFORGE_STAFF;
            case "eclipse" -> MasteryEvidence.Tactic.OSTEOFORGE_ECLIPSE;
            default -> null;
        };
    }
    private static boolean valid(ServerPlayer owner,LivingEntity target,String form,UUID source,long generation){
        return owner!=null&&target!=null&&owner.getServer()!=null&&owner.getServer().isSameThread()
                &&owner.isAlive()&&!owner.isSpectator()&&owner.level()==target.level()&&owner.distanceToSqr(target)<=24*24
                &&PowerCombat.eligible(owner,PowerFamily.SANS)&&form(form)!=null&&JudgmentTrialRules.identity(source)
                &&generation>=0&&validator!=null&&validator.current(owner,source,generation,form);
    }
    private static void observe(ServerPlayer owner,LivingEntity target,String form,UUID source,long generation,double amount,MasteryEvidence.Kind kind){
        if(!valid(owner,target,form,source,generation)||!NativeHunterAccess.isValidTarget(owner,target)
                ||!Double.isFinite(amount)||amount<=0)return;
        PowerMasteryEvents.nativeWeapon(owner,target,kind,Math.min(amount,1_000_000),form(form));
    }
}
