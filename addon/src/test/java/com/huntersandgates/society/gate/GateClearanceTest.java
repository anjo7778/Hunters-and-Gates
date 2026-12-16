package com.huntersandgates.society.gate;

import com.huntersandgates.society.raid.GateRaidRoster.*;
import static com.huntersandgates.society.gate.GateClearance.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.raid.OrdinarySGroup;

class GateClearanceTest {
    static UUID id(int n) {return new UUID(1,n);}
    static Member m(int n,Rank rank) {
        return new Member(new Hunter(id(n),rank,true,true,true,false),n%2==1,7,9,null);
    }
    static Plan plan(Gate rank,Route route,UUID guild,Member... crew) {
        return new Plan(id(100),"minecraft:overworld",rank,id(1),route,guild,"claim1",List.of(crew));
    }
    static Review again(Plan p,String prior,Consent c) {return inspect(p,20,"","",c,prior);}
    private static CompoundTag guildRaid(UUID guild) {
        var gate=new CompoundTag();
        gate.putBoolean("hs_live_npc_raid",true);
        gate.putBoolean("hs_raid_occupied",true);
        gate.putString("hs_raid_party_type","NPC_GUILD");
        gate.putUUID("hs_raid_party_id",id(20));
        gate.putUUID("hs_raid_party_guild",guild);
        gate.putUUID("hs_raid_party_owner",id(30));
        gate.putLong("hs_raid_party_started",110);
        gate.putLong("hs_live_npc_raid_started",110);
        var roster=new ListTag();
        for(int n=1;n<=3;n++) {
            var row=new CompoundTag();
            row.putUUID("id",id(n));
            row.putString("kind","GUILD_HUNTER");
            roster.add(row);
        }
        gate.put("hs_raid_party_members",roster);
        return gate;
    }

    private static CompoundTag reload(CompoundTag tag) throws IOException {
        var bytes=new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag,bytes);
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()),
                NbtAccounter.create(65536));
    }

    @Test void aCompetingGuildCannotAliasTheSameSavedNpcParty() throws IOException {
        var original=OccupiedRaid.read(reload(guildRaid(id(40))));
        assertNotNull(original);
        assertEquals(original,OccupiedRaid.read(reload(guildRaid(id(40)))));
        assertNotEquals(original,OccupiedRaid.read(reload(guildRaid(id(41)))));
    }

    @Test void npcGuildOccupancyRequiresAnIdentifiableGuild() throws IOException {
        var gate=guildRaid(id(40));
        gate.remove("hs_raid_party_guild");
        assertNull(OccupiedRaid.read(reload(gate)));
        gate.putUUID("hs_raid_party_guild",new UUID(0,0));
        assertNull(OccupiedRaid.read(reload(gate)));
        gate.putUUID("hs_raid_party_guild",id(40));
        gate.putByte("hs_raid_occupied",(byte)2);
        assertNull(OccupiedRaid.read(reload(gate)));
    }

    @Test void onlyTheDispatchedGuildMatchesALiveUnreinforcedOperation() throws IOException {
        var site=new GateRightsState.GateKey(id(100),"minecraft:overworld");
        var gate=reload(guildRaid(id(40)));
        var roster=List.of(id(3),id(2),id(1));
        assertTrue(OccupiedRaid.confirmsGuild(site,gate,site,id(20),id(40),roster));
        assertFalse(OccupiedRaid.confirmsGuild(site,gate,site,id(20),id(41),roster));
        assertFalse(OccupiedRaid.confirmsGuild(site,gate,site,id(20),id(30),roster)); // owner
        assertFalse(OccupiedRaid.confirmsGuild(site,gate,site,id(21),id(40),roster));
        assertFalse(OccupiedRaid.confirmsGuild(site,gate,new GateRightsState.GateKey(id(101),"minecraft:overworld"),
                id(20),id(40),roster));
        assertFalse(OccupiedRaid.confirmsGuild(site,gate,new GateRightsState.GateKey(id(100),"minecraft:the_end"),
                id(20),id(40),roster));
        for(var wrong:List.of(List.of(id(1),id(2)), List.of(id(1),id(2),id(2)), List.of(id(1),id(2),id(4))))
            assertFalse(OccupiedRaid.confirmsGuild(site,gate,site,id(20),id(40),wrong));

        gate.putUUID("hs_raid_party_owner",id(31));
        gate.putLong("hs_live_npc_raid_started",120); // transit can delay combat
        assertTrue(OccupiedRaid.confirmsGuild(site,reload(gate),site,id(20),id(40),roster));
        gate.putBoolean("hs_live_npc_raid",false);
        assertFalse(OccupiedRaid.confirmsGuild(site,reload(gate),site,id(20),id(40),roster));
        gate.putBoolean("hs_live_npc_raid",true);
        gate.putString("hs_raid_party_type","SOLO");
        assertFalse(OccupiedRaid.confirmsGuild(site,gate,site,id(20),id(40),roster));
        gate.putString("hs_raid_party_type","NPC_GUILD");
        gate.getList("hs_raid_party_members",Tag.TAG_COMPOUND).getCompound(0).putString("kind","PLAYER");
        assertFalse(OccupiedRaid.confirmsGuild(site,reload(gate),site,id(20),id(40),roster));
    }

    @Test void onlyAnEnteredPlayerOfTheCurrentPartyCanVerifyTheGate() {
        var session=new CompoundTag();
        session.putUUID("hs_active_gate",id(100));
        session.putUUID("hs_active_gate_party_id",id(20));
        session.putBoolean("hs_active_gate_entered",true);
        var occupation=new CompoundTag();
        occupation.putBoolean("hs_raid_occupied",true);
        occupation.putUUID("hs_raid_party_id",id(20));
        var roster=new ListTag();
        for(int n=1;n<=3;n++) {
            var row=new CompoundTag();
            row.putUUID("id",id(n));
            row.putString("kind",n==3?"INDEPENDENT_HUNTER":"PLAYER");
            roster.add(row);
        }
        occupation.put("hs_raid_party_members",roster);
        assertTrue(OccupiedRaid.confirmsPlayer(id(100),id(2),session,occupation));
        assertFalse(OccupiedRaid.confirmsPlayer(id(101),id(2),session,occupation));
        assertFalse(OccupiedRaid.confirmsPlayer(id(100),id(3),session,occupation));
        assertFalse(OccupiedRaid.confirmsPlayer(id(100),id(4),session,occupation));
        occupation.putUUID("hs_raid_party_id",id(21));
        assertFalse(OccupiedRaid.confirmsPlayer(id(100),id(2),session,occupation));
        occupation.putUUID("hs_raid_party_id",id(20));
        session.putInt("hs_active_gate_entered",1);
        assertFalse(OccupiedRaid.confirmsPlayer(id(100),id(2),session,occupation));
        session.putBoolean("hs_active_gate_entered",true);
        roster.getCompound(2).putUUID("id",id(1));
        assertFalse(OccupiedRaid.confirmsPlayer(id(100),id(2),session,occupation));
    }

    @Test void aCorrectionInvalidatesTheOldReviewEvenWhenTheSamePartyQualifies() {
        var crew=List.of(m(1,Rank.D),m(2,Rank.D),m(3,Rank.E),m(4,Rank.E),m(5,Rank.E));
        var provisional=plan(Gate.E,Route.LOBBY,null,crew.toArray(Member[]::new));
        var corrected=plan(Gate.D,Route.LOBBY,null,crew.toArray(Member[]::new));
        String stamp=provisional.identity();
        assertTrue(inspect(provisional,5,"","",null,stamp).cleared());
        assertFalse(inspect(corrected,5,"","",null,stamp).cleared());
        assertFalse(inspect(corrected,5,"Rights changed","",null,null).cleared());
        assertFalse(inspect(corrected,5,"","Needs aid",null,null).cleared());
        assertTrue(inspect(corrected,5,"","",null,null).cleared());
    }

    @Test void capacityIsSeparateFromClearanceAndCombat() {
        var p=plan(Gate.D,Route.LOBBY,null,m(1,Rank.D),m(2,Rank.D),m(3,Rank.E),m(4,Rank.E),m(5,Rank.E));
        var r=inspect(p,4,"","Equipment damaged.",null,null);
        assertTrue(r.roster().rosterMet());
        assertFalse(r.cleared());
        assertTrue(r.explanation().contains("4 places"));
        assertTrue(r.explanation().contains("Equipment damaged"));
        assertFalse(inspect(p,5,"",null,null,null).cleared());
        assertTrue(inspect(p,5,"","",null,null).cleared());
    }
    @Test void mixedTeamRevalidatedAfterOrderChangeAndRestart() {
        var a=m(1,Rank.C); var b=m(2,Rank.D); var c=m(3,Rank.D);
        var p=plan(Gate.E,Route.INDEPENDENT_HELP,null,a,b,c);
        String saved=p.identity();
        assertTrue(again(plan(Gate.E,p.route(),null,c,a,b),saved,null).cleared());
        assertFalse(again(p,"",null).cleared());
        for(var replacement:List.of(m(4,Rank.D),m(2,Rank.C),new Member(b.hunter(),true,7,9,null),
                new Member(b.hunter(),false,8,9,null),new Member(b.hunter(),false,7,9,id(9)),
                new Member(new Hunter(id(2),Rank.D,false,true,true,false),false,7,9,null),
                new Member(new Hunter(id(2),Rank.D,true,true,true,true),false,7,9,null))) {
            assertFalse(again(plan(Gate.E,p.route(),null,a,replacement,c),saved,null).cleared());
        }
        assertFalse(again(new Plan(p.gate(),p.dimension(),p.assessed(),id(2),p.route(),null,"claim1",p.members()),saved,null).cleared());
        assertFalse(again(new Plan(p.gate(),p.dimension(),p.assessed(),id(1),p.route(),null,"claim2",p.members()),saved,null).cleared());
    }
    @Test void ordinarySpecialRaidNeedsBothProofs() {
        var s=m(1,Rank.S);var t=m(2,Rank.S);
        var team=new Plan(id(100),"minecraft:overworld",Gate.S,id(1),Route.GUILD_HELP,id(50),
                site(null,null),List.of(s,t));
        var civic=new CivicState();
        for (var m:team.members()) {
            civic.observe(m.hunter().id(),m.player(),"Member",0,"A",CivicState.LicenseStatus.ACTIVE,7);
            civic.observe(m.hunter().id(),m.player(),"Member",0,"S",CivicState.LicenseStatus.ACTIVE,9);
        }
        var party=new OrdinarySGroup.Party(new GateRightsState.GateKey(team.gate(),team.dimension()),6,team.leader(),
                team.members().stream().map(m->new OrdinarySGroup.Entrant(m.hunter(),m.guild())).toList(),null);
        var command=new OrdinarySGroup.Command(id(50),id(10),id(11),id(12),8,14);
        var order=new OrdinarySGroup.Coordination(id(13),OrdinarySGroup.bind(civic,party),command,9,14);
        var approval=new OrdinarySGroup.Approval(id(14),order,10,14);
        class Source implements OrdinarySGroup.Records {
            long now=10;
            public CivicState civic(){return civic;}
            public long currentCycle(){return now;}
            public OrdinarySGroup.Party currentParty(){return party;}
            public OrdinarySGroup.Command command(UUID guild,UUID op){return command;}
            public OrdinarySGroup.Coordination coordination(UUID key){return order;}
            public OrdinarySGroup.Approval approval(UUID key){return approval;}
        }
        var source=new Source();
        var c=new Consent(Approval.SPECIAL,team,new GroupReview(source,order.id(),approval.id()));
        assertTrue(again(team,null,c).cleared());
        assertFalse(again(team,null,new Consent(Approval.SPECIAL,team)).cleared());
        assertFalse(inspect(team,1,"","",c,null).cleared());
        assertFalse(inspect(team,2,"Denied","",c,null).cleared());
        assertFalse(inspect(team,2,"","Unprepared",c,null).cleared());
        var altered=new Plan(team.gate(),team.dimension(),Gate.S,id(1),team.route(),team.coordinator(),
                team.authority(),List.of(s,m(3,Rank.S)));
        assertFalse(again(altered,null,new Consent(Approval.SPECIAL,altered,c.group())).cleared());
        var wrongSite=new Plan(team.gate(),team.dimension(),Gate.S,id(1),team.route(),team.coordinator(),
                site(new GateRightsState.Ownership(id(5),id(1),3),null),team.members());
        assertFalse(again(wrongSite,null,new Consent(Approval.SPECIAL,wrongSite,c.group())).cleared());
        var wrongGuild=new Plan(team.gate(),team.dimension(),Gate.S,id(1),team.route(),id(99),
                team.authority(),team.members());
        assertFalse(again(wrongGuild,null,new Consent(Approval.SPECIAL,wrongGuild,c.group())).cleared());
        var wrongTime=new Plan(team.gate(),team.dimension(),Gate.S,id(1),team.route(),team.coordinator(),
                team.authority(),List.of(s,new Member(t.hunter(),t.player(),7,8,null)));
        assertFalse(again(wrongTime,null,new Consent(Approval.SPECIAL,wrongTime,c.group())).cleared());
        assertTrue(again(team,team.identity(),c).cleared());
        source.now=14;
        assertFalse(again(team,team.identity(),c).cleared());
        assertFalse(again(team,null,null).cleared());
        assertFalse(again(plan(Gate.S,Route.GUILD_HELP,id(50),s,m(3,Rank.S)),null,c).cleared());
        var no=plan(Gate.S,Route.GUILD_HELP,null,s,t);
        assertFalse(again(no,null,new Consent(Approval.SPECIAL,no)).cleared());
    }
    @Test void specialSoloNeverWaivesLicenseOwnershipOrReadiness() {
        var p=plan(Gate.S,Route.SOLO,null,m(1,Rank.E));
        var c=new Consent(Approval.SOLO,p);
        assertFalse(again(p,null,null).cleared());
        assertTrue(again(p,null,c).cleared());
        assertFalse(inspect(p,1,"Owner refused.","",c,null).cleared());
        assertFalse(inspect(p,1,"","Recover before entry.",c,null).cleared());
        var suspended=plan(Gate.S,Route.SOLO,null,new Member(new Hunter(id(1),Rank.S,true,false,true,false),true,7,9,null));
        assertFalse(again(suspended,null,new Consent(Approval.SOLO,suspended)).cleared());
        var other=new Plan(id(101),p.dimension(),p.assessed(),p.leader(),p.route(),null,p.authority(),p.members());
        assertFalse(again(other,null,c).cleared());
        var mixed=plan(Gate.S,Route.SOLO,null,m(1,Rank.S),m(2,Rank.S));
        assertFalse(again(mixed,null,new Consent(Approval.SOLO,mixed)).cleared());
    }
    @Test void noPowerOrRankSubstitute() {
        var p=plan(Gate.E,Route.LOBBY,null,m(1,Rank.GOD));
        assertFalse(again(p,null,null).cleared());
        assertTrue(again(p,null,null).explanation().contains("2 more eligible"));
        assertFalse(again(plan(Gate.E,Route.SOLO,null,m(1,Rank.GOD)),null,null).cleared());
        assertFalse(again(plan(Gate.E,Route.LOBBY,null,m(1,Rank.GOD),m(2,Rank.C),m(2,Rank.C)),null,null).cleared());
    }
    @Test void publicBriefingKeepsRankQuotaWithinTotalAndShowsSpecialConditions() {
        assertTrue(requirements(Gate.E).contains("3 E+"));
        assertTrue(requirements(Gate.D).contains("5 Hunters total, including 2 D+"));
        assertTrue(requirements(Gate.C).contains("8 Hunters total, including 4 C+"));
        assertTrue(requirements(Gate.B).contains("10 Hunters total, including 3 A."));
        assertTrue(requirements(Gate.A).contains("15 Hunters total, including 10 A or 1 S"));
        assertTrue(requirements(Gate.S).contains("at least 2 S Hunters, guild coordination and explicit Association approval"));
        assertFalse(requirements(null).contains("E Gate"));
    }

    @Test void independentEPreviewIsBoundToTheExactPartyAndRecheckedOnEntry() throws IOException {
        var leader=m(1,Rank.E);
        var helper=m(2,Rank.E);
        var second=m(4,Rank.E);
        var team=plan(Gate.E,Route.INDEPENDENT_HELP,null,leader,helper,second);
        var offer=preview(team,3,"","");
        assertEquals(team.identity(),offer.stamp());
        assertTrue(offer.feedback().contains("still requires"));
        assertFalse(offer.feedback().contains(offer.stamp()));
        var tags=new CompoundTag();
        tags.putString("stamp",offer.stamp());
        var bytes=new ByteArrayOutputStream();
        NbtIo.write(tags,new java.io.DataOutputStream(bytes));
        String restored=NbtIo.read(new java.io.DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))).getString("stamp");
        assertTrue(inspect(team,3,"","",null,restored).cleared());
        assertTrue(inspect(team,3,"Permission expired.","",null,restored).explanation().contains("Permission expired."));
        assertFalse(inspect(team,3,"","Helper conflict.",null,restored).cleared());
        assertFalse(inspect(team,3,"","",null,"").cleared());
        assertTrue(inspect(team,3,"","",null,"").explanation().contains("No current roster review"));
        var switched=plan(Gate.E,team.route(),null,leader,helper,m(6,Rank.E));
        assertTrue(inspect(switched,3,"","",null,restored).explanation().contains("team changed"));
        var revoked=new Member(new Hunter(id(4),Rank.E,true,false,true,false),false,7,9,null);
        var changed=plan(Gate.E,team.route(),null,leader,helper,revoked);
        assertTrue(inspect(changed,3,"","",null,restored).explanation().contains("unlicensed"));
        assertNull(preview(changed,3,"","").stamp());
        assertTrue(offer.stamp().equals(team.identity()));
    }

    @Test void previewExplainsShortageInsteadOfStampingAFullOrShortNativeListBlindly() {
        var leader=m(1,Rank.E);
        var helper=m(2,Rank.E);
        var pair=plan(Gate.E,Route.INDEPENDENT_HELP,null,leader,helper);
        var shortage=preview(pair,3,"","");
        assertNull(shortage.stamp());
        assertEquals("Need 1 more eligible Hunter (E+).",shortage.feedback());
        assertFalse(shortage.feedback().contains("team changed"));
        var trio=plan(Gate.E,pair.route(),null,leader,helper,m(4,Rank.E));
        assertNull(preview(trio,2,"","").stamp());
        assertTrue(preview(trio,2,"","").feedback().contains("2 places"));
        assertNull(preview(trio,3,"Permit expired.","").stamp());
        assertNull(preview(trio,3,"","Helper conflict.").stamp());
        assertNull(preview(plan(Gate.E,pair.route(),null,leader,helper,helper),3,"","").stamp());
        assertNull(preview(null,3,"","").stamp());
        assertNull(preview(plan(Gate.E,Route.SOLO,null,leader),3,"","").stamp());
    }
}
