package com.huntersandgates.mixin;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.tournament.TournamentSuppression;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.skill.HunterAbilityRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** SLR 1.3.3 starts cooldown even after executor noEffect(). Reject incompatible
 * native action overlap before the registered cast transaction. Only already
 * learned, eligible contributed abilities are intercepted. Return handled=true
 * so native dispatch does not reinterpret the refused ability as unregistered.
 * Tournament rejection retains priority and unrelated SLR skills remain native. */
@Mixin(value=HunterAbilityRegistry.class,remap=false,priority=900)
public abstract class NativeActionCastMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$nativeActionPreflight(Entity actor,String name,CallbackInfoReturnable<Boolean> callback){
        if(!(actor instanceof ServerPlayer player)||player.level().isClientSide||name==null)return;
        if(com.huntersandgates.endgame.PrivateSanctuary.isSanctuary(player.level())){
            NativeActionCastGate.refused(player,"Combat abilities are disabled in the private sanctuary.");
            callback.setReturnValue(true);return;
        }
        if(!TournamentSuppression.allowsNativeSkill(player,name))return;
        var ability=HunterAbilityRegistry.byName(name).orElse(null);
        if(ability==null||!ability.id().getNamespace().equals(HuntersGates.ID))return;
        var definition=PowerAbilities.byId(ability.id().getPath());
        if(definition!=null&&com.huntersandgates.families.sans.SansV2Powers.retired(definition.id())){
            NativeActionCastGate.refused(player,"This legacy technique is retired in Sans V2. Open /huntersans menu.");
            callback.setReturnValue(true);return;
        }
        if(definition!=null&&com.huntersandgates.families.sans.SansV2Powers.parent(definition.id())
                .filter(power->power==com.huntersandgates.families.sans.SansV2Powers.SOUL_RESTORATION).isPresent()
                &&net.solocraft.api.AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,"sans_v2_recovery")){
            NativeActionCastGate.refused(player,"Soul Restoration profiles share the native recovery cooldown.");callback.setReturnValue(true);return;
        }
        if(definition==null||!NativeHunterAccess.hasLearned(player,definition.name())||!PowerCombat.eligible(player,definition.family()))return;
        if(!com.huntersandgates.families.sans.JudgmentHall.permitsAbilityAdmission(player,definition.id())){
            NativeActionCastGate.refused(player,"The announced Judgment sanctuary protects its guardians. Hold offensive casts until it ends.");
            callback.setReturnValue(true);return;
        }
        String reason=NativeActionCastGate.reason(player);
        if(reason!=null){
            NativeActionCastGate.refused(player,reason);
            callback.setReturnValue(true);
        }
    }
}
