package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeSalaryCreditWitness;
import com.huntersandgates.test.NativeWeaponSalaryObservation;
import com.llamalad7.mixinextras.sugar.Local;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.MinecraftServer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Passive observation of the pinned SLHS salary instruction, not its wallet
 * initialization or later market operations. No redirect, cancellation, local
 * reference mutation or replacement financial instruction is used. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.market.HunterMarketManager", remap = false)
public abstract class NativeMarketSalaryObservationMixin {
    @Inject(method = "runDaily(Lnet/minecraft/server/MinecraftServer;J)V",
            at = @At("HEAD"), require = 1, allow = 1, remap = false)
    private static void huntersgates$enterOriginalDaily(MinecraftServer server, long cycle, CallbackInfo callback) {
        NativeWeaponSalaryObservation.enter(server, cycle);
    }

    // Exact pinned bytecode: initializer PUTFIELD132 is ordinal0; salary
    // PUTFIELD190 is ordinal1. Only BEFORE has locals3/7/8/10 in scope.
    @Inject(method = "runDaily(Lnet/minecraft/server/MinecraftServer;J)V",
            at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
                    target = "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;marketGold:J",
                    ordinal = 1, shift = At.Shift.BEFORE), require = 1, allow = 1, remap = false)
    private static void huntersgates$beforeOriginalSalary(MinecraftServer server, long cycle, CallbackInfo callback,
            @Local(index = 3) HunterSocietySavedData data, @Local(index = 7) SocietyHunterProfile profile,
            @Local(index = 8) long income, @Local(index = 10) long cap) {
        if (!NativeWeaponSalaryObservation.tracks(server, profile)) return;
        try {
            var original = new NativeSalaryCreditWitness.Before(server, data, profile,
                    server.overworld().getGameTime(), cycle, profile.marketGold, income, cap, profile.dailySalary,
                    data.getHunterProfile(profile.hunterId) == profile, data.getSimulationCycle() == cycle,
                    profile.status == HunterLifeStatus.ACTIVE, profile.contractSalaryCustomized,
                    profile.rank, profile.level, profile.potential, profile.hunterClass);
            NativeWeaponSalaryObservation.before(server, original, () -> profile.marketGold);
        } catch (RuntimeException | Error failure) {
            NativeWeaponSalaryObservation.unavailable(server, "salary_before_capture", failure);
        }
    }

    @Inject(method = "runDaily(Lnet/minecraft/server/MinecraftServer;J)V",
            at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
                    target = "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;marketGold:J",
                    ordinal = 1, shift = At.Shift.AFTER), require = 1, allow = 1, remap = false)
    private static void huntersgates$afterOriginalSalary(MinecraftServer server, long cycle, CallbackInfo callback) {
        NativeWeaponSalaryObservation.after(server, cycle);
    }

    @Inject(method = "runDaily(Lnet/minecraft/server/MinecraftServer;J)V",
            at = @At("TAIL"), require = 1, allow = 1, remap = false)
    private static void huntersgates$leaveOriginalDaily(MinecraftServer server, long cycle, CallbackInfo callback) {
        NativeWeaponSalaryObservation.leave(server, cycle);
    }
}
