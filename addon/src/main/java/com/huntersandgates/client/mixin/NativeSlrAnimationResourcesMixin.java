package com.huntersandgates.client.mixin;

import com.huntersandgates.client.NativeSlrAnimationRepair;
import com.huntersandgates.release.Alpha1Profile;
import java.nio.charset.StandardCharsets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.loading.FileLoader;

/** Observe only the selected original resource. GeckoLib still performs its normal parse and bake. */
@Mixin(value = FileLoader.class, remap = false)
abstract class NativeSlrAnimationResourcesMixin {
    @Inject(method = "getFileContents(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/server/packs/resources/ResourceManager;)Ljava/lang/String;",
            at = @At("RETURN"), cancellable = true, require = 1)
    private static void huntersgates$originalAnimationChannels(ResourceLocation resource, ResourceManager resources,
                                                               CallbackInfoReturnable<String> callback) {
        if (!Alpha1Profile.reducedRuntime() || !NativeSlrAnimationRepair.isTarget(resource.toString())) return;
        var result = NativeSlrAnimationRepair.repair(true, resource.toString(), callback.getReturnValue(), () -> {
            try (var input = resources.getResourceOrThrow(ResourceLocation.parse(NativeSlrAnimationRepair.BERU_DONOR_RESOURCE)).open()) {
                // The donor is exactly 91,029 bytes. An oversized or replaced resource cannot qualify.
                return new String(input.readNBytes(91_030), StandardCharsets.UTF_8);
            }
        });
        if (!result.changed()) return;
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_ALPHA1_ANIMATION_REPAIR: {}; source {}; corrected {}; restored {}; omitted {}; preserved {}",
                resource, result.inputSha256(), result.outputSha256(), result.restoredChannels(),
                result.omittedChannels(), result.preservedChannels());
        callback.setReturnValue(result.contents());
    }
}
