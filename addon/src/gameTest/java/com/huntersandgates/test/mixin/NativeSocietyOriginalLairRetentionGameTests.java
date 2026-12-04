package com.huntersandgates.test.mixin;

import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.huntersandgates.equipment.NativeExpansionOutcrops;
import com.huntersandgates.test.NativeSocietyGodAcquisitionGameTests;
import java.util.Collection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.entity.DatapackGateEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Test-only hook. The NativeSociety*GameTests name deliberately follows the
 * existing withoutSociety source exclusion; this class registers no test.
 */
@Mixin(value = NativeExpansionOutcrops.class, remap = false)
public abstract class NativeSocietyOriginalLairRetentionGameTests {
    // TAIL leaves the complete original outcrop callback untouched, then
    // retains the native generated room before the native entry task resumes.
    @Inject(method = "generated(Lnet/solocraft/entity/DatapackGateEntity;Lcom/huntersandgates/equipment/NativeExpansionDepositContext$Binding;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Ljava/util/Collection;Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator$GenerationResult;)V",
            at = @At("TAIL"), remap = false, require = 1)
    private static void huntersgates$retainOriginalLair(DatapackGateEntity gate,
            NativeExpansionDepositContext.Binding before, ServerLevel level, ResourceLocation dungeon,
            Collection<ServerPlayer> entrants, DungeonRuntimeGenerator.GenerationResult generation,
            CallbackInfo callback) {
        NativeSocietyGodAcquisitionGameTests.retainOriginalGeneratedLair(gate, before, level, dungeon, entrants, generation);
    }
}
