package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.CityLifeService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe committed native escape tagging and resolved native combat; never replace the gate ecology owner. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateBreakResponseManager",remap=false)
public abstract class CityGateBreakMixin {
    @Inject(method="tagEscapedMob",at=@At("RETURN"))
    private static void hg$actualEscapedThreat(Mob mob,UUID incident,int rank,String name,BlockPos origin,CallbackInfo callback){
        if(mob.level() instanceof ServerLevel level)CityLifeService.observedGateBreak(level,incident,origin);
    }
    @Inject(method="resolveIncident",at=@At("RETURN"))
    private static void hg$nativeResolution(MinecraftServer server,HunterSocietySavedData data,@Coerce Object incident,long tick,CallbackInfo callback){
        CityLifeService.resolvedGateBreak(server,((CityGateIncidentAccessor)incident).hg$cityIncidentId());
    }
}
