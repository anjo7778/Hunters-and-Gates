package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.util.TemporaryStatBonusManager;

/** Player-only original visible marked target and finite paid output quote.
 * No legacy skill/root/mastery label may replace earned Authority. Current
 * native Authority integration remains fail-closed; this does not certify it. */
public final class RangedVerdictPlanning {
    static boolean qualified(ServerPlayer owner){
        return owner!=null&&owner.server.isSameThread()&&SansQualification.trueAuthority(owner)
                &&JudgmentNativeAccess.view(owner).filter(v->v.soulWarden()&&(v.nativeFinished()||JudgmentAwakening.awakened(owner))).isPresent();
    }
    static double soulResistance(LivingEntity target){
        double intelligence=NativeHunterAccess.intelligence(target),strength=NativeHunterAccess.strength(target);
        if(!Double.isFinite(intelligence)||intelligence<0||!Double.isFinite(strength)||strength<0)throw new IllegalArgumentException("Original finite native target soul stats required");
        return Math.max(intelligence,strength*.5);
    }
    public static final class Prepared {
        private final ServerPlayer owner;private final RangedCombatRuntime runtime;private final RangedCombatObservation observation;
        private final LivingEntity target;private final boolean focused;private final UUID session;private final Vec3 origin;
        private final RangedManaPlanner.WorkQuote resource;private final double marks,damage;
        private Prepared(ServerPlayer owner,RangedCombatRuntime runtime,RangedCombatObservation observation,LivingEntity target,boolean focused,
                RangedManaPlanner.WorkQuote resource,double marks){
            this.owner=owner;this.runtime=runtime;this.observation=observation;this.target=target;this.focused=focused;this.resource=resource;this.marks=marks;
            origin=owner.position();session=PowerCombat.castSession(owner);
            damage=RangedVerdictProgram.damage(marks,resource.numerical().outputRawIntelligence(),soulResistance(target));
        }
        public RangedManaPlanner.WorkQuote resource(){return resource;}
        public double marks(){return marks;}public double damage(){return damage;}
        LivingEntity target(){return target;}
        boolean legalTarget(){
            return qualified(owner)&&runtime.live()&&PowerCombat.isCurrentSession(owner,session)&&target.isAlive()&&!target.isRemoved()
                    &&target.level()==owner.level()&&owner.serverLevel().getEntity(target.getUUID())==target
                    &&owner.distanceToSqr(target)<=RangedVerdictProgram.RANGE*RangedVerdictProgram.RANGE
                    &&owner.serverLevel().getWorldBorder().isWithinBounds(target.getBoundingBox())
                    &&RangedHostility.allowed(owner,target,focused)&&RangedCombatRuntime.acceptsPaidKarmaTarget(owner,target)
                    &&!target.isInvisible()&&RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().minmax(target.getBoundingBox()),
                        8+3*(int)Math.ceil(owner.getEyePosition().distanceTo(target.getEyePosition())))&&PowerCombat.hasLoadedLineOfSight(owner,target);
        }
        public boolean currentObservation(ServerPlayer actual){return actual==owner&&origin.equals(actual.position())&&observation.belongsTo(actual)&&legalTarget();}
        double actualDamage(double spent){return RangedVerdictProgram.withinPaidBudget(damage,spent,TemporaryStatBonusManager.effectiveIntelligence(owner),soulResistance(target));}
    }
    private RangedVerdictPlanning(){}
    static Optional<Prepared> prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,RangedDevelopmentLimits stage,int emergency){
        if(!qualified(owner)||choices==null||runtime==null||!runtime.live()||stage==null)return Optional.empty();
        var focus=runtime.focus().orElse(null);
        var observed=RangedCombatObservation.captureForAction(owner,RangedVerdictProgram.RANGE,focus,
                body->RangedCombatRuntime.acceptsPaidKarmaTarget(owner,body),RangedCombatObservation.MAX_TARGETS).orElse(null);
        if(observed==null||focus!=null&&observed.targets().stream().noneMatch(RangedCombatObservation.Target::focused))return Optional.empty();
        LivingEntity selected=null;boolean focused=false;double marks=0;
        for(var candidate:observed.targets()){
            if(focus!=null&&!candidate.focused())continue;var body=observed.resolve(candidate.id()).orElse(null);if(body==null)return Optional.empty();
            if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().minmax(body.getBoundingBox()),8))return Optional.empty();
            double actual=runtime.karmaOn(body);if(actual>marks){selected=body;focused=candidate.focused();marks=actual;}
        }
        if(selected==null||marks<=0)return Optional.empty();
        var resource=RangedManaPlanner.work(owner,choices,runtime.capacity(),new RangedCapacityLedger.Limits(stage.blasterPoints,stage.bonePoints),
                RangedManaPlanner.Pool.UTILITY,RangedVerdictProgram.WORK_WEIGHT,1,1,emergency,runtime.manaDemands(),runtime.spending(),UncappedProgressionRules.Band.NOMINAL).quote().orElse(null);
        if(resource==null)return Optional.empty();var result=new Prepared(owner,runtime,observed,selected,focused,resource,marks);
        return result.currentObservation(owner)&&resource.current(owner,choices)?Optional.of(result):Optional.empty();
    }
}
