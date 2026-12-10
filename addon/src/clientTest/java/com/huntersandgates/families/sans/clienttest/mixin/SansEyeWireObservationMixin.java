package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.appearance.SansEyeStateNetwork;
import com.huntersandgates.appearance.ClientReceiptClock;
import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.client.appearance.ClientEyeCues;
import com.huntersandgates.families.sans.clienttest.SansEyeClientProbe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Passive receipt from the unchanged production decoded-packet handler. */
@Mixin(value=ClientEyeCues.class,remap=false)
public abstract class SansEyeWireObservationMixin {
    @Shadow private static ClientLevel level;
    @Shadow @Final private static Map<AbstractClientPlayer,?> settings;
    @Shadow @Final private static ClientReceiptClock receiptClock;
    @Unique private static boolean huntersgates$snapshotAccessAttempted;
    @Unique private static Class<?> huntersgates$snapshotClass;
    @Unique private static MethodHandle huntersgates$snapshotState,huntersgates$snapshotReceived;
    @Unique private static String huntersgates$snapshotAccessFailure="";
    @Unique private static AbstractClientPlayer huntersgates$receivePlayer,huntersgates$tickPlayer;
    @Unique private static Object huntersgates$receiveRawBefore,huntersgates$tickRawBefore;
    @Unique private static SansEyeClientProbe.NativeSnapshot huntersgates$receiveBefore,huntersgates$tickBefore;

    @Inject(method="receive",at=@At("HEAD"))
    private static void huntersgates$observeBeforeEyeState(SansEyeStateNetwork.State state,CallbackInfo ci){
        huntersgates$receiveBefore=null;huntersgates$receiveRawBefore=null;huntersgates$receivePlayer=null;
        if(!SansEyeClientProbe.nativeReceiveDiagnosticsActive(state))return;
        try{
            huntersgates$receivePlayer=Minecraft.getInstance().player;
            huntersgates$receiveRawBefore=settings.get(huntersgates$receivePlayer);
            huntersgates$receiveBefore=huntersgates$nativeSnapshot(huntersgates$receivePlayer,huntersgates$receiveRawBefore);
        }catch(Throwable error){SansEyeClientProbe.nativeDiagnosticError("receive_before",error);}
    }

    // current() first reads sources, then settings. Observe the actual second Map.get,
    // invoke it exactly once, and retain its unmodified immutable snapshot or null.
    @WrapOperation(method="current",at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;",ordinal=1))
    private static Object huntersgates$observeOriginalSettingsLookup(Map<?,?> map,Object key,Operation<Object> original){
        Object snapshot=original.call(map,key);
        SansEyeClientProbe.actualSettingsLookup(key,snapshot);
        if(key instanceof AbstractClientPlayer player && SansEyeClientProbe.nativeLookupDiagnosticsActive(player)){
            try{SansEyeClientProbe.nativeLookup(player,huntersgates$nativeSnapshot(player,snapshot));}
            catch(Throwable error){SansEyeClientProbe.nativeDiagnosticError("cue_lookup",error);}
        }
        return snapshot;
    }
    @Inject(method="receive",at=@At("RETURN"))
    private static void huntersgates$observeEyeState(SansEyeStateNetwork.State state,CallbackInfo ci){
        SansEyeClientProbe.received(state);
        try{
            if(huntersgates$receiveBefore!=null){
                Object after=settings.get(huntersgates$receivePlayer);
                SansEyeClientProbe.nativeReceive(state,huntersgates$receiveBefore,
                        huntersgates$nativeSnapshot(huntersgates$receivePlayer,after),after!=huntersgates$receiveRawBefore);
            }
        }catch(Throwable error){SansEyeClientProbe.nativeDiagnosticError("receive_after",error);}
        finally{huntersgates$receiveBefore=null;huntersgates$receiveRawBefore=null;huntersgates$receivePlayer=null;}
    }
    @Inject(method="current(Lnet/minecraft/client/player/AbstractClientPlayer;)Lcom/huntersandgates/appearance/SansEyePulse$Cue;",at=@At("RETURN"))
    private static void huntersgates$observeActualEyeCue(AbstractClientPlayer player,CallbackInfoReturnable<SansEyePulse.Cue> ci){
        SansEyeClientProbe.returnedCue(player,ci.getReturnValue());
        SansEyeClientProbe.actualCueReturn(player,ci.getReturnValue(),level);
    }
    @Inject(method="tick",at=@At("HEAD"))
    private static void huntersgates$observeBeforeEyeTick(ClientTickEvent.Post event,CallbackInfo ci){
        huntersgates$tickBefore=null;huntersgates$tickRawBefore=null;huntersgates$tickPlayer=null;
        if(!SansEyeClientProbe.nativeDiagnosticsActive())return;
        try{
            huntersgates$tickPlayer=Minecraft.getInstance().player;
            huntersgates$tickRawBefore=huntersgates$tickPlayer==null?null:settings.get(huntersgates$tickPlayer);
            huntersgates$tickBefore=huntersgates$nativeSnapshot(huntersgates$tickPlayer,huntersgates$tickRawBefore);
        }catch(Throwable error){SansEyeClientProbe.nativeDiagnosticError("tick_before",error);}
    }
    @Inject(method="tick",at=@At("RETURN"))
    private static void huntersgates$observeAfterEyeTick(ClientTickEvent.Post event,CallbackInfo ci){
        try{
            if(huntersgates$tickBefore!=null){
                Object after=huntersgates$tickPlayer==null?null:settings.get(huntersgates$tickPlayer);
                SansEyeClientProbe.nativeTick(huntersgates$tickBefore,huntersgates$nativeSnapshot(huntersgates$tickPlayer,after),
                        after!=huntersgates$tickRawBefore);
            }
        }catch(Throwable error){SansEyeClientProbe.nativeDiagnosticError("tick_after",error);}
        finally{huntersgates$tickBefore=null;huntersgates$tickRawBefore=null;huntersgates$tickPlayer=null;}
    }

    /** Observe actual cue lookups and bounded receive/tick snapshots; do not re-read the cue's map entry. */
    @Unique private static SansEyeClientProbe.NativeSnapshot huntersgates$nativeSnapshot(AbstractClientPlayer player,Object snapshot){
        var mc=Minecraft.getInstance();var nativeWorld=level;var clientWorld=mc.level;
        var tracked=nativeWorld==null||player==null?null:nativeWorld.getEntity(player.getId());
        SansEyeStateNetwork.State state=null;boolean fresh45=false,fresh80=false,readable=true;
        if(snapshot!=null){
            if(!huntersgates$snapshotAccessAttempted){
                huntersgates$snapshotAccessAttempted=true;huntersgates$snapshotClass=snapshot.getClass();
                try{
                    // This helper is merged into ClientEyeCues, the enclosing class of its private Snapshot record.
                    var lookup=MethodHandles.privateLookupIn(huntersgates$snapshotClass,MethodHandles.lookup());
                    huntersgates$snapshotState=lookup.findVirtual(huntersgates$snapshotClass,"state",MethodType.methodType(SansEyeStateNetwork.State.class))
                            .asType(MethodType.methodType(SansEyeStateNetwork.State.class,Object.class));
                    huntersgates$snapshotReceived=lookup.findVirtual(huntersgates$snapshotClass,"received",MethodType.methodType(ClientReceiptClock.Receipt.class))
                            .asType(MethodType.methodType(ClientReceiptClock.Receipt.class,Object.class));
                }catch(Throwable error){huntersgates$snapshotAccessFailed(error);}
            }
            readable=huntersgates$snapshotState!=null&&snapshot.getClass()==huntersgates$snapshotClass;
            if(readable)try{
                state=(SansEyeStateNetwork.State)huntersgates$snapshotState.invokeExact(snapshot);
                var receipt=(ClientReceiptClock.Receipt)huntersgates$snapshotReceived.invokeExact(snapshot);
                fresh45=receiptClock.fresh(receipt,45);fresh80=receiptClock.fresh(receipt,80);
            }catch(Throwable error){readable=false;huntersgates$snapshotAccessFailed(error);}
        }
        return new SansEyeClientProbe.NativeSnapshot(System.identityHashCode(nativeWorld),System.identityHashCode(clientWorld),
                player==null?0:System.identityHashCode(player.level()),nativeWorld!=null,nativeWorld!=null&&nativeWorld==clientWorld,
                nativeWorld!=null&&player!=null&&nativeWorld==player.level(),player!=null,player!=null&&player==mc.player,
                tracked!=null,player!=null&&tracked==player,player!=null&&player.isRemoved(),player!=null&&player.isAlive(),
                settings.size(),snapshot!=null,readable,state,player!=null&&state!=null&&state.entityId()==player.getId()&&state.owner().equals(player.getUUID()),
                fresh45,fresh80,nativeWorld==null?-1:nativeWorld.getGameTime(),clientWorld==null?-1:clientWorld.getGameTime(),
                snapshot!=null&&!readable?huntersgates$snapshotAccessFailure:"");
    }
    @Unique private static void huntersgates$snapshotAccessFailed(Throwable error){
        if(huntersgates$snapshotAccessFailure.isEmpty()){
            huntersgates$snapshotAccessFailure=error.getClass().getName();SansEyeClientProbe.nativeDiagnosticError("snapshot_getters",error);
        }
        huntersgates$snapshotState=null;huntersgates$snapshotReceived=null;
    }
}
