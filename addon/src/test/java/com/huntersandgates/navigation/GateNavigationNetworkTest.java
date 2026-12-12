package com.huntersandgates.navigation;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GateNavigationNetworkTest {
    private static final UUID GATE = UUID.fromString("b6869efc-1213-4fa0-b28d-e39a36d4da0f");
    private static final String OVERWORLD = "minecraft:overworld";

    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    }

    @Test void allAssignmentStatesRoundTripWithoutLosingIdentityOrOriginDimension() {
        var target = new GateNavigation.Target(GATE, OVERWORLD, -30_000_000, 72, 30_000_000);
        for (var status : GateNavigation.Status.values()) {
            for (boolean enabled : new boolean[] {false, true}) {
                var view = new GateNavigation.View(enabled, status, status == GateNavigation.Status.NONE ? null : target);
                var expected = new GateNavigationNetwork.Update("minecraft:the_nether", view);
                var wire = buffer();
                try {
                    GateNavigationNetwork.Update.CODEC.encode(wire, expected);
                    var decoded = GateNavigationNetwork.Update.CODEC.decode(wire);
                    assertEquals(expected, decoded);
                    assertEquals(0, wire.readableBytes());
                    assertFalse(GateNavigation.canGuide(decoded.view(), decoded.viewerDimension()),
                            "A target in another world must remain a notice, even after a packet round trip");
                } finally { wire.release(); }
            }
        }
        for (var status : new GateNavigation.Status[] {GateNavigation.Status.PREPARING, GateNavigation.Status.ENTERED,
                GateNavigation.Status.CLEARED, GateNavigation.Status.UNAVAILABLE}) {
            var expected = new GateNavigationNetwork.Update(OVERWORLD, new GateNavigation.View(true, status, null));
            var wire = buffer();
            try {
                GateNavigationNetwork.Update.CODEC.encode(wire, expected);
                assertEquals(expected, GateNavigationNetwork.Update.CODEC.decode(wire));
            } finally { wire.release(); }
        }
    }

    @Test void theClientPreferencePacketContainsOnlyTheBoolean() {
        for (boolean enabled : new boolean[] {false, true}) {
            var expected = new GateNavigationNetwork.SetEnabled(enabled);
            var wire = buffer();
            try {
                GateNavigationNetwork.SetEnabled.CODEC.encode(wire, expected);
                assertEquals(1, wire.readableBytes(), "A preference request cannot encode a Gate identity or coordinates");
                assertEquals(expected, GateNavigationNetwork.SetEnabled.CODEC.decode(wire));
                assertEquals(0, wire.readableBytes());
            } finally { wire.release(); }
        }
    }

    @Test void unknownStatusesAndImpossibleStateTargetCombinationsFailClosed() {
        for (int ordinal : new int[] {-1, GateNavigation.Status.values().length, Integer.MAX_VALUE})
            malformed(wire -> header(wire, OVERWORLD, ordinal, false));
        malformed(wire -> header(wire, OVERWORLD, GateNavigation.Status.REGISTERED.ordinal(), false));
        malformed(wire -> header(wire, OVERWORLD, GateNavigation.Status.LAST_KNOWN.ordinal(), false));
        malformed(wire -> {
            header(wire, OVERWORLD, GateNavigation.Status.NONE.ordinal(), true);
            target(wire, OVERWORLD, 1, 64, 2);
        });
    }

    @Test void malformedWireDimensionsAndCoordinatesCannotReachClientState() {
        malformed(wire -> header(wire, "not_a_namespaced_dimension", GateNavigation.Status.NONE.ordinal(), false));
        malformed(wire -> header(wire, "x:" + "y".repeat(159), GateNavigation.Status.NONE.ordinal(), false));
        malformed(wire -> {
            header(wire, OVERWORLD, GateNavigation.Status.REGISTERED.ordinal(), true);
            target(wire, "Minecraft:overworld", 1, 64, 2);
        });
        for (int[] position : new int[][] {{30_000_001, 0, 0}, {0, Integer.MIN_VALUE, 0}, {0, 0, -30_000_001}})
            malformed(wire -> {
                header(wire, OVERWORLD, GateNavigation.Status.REGISTERED.ordinal(), true);
                target(wire, OVERWORLD, position[0], position[1], position[2]);
            });
    }

    private static void header(RegistryFriendlyByteBuf wire, String dimension, int status, boolean hasTarget) {
        wire.writeUtf(dimension);
        wire.writeBoolean(true);
        wire.writeVarInt(status);
        wire.writeBoolean(hasTarget);
    }

    private static void target(RegistryFriendlyByteBuf wire, String dimension, int x, int y, int z) {
        wire.writeUUID(GATE);
        wire.writeUtf(dimension);
        wire.writeInt(x); wire.writeInt(y); wire.writeInt(z);
    }

    private static void malformed(Consumer<RegistryFriendlyByteBuf> write) {
        var wire = buffer();
        try {
            write.accept(wire);
            assertThrows(DecoderException.class, () -> GateNavigationNetwork.Update.CODEC.decode(wire));
        } finally { wire.release(); }
    }
}
