package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.api.HunterMana;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.JobChangeQuestManager;

/**
 * A synchronous, one-use authorization for the actual native contributed Vessel
 * selection. SLR performs its own selection authorization, server claim limit,
 * stored identity and job field updates. This never sets native job fields,
 * creates advancement points or invokes the operator selection bypass.
 */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class JudgmentVesselClaim {
    private static final ThreadLocal<Scope> SELECTING=new ThreadLocal<>();
    // Presentation only: no saved opt-in, quest authorization or certificate.
    private static final Map<ServerPlayer,Preparation> PREPARING=new WeakHashMap<>();
    private record Preparation(WeakReference<ServerPlayer> owner,
            WeakReference<ServerGamePacketListenerImpl> connection,ResourceKey<Level> dimension){}
    private static final class Scope {
        final ServerPlayer owner;
        boolean attempted,assigned;
        Scope(ServerPlayer owner){this.owner=owner;}
    }
    private JudgmentVesselClaim(){}
    public static boolean isSoulWarden(String identity){
        return identity!=null&&JudgmentNativeAccess.SOUL_WARDEN.toString().equalsIgnoreCase(identity.trim());
    }
    public static boolean ready(ServerPlayer owner){
        return owner!=null&&owner.getServer()!=null&&owner.getServer().isSameThread()
                &&owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()&&!owner.isCreative()&&!HunterMana.isFree(owner)
                &&owner.level().dimension().equals(Level.OVERWORLD)&&!JudgmentReturnStore.pending(owner)
                &&JudgmentTrialStore.canRequestNativeJob(owner)
                // An operator-opened native selection is not ordinary earned quest evidence.
                &&!owner.getPersistentData().getBoolean("slr_command_vessel_selection_authorized")
                &&VesselRegistry.byId(JudgmentNativeAccess.SOUL_WARDEN).orElse(null)==JudgmentNativeAccess.definition();
    }
    private static boolean mayPrepare(ServerPlayer owner){
        return owner!=null&&owner.getServer()!=null&&owner.getServer().isSameThread()&&owner.connection!=null
                &&owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()&&!owner.isCreative()&&!HunterMana.isFree(owner)
                &&!owner.level().dimension().equals(JudgmentHall.DIMENSION)&&!JudgmentReturnStore.pending(owner)
                &&JudgmentTrialStore.jobReady(owner)
                &&JudgmentTrialStore.read(owner).filter(s->!s.certified(JudgmentTrialProgress.Trial.JOB_CHANGE)).isPresent()
                &&!owner.getPersistentData().getBoolean("slr_command_vessel_selection_authorized")
                &&VesselRegistry.byId(JudgmentNativeAccess.SOUL_WARDEN).orElse(null)==JudgmentNativeAccess.definition();
    }
    /** Read-only validity of this exact original player's opted-in preparation. */
    public static boolean preparing(ServerPlayer owner){
        if(!mayPrepare(owner))return false;
        var value=PREPARING.get(owner);
        return value!=null&&value.owner().get()==owner&&value.connection().get()==owner.connection
                &&value.dimension().equals(owner.level().dimension());
    }
    static void releasePreparation(ServerPlayer owner){
        if(owner!=null&&owner.getServer()!=null&&owner.getServer().isSameThread())PREPARING.remove(owner);
    }
    private static boolean prepare(ServerPlayer owner){
        if(!mayPrepare(owner))return false;
        // Install only around the actual menu send, and roll back any failed
        // delivery/throttle before the original native refusal reopens its UI.
        var previous=PREPARING.put(owner,new Preparation(new WeakReference<>(owner),
                new WeakReference<>(owner.connection),owner.level().dimension()));
        boolean sent=false;
        try{sent=SansMenuNetwork.send(owner,true);}
        catch(RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().warn("Could not open Judgment preparation for {}",owner.getUUID(),failure);
        }finally{
            if(!sent){if(previous==null)PREPARING.remove(owner);else PREPARING.put(owner,previous);}
        }
        if(!sent)return false;
        JobChangeQuestManager.requestSelectionScreen(owner);
        owner.sendSystemMessage(Component.literal("Prepare for Judgment in Sans controls or ordinary play. Preparation grants no job. Use Progression > Vessel selection to return to all native vessel choices."));
        return true;
    }
    /** Wrap the actual native selection entry point; all other Vessel requests pass unchanged. */
    public static void select(ServerPlayer owner,String type,String identity,Runnable original){
        if(!isSoulWarden(identity)){original.run();return;}
        if(SELECTING.get()==null&&Vessel.Kind.MONARCH.legacyType().equalsIgnoreCase(type==null?"":type)
                &&prepare(owner))return;
        if(SELECTING.get()!=null||!ready(owner)||!Vessel.Kind.MONARCH.legacyType().equalsIgnoreCase(type==null?"":type)){
            if(owner!=null&&owner.getServer()!=null&&owner.getServer().isSameThread()){
                owner.sendSystemMessage(Component.literal("Soul Warden requires awakened Sans, earned native Job Change eligibility and a completed Trial of Judgment. Return to the Overworld before claiming."));
                JobChangeQuestManager.requestSelectionScreen(owner);
            }
            return;
        }
        releasePreparation(owner);
        var scope=new Scope(owner);SELECTING.set(scope);
        try{original.run();}finally{SELECTING.remove();}
        // SLR 1.3.3 normally finalizes a contributed job on its next native tick.
        // Close that small stale-selection window with the SAME native finish
        // method, only after this real selection actually assigned our vessel.
        if(scope.assigned&&VesselRegistry.of(owner).filter(v->v==JudgmentNativeAccess.definition()).isPresent()
                &&JobChangeQuestManager.isSelectionPending(owner)&&!JobChangeQuestManager.isFinished(owner))
            JobChangeQuestManager.finish(owner);
    }
    /** Guard the lower-level native assignment API against direct/free grants of Soul Warden. */
    public static boolean assign(Entity entity,Vessel vessel,BooleanSupplier original){
        if(vessel==null||!JudgmentNativeAccess.SOUL_WARDEN.equals(vessel.id()))return original.getAsBoolean();
        var scope=SELECTING.get();
        if(scope==null||scope.attempted||scope.owner!=entity||vessel!=JudgmentNativeAccess.definition()
                ||!ready(scope.owner))return false;
        scope.attempted=true;
        boolean assigned=original.getAsBoolean();
        scope.assigned=assigned&&VesselRegistry.of(entity).filter(v->v==vessel).isPresent();
        return assigned;
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer owner&&PREPARING.containsKey(owner)&&!preparing(owner))
            releasePreparation(owner);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer owner)releasePreparation(owner);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer owner)releasePreparation(owner);
    }
    @SubscribeEvent public static void death(LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer owner)releasePreparation(owner);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){PREPARING.clear();}
}
