package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeSocietySparringGameTests;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Copy-only original admission and successful resolution clocks; no production learning-state access. */
@Mixin(value=TournamentService.class,remap=false)
public abstract class NativeSparringBoutObservationMixin {
    @Inject(method="begin(Lnet/minecraft/server/MinecraftServer;Lcom/huntersandgates/tournament/TournamentState$Event;Lcom/huntersandgates/tournament/TournamentState$Match;J)V",at=@At("RETURN"),require=1)
    private static void hg$originalBout(MinecraftServer server,TournamentState.Event event,TournamentState.Match match,long tick,CallbackInfo ci){
        NativeSocietySparringGameTests.actualBoutBegan(server,event,match,tick);
    }
    @WrapOperation(method="finish(Lnet/minecraft/server/MinecraftServer;Lcom/huntersandgates/tournament/TournamentService$Bout;Ljava/util/UUID;Lcom/huntersandgates/tournament/TournamentState$Outcome;)V",at=@At(value="INVOKE",target="Lcom/huntersandgates/tournament/TournamentState;resolve(Ljava/util/UUID;Ljava/util/UUID;Ljava/util/UUID;Lcom/huntersandgates/tournament/TournamentState$Outcome;JZ)Z"),require=1,allow=1)
    private static boolean hg$originalTerminal(TournamentState state,UUID event,UUID match,UUID winner,TournamentState.Outcome outcome,
                                              long tick,boolean contested,Operation<Boolean> original){
        boolean result=original.call(state,event,match,winner,outcome,tick,contested);
        if(result)NativeSocietySparringGameTests.actualOriginalResolution(state,event,match,tick);
        return result;
    }
}
