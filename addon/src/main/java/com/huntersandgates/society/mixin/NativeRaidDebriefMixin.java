package com.huntersandgates.society.mixin;

import com.huntersandgates.society.raid.NativeRaidDebriefs;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.Random;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** A single invocation-scoped observation of the already used native settlement seam. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.hunter.HunterLifeSimulation",remap=false)
public abstract class NativeRaidDebriefMixin {
    @WrapMethod(method="recordRaidProfiles(Ljava/lang/Iterable;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;IZLjava/util/Random;Z)V",
            remap=false,require=1)
    private static void huntersgates$recordActualDebrief(Iterable<UUID> participants,HunterSocietySavedData data,
            int rank,boolean success,Random random,boolean mayInjure,Operation<Void> original) {
        var before=NativeRaidDebriefs.begin(data,participants,rank);
        original.call(participants,data,rank,success,random,mayInjure);
        NativeRaidDebriefs.committed(data,before,rank,success);
    }
}
