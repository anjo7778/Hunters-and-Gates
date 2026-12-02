package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.CityPhysicalAudit;
import com.huntersandgates.worldgen.CityFoundations;
import com.huntersandgates.worldgen.CityGenerationDomains;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Plain observations only, available in explicitly enabled disposable client fixtures. */
@Mixin(value = CityFoundations.class, remap = false)
public abstract class CityFoundationEvidenceMixin {
    @Inject(method = "prepare(Lnet/minecraft/server/level/ServerLevel;Lcom/huntersandgates/worldgen/CityGenerationDomains$Domain;Ljava/util/Map;)V",
            at = @At("RETURN"), require = 1, allow = 1)
    private static void huntersgates$captureOriginalColumns(ServerLevel level, CityGenerationDomains.Domain domain,
                                                           Map<Long, ChunkAccess> prepared, CallbackInfo callback) {
        CityPhysicalAudit.prepared(level, domain, prepared);
    }

    @Inject(method = "complete(Lcom/huntersandgates/worldgen/CityFoundations$Scope;)Lcom/huntersandgates/worldgen/CityFoundations$Result;",
            at = @At("RETURN"), require = 3, allow = 3)
    private static void huntersgates$captureCompletedSupport(CityFoundations.Scope scope,
                                                            CallbackInfoReturnable<CityFoundations.Result> callback) {
        CityPhysicalAudit.completed(scope, callback.getReturnValue());
    }
}
