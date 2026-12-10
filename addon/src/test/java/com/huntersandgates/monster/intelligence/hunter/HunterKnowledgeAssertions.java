package com.huntersandgates.monster.intelligence.hunter;

import com.huntersandgates.monster.intelligence.model.*;
import java.util.*;

/** Native-independent facts/provenance tests; native event, identity and paid lesson adapters have separate GameTests. */
public final class HunterKnowledgeAssertions {
    private static final UUID HUNTER=new UUID(1,1),OPPONENT=new UUID(2,2),OPERATION=new UUID(3,3);
    private static final IntelligenceSettings CONFIG=IntelligenceSettings.defaults();
    private static final Observation.Point POINT=new Observation.Point(2,64,4);
    private static void check(boolean valid,String why){if(!valid)throw new AssertionError(why);}
    private static Observation hit(UUID observer,long sequence,long tick){
        return new Observation(new UUID(7,sequence),OPPONENT,observer,"attack:beam",Observation.Sense.DAMAGE,Observation.Outcome.HIT,tick,POINT,.9);
    }
    public static void fieldEvidenceChangesOnlyCompatiblePreferences(){
        var knowledge=new HunterKnowledge(HUNTER);var expert=new HunterExpertise("TACTICAL","COUNTER_ATTACK",80,70,40,50,30,90,"FIGHTER");
        check(expert.preference(knowledge.risk(OPPONENT,10,CONFIG),"DEFENSE",.5)==0,"Even a veteran has no unobserved monster knowledge");
        check(!knowledge.observe(hit(new UUID(9,9),1,10),null,10,CONFIG),"A foreign witness cannot impersonate this Hunter");
        check(!knowledge.observe(hit(HUNTER,1,11),null,10,CONFIG),"Future facts are refused");
        check(knowledge.observe(hit(HUNTER,1,10),null,10,CONFIG)&&knowledge.observe(hit(HUNTER,2,11),null,11,CONFIG),"Actual independent harmful outcomes are learned");
        check(!knowledge.observe(hit(HUNTER,1,10),null,11,CONFIG),"Repeated callback is not a new exposure");
        var risk=knowledge.risk(OPPONENT,11,CONFIG);
        check(risk.harmful()==2&&expert.preference(risk,"DEFENSE",.5)>0&&expert.preference(risk,"STRIKE",.5)==0,"Learned danger influences compatible defense utility only");
        check(expert.preference(risk,"ESCAPE",.9)==0&&expert.preference(risk,"ESCAPE",.2)>0,"Withdrawal preference respects current observed condition");
        check(expert.shouldWithdraw(risk,.30)&&!expert.shouldWithdraw(risk,.8),"Repeated harm changes the wounded Hunter's native withdrawal input without forcing healthy flight");
        check(!expert.shouldWithdraw(knowledge.risk(new UUID(2,3),11,CONFIG),.2)
                &&!expert.shouldWithdraw(new HunterKnowledge.Risk(2,2,.9,true),.30),"Unknown opponents and uncertain secondhand reports cannot borrow firsthand caution");
        check(knowledge.reports(11,CONFIG).isEmpty(),"Private field observations do not become remote debrief reports");
        check(expert.focuses(24).containsAll(Set.of(HunterExpertise.Focus.DUELIST,HunterExpertise.Focus.TACTICIAN,
                HunterExpertise.Focus.MONSTER_SPECIALIST,HunterExpertise.Focus.VETERAN)),"Descriptions derive from actual native strategy and service");
    }
    public static void survivorRequiresExactOutcomeAndReturn(){
        var knowledge=new HunterKnowledge(HUNTER);knowledge.observeOperation(OPERATION,4,10);knowledge.observe(hit(HUNTER,1,10),OPERATION,10,CONFIG);
        check(!knowledge.nativeOutcome(new UUID(3,4),4,5,11,true),"Another operation cannot certify this observation");
        check(!knowledge.nativeOutcome(OPERATION,4,4,11,true),"An unchanged native counter is not an outcome");
        check(!knowledge.returned(OPERATION,11),"Idle without a committed result cannot invent a completed raid");
        check(knowledge.nativeOutcome(OPERATION,4,5,12,true),"Exact native operation records the survivor's outcome");
        check(knowledge.reports(12,CONFIG).isEmpty(),"Settlement cannot teleport a returning survivor's report");
        var restored=HunterKnowledge.decode(knowledge.encode(),HUNTER);
        check(restored.returned(OPERATION,20),"A subsequent verified return completes the same saved pending debrief");
        var fact=restored.reports(20,CONFIG).getFirst();
        check(fact.origin()==HunterKnowledge.Origin.SURVIVOR&&fact.operation().equals(OPERATION)
                &&fact.observation().sourceId().equals(HUNTER)&&fact.observation().observedTick()==10,"Return preserves actual original provenance");
        check(!restored.returned(OPERATION,21),"Returning callback settles once");
        var dead=new HunterKnowledge(HUNTER);dead.observeOperation(OPERATION,4,10);dead.observe(hit(HUNTER,1,10),OPERATION,10,CONFIG);
        check(dead.nativeOutcome(OPERATION,4,5,12,false)&&!dead.returned(OPERATION,20)&&dead.reports(20,CONFIG).isEmpty(),"A dead participant cannot give a survivor debrief");
    }
    public static void academyKeepsWitnessAndCannotLaunderReports(){
        var teacher=new HunterKnowledge(HUNTER);teacher.observe(hit(HUNTER,1,10),null,10,CONFIG);
        check(teacher.localDebrief(20),"A real completed lesson may debrief the surviving instructor's local observation");
        UUID studentId=new UUID(4,4);var student=new HunterKnowledge(studentId);var fact=teacher.reports(20,CONFIG).getFirst();
        check(student.learn(fact,HUNTER,.75,20,CONFIG),"A paid lesson transmits the genuine report");
        var report=student.facts(20,CONFIG).getFirst();
        check(report.observation().eventId().equals(fact.observation().eventId())&&report.observation().sourceId().equals(HUNTER)
                &&report.messenger().equals(HUNTER)&&report.observation().observedTick()==10&&report.origin()==HunterKnowledge.Origin.ACADEMY,
                "Teaching retains original event and witness rather than inventing student firsthand experience");
        check(report.observation().confidence()<fact.observation().confidence()&&student.directObservations()==0,"Reported knowledge stays uncertain and is not field expertise");
        check(!student.learn(fact,new UUID(5,5),.9,21,CONFIG),"A second teacher cannot multiply the same event");
        check(!teacher.learn(report,studentId,.9,21,CONFIG),"Circular report cannot reinforce its original observer");
        var mission=new HunterKnowledge(new UUID(6,6));mission.observe(hit(mission.hunter(),3,10),OPERATION,10,CONFIG);
        check(!mission.localDebrief(20)&&mission.reports(20,CONFIG).isEmpty(),"Academy callback cannot certify a still-unreturned operation");
        check(student.risk(OPPONENT,CONFIG.retention().ticks()+11,CONFIG).observations()==0,"Oral reports respect original observation age");
    }
    public static void boundedPersistenceAndOperationContinuity(){
        var knowledge=new HunterKnowledge(HUNTER);var lifetime=CONFIG.withRetention(IntelligenceSettings.Retention.LIFETIME);
        for(int i=0;i<200;i++)check(knowledge.observe(new Observation(new UUID(7,i),OPPONENT,HUNTER,"a".repeat(128),
                Observation.Sense.DAMAGE,Observation.Outcome.HIT,i,POINT,.9),null,i,lifetime),"Distinct actual exposures fit bounded work");
        check(knowledge.facts(200,lifetime).size()==HunterKnowledge.MAX_FACTS&&knowledge.receiptCount()==HunterKnowledge.MAX_RECEIPTS,"Knowledge and replay receipts stay capped");
        byte[] saved=knowledge.encode();check(saved.length<=HunterKnowledge.MAX_BYTES,"Largest field notes remain within native profile byte budget");
        var restored=HunterKnowledge.decode(saved,HUNTER);check(Arrays.equals(saved,restored.encode()),"Exact facts and replay barriers survive restart");
        check(!restored.observe(new Observation(new UUID(7,0),OPPONENT,HUNTER,"a".repeat(128),Observation.Sense.DAMAGE,
                Observation.Outcome.HIT,0,POINT,.9),null,200,lifetime),"Evicted receipt cannot be replayed after restart");
        boolean foreign=false,truncated=false;try{HunterKnowledge.decode(saved,new UUID(99,99));}catch(IllegalArgumentException expected){foreign=true;}
        try{HunterKnowledge.decode(Arrays.copyOf(saved,saved.length-1),HUNTER);}catch(IllegalArgumentException expected){truncated=true;}
        check(foreign&&truncated,"Foreign identity and damaged payload are refused without invented memories");
        var operation=new HunterKnowledge(HUNTER);operation.observeOperation(OPERATION,4,1);operation.observe(hit(HUNTER,1,1),OPERATION,1,CONFIG);
        UUID next=new UUID(3,4);operation.observeOperation(next,4,2);operation.observe(hit(HUNTER,2,2),next,2,CONFIG);
        check(!operation.nativeOutcome(OPERATION,4,5,3,true),"A replaced owner cannot certify an older pending trip");
        check(operation.nativeOutcome(next,4,5,3,true)&&operation.returned(next,4),"Only the currently verified operation is returned");
        check(operation.reports(4,CONFIG).size()==1&&operation.reports(4,CONFIG).getFirst().operation().equals(next),"Handoff does not silently inherit another operation's history");
        System.out.println("Saturated Hunter knowledge profile: "+saved.length+" bytes");
    }
    public static void main(String[] args){
        fieldEvidenceChangesOnlyCompatiblePreferences();survivorRequiresExactOutcomeAndReturn();
        academyKeepsWitnessAndCannotLaunderReports();boundedPersistenceAndOperationContinuity();
        System.out.println("PASS: Hunter factual learning, native expertise, verified survivor return, paid teaching provenance and bounded persistence");
    }
}
