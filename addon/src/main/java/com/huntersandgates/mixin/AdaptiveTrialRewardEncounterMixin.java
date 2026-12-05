package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LevelAccessor;
import net.solocraft.dungeon.runtime.DungeonEncounterRuntime;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DungeonEncounterRuntime.class, remap = false)
public abstract class AdaptiveTrialRewardEncounterMixin {
    @WrapOperation(method = "activate(Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$EncounterState;)Z",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$EncounterState;trackMob(Ljava/util/UUID;)Z", remap = false), remap = false)
    private static boolean hg$rememberOnlyOriginalTrackedPracticeBody(DungeonInstanceSavedData.EncounterState encounter,
            UUID id, Operation<Boolean> original, @Local(argsOnly = true) ServerLevel level,
            @Local(argsOnly = true) DungeonInstanceSavedData.Instance instance, @Local(index = 6) Mob body) {
        boolean tracked = original.call(encounter, id);
        AdaptiveTrialRewards.tracked(level, instance, encounter, body, id, tracked); return tracked;
    }

    @WrapOperation(method = "completeInstance(Lnet/minecraft/server/MinecraftServer;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/CartenonTempleManager;onDungeonBossDefeated(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Ljava/lang/String;Ljava/util/Collection;)Z", remap = false), remap = false)
    private static boolean hg$practiceCannotClearOrOfferCartenon(LevelAccessor level, Entity victim, Entity source,
            String dungeonTag, Collection<ServerPlayer> participants, Operation<Boolean> original,
            @Local(argsOnly = true) DungeonInstanceSavedData.Instance instance) {
        return !AdaptiveTrialRuntime.isTrial(instance) && original.call(level, victim, source, dungeonTag, participants);
    }

    @Inject(method = "setBossKilledCompatibility(Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$practiceCannotSetCampaignCompatibility(ServerPlayer player, CallbackInfo callback) {
        if (AdaptiveTrialRewards.practicePlayer(player)) callback.cancel();
    }
}
