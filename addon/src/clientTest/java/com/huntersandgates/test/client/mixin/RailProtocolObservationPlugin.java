package com.huntersandgates.test.client.mixin;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Explicit opt-in for the pinned complete-journey or complete-ferry diagnostic. */
public final class RailProtocolObservationPlugin implements IMixinConfigPlugin {
    private static final String PREFIX="com.huntersandgates.test.client.mixin.";
    private static final Map<String,String> TARGETS=Map.of(
            PREFIX+"RailNativeProtocolObservationMixin","org.mtr.client.VehicleRidingMovement",
            PREFIX+"RailPacketContentAccess","org.mtr.packet.PacketRequestResponseBase",
            PREFIX+"RailPacketDispatchObservationMixin","org.mtr.registry.RegistryClient",
            PREFIX+"RailTicketAdmissionObservationMixin","com.huntersandgates.transport.service.MtrTicketGuard",
            PREFIX+"RailExitObservationMixin","com.huntersandgates.transport.service.TransportPassengerNetwork",
            PREFIX+"RailAdmissionBoundaryObservationMixin","com.huntersandgates.transport.service.MtrTicketGuard",
            PREFIX+"RailSimulatorRideObservationMixin","org.mtr.core.simulation.Simulator");
    private boolean enabled;
    private boolean boundary;
    @Override public void onLoad(String packageName){
        boolean ferry=Boolean.getBoolean("huntersgates.modernFerrySmoke");
        boolean selected=ferry?Boolean.getBoolean("huntersgates.ferryProtocolObservation"):
                Boolean.getBoolean("huntersgates.railProtocolObservation");
        if(!selected||!Boolean.getBoolean("huntersgates.modernSmoke")
                ||!System.getProperty("huntersgates.modernOrder","").isEmpty())return;
        var mods=FMLLoader.getLoadingModList();if(mods==null)return;
        var nativeMod=mods.getMods().stream().filter(mod->"mtr".equals(mod.getModId())).findFirst();
        if(nativeMod.isEmpty())return;
        if(!"4.1.0-beta.2".equals(nativeMod.get().getVersion().toString()))
            throw new IllegalStateException("Rail protocol observation requires pinned MTR 4.1.0-beta.2");
        boundary=!ferry&&Boolean.getBoolean("huntersgates.railAdmissionBoundaryObservation");
        enabled=true;
    }
    @Override public boolean shouldApplyMixin(String target,String mixin){
        if(!enabled)return false;
        if(!target.equals(TARGETS.get(mixin)))throw new IllegalStateException("Unexpected rail protocol observation target");
        if(mixin.equals(PREFIX+"RailAdmissionBoundaryObservationMixin")||mixin.equals(PREFIX+"RailSimulatorRideObservationMixin"))return boundary;
        return true;
    }
    @Override public String getRefMapperConfig(){return null;}
    @Override public void acceptTargets(Set<String> mine,Set<String> others){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
    @Override public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
