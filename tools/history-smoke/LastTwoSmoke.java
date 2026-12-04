import com.huntersandgates.history.*;
import java.util.*;
import static com.huntersandgates.history.WorldChronicle.*;
public class LastTwoSmoke {
    static UUID id(int n) { return new UUID(317,n); }
    static void check(boolean ok, String msg) { if(!ok) throw new AssertionError(msg); }
    public static void main(String[] args) {
        var h=WorldChronicle.existingWorld(42,0,Era.DEVELOPING,List.of(id(1)));
        var pair=new GuildPolitics.Pair(id(1),id(3),id(2));
        check(pair.first().equals(id(2)),"canonical pair");
        for(int n=1;n<=3;n++) {
            check(GuildPolitics.observe(h,pair,n,GuildPolitics.Signal.COOPERATION,true).changed(),"actual cooperation");
            check(!GuildPolitics.observe(h,pair,n,GuildPolitics.Signal.COOPERATION,true).changed(),"daily replay");
        }
        check(GuildPolitics.current(h,pair)==GuildPolitics.Relation.ALLIED,"sustained cooperation forms alliance");
        h=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(GuildPolitics.current(h,pair)==GuildPolitics.Relation.ALLIED,"alliance reload");
        for(int n=4;n<=8;n++) GuildPolitics.observe(h,pair,n,GuildPolitics.Signal.CONTEST,true);
        check(GuildPolitics.current(h,pair)==GuildPolitics.Relation.RIVALS,"sustained competing interests reverse alliance");
        for(int n=9;n<=15;n++) GuildPolitics.observe(h,pair,n,GuildPolitics.Signal.COOPERATION,false);
        check(GuildPolitics.current(h,pair)==GuildPolitics.Relation.NEUTRAL,"cooperation cannot override blocked diplomacy");
        h=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(GuildPolitics.current(h,pair)==GuildPolitics.Relation.NEUTRAL,"neutral transition reload");
        var root=id(10); var player=id(11); var other=id(12); var creature=id(13); var recovery=id(14); var caseId=id(15); var bounty=id(16);
        check(h.enqueue(new Event(root,16,id(1),Kind.MONSTER_INCIDENT_OBSERVED,Origin.COMMITTED,Visibility.PUBLIC,List.of(),List.of()))==Offer.QUEUED,"Public incident queued");
        check(h.retainedEvent(root).isPresent()&&h.archivedEvent(root).isEmpty(),"Pending incident is not archived");
        check(StoryObjectives.accept(h,player,root,StoryObjectives.Type.SCOUT,17)==Result.MISSING_CAUSE,"No scouting before the incident is archived");
        check(h.drain(1).recorded()==1&&h.archivedEvent(root).isPresent(),"Incident now archived");
        check(StoryObjectives.surveyed(h,player,root,StoryObjectives.Type.SCOUT,creature,17)==Result.CONFLICT,"no unaccepted credit");
        check(StoryObjectives.accept(h,player,root,StoryObjectives.Type.SCOUT,17)==Result.ADDED,"accept scout");
        check(StoryObjectives.surveyed(h,other,root,StoryObjectives.Type.SCOUT,creature,18)==Result.CONFLICT,"actor isolation");
        check(StoryObjectives.surveyed(h,player,root,StoryObjectives.Type.SCOUT,creature,18)==Result.ADDED,"native survey");
        check(StoryObjectives.accept(h,player,root,StoryObjectives.Type.RECOVERY,19)==Result.ADDED,"accept recovery");
        check(StoryObjectives.surveyed(h,player,root,StoryObjectives.Type.RECOVERY,creature,20)==Result.MISSING_CAUSE,"recovery requires actual public evidence");
        h.enqueue(new Event(recovery,20,id(1),Kind.MONSTER_RECOVERY_OBSERVED,Origin.COMMITTED,Visibility.PUBLIC,List.of(),List.of(root)));
        check(StoryObjectives.surveyed(h,player,root,StoryObjectives.Type.RECOVERY,recovery,21)==Result.MISSING_CAUSE,"queued recovery cannot complete before causal archival");
        check(h.drain(1).recorded()==1,"actual recovery archived");
        check(StoryObjectives.surveyed(h,player,root,StoryObjectives.Type.RECOVERY,recovery,21)==Result.ADDED,"recovery evidence");
        check(StoryObjectives.caseContext(h,player,caseId,id(1),22)==Result.ADDED,"private authorized case");
        var cr=StoryObjectives.caseRoot(player,caseId);
        check(StoryObjectives.accept(h,other,cr,StoryObjectives.Type.INVESTIGATION,22)==Result.MISSING_CAUSE,"private case isolation");
        check(StoryObjectives.accept(h,player,cr,StoryObjectives.Type.INVESTIGATION,22)==Result.ADDED,"opt into case");
        check(StoryObjectives.paid(h,player,caseId,bounty,23)==Result.CONFLICT,"cannot complete before native funding");
        check(StoryObjectives.funded(h,player,caseId,bounty,23)==Result.ADDED,"exact escrow bound");
        check(StoryObjectives.paid(h,player,caseId,id(17),24)==Result.CONFLICT,"wrong bounty denied");
        check(StoryObjectives.paid(h,player,caseId,bounty,24)==Result.ADDED,"native paid work");
        check(StoryObjectives.paid(h,player,caseId,bounty,25)==Result.CONFLICT,"repeat denied");
        h=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(StoryObjectives.journal(h,player,8).size()==3 && StoryObjectives.journal(h,other,8).isEmpty(),"private reload journal");
        check(StoryObjectives.journal(h,player,8).stream().allMatch(e->e.status()==StoryObjectives.Status.COMPLETED),"completed objectives reload");
        check(h.publicPage(0,128).stream().noneMatch(e->e.kind().name().startsWith("STORY_")),"no private story evidence exported");
        System.out.println("Guild politics and contextual objective smoke passed: causal relations, replay, private field/investigation participation and save/reload");
    }
}
