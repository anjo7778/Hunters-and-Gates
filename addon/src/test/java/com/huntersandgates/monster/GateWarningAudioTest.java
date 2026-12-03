package com.huntersandgates.monster;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GateWarningAudioTest {
    @Test void overlappingReportsShareOnlyTheRecipientSoundInterval() {
        var audio = new GateWarningAudio();
        var first = new UUID(1,1);
        var other = new UUID(1,2);
        assertTrue(audio.allow(first,0));
        for (int tick=0;tick<100;tick++) assertFalse(audio.allow(first,tick));
        assertTrue(audio.allow(other,10));
        assertTrue(audio.allow(first,100));
        assertFalse(audio.allow(first,101));
    }

    @Test void disconnectedRecipientsAndInvalidOrResetClocksAreHandled() {
        var audio = new GateWarningAudio();
        var id = new UUID(2,1);
        assertFalse(audio.allow(null,0));
        assertFalse(audio.allow(id,-1));
        assertTrue(audio.allow(id,200));
        assertTrue(audio.allow(id,199));
        assertFalse(audio.allow(id,200));
        audio.prune(Set.of(id));
        assertFalse(audio.allow(id,201));
        audio.prune(Set.of());
        assertTrue(audio.allow(id,201));
        assertTrue(audio.allow(id,Long.MAX_VALUE-99));
        assertFalse(audio.allow(id,Long.MAX_VALUE));
    }
}
