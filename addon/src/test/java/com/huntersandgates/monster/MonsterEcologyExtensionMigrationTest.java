package com.huntersandgates.monster;

import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.test.ExceptionalObjectiveFixture;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonsterEcologyExtensionMigrationTest {
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(0,0);
    private static final IntelligenceSettings SETTINGS = IntelligenceSettings.defaults();
    private static final UUID EVENT = new UUID(81,1), MESSENGER = new UUID(81,2), OPPONENT = new UUID(81,3);
    private static MonsterSocietyState mature() { return ExceptionalObjectiveFixture.mature(107,HOME); }
    private static long tick(MonsterSocietyState state) {
        return state.colony(HOME).orElseThrow().lastDay() * 24_000L + 1;
    }
    private static void addObjective(MonsterSocietyState state) {
        var id = state.elite(HOME).orElseThrow().id();
        var lease = state.reservePresence(HOME).orElseThrow();
        assertTrue(state.objectives().observe(state, lease, id,
            new EliteObjectives.Observation(OPPONENT,new EliteObjectives.Point(8,70,8),25),tick(state)));
        assertTrue(state.objectives().acceptedHit(state,lease,id,OPPONENT,tick(state)+1));
    }
    private static ColonyIntelligence.Report report(MonsterSocietyState state) {
        return new ColonyIntelligence.Report(EVENT,MESSENGER,OPPONENT,"encounter:raid",tick(state),90,true);
    }
    private static void addKnowledge(MonsterSocietyState state) {
        var colony=state.colony(HOME).orElseThrow();
        assertTrue(state.intelligence().record(colony.id(),report(state),MESSENGER,
                ColonyIntelligence.Origin.RAID_DEBRIEF,colony.lastDay(),SETTINGS));
    }
    @FunctionalInterface private interface Writer { void write(DataOutputStream out) throws IOException; }
    private static byte[] bytes(Writer writer) {
        try {
            var buffer = new ByteArrayOutputStream();
            try(var out = new DataOutputStream(buffer)) { writer.write(out); }
            return buffer.toByteArray();
        } catch(IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    private static byte[] objectiveTail(MonsterSocietyState state) { return bytes(state.objectives()::write); }
    private static byte[] knowledgeTail(MonsterSocietyState state) { return bytes(state.intelligence()::write); }
    private static byte[] archive(MonsterSocietyState state, int version, byte[] tail) {
        byte[] full=state.encode(), knowledge=knowledgeTail(state), objectives=objectiveTail(state);
        int prefix=full.length-knowledge.length-objectives.length;
        assertEquals(11,ByteBuffer.wrap(full).getInt());
        assertArrayEquals(knowledge,Arrays.copyOfRange(full,prefix,prefix+knowledge.length));
        assertArrayEquals(objectives,Arrays.copyOfRange(full,prefix+knowledge.length,full.length));
        byte[] legacy=Arrays.copyOf(full,prefix+tail.length);
        ByteBuffer.wrap(legacy).putInt(version);
        System.arraycopy(tail,0,legacy,prefix,tail.length);
        return legacy;
    }
    private static void sameCore(MonsterSocietyState original,MonsterSocietyState loaded) {
        assertEquals(original.colony(HOME),loaded.colony(HOME));
        assertEquals(original.eliteHistory(HOME),loaded.eliteHistory(HOME));
        assertEquals(original.presence(HOME),loaded.presence(HOME));
        assertEquals(original.campaign(HOME),loaded.campaign(HOME));
        assertEquals(original.settlement(HOME),loaded.settlement(HOME));
        assertEquals(original.summary(),loaded.summary());
    }
    private static void sameKnowledge(MonsterSocietyState original,MonsterSocietyState loaded) {
        UUID colony=original.colony(HOME).orElseThrow().id();
        assertEquals(original.intelligence().knowledge(colony,tick(original),SETTINGS),
                loaded.intelligence().knowledge(colony,tick(original),SETTINGS));
    }
    @Test void releasedSchemaNineAndIdenticalEmptySchemaTenMigrateWithoutInventedRecords() {
        var state=mature();
        for(byte[] legacy: new byte[][] {archive(state,9,new byte[0]), archive(state,10,new byte[4])}) {
            var loaded=MonsterSocietyState.decode(legacy);
            sameCore(state,loaded);
            assertEquals(0,loaded.objectives().individuals());
            assertEquals(0,loaded.intelligence().groups());
            assertArrayEquals(state.encode(),loaded.encode());
        }
    }
    @Test void originalObjectiveLayoutKeepsExactNativeOwnerAndHistory() {
        var state=mature(); addObjective(state);
        var loaded=MonsterSocietyState.decode(archive(state,10,objectiveTail(state)));
        sameCore(state,loaded);
        var id=state.elite(HOME).orElseThrow().id();
        assertEquals(state.objectives().current(id),loaded.objectives().current(id));
        assertEquals(state.objectives().history(id),loaded.objectives().history(id));
        assertEquals(1,loaded.objectives().current(id).orElseThrow().acceptedHits());
        assertEquals(0,loaded.intelligence().groups());
        assertArrayEquals(state.encode(),loaded.encode());
    }
    @Test void originalIntelligenceLayoutKeepsFactAndReplayProtection() {
        var state=mature(); addKnowledge(state);
        var loaded=MonsterSocietyState.decode(archive(state,10,knowledgeTail(state)));
        sameCore(state,loaded); sameKnowledge(state,loaded);
        assertEquals(0,loaded.objectives().individuals());
        var colony=loaded.colony(HOME).orElseThrow();
        assertFalse(loaded.intelligence().record(colony.id(),report(loaded),MESSENGER,
                ColonyIntelligence.Origin.RAID_DEBRIEF,colony.lastDay(),SETTINGS));
        assertArrayEquals(state.encode(),loaded.encode());
    }
    @Test void combinedSchemaRoundTripRetainsBothIndependentExtensions() {
        var state=mature(); addObjective(state); addKnowledge(state);
        var loaded=MonsterSocietyState.decode(state.encode());
        sameCore(state,loaded); sameKnowledge(state,loaded);
        var id=state.elite(HOME).orElseThrow().id();
        assertEquals(state.objectives().current(id),loaded.objectives().current(id));
        assertEquals(1,loaded.intelligence().groups());
        assertEquals(1,loaded.objectives().individuals());
        assertArrayEquals(state.encode(),loaded.encode());
    }
    @Test void malformedLegacyAndCombinedTailsAreNotSilentlyDiscarded() {
        var state=mature(); addObjective(state); addKnowledge(state);
        byte[] legacyObjective=archive(state,10,objectiveTail(state));
        byte[] legacyKnowledge=archive(state,10,knowledgeTail(state));
        for(byte[] valid: new byte[][] {legacyObjective,legacyKnowledge,state.encode()}) {
            assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(Arrays.copyOf(valid,valid.length-1)));
            assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(Arrays.copyOf(valid,valid.length+1)));
        }
        byte[] foreign=knowledgeTail(state); foreign[4]^=1;
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(archive(state,10,foreign)));
        byte[] negative=ByteBuffer.allocate(4).putInt(-1).array();
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(archive(state,10,negative)));
        byte[] future=state.encode(); ByteBuffer.wrap(future).putInt(12);
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(future));
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(archive(state,10,new byte[8])));
    }
}
