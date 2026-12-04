package com.huntersandgates.mixin;

import com.huntersandgates.integration.NativePendingDungeonBinding;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.IsInDungeonProcedure;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=IsInDungeonProcedure.class,remap=false)
public abstract class NativeDungeonBiomeBindingMixin {
    @WrapOperation(method="lambda$execute$0(ZLnet/minecraft/world/entity/Entity;Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;)V",
        at=@At(value="FIELD",target="Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;dungeoning:Z",opcode=Opcodes.PUTFIELD,remap=false),remap=false,require=1)
    private static void huntersgates$preserveOnlyPendingReset(SololevelingModVariables.PlayerVariables state,
            boolean biomeValue,Operation<Void> original,@Local(argsOnly=true) Entity entity) {
        if(!biomeValue&&state.dungeoning&&entity instanceof ServerPlayer player
                &&player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null)
                    .filter(current->current==state).isPresent()
                &&NativePendingDungeonBinding.preserves(player))return;
        original.call(state,biomeValue);
    }
}
