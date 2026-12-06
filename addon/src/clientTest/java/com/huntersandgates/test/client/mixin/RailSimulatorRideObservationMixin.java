package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RailAdmissionBoundaryObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;

/** Exact original native map put/remove boundaries, scoped only by already-observed identities. */
@Mixin(targets="org.mtr.core.simulation.Simulator",remap=false)
public abstract class RailSimulatorRideObservationMixin {
    @WrapMethod(method="ride(Ljava/util/UUID;J)V",require=1,allow=1)
    private void huntersgates$ride(UUID player,long vehicle,Operation<Void> original){
        RailAdmissionBoundaryObservation.Token capture=null;
        try{capture=RailAdmissionBoundaryObservation.beginRide(this,player,vehicle);}
        catch(Throwable ignored){RailAdmissionBoundaryObservation.unavailable();}
        boolean returned=false;
        try{original.call(player,vehicle);returned=true;}
        finally{
            try{RailAdmissionBoundaryObservation.endMutation(capture,returned);}
            catch(Throwable ignored){RailAdmissionBoundaryObservation.unavailable();}
            finally{RailAdmissionBoundaryObservation.cancelIfPending(capture);}
        }
    }

    @WrapMethod(method="stopRiding(Ljava/util/UUID;)V",require=1,allow=1)
    private void huntersgates$stopRiding(UUID player,Operation<Void> original){
        RailAdmissionBoundaryObservation.Token capture=null;
        try{capture=RailAdmissionBoundaryObservation.beginStopRiding(this,player);}
        catch(Throwable ignored){RailAdmissionBoundaryObservation.unavailable();}
        boolean returned=false;
        try{original.call(player);returned=true;}
        finally{
            try{RailAdmissionBoundaryObservation.endMutation(capture,returned);}
            catch(Throwable ignored){RailAdmissionBoundaryObservation.unavailable();}
            finally{RailAdmissionBoundaryObservation.cancelIfPending(capture);}
        }
    }
}
