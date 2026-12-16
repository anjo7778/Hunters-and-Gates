package com.huntersandgates.endgame;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.endgame.SystemObjectiveState.*;
import static org.junit.jupiter.api.Assertions.*;

class SystemObjectiveStateTest {
    private static final UUID OWNER = new UUID(227, 1), PEER = new UUID(227, 2), OTHER = new UUID(227, 3);
    private static final UUID INSTANCE = new UUID(228, 1);
    private static final Key HIDDEN = new Key(Kind.HIDDEN, INSTANCE, 0);

    private static CompoundTag reload(CompoundTag tag) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, bytes);
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.create(65536));
    }

    private static SystemArchiveLedger.Entry clear(UUID instance, String dungeon, int bosses, long observed) {
        return new SystemArchiveLedger.Entry(instance, dungeon, "test:room", 2, 2, bosses, observed);
    }

    @Test void independentArchiveAndObjectiveRestartsCannotBackdateOrRepeatCompletion() throws IOException {
        var accepted = new SystemObjectiveState().accept(HIDDEN, 10).orElseThrow();
        var checkpoint = reload(accepted.save(OWNER));
        var ledger = new SystemArchiveLedger();
        var evidence = clear(INSTANCE, "huntersgates:buried_annex", 2, 20);
        assertTrue(ledger.append(OWNER, evidence));
        ledger = SystemArchiveLedger.load(reload(ledger.save(new CompoundTag(), null)), null);
        assertTrue(ledger.healthy());
        var restored = load(OWNER, checkpoint).orElseThrow();
        var active = restored.active(Kind.HIDDEN).orElseThrow();
        assertFalse(ledger.own(OWNER).stream().anyMatch(e -> active.confirmsHiddenClear(e, 15)));
        assertEquals(accepted.entries(), restored.entries());
        assertTrue(ledger.own(OWNER).stream().anyMatch(e -> active.confirmsHiddenClear(e, 20)));
        var done = restored.finish(active.key(), Status.COMPLETED, 20).orElseThrow();
        done = load(OWNER, reload(done.save(OWNER))).orElseThrow();
        assertEquals(20, done.entries().getFirst().finishedAt());
        assertFalse(done.entries().getFirst().confirmsHiddenClear(evidence, 21));
        assertTrue(done.finish(HIDDEN, Status.COMPLETED, 21).isEmpty());
        assertFalse(done.canAccept(HIDDEN));
        assertFalse(ledger.append(OWNER, evidence));
        assertEquals(1, ledger.size());
    }

    @Test void aSharedInstanceDoesNotSharePrivateAcceptanceOrCompletion() throws IOException {
        var state = new SystemObjectiveState().accept(HIDDEN, 10).orElseThrow();
        var saved = reload(state.save(OWNER));
        assertTrue(load(PEER, saved).isEmpty());
        assertTrue(load(OTHER, saved).isEmpty());
        var peer = new SystemObjectiveState().accept(HIDDEN, 11).orElseThrow();
        var ledger = new SystemArchiveLedger();
        assertTrue(ledger.append(OWNER, clear(INSTANCE, HIDDEN_DUNGEON, 2, 15)));
        assertTrue(ledger.append(PEER, clear(new UUID(228, 2), HIDDEN_DUNGEON, 2, 15)));
        ledger = SystemArchiveLedger.load(reload(ledger.save(new CompoundTag(), null)), null);
        var active = load(PEER, reload(peer.save(PEER))).orElseThrow().active(Kind.HIDDEN).orElseThrow();
        assertTrue(ledger.healthy());
        assertTrue(ledger.own(OTHER).isEmpty());
        assertFalse(ledger.own(PEER).stream().anyMatch(e -> active.confirmsHiddenClear(e, 16)));
        assertTrue(ledger.append(PEER, clear(INSTANCE, HIDDEN_DUNGEON, 2, 16)));
        assertTrue(ledger.own(PEER).stream().anyMatch(e -> active.confirmsHiddenClear(e, 16)));
        assertEquals(1, ledger.own(OWNER).size());
    }

    @Test void oneBossWrongDungeonPriorEvidenceAndAbandonmentDoNotQualify() {
        var state = new SystemObjectiveState().accept(HIDDEN, 10).orElseThrow();
        var active = state.active(Kind.HIDDEN).orElseThrow();
        assertFalse(active.confirmsHiddenClear(clear(INSTANCE, HIDDEN_DUNGEON, 1, 12), 15));
        assertFalse(active.confirmsHiddenClear(clear(INSTANCE, "test:other", 2, 12), 15));
        assertFalse(active.confirmsHiddenClear(clear(INSTANCE, HIDDEN_DUNGEON, 2, 9), 15));
        var sameTick = clear(INSTANCE, HIDDEN_DUNGEON, 2, 10);
        assertTrue(active.confirmsHiddenClear(sameTick, 10));
        var abandoned = state.finish(HIDDEN, Status.ABANDONED, 11).orElseThrow();
        assertFalse(abandoned.entries().getFirst().confirmsHiddenClear(sameTick, 15));
        var emergency = new Key(Kind.EMERGENCY, INSTANCE, 0);
        assertFalse(state.accept(emergency, 10).orElseThrow().active(Kind.EMERGENCY).orElseThrow()
                .confirmsHiddenClear(sameTick, 15));
    }
}
