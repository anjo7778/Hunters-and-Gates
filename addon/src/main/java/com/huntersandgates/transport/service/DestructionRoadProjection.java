package com.huntersandgates.transport.service;

import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.integration.WorldIntegrationEvent.DestructionObserved;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;

/** One journal entry restricts one existing road cell under its own saved source. */
public final class DestructionRoadProjection {
    public enum Surface { NOT_ROAD, UNKNOWN, AFFECTED, CLEAR }
    private DestructionRoadProjection() {}

    public static UUID source(DestructionLedger.Entry entry) {
        Objects.requireNonNull(entry);
        return UUID.nameUUIDFromBytes(("huntersgates:destruction-entry:v1:" + entry.id() + ":"
                + entry.incident() + ":" + entry.key().dimension() + ":" + entry.key().position()).getBytes(StandardCharsets.UTF_8));
    }
    public static String cell(DestructionLedger.Entry entry) {
        // The journal stores the active native BlockPos codec. Optional native
        // height providers may change that codec; its layout is not ours to infer.
        var position = BlockPos.of(entry.key().position());
        return RoadVehicleRoute.cell(position.getX(), position.getZ());
    }
    public static boolean current(DestructionLedger ledger, DestructionObserved event, long cycle) {
        return ledger != null && event != null && event.cycle() == cycle
                && event.journalRevision() == ledger.changes()
                && ledger.entry(event.entry().id()).filter(event.entry()::equals).isPresent();
    }
    public static void apply(TransportState state, DestructionObserved event, Surface surface, boolean paidRestoration) {
        Objects.requireNonNull(state); Objects.requireNonNull(event); Objects.requireNonNull(surface);
        var entry = event.entry();
        if (!entry.key().dimension().equals("minecraft:overworld") || surface == Surface.NOT_ROAD) return;
        boolean release = surface == Surface.CLEAR && (event.abandoned()
                || entry.status() == DestructionLedger.Status.RESTORED && paidRestoration);
        try { state.replaceDestructionClosure(source(entry), release ? Set.of() : Set.of(cell(entry))); }
        catch (RuntimeException unavailable) { state.destructionProjectionReady(false); throw unavailable; }
    }
}
