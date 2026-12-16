package com.huntersandgates.society.gate;

import com.huntersandgates.society.raid.GateRaidRoster.*;
import static com.huntersandgates.society.gate.GateClearance.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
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
}
