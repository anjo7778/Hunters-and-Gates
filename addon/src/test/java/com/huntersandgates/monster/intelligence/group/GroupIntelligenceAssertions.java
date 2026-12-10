package com.huntersandgates.monster.intelligence.group;

import com.huntersandgates.monster.intelligence.model.*;
import java.io.*;
import java.util.*;

/** Executable communication, command and bounded knowledge scenarios, independent of Minecraft timing. */
public final class GroupIntelligenceAssertions {
    private static final IntelligenceSettings SETTINGS=IntelligenceSettings.defaults();
    private static final UUID ENEMY=new UUID(9,9);
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static CognitionTraits traits(int leadership){return new CognitionTraits(65,75,60,75,70,70,75,60,80,leadership,60,80,CognitionTraits.Personality.LOYAL);}
    private static MonsterMind mind(long id){return new MonsterMind(new UUID(0,id),traits(60));}
    private static Observation observation(MonsterMind owner,long event,long tick){return new Observation(new UUID(8,event),ENEMY,owner.id(),"attack:beam",Observation.Sense.VISUAL,Observation.Outcome.HIT,tick,new Observation.Point(4,1,0),.9);}
    private static GroupCommunication.Contact contact(MonsterMind sender,MonsterMind receiver,double distance,
            boolean sameDimension,boolean allied,boolean heard,GroupCommunication.Channel channel,boolean hive){
        return new GroupCommunication.Contact(sender.id(),receiver.id(),new Observation.Point(0,0,0),
                new Observation.Point(distance,0,0),sameDimension,allied,channel,heard,true,24,.8,hive);
    }
    public static void localCommunicationAndProvenance(){
        var sender=mind(1);var receiver=mind(2);var stranger=mind(3);
        Observation fact=observation(sender,1,10);check(sender.observe(fact,10,SETTINGS),"A direct visual observation is accepted");
        for(var blocked:List.of(contact(sender,receiver,30,true,true,true,GroupCommunication.Channel.CALL,false),
                contact(sender,receiver,10,false,true,true,GroupCommunication.Channel.CALL,false),
                contact(sender,receiver,10,true,false,true,GroupCommunication.Channel.CALL,false),
                contact(sender,receiver,10,true,true,false,GroupCommunication.Channel.GESTURE,false),
                contact(sender,receiver,10,true,true,true,GroupCommunication.Channel.HIVE,false)))
            check(GroupCommunication.reports(sender,receiver,blocked,20,SETTINGS).isEmpty(),"No out-of-range, unseen, hostile or invented-hive communication");
        var link=contact(sender,receiver,10,true,true,true,GroupCommunication.Channel.CALL,false);
        List<Observation> reports=GroupCommunication.reports(sender,receiver,link,20,SETTINGS);
        check(reports.size()==1&&receiver.knowledgeCount()==0,"Authenticated report preparation does not mutate its persistence owner");
        Observation report=reports.getFirst();
        check(report.eventId().equals(fact.eventId())&&report.sourceId().equals(sender.id())&&report.observedTick()==10
                &&report.sense()==Observation.Sense.ALLY_REPORT&&report.confidence()<fact.confidence(),"Reporting preserves original source/time and uncertainty");
        check(receiver.observe(report,20,SETTINGS),"Receiver learns via its actual owner");
        check(GroupCommunication.communicate(sender,receiver,link,21,SETTINGS)==0,"Repeated warning is not a second exposure");
        check(receiver.knowledge(ENEMY,"attack:beam",21,SETTINGS).orElseThrow().directExposures()==0,"Reported knowledge is never firsthand");
        check(GroupCommunication.reports(receiver,stranger,contact(receiver,stranger,10,true,true,true,GroupCommunication.Channel.CALL,false),21,SETTINGS).isEmpty(),
                "No global rumor relay or source laundering");
        check(GroupCommunication.reports(sender,stranger,contact(sender,stranger,10,true,true,true,GroupCommunication.Channel.CALL,false),21,
                SETTINGS.withSophistication(IntelligenceSettings.Sophistication.BASIC)).isEmpty(),"Basic sophistication does not gain advanced coordination");
    }
    public static void commandAndCapabilityLimits(){
        var leader=new GroupTactics.Member(new UUID(0,1),traits(95),1,true,false,false,true,true,true);
        var deputy=new GroupTactics.Member(new UUID(0,2),traits(70),1,true,true,false,false,true,true);
        var wounded=new GroupTactics.Member(new UUID(0,3),traits(20),.1,true,false,false,false,true,true);
        var rooted=new GroupTactics.Member(new UUID(0,4),traits(10),.1,false,false,false,false,true,true);
        var plan=GroupTactics.plan(List.of(leader,deputy,wounded,rooted),null,0,false,true);
        check(plan.commander().orElseThrow().equals(leader.id()),"Observed eligible leadership selects commander");
        check(plan.assignments().size()==4&&plan.forMember(wounded.id()).orElseThrow().order()==GroupTactics.Order.WITHDRAW,"Wounded mobile member can choose retreat without new bodies");
        check(plan.forMember(rooted.id()).orElseThrow().order()==GroupTactics.Order.HOLD,"Intelligence cannot give a rooted creature movement");
        check(plan.forMember(deputy.id()).orElseThrow().role()!=GroupTactics.Role.DEFENDER,"A ranged ally without a guard capability does not acquire active blocking");
        var succession=GroupTactics.plan(List.of(deputy,wounded,rooted),leader.id(),1,true,false);
        check(succession.succession()&&succession.commander().orElseThrow().equals(deputy.id())&&succession.cohesion()<plan.cohesion(),"Lost contact/leadership and witnessed loss affect cohesion and succession");
        check(succession.forMember(deputy.id()).orElseThrow().order()==GroupTactics.Order.SPREAD,"Mobile ally can respond to an actually observed area threat");
    }
    public static void boundedGroupPersistenceAndReplay() throws Exception {
        var settings=SETTINGS.withRetention(IntelligenceSettings.Retention.LIFETIME);
        UUID group=new UUID(2,1),source=new UUID(3,1);var ledger=new ColonyIntelligence();
        var original=new ColonyIntelligence.Report(new UUID(7,0),source,ENEMY,"attack:0",240_000,90,true);
        check(ledger.record(group,original,source,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(240_100,10),settings),"First group observation");
        for(int i=1;i<80;i++)check(ledger.record(group,new ColonyIntelligence.Report(new UUID(7,i),source,ENEMY,
                "attack:"+(i%10),240_000+i,90,i%2==0),source,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(240_100,10),settings),"Bounded distinct observations continue");
        check(ledger.knowledge(group,240_100,settings).size()==ColonyIntelligence.MAX_FACTS,"Lifetime knowledge is bounded");
        check(!ledger.record(group,original,source,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(240_100,10),settings),"Evicted observation cannot be replayed as new learning");
        var bytes=new ByteArrayOutputStream();ledger.write(new DataOutputStream(bytes));var restored=new ColonyIntelligence();
        restored.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())),Map.of(group,10L));
        var copy=new ByteArrayOutputStream();restored.write(new DataOutputStream(copy));
        check(Arrays.equals(bytes.toByteArray(),copy.toByteArray()),"Knowledge and replay receipts round-trip exactly");
        check(!restored.record(group,original,source,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(240_100,10),settings),"Reload preserves replay floor");
        check(restored.knowledge(group,300_000,SETTINGS.withRetention(IntelligenceSettings.Retention.SHORT_TERM)).isEmpty(),"Short retention stops old knowledge influencing current decisions");
        var receiver=new UUID(2,2);check(restored.knowledge(receiver,240_100,settings).isEmpty(),"Uncontacted group receives no faction-wide telepathy");
        check(restored.share(group,receiver,new ColonyIntelligence.Clock(264_000,11),settings)>0,"An authenticated meeting can deliver bounded known facts");
        var received=restored.knowledge(receiver,264_000,settings).getFirst();
        check(received.sourceId().equals(source)&&received.messengerId().equals(group)&&received.origin()==ColonyIntelligence.Origin.SHARED_CONTACT
                &&received.confidence()<90,"Teaching retains original witness and identifies messenger");
        check(restored.share(group,receiver,new ColonyIntelligence.Clock(264_000,11),settings)==0,"The same meeting cannot duplicate its learning");
    }
    public static void messengerCannotKnowFutureHomeReports(){
        var ledger=new ColonyIntelligence();UUID home=new UUID(5,1),destination=new UUID(5,2),source=new UUID(6,1);
        check(ledger.record(home,new ColonyIntelligence.Report(new UUID(7,1),source,ENEMY,"known:before",24_000,90,true),
                source,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(24_000,1),SETTINGS),"Origin knows a genuine predeparture fact");
        check(ledger.record(home,new ColonyIntelligence.Report(new UUID(7,2),source,ENEMY,"known:after",72_000,90,true),
                source,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(72_000,3),SETTINGS),"Origin learns something while messenger is away");
        check(ledger.record(home,new ColonyIntelligence.Report(new UUID(7,3),source,ENEMY,"delivered:after",24_010,90,true),
                source,ColonyIntelligence.Origin.SHARED_CONTACT,new ColonyIntelligence.Clock(72_000,3),SETTINGS),"A delayed report preserves its older observation time");
        check(ledger.share(home,destination,new ColonyIntelligence.Clock(96_000,4),2,48_000,SETTINGS)==1,"Actual traveling unit carries only predeparture knowledge");
        var learned=ledger.knowledge(destination,96_000,SETTINGS);
        check(learned.size()==1&&learned.getFirst().cue().equals("known:before"),"Neither future observation nor late delivery reaches the absent messenger");
    }
    public static void maxGroupCapacity() throws Exception {
        var ledger=new ColonyIntelligence();Map<UUID,Long> days=new HashMap<>();
        var settings=SETTINGS.withRetention(IntelligenceSettings.Retention.LIFETIME);
        for(int group=0;group<ColonyIntelligence.MAX_GROUPS;group++){
            UUID id=new UUID(99,group);days.put(id,1L);
            for(int i=0;i<32;i++)check(ledger.record(id,new ColonyIntelligence.Report(new UUID(group,i),id,ENEMY,
                    "a".repeat(125)+(i%10),24_000+i,95,true),id,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(24_100,1),settings),"Each valid bounded group observation");
        }
        var extra=new UUID(99,ColonyIntelligence.MAX_GROUPS);
        check(!ledger.record(extra,new ColonyIntelligence.Report(extra,extra,ENEMY,"attack",24_100,90,true),extra,
                ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(24_100,1),settings),"Full ledger refuses a new group without overwriting history");
        var bytes=new ByteArrayOutputStream();ledger.write(new DataOutputStream(bytes));
        check(bytes.size()<1_900_000,"Saturated group memory remains inside its bounded portion of the combined ecology checkpoint");
        var restored=new ColonyIntelligence();restored.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())),days);
        check(restored.groups()==ColonyIntelligence.MAX_GROUPS,"Saturated valid group records persist");
        System.out.println("Saturated intelligence group checkpoint: "+bytes.size()+" bytes");
    }
}
