package com.huntersandgates.integration;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.integration.IntegrationDiagnosticSnapshot.*;

final class IntegrationDiagnosticProtocolTest {
    private static Row row() { return new Row(Section.TRANSPORT, "ORIGINAL_OWNER", IntegrationHealthReport.Level.UNOBSERVED, "The saved owner has not been observed."); }
    private static void malformed(Consumer<FriendlyByteBuf> write) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try { write.accept(buffer); assertThrows(DecoderException.class, () -> IntegrationDiagnosticsNetwork.readSnapshot(buffer)); }
        finally { buffer.release(); }
    }
    @Test void immutableSnapshotRejectsUnboundedOrAmbiguousText() {
        var rows = new ArrayList<>(List.of(row()));
        var snapshot = new IntegrationDiagnosticSnapshot(77, "Observation", rows); rows.clear();
        assertEquals(1, snapshot.rows().size());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.rows().clear());
        for (String invalid : List.of("", "  ", "hidden\0suffix", "x".repeat(MAX_SUMMARY + 1)))
            assertThrows(IllegalArgumentException.class, () -> new IntegrationDiagnosticSnapshot(0, invalid, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Row(Section.HEALTH, "x".repeat(MAX_CODE + 1), IntegrationHealthReport.Level.READY, "text"));
        assertThrows(IllegalArgumentException.class, () -> new Row(Section.HEALTH, "CODE", IntegrationHealthReport.Level.READY, "x".repeat(MAX_DETAIL + 1)));
        assertThrows(IllegalArgumentException.class, () -> new IntegrationDiagnosticSnapshot(0, "text", java.util.Collections.nCopies(MAX_ROWS + 1, row())));
    }
    @Test void nativeBufferRoundTripPreservesEverySectionAndLevel() {
        var rows = new ArrayList<Row>();
        for (var section : Section.values()) for (var level : IntegrationHealthReport.Level.values())
            rows.add(new Row(section, "CODE_" + section + "_" + level, level, "Unicode observation: route → gate · état"));
        var snapshot = new IntegrationDiagnosticSnapshot(Long.MAX_VALUE, "Actual bounded observations", rows);
        for (boolean opening : List.of(false, true)) {
            var expected = new IntegrationDiagnosticsNetwork.Reply(opening, opening ? 0 : Long.MAX_VALUE, snapshot);
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                IntegrationDiagnosticsNetwork.Reply.CODEC.encode(buffer, expected);
                assertEquals(expected, IntegrationDiagnosticsNetwork.Reply.CODEC.decode(buffer));
                assertFalse(buffer.isReadable());
            } finally { buffer.release(); }
        }
    }
    @Test void nativeRequestAndPermissionDeniedRepliesCarryNoOwnerRows() {
        var request = new IntegrationDiagnosticsNetwork.Read(Long.MAX_VALUE);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            IntegrationDiagnosticsNetwork.Read.CODEC.encode(buffer, request);
            assertEquals(request, IntegrationDiagnosticsNetwork.Read.CODEC.decode(buffer));
            assertFalse(buffer.isReadable()); buffer.clear(); buffer.writeVarLong(0);
            assertThrows(DecoderException.class, () -> IntegrationDiagnosticsNetwork.Read.CODEC.decode(buffer));
            buffer.clear(); buffer.writeVarLong(-1);
            assertThrows(DecoderException.class, () -> IntegrationDiagnosticsNetwork.Read.CODEC.decode(buffer));
        } finally { buffer.release(); }
        var denied = IntegrationDiagnosticSnapshot.denied();
        assertTrue(denied.rows().isEmpty()); assertEquals(0, denied.gameTime());
    }
    @Test void unknownEnumsAndUnboundedCountsAreRejectedBeforeRowsAreRead() {
        for (int count : List.of(-1, MAX_ROWS + 1, Integer.MAX_VALUE))
            malformed(buffer -> buffer.writeLong(0).writeUtf("text").writeVarInt(count));
        malformed(buffer -> buffer.writeLong(0).writeUtf("text").writeVarInt(1).writeByte(255).writeByte(0));
        malformed(buffer -> buffer.writeLong(0).writeUtf("text").writeVarInt(1).writeByte(0).writeByte(255));
        malformed(buffer -> buffer.writeLong(0).writeUtf("x".repeat(MAX_SUMMARY + 1)).writeVarInt(0));
        malformed(buffer -> buffer.writeLong(0).writeUtf("text").writeVarInt(1).writeByte(0).writeByte(0).writeUtf("x".repeat(MAX_CODE + 1)));
        malformed(buffer -> buffer.writeLong(0).writeUtf("text").writeVarInt(1).writeByte(0).writeByte(0).writeUtf("CODE").writeUtf("x".repeat(MAX_DETAIL + 1)));
        malformed(buffer -> buffer.writeLong(0).writeUtf("text").writeVarInt(1).writeByte(0).writeByte(0).writeUtf("CODE").writeUtf("hidden\0suffix"));
    }
    @Test void malformedOpeningFlagsAndMismatchedReplyIdentitiesAreRejected() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeByte(2); assertThrows(DecoderException.class, () -> IntegrationDiagnosticsNetwork.Reply.CODEC.decode(buffer));
            for (var pair : List.of(new long[] { 1, 1 }, new long[] { 0, 0 }, new long[] { 0, -1 })) {
                buffer.clear(); buffer.writeByte((int) pair[0]); buffer.writeVarLong(pair[1]);
                IntegrationDiagnosticsNetwork.writeSnapshot(buffer, IntegrationDiagnosticSnapshot.denied());
                assertThrows(DecoderException.class, () -> IntegrationDiagnosticsNetwork.Reply.CODEC.decode(buffer));
            }
        } finally { buffer.release(); }
    }
}
