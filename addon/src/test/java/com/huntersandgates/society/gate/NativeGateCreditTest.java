package com.huntersandgates.society.gate;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeGateCreditTest {
    @Test void twoEntriesMayShareOneGuildAndIndependentRaidsNeedNoGuild() {
        var session = new CompoundTag();
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        session.putUUID("hs_active_gate", first);
        session.putBoolean("hs_active_gate_entered", true);
        session.putInt("hs_active_gate_rank", 4);
        assertEquals(first, NativeGateCredit.entered(session, 4));
        session.putUUID("hs_active_gate_guild", UUID.randomUUID());
        session.putBoolean("hs_active_gate_joined_existing", true);
        assertEquals(first, NativeGateCredit.entered(session, 4));
        session.putUUID("hs_active_gate", second);
        assertEquals(second, NativeGateCredit.entered(session, 4));
    }

    @Test void rejectMissingStaleClampedOrMistypedRaidData() {
        var session = new CompoundTag();
        session.putUUID("hs_active_gate_guild", UUID.randomUUID());
        session.putInt("hs_active_gate_rank", 4);
        session.putBoolean("hs_active_gate_entered", true);
        assertNull(NativeGateCredit.entered(session, 4));
        session.putUUID("hs_active_gate", new UUID(0,0));
        assertNull(NativeGateCredit.entered(session, 4));
        session.putUUID("hs_active_gate", UUID.randomUUID());
        assertNull(NativeGateCredit.entered(session, 5));
        for(int rank : new int[]{0,10}) {
            session.putInt("hs_active_gate_rank", rank);
            assertNull(NativeGateCredit.entered(session, rank));
            assertNull(NativeGateCredit.entered(session, Math.clamp(rank,1,9)));
        }
        session.putString("hs_active_gate_rank", "4");
        assertNull(NativeGateCredit.entered(session, 4));
        session.putInt("hs_active_gate_rank", 4);
        session.putBoolean("hs_active_gate_entered", false);
        assertNull(NativeGateCredit.entered(session, 4));
        session.putInt("hs_active_gate_entered", 1);
        assertNull(NativeGateCredit.entered(session, 4));
    }

    @Test void redDecisionMustDescribeTheBoundExpansionDungeon() {
        var gate = ResourceLocation.parse("slrdungeons:blood_catacombs");
        assertTrue(NativeGateCredit.matches("blood_catacombs", gate));
        assertTrue(NativeGateCredit.matches("slrdungeons:blood_catacombs", gate));
        assertFalse(NativeGateCredit.matches("foreign:blood_catacombs", gate));
        assertFalse(NativeGateCredit.matches("blood_catacombs", ResourceLocation.parse("foreign:blood_catacombs")));
        assertFalse(NativeGateCredit.matches("slrdungeons:other", gate));
    }
}
