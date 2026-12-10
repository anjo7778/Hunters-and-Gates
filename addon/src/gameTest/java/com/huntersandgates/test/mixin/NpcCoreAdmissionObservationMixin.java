package com.huntersandgates.test.mixin;

import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.test.NpcCoreCollectionObservation;
import java.util.UUID;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Return ordinals are pinned to the original 88998 method bytecode, without replaying authority checks. */
@Mixin(targets="com.huntersandgates.equipment.NativeAegisDiscovery",remap=false)
abstract class NpcCoreAdmissionObservationMixin {
    @Inject(method="npcTick",at=@At("HEAD"),require=1,allow=1)
    private static void huntersgates$hook(EntityTickEvent.Post event,CallbackInfo callback){NpcCoreCollectionObservation.hook(event.getEntity());}
    @Inject(method="npcParty",at=@At(value="RETURN",ordinal=0),require=1,allow=1)
    private static void huntersgates$npcParty0(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"npcParty.no_witness",callback.getReturnValue()!=null);
    }
    @Inject(method="npcParty",at=@At(value="RETURN",ordinal=1),require=1,allow=1)
    private static void huntersgates$npcParty1(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"npcParty.changed_player_session",callback.getReturnValue()!=null);
    }
    @Inject(method="npcParty",at=@At(value="RETURN",ordinal=2),require=1,allow=1)
    private static void huntersgates$npcParty2(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"npcParty.session_rejected",callback.getReturnValue()!=null);
    }
    @Inject(method="npcParty",at=@At(value="RETURN",ordinal=3),require=1,allow=1)
    private static void huntersgates$npcParty3(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"npcParty.changed_identity",callback.getReturnValue()!=null);
    }
    @Inject(method="npcParty",at=@At(value="RETURN",ordinal=4),require=1,allow=1)
    private static void huntersgates$npcParty4(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"npcParty.changed_loaded_gate",callback.getReturnValue()!=null);
    }
    @Inject(method="npcParty",at=@At(value="RETURN",ordinal=5),require=1,allow=1)
    private static void huntersgates$npcParty5(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"npcParty.removed_original_gate",callback.getReturnValue()!=null);
    }
    @Inject(method="npcParty",at=@At(value="RETURN",ordinal=6),require=1,allow=1)
    private static void huntersgates$npcParty6(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"npcParty.accepted",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=0),require=1,allow=1)
    private static void huntersgates$sessionParty0(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.body_eligibility",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=1),require=1,allow=1)
    private static void huntersgates$sessionParty1(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.helper_tags",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=2),require=1,allow=1)
    private static void huntersgates$sessionParty2(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.profile",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=3),require=1,allow=1)
    private static void huntersgates$sessionParty3(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.player_survival",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=4),require=1,allow=1)
    private static void huntersgates$sessionParty4(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.active_session",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=5),require=1,allow=1)
    private static void huntersgates$sessionParty5(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.instance_or_room",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=6),require=1,allow=1)
    private static void huntersgates$sessionParty6(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.helper_roster",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=7),require=1,allow=1)
    private static void huntersgates$sessionParty7(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.body_roster",callback.getReturnValue()!=null);
    }
    @Inject(method="sessionParty",at=@At(value="RETURN",ordinal=8),require=1,allow=1)
    private static void huntersgates$sessionParty8(HunterEntity hunter,UUID instance,CallbackInfoReturnable<NativeAegisDiscovery.NpcParty> callback){
        NpcCoreCollectionObservation.admission(hunter,"sessionParty.exact_body_row",callback.getReturnValue()!=null);
    }
    @Inject(method="npcCoreOwner",at=@At("RETURN"),require=5,allow=5)
    private static void huntersgates$owner(HunterEntity hunter,ItemEntity drop,CallbackInfoReturnable<UUID> callback){
        NpcCoreCollectionObservation.owner(hunter,drop,callback.getReturnValue());
    }
}
