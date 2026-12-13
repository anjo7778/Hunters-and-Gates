package com.huntersandgates.families.sans;

import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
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
public final class JudgmentVesselClaim {
    private static final ThreadLocal<Scope> SELECTING=new ThreadLocal<>();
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
                &&com.huntersandgates.release.Alpha1Profile.permitsNewAdvancement("judgment")
                &&owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()&&!owner.isCreative()&&!HunterMana.isFree(owner)
                &&owner.level().dimension().equals(Level.OVERWORLD)&&!JudgmentReturnStore.pending(owner)
                &&JudgmentTrialStore.canRequestNativeJob(owner)
                // An operator-opened native selection is not ordinary earned quest evidence.
                &&!owner.getPersistentData().getBoolean("slr_command_vessel_selection_authorized")
                &&VesselRegistry.byId(JudgmentNativeAccess.SOUL_WARDEN).orElse(null)==JudgmentNativeAccess.definition();
    }
    /** Wrap the actual native selection entry point; all other Vessel requests pass unchanged. */
    public static void select(ServerPlayer owner,String type,String identity,Runnable original){
        if(!isSoulWarden(identity)){original.run();return;}
        // This wrapper can run before the native method's injected admission
        // guard. A deferred request must not reopen selection: the native UI
        // request initializes PlayerPersisted and may consume its open delay.
        if(!com.huntersandgates.release.Alpha1Profile.permitsNewAdvancement("judgment")){
            if(owner!=null&&owner.getServer()!=null&&owner.getServer().isSameThread())
                owner.sendSystemMessage(Component.literal("This class advancement is reserved for a later release. Existing earned jobs are preserved."));
            return;
        }
        if(SELECTING.get()!=null||!ready(owner)||!Vessel.Kind.MONARCH.legacyType().equalsIgnoreCase(type==null?"":type)){
            if(owner!=null&&owner.getServer()!=null&&owner.getServer().isSameThread()){
                owner.sendSystemMessage(Component.literal("Soul Warden requires a native hunter class, earned native Job Change eligibility and a completed Trial of Judgment. Return to the Overworld before claiming."));
                JobChangeQuestManager.requestSelectionScreen(owner);
            }
            return;
        }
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
        if (entity instanceof ServerPlayer player
                && com.huntersandgates.families.sans.ranged.JudgmentAwakening.consumeAssignment(player,vessel))
            return original.getAsBoolean();
        var scope=SELECTING.get();
        if(scope==null||scope.attempted||scope.owner!=entity||vessel!=JudgmentNativeAccess.definition()
                ||!ready(scope.owner))return false;
        scope.attempted=true;
        boolean assigned=original.getAsBoolean();
        scope.assigned=assigned&&VesselRegistry.of(entity).filter(v->v==vessel).isPresent();
        return assigned;
    }
}
