package com.huntersandgates.society.mixin;

import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.solocraft.guild.GuildData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A memory is created only after the native owner records a real changed outcome counter. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.hunter.HunterLifeSimulation", remap = false)
public abstract class LifeOutcomeMixin {
    @Unique private static final ThreadLocal<ArrayDeque<Map<UUID, LifeService.OutcomeCounters>>> huntersgates$training = ThreadLocal.withInitial(ArrayDeque::new);
    @Unique private static final ThreadLocal<ArrayDeque<Map<UUID, LifeService.OutcomeCounters>>> huntersgates$raids = ThreadLocal.withInitial(ArrayDeque::new);

    @Inject(method = "runTraining(Lnet/solocraft/guild/GuildData;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Ljava/util/Random;)I", at = @At("HEAD"))
    private static void huntersgates$trainingStarted(GuildData guild, HunterSocietySavedData data, Random random,
                                                     CallbackInfoReturnable<Integer> callback) {
        var stack = huntersgates$training.get(); if (stack.size() >= 8) stack.clear();
        stack.push(LifeService.counters(data, guild.hunters.stream().map(hunter -> hunter.id).limit(64).toList()));
    }

    @Inject(method = "runTraining(Lnet/solocraft/guild/GuildData;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Ljava/util/Random;)I", at = @At("RETURN"))
    private static void huntersgates$trainingCompleted(GuildData guild, HunterSocietySavedData data, Random random,
                                                       CallbackInfoReturnable<Integer> callback) {
        var stack = huntersgates$training.get(); if (stack.isEmpty()) return;
        var before = stack.pop();
        LifeService.recordSharedActivity(data, List.copyOf(before.keySet()), LifeState.Activity.TRAINING, before);
        if (stack.isEmpty()) huntersgates$training.remove();
    }

    @Inject(method = "recordRaidProfiles(Ljava/lang/Iterable;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;IZLjava/util/Random;Z)V", at = @At("HEAD"))
    private static void huntersgates$raidStarted(Iterable<UUID> participants, HunterSocietySavedData data,
                                                int rank, boolean success, Random random, boolean mayInjure, CallbackInfo callback) {
        var stack = huntersgates$raids.get(); if (stack.size() >= 8) stack.clear();
        stack.push(LifeService.counters(data, participants));
    }

    @Inject(method = "recordRaidProfiles(Ljava/lang/Iterable;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;IZLjava/util/Random;Z)V", at = @At("RETURN"))
    private static void huntersgates$raidCompleted(Iterable<UUID> participants, HunterSocietySavedData data,
                                                  int rank, boolean success, Random random, boolean mayInjure, CallbackInfo callback) {
        var stack = huntersgates$raids.get(); if (stack.isEmpty()) return;
        var before = stack.pop();
        LifeService.recordSharedActivity(data, List.copyOf(before.keySet()),
                success ? LifeState.Activity.RAID_SUCCESS : LifeState.Activity.RAID_FAILURE, before);
        com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.afterNativeRaid(data,before);
        if (stack.isEmpty()) huntersgates$raids.remove();
    }
}
