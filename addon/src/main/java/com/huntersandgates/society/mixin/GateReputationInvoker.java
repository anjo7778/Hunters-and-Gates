package com.huntersandgates.society.mixin;

import com.nexshey.huntersociety.data.SocietyPlayerProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Pinned native standing mutation. No assault, kill, payment or second balance. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.reputation.HunterReputationManager",remap=false)
public interface GateReputationInvoker {
    @Invoker("changePlayer")
    static void huntersgates$entryStanding(SocietyPlayerProfile profile,int change,String reason,long cycle) {
        throw new AssertionError("Untransformed reputation owner");
    }
}
