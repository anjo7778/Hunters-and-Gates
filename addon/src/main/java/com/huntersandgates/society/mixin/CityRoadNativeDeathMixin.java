package com.huntersandgates.society.mixin;
import com.huntersandgates.citylife.MunicipalRoadDeathRecovery;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LivingEntity.class)
public abstract class CityRoadNativeDeathMixin {
    @Inject(method="die",at=@At("TAIL"))
    private void hg$nativeRoadDeath(DamageSource source,CallbackInfo ci){
        if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalRoadDeathRecovery.nativeDeathCommitted((LivingEntity)(Object)this);
    }
}
