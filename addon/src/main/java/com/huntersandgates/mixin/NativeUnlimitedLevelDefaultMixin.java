package com.huntersandgates.mixin;

import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.LevelCapRules;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

/** Use SLR's existing unlimited rule for new worlds. Explicit serialized world
 * rules, native level costs, rank transitions and progression remain native. */
@Mixin(value = SololevelingModGameRules.class, remap = false)
public abstract class NativeUnlimitedLevelDefaultMixin {
    @ModifyArg(method = "<clinit>", index = 0,
            slice = @Slice(
                    from = @At(value = "CONSTANT", args = "stringValue=soloLevelingLevelCap", remap = false),
                    to = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC, target =
                            "Lnet/solocraft/init/SololevelingModGameRules;SOLO_LEVELING_LEVEL_CAP:Lnet/minecraft/world/level/GameRules$Key;",
                            remap = false)),
            at = @At(value = "INVOKE", target =
                    "Lnet/minecraft/world/level/GameRules$IntegerValue;create(I)Lnet/minecraft/world/level/GameRules$Type;",
                    remap = false),
            remap = false, require = 1, allow = 1)
    private static int huntersgates$defaultToNativeUnlimited(int nativeDefault) {
        return LevelCapRules.UNLIMITED;
    }
}
