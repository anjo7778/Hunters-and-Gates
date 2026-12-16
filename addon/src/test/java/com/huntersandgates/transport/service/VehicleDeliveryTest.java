package com.huntersandgates.transport.service;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.transport.service.TransportState.*;
import static org.junit.jupiter.api.Assertions.*;

class VehicleDeliveryTest {
    @Test void uncertainDeliveryRetainsCustodyAcrossCodecWithoutBecomingStock() {
        var state = new TransportState();
        var actor = new Actor(ActorKind.PLAYER, new UUID(0, 101));
        var guest = new UUID(0, 102);
        UUID request = new UUID(0, 103);
        var body = UUID.nameUUIDFromBytes(("vehicle:" + request).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var stored = new Vehicle(request, actor, "huntersgates:city_car", "city/garage",
                VehicleStatus.STORED, body, null, null, -1, 1200, true, Set.of(guest), 3, 98, "");
        state.registerVehicle(stored);
        assertTrue(stored.canRequestCollection());
        state.captureVehicle(request, "unchanged native payload", 3, 98, VehicleStatus.PUBLISHING);
        var pending = state.vehicle(request);
        var reloaded = TransportCodec.decode(TransportCodec.encode(state));
        assertEquals(pending, reloaded.vehicle(request));
        assertTrue(pending.canRequestCollection());
        assertFalse(reloaded.setKeys(request, actor, false, Set.of()));
        assertFalse(reloaded.transferVehicle(request, actor, new Actor(ActorKind.PLAYER, guest), "city/garage"));
        assertEquals(pending, reloaded.vehicle(request));
        reloaded.captureVehicle(request, pending.nativeData(), 3, 98, VehicleStatus.PARKED);
        var parked = TransportCodec.decode(TransportCodec.encode(reloaded)).vehicle(request);
        assertFalse(parked.canRequestCollection());
        assertEquals(body, parked.entityId());
        assertEquals(Set.of(guest), parked.keys());
        assertEquals(actor, parked.owner());
        assertEquals(1200, parked.purchasePrice());
        assertEquals(pending.nativeData(), parked.nativeData());
    }
}
