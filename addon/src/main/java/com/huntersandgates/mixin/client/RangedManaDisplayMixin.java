package com.huntersandgates.mixin.client;

import com.huntersandgates.families.sans.client.ranged.RangedHudClient;
import com.huntersandgates.tournament.TournamentSuppression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.solocraft.procedures.IntelligenceUpdateProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** SLR refreshes the displayed maximum on both sides. Only the server knows
 * the earned passive. Preserve the native computation for all other bodies,
 * expired sessions and the integrated server. Never write current MP. */
@Mixin(value=IntelligenceUpdateProcedure.class,remap=false)
public abstract class RangedManaDisplayMixin {
    @ModifyExpressionValue(method="lambda$execute$1",
            at=@At(value="INVOKE",target="Lnet/solocraft/util/ManaRules;maximumMana(Lnet/minecraft/world/entity/Entity;)D"),
            require=1,allow=1)
    private static double huntersgates$observedMaximum(double original,Entity actor){
        if(actor==null||!actor.level().isClientSide()||Minecraft.getInstance().player!=actor)return original;
        // Do not let an earlier uncapped sample overwrite a live tournament limit.
        if(TournamentSuppression.limited(actor))return original;
        var packet=RangedHudClient.observation();
        return packet!=null&&actor.getUUID().equals(packet.owner())?packet.nativeMaximum():original;
    }
}
