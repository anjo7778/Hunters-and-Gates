package com.huntersandgates.society.gate;

import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.gate.GateClearanceTest.id;
import net.minecraft.nbt.*;
import java.io.*;
import com.huntersandgates.society.raid.GateRaidRoster.*;
import org.junit.jupiter.api.Test;

class SoloEntryRecordTest {
    private CompoundTag session() {
        var s=new CompoundTag();
        s.putUUID("hs_active_gate",id(7));s.putInt("hs_active_gate_rank",6);
        s.putBoolean("hs_active_gate_entered",true);s.putUUID("hs_active_gate_party_id",id(10));
        s.putString("hs_active_gate_party_type","SOLO");return s;
    }
    private CompoundTag occupancy() {
        var t=new CompoundTag();t.putBoolean("hs_raid_occupied",true);
        t.putBoolean("hs_raid_ever_multiplayer",false);
        t.putString("hs_raid_party_type","SOLO");t.putUUID("hs_raid_party_id",id(10));
        t.putUUID("hs_raid_party_owner",id(1));
        var row=new CompoundTag();row.putUUID("id",id(1));row.putString("kind","PLAYER");
        var list=new ListTag();list.add(row);t.put("hs_raid_party_members",list);return t;
    }
    @Test void canonicalPartyMustMatchOnEitherSideOfCompressedReload() throws Exception {
        var tag=session();
        assertNull(SoloEntryRecord.outcome(id(1),id(7),tag,true,6));
        SoloEntryRecord.capture(id(1),id(7),tag,occupancy());
        var bytes=new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag,bytes);
        var s=NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()),NbtAccounter.create(65536));
        var proof=SoloEntryRecord.outcome(id(1),id(7),s,true,6);
        assertNotNull(proof);assertEquals(id(10),proof.raid());assertEquals(id(1),proof.entrants().getFirst());
        assertNull(SoloEntryRecord.outcome(id(1),id(7),s,true,5));
        assertNull(SoloEntryRecord.outcome(id(1),id(8),s,true,6));
        assertNull(SoloEntryRecord.outcome(id(2),id(7),s,true,6));
        assertNull(SoloEntryRecord.outcome(id(1),id(7),s,false,6));
        s.putUUID("hs_active_gate_party_id",id(11));
        assertNull(SoloEntryRecord.outcome(id(1),id(7),s,true,6));
        SoloEntryRecord.clear(tag);
        assertNull(SoloEntryRecord.outcome(id(1),id(7),tag,true,6));
    }
    @Test void occupiedPartyNeverDropsAConflictingOrUnknownMember() {
        var t=occupancy();
        var party=OccupiedRaid.read(t);
        assertNotNull(party);
        assertTrue(party.registered(id(1)));
        assertFalse(party.registered(id(2)));
        var list=t.getList("hs_raid_party_members",Tag.TAG_COMPOUND);
        var row=list.getCompound(0).copy();
        row.putString("kind","INDEPENDENT_HUNTER");
        list.add(row);
        assertNull(OccupiedRaid.read(t));
        row.putUUID("id",id(2));
        party=OccupiedRaid.read(t);
        assertNotNull(party);
        assertEquals(2,party.members().size());
        assertFalse(party.registered(id(2)));
        row.putString("kind","FUTURE_KIND");assertNull(OccupiedRaid.read(t));
        row.putString("kind","GUILD_HUNTER");assertNotNull(OccupiedRaid.read(t));
        row.remove("id");assertNull(OccupiedRaid.read(t));
        t.remove("hs_raid_party_members");assertNull(OccupiedRaid.read(t));
    }
    @Test void changedOrMissingOccupancyNeverTurnsIntoASoloClear(){
        for(String key:occupancy().getAllKeys()) {
            var t=occupancy();t.remove(key);
            var s=session();
            SoloEntryRecord.capture(id(1),id(7),s,t);
            assertNull(SoloEntryRecord.outcome(id(1),id(7),s,true,6),key);
        }
        var original=occupancy();var s=session();
        var members=original.getList("hs_raid_party_members",Tag.TAG_COMPOUND);
        members.add(members.get(0).copy());
        SoloEntryRecord.capture(id(1),id(7),s,original);
        members.remove(1);
        assertNull(SoloEntryRecord.outcome(id(1),id(7),s,true,6));
        original.putBoolean("hs_raid_ever_multiplayer",true);
        SoloEntryRecord.capture(id(1),id(7),s,original);
        assertNull(SoloEntryRecord.outcome(id(1),id(7),s,true,6));
    }
    @Test void refusedRequestIsNotAnIncidentAndOneRealCommitCannotBeReportedTwice() {
        var c=new com.huntersandgates.society.civic.CivicState();
        c.observe(id(1),true,"Independent",0,"B",com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,0);
        assertFalse(c.canReportEntry(id(1),1));
        assertTrue(c.configure(c.revision(),1,c.law(0)));
        assertTrue(c.canReportEntry(id(1),1));
        assertFalse(c.canReportEntry(id(2),1));
        var s=session();s.putLong("hs_active_gate_started",431);
        var g=occupancy();
        String before=c.toJson();
        assertFalse(GateIncident.commit(c,id(1),id(7),s,g));
        GateIncident.bind(s,id(1),id(7),0,1);
        s.putBoolean("hs_active_gate_entered",false);
        assertFalse(GateIncident.commit(c,id(1),id(7),s,g));
        s.putBoolean("hs_active_gate_entered",true);
        assertFalse(GateIncident.commit(c,id(1),id(8),s,g));
        assertFalse(GateIncident.commit(c,id(2),id(7),s,g));
        s.putLong("hs_active_gate_started",432);
        assertFalse(GateIncident.commit(c,id(1),id(7),s,g));
        assertEquals(before,c.toJson());
        s.putLong("hs_active_gate_started",431);
        assertTrue(GateIncident.commit(c,id(1),id(7),s,g));
        var copy=com.huntersandgates.society.civic.CivicState.fromJson(c.toJson());
        assertFalse(GateIncident.commit(copy,id(1),id(7),s,g));
        assertEquals(1,copy.investigations().size());
        assertEquals(com.huntersandgates.society.civic.CivicState.Offense.ILLEGAL_GATE_ENTRY,
                copy.investigations().getFirst().offense());
        assertEquals(c.toJson(),copy.toJson());
        copy.observe(id(4),false,"Case Officer",0,"B",com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,1);
        assertTrue(copy.assignStaff(0,com.huntersandgates.society.civic.CivicState.Department.INVESTIGATIONS,id(4)));
        assertEquals(0,copy.investigate(2,java.util.Set.of(),1));
        assertEquals(1,copy.investigate(3,java.util.Set.of(id(4)),1));
        assertEquals(com.huntersandgates.society.civic.CivicState.CaseStatus.WARRANT,
                copy.investigations().getFirst().status());
        assertFalse(GateIncident.commit(copy,id(1),id(7),s,g));
        GateIncident.clear(s);
        assertFalse(GateIncident.marked(s));
    }
    @Test void explicitIntentCannotTransferOrAuthorizeASecondEntry() {
        var m=GateClearanceTest.m(1,Rank.A);
        var p=GateClearanceTest.plan(Gate.A,GateClearance.Route.SOLO,null,m);
        var i=new GateIncident.Intent(p,2);
        var s=session();
        i.pending(s,id(1),p.gate(),0);
        assertFalse(GateIncident.marked(s));
        assertFalse(i.start(p,3));
        assertFalse(i.start(GateClearanceTest.plan(Gate.D,p.route(),null,m),2));
        assertTrue(i.start(p,2));
        assertFalse(i.start(p,2));
        i.pending(s,id(1),id(11),0);
        assertFalse(GateIncident.marked(s));
        i.pending(s,id(1),p.gate(),0);
        assertTrue(GateIncident.marked(s));
        GateIncident.clear(s);
        i.pending(s,id(1),p.gate(),1);
        assertFalse(GateIncident.marked(s));
        var special=GateClearanceTest.plan(Gate.S,p.route(),null,m);
        assertFalse(new GateIncident.Intent(special,2).start(special,2));
    }
    @Test void clearRequiresOriginalLegalEntryAcrossBothCodecs() throws Exception {
        var civic=new com.huntersandgates.society.civic.CivicState();
        civic.observe(id(1),true,"Confidential",0,"E",com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,0);
        civic.conceal(id(1),true);
        var m=GateClearanceTest.m(1,Rank.E);
        var a=new com.huntersandgates.society.civic.SoloSClearance.Achievement(id(1),
                com.huntersandgates.society.civic.SoloSClearance.Route.SOLO_A_CLEAR,true);
        for(int attempt=0;attempt<=3;attempt++) {
            var gate=id(70+attempt);
            var plan=new GateClearance.Plan(gate,"minecraft:overworld",Gate.S,id(1),
                    GateClearance.Route.SOLO,null,"public",java.util.List.of(m));
            var decision=SoloApplication.decide(civic,plan,attempt<2 ? java.util.List.of(a) : java.util.List.of());
            assertEquals(Math.max(0,attempt-1),decision.credited());
            var request=SoloApplication.issue(plan,decision);
            var permission=request.consume(plan);
            assertNotNull(permission);
            assertNull(request.consume(plan));
            assertFalse(GateClearance.inspect(plan,1,"Restricted site.","",permission,null).cleared());
            assertFalse(GateClearance.inspect(plan,1,"","Recover first.",permission,null).cleared());
            assertTrue(GateClearance.inspect(plan,1,"","",permission,null).cleared());
            var s=session();s.putUUID("hs_active_gate",gate);
            var g=occupancy();
            s.putUUID("hs_active_gate_party_id",id(90+attempt));
            g.putUUID("hs_raid_party_id",id(90+attempt));
            SoloEntryRecord.capture(id(1),gate,s,g);
            var bytes=new ByteArrayOutputStream();
            NbtIo.writeCompressed(s,bytes);
            s=NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()),NbtAccounter.create(65536));
            if(attempt==0) {
                // No career delta on a failed raid. Discard the original entry record on session cleanup.
                SoloEntryRecord.clear(s);
                assertNull(SoloEntryRecord.outcome(id(1),gate,s,true,6));
                civic=com.huntersandgates.society.civic.CivicState.fromJson(civic.toJson());
                continue;
            }
            assertNull(SoloEntryRecord.outcome(id(1),gate,s,false,6));
            var proof=SoloEntryRecord.outcome(id(1),gate,s,true,6);
            assertTrue(civic.recordSoloS(proof));
            civic=com.huntersandgates.society.civic.CivicState.fromJson(civic.toJson());
            assertFalse(civic.recordSoloS(proof));
            var next=SoloApplication.decide(civic,plan,java.util.List.of());
            assertEquals(attempt,next.credited());
            assertEquals(attempt==3 ? "PERMANENT":"PROVISIONAL",next.action().name());
            assertTrue(civic.registration(id(1)).concealed());
            assertTrue(civic.news().isEmpty());
        }
    }
    @Test void invalidOrUnauthorizedEntrantsEarnNoStanding() {
        var s=session();
        var g=occupancy();
        var row=g.getList("hs_raid_party_members",Tag.TAG_COMPOUND).getCompound(0);
        row.putUUID("id",new java.util.UUID(0,0));
        assertNull(OccupiedRaid.read(g));
        row.putUUID("id",id(1));
        SoloEntryRecord.capture(id(1),id(7),s,g);
        GateIncident.bind(s,id(1),id(7),0,1);
        assertNull(SoloEntryRecord.outcome(id(1),id(7),s,true,6));
        SoloEntryRecord.capture(id(1),id(7),s,g);
        GateIncident.clear(s);
        assertNull(SoloEntryRecord.outcome(id(1),id(7),s,true,6));
    }
}
