package com.huntersandgates.families.sans.ranged;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Reprice the next service interval against all other commitments. Do not
 * lower intensity on a work refusal or treat an unpaid quote as an effect. */
final class RangedManifestPlanning {
    static final int INTERVAL=20,LIFETIME=1024;
    record Prepared(ServerPlayer owner,RangedCombatRuntime runtime,int tick,int intensity,RangedManaPlanner.WorkQuote resource){
        boolean currentObservation(ServerPlayer actual){
            return owner==actual&&actual.server.isSameThread()&&tick==actual.server.getTickCount()
                    &&runtime.live()&&RangedSovereignResistance.active(actual);
        }
    }
    private RangedManifestPlanning(){}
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
