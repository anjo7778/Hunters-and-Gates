package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RailPassengerProtocolObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.huntersandgates.transport.service.TransportState;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.mtr.core.data.Platform;
import org.mtr.core.data.VehicleExtraData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observes each existing authority invocation and its already-selected refusal reason once. */
@Mixin(targets="com.huntersandgates.transport.service.MtrTicketGuard",remap=false)
public abstract class RailTicketAdmissionObservationMixin {
    @WrapMethod(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",require=1)
    private static boolean huntersgates$allow(ServerPlayer player,String content,Operation<Boolean> original){
        var call=RailPassengerProtocolObservation.beginAdmission(player,content);
        var capture=RailPassengerProtocolObservation.openAdmission(call);boolean returned=false,value=false;
        try{value=original.call(player,content);returned=true;return value;}
        finally{RailPassengerProtocolObservation.endAdmission(capture,call,returned,value);}
    }
    @WrapMethod(method="reject(Lnet/minecraft/server/level/ServerPlayer;JLjava/lang/String;)Z",require=1)
    private static boolean huntersgates$reject(ServerPlayer player,long vehicle,String reason,Operation<Boolean> original){
        var call=RailPassengerProtocolObservation.beginRejection(player,vehicle,reason);boolean returned=false,value=false;
        try{value=original.call(player,vehicle,reason);returned=true;return value;}
        finally{RailPassengerProtocolObservation.end(call,returned,value);}
    }

    // Each wrapper forwards the exact receiver/arguments once; native failures escape unchanged.
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;",ordinal=3),require=1,allow=1)
    private static Object huntersgates$originStop(Optional<?> instance,Object fallback,Operation<Object> original){
        Object value=original.call(instance,fallback);
        RailPassengerProtocolObservation.admissionOperand("origin_stop_present",value!=null);return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;",ordinal=4),require=1,allow=1)
    private static Object huntersgates$originPlatform(Optional<?> instance,Object fallback,Operation<Object> original){
        Object value=original.call(instance,fallback);
        RailPassengerProtocolObservation.admissionOperand("origin_platform_present",value!=null);return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;",ordinal=5),require=1,allow=1)
    private static Object huntersgates$destinationStop(Optional<?> instance,Object fallback,Operation<Object> original){
        Object value=original.call(instance,fallback);
        RailPassengerProtocolObservation.admissionOperand("destination_stop_present",value!=null);return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;",ordinal=6),require=1,allow=1)
    private static Object huntersgates$destinationPlatform(Optional<?> instance,Object fallback,Operation<Object> original){
        Object value=original.call(instance,fallback);
        RailPassengerProtocolObservation.admissionOperand("destination_platform_present",value!=null);return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lcom/huntersandgates/transport/service/TransportService;clock(Lnet/minecraft/server/MinecraftServer;)J"),require=1,allow=1)
    private static long huntersgates$cycle(MinecraftServer server,Operation<Long> original){
        long value=original.call(server);
        RailPassengerProtocolObservation.admissionOperand("server_cycle",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lcom/huntersandgates/transport/service/TransportState;available(Lcom/huntersandgates/transport/service/TransportState$Route;)Z"),require=1,allow=1)
    private static boolean huntersgates$available(TransportState state,TransportState.Route route,Operation<Boolean> original){
        boolean value=original.call(state,route);
        RailPassengerProtocolObservation.admissionOperand("route_available",value);return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lcom/huntersandgates/transport/service/TransportState$Trip;departureCycle()J"),require=1,allow=1)
    private static long huntersgates$departure(TransportState.Trip trip,Operation<Long> original){
        long value=original.call(trip);
        RailPassengerProtocolObservation.admissionOperand("departure_cycle",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lcom/huntersandgates/city/infrastructure/InfrastructureServer;isReady(Lnet/minecraft/server/level/ServerLevel;Ljava/lang/String;)Z"),require=1,allow=1)
    private static boolean huntersgates$ready(ServerLevel level,String stop,Operation<Boolean> original){
        boolean value=original.call(level,stop);
        RailPassengerProtocolObservation.admissionOperand("origin_ready",value);return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;distanceToSqr(Lnet/minecraft/world/phys/Vec3;)D"),require=1,allow=1)
    private static double huntersgates$distance(ServerPlayer player,Vec3 where,Operation<Double> original){
        double value=original.call(player,where);
        RailPassengerProtocolObservation.admissionOperand("distance_squared",Double.isFinite(value)?value:"nonfinite");return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lorg/mtr/core/data/VehicleExtraData;getThisPlatformId()J"),require=1,allow=1)
    private static long huntersgates$getThisPlatformId(VehicleExtraData extra,Operation<Long> original){
        long value=original.call(extra);
        RailPassengerProtocolObservation.admissionOperand("this_platform",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lorg/mtr/core/data/VehicleExtraData;getNextPlatformId()J"),require=1,allow=1)
    private static long huntersgates$getNextPlatformId(VehicleExtraData extra,Operation<Long> original){
        long value=original.call(extra);
        RailPassengerProtocolObservation.admissionOperand("next_platform",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lorg/mtr/core/data/VehicleExtraData;getThisRouteId()J"),require=1,allow=1)
    private static long huntersgates$getThisRouteId(VehicleExtraData extra,Operation<Long> original){
        long value=original.call(extra);
        RailPassengerProtocolObservation.admissionOperand("this_route",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lorg/mtr/core/data/VehicleExtraData;getNextRouteId()J"),require=1,allow=1)
    private static long huntersgates$getNextRouteId(VehicleExtraData extra,Operation<Long> original){
        long value=original.call(extra);
        RailPassengerProtocolObservation.admissionOperand("next_route",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lorg/mtr/core/data/VehicleExtraData;getDoorMultiplier()I"),require=1,allow=1)
    private static int huntersgates$doors(VehicleExtraData extra,Operation<Integer> original){
        int value=original.call(extra);
        RailPassengerProtocolObservation.admissionOperand("door_multiplier",value);return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lorg/mtr/core/data/Platform;getId()J",ordinal=0),require=1,allow=1)
    private static long huntersgates$requiredOrigin(Platform platform,Operation<Long> original){
        long value=original.call(platform);
        RailPassengerProtocolObservation.admissionOperand("required_origin_platform",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lorg/mtr/core/data/Platform;getId()J",ordinal=1),require=1,allow=1)
    private static long huntersgates$requiredDestination(Platform platform,Operation<Long> original){
        long value=original.call(platform);
        RailPassengerProtocolObservation.admissionOperand("required_destination_platform",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lcom/huntersandgates/transport/service/MtrNativeAdapter;stableId(Ljava/lang/String;)J",ordinal=1),require=1,allow=1)
    private static long huntersgates$expectedThisRoute(String key,Operation<Long> original){
        long value=original.call(key);
        RailPassengerProtocolObservation.admissionOperand("expected_this_route",Long.toString(value));return value;
    }
    @WrapOperation(method="allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
            at=@At(value="INVOKE",target="Lcom/huntersandgates/transport/service/MtrNativeAdapter;stableId(Ljava/lang/String;)J",ordinal=2),require=1,allow=1)
    private static long huntersgates$expectedNextRoute(String key,Operation<Long> original){
        long value=original.call(key);
        RailPassengerProtocolObservation.admissionOperand("expected_next_route",Long.toString(value));return value;
    }
}
