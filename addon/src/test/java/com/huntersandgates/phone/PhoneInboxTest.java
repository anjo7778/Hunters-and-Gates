package com.huntersandgates.phone;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneInboxTest {
    private static final UUID OWNER = UUID.randomUUID(), OTHER = UUID.randomUUID(), NPC = UUID.randomUUID();
    private static PhoneInbox.Source source(UUID owner, UUID id, PhoneInbox.Status status, long day) {
        return new PhoneInbox.Source(owner, new PhoneInbox.Notice(id, NPC, PhoneInbox.Kind.COMMISSION, status, day, "Repair sword"));
    }
    @Test void authenticatedOwnerOnlyAndRepeatIsIdempotent() {
        UUID order = UUID.randomUUID();
        var active = source(OWNER, order, PhoneInbox.Status.WORKING, 1);
        var foreign = source(OTHER, UUID.randomUUID(), PhoneInbox.Status.WORKING, 1);
        var state = PhoneInbox.observe(OWNER, PhoneInbox.empty().withAlerts(true), List.of(active, foreign)).state();
        assertEquals(1, state.history().size());
        var ready = source(OWNER, order, PhoneInbox.Status.READY, 2);
        var update = PhoneInbox.observe(OWNER, state, List.of(ready));
        assertEquals(1, update.alerts());
        var replay = PhoneInbox.observe(OWNER, update.state(), List.of(active, ready));
        assertEquals(update.state(), replay.state());
        assertEquals(0, replay.alerts());
    }
    @Test void quietDefaultAndPersistentTerminalNotice() {
        UUID id = UUID.randomUUID();
        var s = PhoneInbox.observe(OWNER, PhoneInbox.empty(), List.of(source(OWNER, id, PhoneInbox.Status.WORKING, 1))).state();
        var ready = PhoneInbox.observe(OWNER, s, List.of(source(OWNER, id, PhoneInbox.Status.READY, 2)));
        assertEquals(0, ready.alerts());
        assertEquals(ready.state(), PhoneProfileCodec.read(PhoneProfileCodec.write(ready.state())).orElseThrow());
        assertEquals(ready.state(), PhoneInbox.observe(OWNER, ready.state(), List.of()).state());
        assertTrue(PhoneProfileCodec.read("{\"schema\":99,\"history\":[]}").isEmpty());
        assertTrue(PhoneProfileCodec.read("not json").isEmpty());
    }
    @Test void historyIsBoundedAndStableAcrossRefresh() {
        var sources = new ArrayList<PhoneInbox.Source>();
        for (int i = 0; i < 100; i++) sources.add(source(OWNER, UUID.randomUUID(), PhoneInbox.Status.WORKING, i));
        var state = PhoneInbox.observe(OWNER, PhoneInbox.empty(), sources).state();
        assertEquals(PhoneInbox.MAX_HISTORY, state.history().size());
        assertEquals(99, state.history().getFirst().cycle());
        assertEquals(state, PhoneInbox.observe(OWNER, state, sources).state());
    }
}
