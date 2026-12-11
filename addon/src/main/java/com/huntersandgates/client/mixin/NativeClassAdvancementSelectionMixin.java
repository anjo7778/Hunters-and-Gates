package com.huntersandgates.client.mixin;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.release.Alpha1Profile;
import java.util.List;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.client.gui.system.VesselSelectionScreen;
import net.solocraft.util.VesselManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the native selection screen, native packets and native claim counts.
 * Only its displayed new-job list changes under the isolated release profile. */
@Mixin(value = VesselSelectionScreen.class, remap = false)
abstract class NativeClassAdvancementSelectionMixin {
    @Shadow private List<VesselManager.VesselDefinition> listedVessels;
    @Shadow private int[] claimCounts;

    @Inject(method = "buildListedVessels()Ljava/util/List;", at = @At("RETURN"), cancellable = true)
    private static void huntersgates$availableClassRoutes(CallbackInfoReturnable<List<VesselManager.VesselDefinition>> callback) {
        if (!Alpha1Profile.scopedAcquisitions()) return;
        callback.setReturnValue(callback.getReturnValue().stream().filter(definition ->
                HunterAdvancements.permitsNewVessel(VesselRegistry.byStoredIdentity(definition.identity()).orElse(null))).toList());
    }

    @Inject(method = "claimCount(I)I", at = @At("HEAD"), cancellable = true)
    private void huntersgates$originalClaimIndex(int index, CallbackInfoReturnable<Integer> callback) {
        if (!Alpha1Profile.scopedAcquisitions()) return;
        // SLR's server sends counts in its original definitions order. A filtered
        // display index must never read some other job's count or free its slot.
        int original = index >= 0 && index < listedVessels.size()
                ? VesselManager.definitions().indexOf(listedVessels.get(index)) : -1;
        callback.setReturnValue(original >= 0 && original < claimCounts.length ? claimCounts[original] : 0);
    }
}
