package com.huntersandgates.families.sans.ranged;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Paid finite perception service quote. No target query/reveal or effect,
 * source, native debit, evasion permission or learned entitlement is minted. */
final class RangedEyePlanning {
    static final int WORK=4,INTERVAL=20,LIFETIME=1024;
    record Prepared(ServerPlayer owner,RangedCombatRuntime runtime,int tick,RangedManaPlanner.WorkQuote resource){
        boolean currentObservation(ServerPlayer actual){return owner==actual&&actual.server.isSameThread()&&tick==actual.server.getTickCount()
                &&runtime.live()&&RangedPlayerSessions.ready(actual).filter(r->r.current(actual)).isPresent();}
    }
    private RangedEyePlanning(){}
    static Optional<Prepared> prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits development,int emergency,RangedEyeController exclude){
        if(owner==null||choices==null||runtime==null||development==null||!runtime.live())return Optional.empty();
        // Same native finite bank, original recovery/reserve and shared source
        // forecasts. Four directional sectors at the EXISTING perception reach;
        // actual world scans/rays still pay their original CPU work separately.
        var quote=RangedManaPlanner.motion(owner,choices,runtime.capacity(),new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints),
                WORK,emergency,runtime.spending(),exclude==null?runtime.manaDemands():runtime.manaDemands(exclude)).quote().orElse(null);
        if(quote==null)return Optional.empty();var prepared=new Prepared(owner,runtime,owner.server.getTickCount(),quote);
        return prepared.currentObservation(owner)&&quote.current(owner,choices)?Optional.of(prepared):Optional.empty();
    }
}
