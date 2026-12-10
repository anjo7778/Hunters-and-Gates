package com.huntersandgates.society.mixin;
import com.huntersandgates.citylife.MunicipalRoadDeathRecovery;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Mob.class)
public abstract class CityRoadNativeToolDeathMixin {
    @Inject(method="getEquipmentDropChance",at=@At("HEAD"),cancellable=true)
    private void hg$retainOriginalRoadTool(EquipmentSlot slot,CallbackInfoReturnable<Float> ci){
        if(net.neoforged.fml.ModList.get().isLoaded("hunter_society")&&MunicipalRoadDeathRecovery.retainsLeasedTool((Mob)(Object)this,slot))ci.setReturnValue(0f);
    }
}
