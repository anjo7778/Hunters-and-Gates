package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.UncappedProgressionHudProbe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Read-only capture of strings the pinned optional SLS renderer actually requests. */
@Pseudo @Mixin(targets="com.nexs.sls.client.hud.StatusWindow",remap=false)
public abstract class NativeStatHudObservationMixin {
    @WrapOperation(method="render",at=@At(value="INVOKE",target="Lnet/solocraft/procedures/ReturnStrengthProcedure;execute(Lnet/minecraft/world/entity/Entity;)Ljava/lang/String;"),require=1,allow=1)
    private String strength(Entity actor,Operation<String> original){var value=original.call(actor);UncappedProgressionHudProbe.text("strength",value);return value;}
    @WrapOperation(method="render",at=@At(value="INVOKE",target="Lnet/solocraft/procedures/ReturnAgilityProcedure;execute(Lnet/minecraft/world/entity/Entity;)Ljava/lang/String;"),require=1,allow=1)
    private String agility(Entity actor,Operation<String> original){var value=original.call(actor);UncappedProgressionHudProbe.text("agility",value);return value;}
    @WrapOperation(method="render",at=@At(value="INVOKE",target="Lnet/solocraft/procedures/ReturnPerceptionProcedure;execute(Lnet/minecraft/world/entity/Entity;)Ljava/lang/String;"),require=1,allow=1)
    private String perception(Entity actor,Operation<String> original){var value=original.call(actor);UncappedProgressionHudProbe.text("perception",value);return value;}
    @WrapOperation(method="render",at=@At(value="INVOKE",target="Lnet/solocraft/procedures/ReturnVitalityProcedure;execute(Lnet/minecraft/world/entity/Entity;)Ljava/lang/String;"),require=1,allow=1)
    private String vitality(Entity actor,Operation<String> original){var value=original.call(actor);UncappedProgressionHudProbe.text("vitality",value);return value;}
    @WrapOperation(method="render",at=@At(value="INVOKE",target="Lnet/solocraft/procedures/ReturnIntelligenceProcedure;execute(Lnet/minecraft/world/entity/Entity;)Ljava/lang/String;"),require=1,allow=1)
    private String intelligence(Entity actor,Operation<String> original){var value=original.call(actor);UncappedProgressionHudProbe.text("intelligence",value);return value;}
    @WrapOperation(method="render",at=@At(value="INVOKE",target="Lnet/solocraft/procedures/ReturnSPProcedure;execute(Lnet/minecraft/world/entity/Entity;)Ljava/lang/String;"),require=1,allow=1)
    private String points(Entity actor,Operation<String> original){var value=original.call(actor);UncappedProgressionHudProbe.text("points",value);return value;}
}
