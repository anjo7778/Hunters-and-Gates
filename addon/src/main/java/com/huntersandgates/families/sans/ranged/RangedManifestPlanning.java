package com.huntersandgates.families.sans.ranged;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Reprice the next service interval against all other commitments. Do not
 * lower intensity on a work refusal or treat an unpaid quote as an effect. */
final class RangedManifestPlanning {
    static final int INTERVAL=20,LIFETIME=1024;
    record Prepared(ServerPlayer owner,RangedCombatRuntime runtime,int tick,int intensity,RangedManaPlanner.WorkQuote resource,
            JudgmentHallFootprint<net.minecraft.world.entity.LivingEntity> hall){
        Prepared(ServerPlayer owner,RangedCombatRuntime runtime,int tick,int intensity,RangedManaPlanner.WorkQuote resource){
            this(owner,runtime,tick,intensity,resource,null);
        }
        boolean currentObservation(ServerPlayer actual){
            return owner==actual&&actual.server.isSameThread()&&tick==actual.server.getTickCount()
                    &&runtime.live()&&RangedSovereignResistance.active(actual)
                    &&(hall==null||hallQualified(actual)&&inside(actual,hall.anchor()));
        }
    }
    private RangedManifestPlanning(){}
    // This only consumes the native Authority decision. Never infer
    // qualification from a legacy alias, high level, or the wheel.
    static boolean hallQualified(ServerPlayer owner){
        return RangedSovereignResistance.active(owner)
                &&com.huntersandgates.families.sans.SansQualification.trueAuthority(owner);
    }
    static boolean inside(ServerPlayer owner,JudgmentHallFootprint.Anchor center){
        return center.contains(JudgmentHallFootprint.MAX_RADIUS,owner.getX(),owner.getY(),owner.getZ())
                &&owner.serverLevel().hasChunkAt(net.minecraft.core.BlockPos.containing(center.x(),center.y(),center.z()));
    }
    static Optional<Prepared> hall(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits development,int emergency,RangedManifestController exclude,JudgmentHallFootprint.Anchor center){
        if(!hallQualified(owner)||choices==null||!runtime.live()||!inside(owner,center))return Optional.empty();
        int radius=JudgmentHallFootprint.MAX_RADIUS;
        var observation=RangedCombatObservation.capture(owner,2*radius,null,
                body->center.contains(radius,body.getX(),body.getY(),body.getZ()),JudgmentHallFootprint.MAX_BODIES).orElse(null);
        if(observation==null||!observation.belongsTo(owner))return Optional.empty();
        var bodies=new java.util.ArrayList<net.minecraft.world.entity.LivingEntity>();
        for(var seen:observation.targets()){
            var body=observation.resolve(seen.id()).orElse(null);
            if(body==null)return Optional.empty();
            bodies.add(body);
        }
        var demands=exclude==null?runtime.manaDemands():runtime.manaDemands(exclude);
        var limits=RangedCombatRuntime.liveLimits(owner,development);
        for(int tier=3;tier>=1;tier--){
            var hall=new JudgmentHallFootprint<>(center,radius,tier,bodies,observation.inspectedCandidates());
            var priced=RangedManaPlanner.motion(owner,choices,runtime.capacity(),limits,hall.weight(),emergency,runtime.spending(),demands);
            if(priced.quote().isEmpty()){
                if(priced.denial()==RangedManaPlanner.Denial.MANUAL_UNAFFORDABLE||priced.denial()==RangedManaPlanner.Denial.NO_PAYABLE_OUTPUT)continue;
                return Optional.empty();
            }
            var quote=priced.quote().orElseThrow();
            var prepared=new Prepared(owner,runtime,owner.server.getTickCount(),tier,quote,hall);
            return prepared.currentObservation(owner)&&quote.current(owner,choices)?Optional.of(prepared):Optional.empty();
        }
        return Optional.empty();
    }
    static Optional<Prepared> prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits development,int emergency,RangedManifestController exclude){
        if(!RangedSovereignResistance.active(owner)||choices==null||runtime==null||development==null||!runtime.live())return Optional.empty();
        var demands=exclude==null?runtime.manaDemands():runtime.manaDemands(exclude);
        var limits=new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints);
        for(int intensity=3;intensity>=1;intensity--){
            var priced=RangedManaPlanner.motion(owner,choices,runtime.capacity(),limits,4*intensity,emergency,runtime.spending(),demands);
            var quote=priced.quote().orElse(null);
            if(quote==null){
                if(priced.denial()==RangedManaPlanner.Denial.MANUAL_UNAFFORDABLE||priced.denial()==RangedManaPlanner.Denial.NO_PAYABLE_OUTPUT)continue;
                return Optional.empty();
            }
            var prepared=new Prepared(owner,runtime,owner.server.getTickCount(),intensity,quote);
            return prepared.currentObservation(owner)&&quote.current(owner,choices)?Optional.of(prepared):Optional.empty();
        }
        return Optional.empty();
    }
}
