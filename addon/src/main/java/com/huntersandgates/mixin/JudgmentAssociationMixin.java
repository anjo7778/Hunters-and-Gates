package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.ranged.JudgmentAwakening;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.HunterEvaluationManager;
import net.solocraft.network.SololevelingModVariables;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=HunterEvaluationManager.class,remap=false)
abstract class JudgmentAssociationMixin {
    @Inject(method="accept",at=@At(value="INVOKE",target="Lnet/solocraft/util/HunterEvaluationManager;commitInitial(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/nbt/CompoundTag;Lnet/solocraft/util/HunterEvaluationManager$Session;)V"),cancellable=true)
    private static void hg$preflight(ServerPlayer p,CompoundTag root,@Coerce Object session,long time,CallbackInfoReturnable<Boolean> ci) {
        if (JudgmentAwakening.selected(p) && (root.getBoolean("InitialComplete") || !JudgmentAwakening.available(p))) {
            p.sendSystemMessage(Component.literal("Judgment registration unavailable. Check survival mode, existing identity and the server vessel limit."));
            ci.setReturnValue(false);
        }
    }
    @Inject(method="resolvedEvaluationRank",at=@At("RETURN"),cancellable=true)
    private static void hg$provisional(ServerPlayer p,SololevelingModVariables.PlayerVariables vars,int rank,CallbackInfoReturnable<Integer> ci) {
        if (ci.getReturnValueI()>0 && JudgmentAwakening.selected(p)
                && !com.huntersandgates.integration.NativeHunterAccess.isAwakened(p)) ci.setReturnValue(1);
    }
    @WrapOperation(method="commitInitial",at=@At(value="INVOKE",target="Lnet/solocraft/util/HunterEvaluationRewardService;applyInitialRewards(Lnet/minecraft/server/level/ServerPlayer;IILnet/minecraft/nbt/CompoundTag;)Z"))
    private static boolean hg$register(ServerPlayer p,int type,int rank,CompoundTag root,Operation<Boolean> original) {
        boolean result = original.call(p,type,rank,root);
        JudgmentAwakening.complete(p,root,rank);
        return result;
    }
    @WrapOperation(method="commitInitial",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;displayClientMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private static void hg$report(ServerPlayer p,Component message,boolean overlay,Operation<Void> original) {
        original.call(p,JudgmentAwakening.awakened(p) ? Component.literal(JudgmentAwakening.REPORT) : message,overlay);
    }
}
