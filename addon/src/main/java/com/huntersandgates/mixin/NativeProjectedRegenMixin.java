package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.ManaRegenProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserve native suppression, finite flat modifiers, capacity clamping and
 * actual-gain stage hooks. Malformed saved numbers remain intact; they cannot
 * reach original non-finite paths that poison MP or convert invalid balances into full MP. */
@Mixin(value = ManaRegenProcedure.class, remap = false)
public abstract class NativeProjectedRegenMixin {
    @Inject(method="execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/entity/Entity;)V",
            at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$preserveMalformedMana(Event event,Entity actor,CallbackInfo ci) {
        if(!NativeStatProjectionConfig.enabled()||actor==null)return;
        var capability=actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if(capability==null||capability.isEmpty())return;
        var state=capability.get();
        if(!Double.isFinite(state.MP)||state.MP<0||!Double.isFinite(state.Mana)||state.Mana<0)ci.cancel();
    }

    @ModifyExpressionValue(method="execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/entity/Entity;)V",
            at=@At(value="FIELD",target="Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;manaregen:D"),
            require=1,allow=1)
    private static double hg$quarantineMalformedFlatRegen(double original) {
        return NativeStatProjectionConfig.enabled()&&!Double.isFinite(original)?0:original;
    }

    @WrapOperation(method = "execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/TemporaryStatBonusManager;effectiveIntelligence(Lnet/minecraft/world/entity/Entity;)D"), require = 1, allow = 1)
    private static double hg$uncappedRegenIntelligence(Entity actor, Operation<Double> original) {
        return NativeStatProjectionConfig.linear(original.call(actor));
    }
}
