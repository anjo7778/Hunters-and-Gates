package com.huntersandgates.society.mixin;

import com.huntersandgates.society.life.LifeService;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Decline unsafe personal conflicts; never weaken a native team after its strength was calculated. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", remap = false)
public abstract class LifePartyMixin {
    @Inject(method = "selectTeam(Ljava/util/List;Ljava/util/Set;ILjava/util/Random;)Ljava/util/List;", at = @At("RETURN"), cancellable = true)
    private static void huntersgates$partyCompatibility(List<SocietyHunterProfile> candidates, Set<UUID> assigned,
                                                        int rank, Random random, CallbackInfoReturnable<List<SocietyHunterProfile>> callback) {
        if (!LifeService.partyCompatible(callback.getReturnValue())
                || !com.huntersandgates.society.raid.NativeTacticalReadiness.approveIndependent(callback.getReturnValue(),rank))
            callback.setReturnValue(List.of());
    }
}
