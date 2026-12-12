package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.solocraft.util.TemporaryStatBonusManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native equipment sources construct checked finite BonusSource records. A corrupt
 * permanent input must not reach percentage providers and throw before quote
 * admission. Preserve that raw value; the consuming channel/payment guard rejects it. */
@Mixin(value=TemporaryStatBonusManager.class,remap=false)
public abstract class NativeInvalidStatSourcesMixin {
    @Inject(method="sources(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/util/TemporaryStatBonusManager$Stat;)Ljava/util/List;",
            at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$quarantineMalformedSource(Entity actor,TemporaryStatBonusManager.Stat stat,
            CallbackInfoReturnable<List<TemporaryStatBonusManager.BonusSource>> cir) {
        if(!NativeStatProjectionConfig.enabled() || stat==null) return;
        boolean malformed=!NativeStatProjectionConfig.validStat(TemporaryStatBonusManager.baseValue(actor,stat));
        // Mana Sensitivity also resolves permanent Intelligence while collecting STR.
        if(stat==TemporaryStatBonusManager.Stat.STRENGTH)
            malformed|=!NativeStatProjectionConfig.validStat(TemporaryStatBonusManager.baseValue(actor,TemporaryStatBonusManager.Stat.INTELLIGENCE));
        if(malformed) cir.setReturnValue(List.of());
    }
}
