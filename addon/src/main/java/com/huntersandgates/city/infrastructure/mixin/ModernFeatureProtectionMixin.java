package com.huntersandgates.city.infrastructure.mixin;
import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(WorldGenRegion.class)
public abstract class ModernFeatureProtectionMixin {
    @Inject(method="ensureCanWrite",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$preserveReservedModernVolume(BlockPos position,CallbackInfoReturnable<Boolean> callback){
        var region=(WorldGenRegion)(Object)this;if(!ModernWorldServer.enabled(region.getLevel()))return;
        if(InfrastructureGeneration.prevents(region,position)||!com.huntersandgates.release.Alpha1Profile.reducedRuntime()
                &&com.huntersandgates.transport.service.RailInfrastructureGeneration.prevents(region,position)||RoadConstructionServer.planFor(region.getLevel())
                .map(p->p.reserved(position.getX(),position.getY(),position.getZ())).orElse(false))callback.setReturnValue(false);
    }
}
