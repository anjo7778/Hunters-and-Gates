package com.huntersandgates.immersion;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class NativeNpcMiningStorageTest {
    @Test void aLegacyOperationNeverGetsPermissionByReadingOrWriting() {
        var carrier=new Carrier(); var original=new CompoundTag(); original.putInt("stored",17);
        assertTrue(carrier.state.absent()); NativeNpcMiningStorage.write(carrier,original);
        assertEquals(1,original.size()); assertFalse(original.contains(NativeNpcMiningStorage.KEY));
        assertTrue(NativeNpcMiningStorage.read(null).absent());
    }
    @Test void oneExactClaimAndRosterRoundTripWithoutResourceOrElapsedBalances() {
        var session=session(); var encoded=NativeNpcMiningStorage.write(session);
        var decoded=NativeNpcMiningStorage.read(encoded);
        assertEquals(session,decoded.session()); assertFalse(decoded.quarantined());
        assertEquals(encoded,NativeNpcMiningStorage.write(decoded.session()));
        for (String forbidden:List.of("stored","reserve","xp","crystals","treasury","elapsed","billing_player")) assertFalse(encoded.contains(forbidden));
    }
    @Test void copiedRosterAndTerminalReasonCannotBeReactivated() {
        var ids=new ArrayList<>(session().crew()); var template=session();
        var issued=new NativeNpcMiningSession(template.id(),template.gate(),template.guild(),template.guildOwner(),template.team(),ids,50,50,3,1,NativeNpcMiningSession.End.NONE);
        ids.clear(); assertEquals(2,issued.crew().size()); assertThrows(UnsupportedOperationException.class,()->issued.crew().clear());
        var closed=issued.closed(NativeNpcMiningSession.End.POLICY_CHANGED);
        assertFalse(closed.active()); assertSame(closed,closed.closed(NativeNpcMiningSession.End.NATIVE_COMPLETION));
        assertEquals(closed,NativeNpcMiningStorage.read(NativeNpcMiningStorage.write(closed)).session());
        assertThrows(IllegalArgumentException.class,()->closed.closed(NativeNpcMiningSession.End.NONE));
    }
    @Test void allUnknownOptionalDataIsDeeplyPreservedWithoutPermission() {
        List<Tag> malformed=new ArrayList<>(); malformed.add(StringTag.valueOf("future owner"));
        var future=NativeNpcMiningStorage.write(session()); future.putInt("schema",2); malformed.add(future);
        var extra=NativeNpcMiningStorage.write(session()); extra.putString("new_authority","unreviewed"); malformed.add(extra);
        var missing=NativeNpcMiningStorage.write(session()); missing.remove("guild_owner"); malformed.add(missing);
        var type=NativeNpcMiningStorage.write(session()); type.put("claim_tick",IntTag.valueOf(50)); malformed.add(type);
        var badEnd=NativeNpcMiningStorage.write(session()); badEnd.putString("end","NEW_RULE"); malformed.add(badEnd);
        for (Tag raw:malformed) {
            var carrier=new Carrier(); carrier.state=NativeNpcMiningStorage.read(raw); var expected=raw.copy();
            assertTrue(carrier.state.quarantined()); assertNull(carrier.state.session());
            if (raw instanceof CompoundTag compound) compound.putInt("external_change",1);
            var returned=carrier.state.raw(); if (returned instanceof CompoundTag compound) compound.putInt("caller_change",1);
            var output=new CompoundTag(); NativeNpcMiningStorage.write(carrier,output);
            assertEquals(expected,output.get(NativeNpcMiningStorage.KEY));
        }
    }
    @Test void invalidRosterAndRewrittenClaimCheckpointsCannotBeAdmitted() {
        var cases=new ArrayList<CompoundTag>();
        var empty=NativeNpcMiningStorage.write(session()); empty.put("crew",new ListTag()); cases.add(empty);
        var duplicate=NativeNpcMiningStorage.write(session()); var crew=duplicate.getList("crew",Tag.TAG_INT_ARRAY); crew.add(crew.getFirst().copy()); cases.add(duplicate);
        var malformedUuid=NativeNpcMiningStorage.write(session()); malformedUuid.putIntArray("team",new int[]{1,2,3}); cases.add(malformedUuid);
        var delayed=NativeNpcMiningStorage.write(session()); delayed.putLong("admitted_tick",51); cases.add(delayed);
        var negative=NativeNpcMiningStorage.write(session()); negative.putLong("start_cycle",-1); cases.add(negative);
        var revision=NativeNpcMiningStorage.write(session()); revision.putLong("policy_revision",0); cases.add(revision);
        for (var raw:cases) { var read=NativeNpcMiningStorage.read(raw); assertTrue(read.quarantined()); assertNull(read.session()); assertEquals(raw,read.raw()); }
    }
    @Test void overCapacityCannotBeSilentlyTruncatedIntoDifferentCrew() {
        var raw=NativeNpcMiningStorage.write(session()); var crew=new ListTag();
        for(int i=0;i<=NativeNpcMiningSession.MAX_CREW;i++) crew.add(net.minecraft.nbt.NbtUtils.createUUID(new UUID(1,i)));
        raw.put("crew",crew); var read=NativeNpcMiningStorage.read(raw);
        assertTrue(read.quarantined()); assertEquals(raw,read.raw());
    }
    private static NativeNpcMiningSession session() {
        return new NativeNpcMiningSession(new UUID(0,1),new UUID(0,2),new UUID(0,3),new UUID(0,4),new UUID(0,5),
                List.of(new UUID(0,6),new UUID(0,7)),50,50,3,1,NativeNpcMiningSession.End.NONE);
    }
    private static final class Carrier implements NativeNpcMiningCarrier {
        NativeNpcMiningStorage.Read state=NativeNpcMiningStorage.absent();
        @Override public NativeNpcMiningStorage.Read hg$getNpcMining(){return state;}
        @Override public void hg$setNpcMining(NativeNpcMiningStorage.Read state){this.state=state;}
    }
}
