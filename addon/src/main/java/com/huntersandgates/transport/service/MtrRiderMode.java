package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.service.mixin.MtrMainAccessor;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.data.Vehicle;

/** Repairs the ordering between MTR's start-of-server-tick rider operation and
 * vanilla Player.tick's subsequent noPhysics reset. This never boards, moves,
 * funds or registers a passenger, and never owns passenger cleanup. */
public final class MtrRiderMode {
    private MtrRiderMode() {}

    public static void afterVanillaReset(ServerPlayer player) {
        if (player.isRemoved() || !player.isAlive()
                || player.server.getPlayerList().getPlayer(player.getUUID()) != player
                || !MtrMainAccessor.huntersgates$ridingPlayers().containsKey(player.getUUID())
                || RailInfrastructureServer.planFor(player.serverLevel()).isEmpty()) return;
        var state = TransportService.state(player.server);
        if (state == null) return;
        for (var trip : state.trips.values()) {
            if (trip.terminal() || !trip.materialized() || trip.purpose() == Purpose.FREIGHT
                    || trip.actor().kind() != ActorKind.PLAYER || !trip.actor().id().equals(player.getUUID())) continue;
            var route = state.route(trip.currentRoute());
            var record = state.vehicle(trip.vehicle());
            if (route == null || !TransportService.nativeMode(route.mode()) || record == null
                    || !record.model().startsWith("mtr:")) continue;
            String[] reference = record.nativeData().split("/", -1);
            if (reference.length != 3 || !reference[0].equals("mtr")) continue;
            final long sidingId, vehicleId;
            try { sidingId = Long.parseLong(reference[1]); vehicleId = Long.parseLong(reference[2]); }
            catch (NumberFormatException malformed) { continue; }
            if (!record.id().equals(PrivateAirService.recordId(player.serverLevel(), vehicleId))) continue;
            var simulator = MtrNativeAdapter.simulator(player.serverLevel()).orElse(null);
            if (simulator == null || !simulator.isRiding(player.getUUID(), vehicleId)) continue;
            var siding = simulator.sidingIdMap.get(sidingId);
            if (siding == null) continue;
            Vehicle[] found = {null};
            siding.iterateVehicles(vehicle -> { if (vehicle.getId() == vehicleId) found[0] = vehicle; });
            if (found[0] == null) continue;
            // Reapply the pinned engine's own operation, after vanilla's reset.
            // Native dismount/logout still remove its registry and restore flags.
            MtrMainAccessor.huntersgates$updatePlayer(player, true);
            return;
        }
    }
}
