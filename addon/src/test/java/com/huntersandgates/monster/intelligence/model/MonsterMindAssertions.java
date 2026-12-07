package com.huntersandgates.monster.intelligence.model;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static com.huntersandgates.monster.intelligence.model.TacticalContext.Action;

/** Runnable without Minecraft; the JUnit bridge executes these same behavioral scenarios. */
public final class MonsterMindAssertions {
    private static final UUID SELF=new UUID(1,1),ENEMY=new UUID(2,2),ALLY=new UUID(3,3);
    private static final IntelligenceSettings SETTINGS=IntelligenceSettings.defaults();
    private static final CognitionTraits SMART=new CognitionTraits(75,75,75,75,80,80,80,70,80,75,50,80,CognitionTraits.Personality.CAUTIOUS);
    private static final Observation.Point POSITION=new Observation.Point(10,64,5);
    private MonsterMindAssertions() { }
    public static void main(String[] args)throws Exception {
        deterministicSpecies();unknownAndHiddenTargets();reactionAndCommitment();actualCapabilities();learningChangesResponse();
        communicatedKnowledge();replaySurvivesEviction();retentionAndSearch();boundedLifetimeMemory();codecRejectsMalformedState();
        moraleAndCommand();presetsRemainCapabilityBounded();sightingRefreshDoesNotTrain();unidentifiedImpact();
        System.out.println("Monster intelligence model: 14 behavioral scenario groups passed");
    }
    static void deterministicSpecies() {
        var first=CognitionTraits.forSpecies("goblin",SELF,false);
        require(first.equals(CognitionTraits.forSpecies("goblin",SELF,false)),"A stable identity rerolled cognition");
        require(!first.equals(CognitionTraits.forSpecies("goblin",ALLY,false)),"Individual variation is absent");
        require(!first.equals(CognitionTraits.forSpecies("undead",SELF,false)),"Species tendencies are absent");
        var instinct=new CognitionTraits(10,75,70,10,10,10,80,90,20,20,10,20,CognitionTraits.Personality.AGGRESSIVE);
        var context=TacticalContext.builder(50).target(ENEMY,true,false,5).numbers(2,1).actions(Action.FLANK).build();
        require(new MonsterMind(SELF,SMART).decide(context,SETTINGS).action()==Action.FLANK,"Cunning monster cannot plan a legal flank");
        require(new MonsterMind(SELF,instinct).decide(context,SETTINGS).action()==Action.CONTINUE_NATIVE,"Instinctive monster received generic tactical genius");
        require(SMART.reactionTicks(Long.MAX_VALUE)>=3,"Experience supplied instant reactions");
    }
    static void unknownAndHiddenTargets() {
        var mind=new MonsterMind(SELF,SMART);
        var invisible=TacticalContext.builder(10).target(ENEMY,false,false,1).actions(Action.SEARCH,Action.FLANK,Action.OBSERVE).build();
        require(mind.decide(invisible,SETTINGS).action()==Action.OBSERVE,"Unseen enemy was tracked without knowledge");
        require(!mind.observe(observation(1,ALLY,ENEMY,10,Observation.Outcome.SEEN),10,SETTINGS),"Foreign direct observation was accepted");
        require(!mind.observe(observation(1,SELF,ENEMY,11,Observation.Outcome.SEEN),10,SETTINGS),"Future observation was accepted");
        require(mind.observe(observation(1,SELF,ENEMY,10,Observation.Outcome.SEEN),10,SETTINGS),"Valid sighting was rejected");
        var lost=TacticalContext.builder(30).target(ENEMY,false,false,0).actions(Action.SEARCH,Action.FLANK,Action.INTERRUPT).build();
        require(mind.decide(lost,SETTINGS).action()==Action.SEARCH,"Lost target was attacked from hidden current position");
        require(mind.target(ENEMY,30,SETTINGS).orElseThrow().position().equals(POSITION),"Last known position changed without observation");
        var noise=new Observation(new UUID(4,4),null,SELF,"footstep",Observation.Sense.AUDITORY,Observation.Outcome.SEEN,40,
                new Observation.Point(-3,64,8),.4);
        require(mind.observe(noise,40,SETTINGS),"Unidentified audible noise was discarded");
        require(mind.knowledge(ALLY,"footstep",40,SETTINGS).isEmpty(),"Unidentified sound exposed a private identity");
        require(mind.lastHeard(41).orElseThrow().opponentId()==null,"Sound acquired an identity");
    }
    static void reactionAndCommitment() {
        var mind=new MonsterMind(SELF,SMART);
        var immediate=threatContext(100,100,40,false,Action.DODGE);
        require(mind.decide(immediate,SETTINGS).reason().equals("reaction_pending"),"Monster dodged before its reaction delay");
        require(mind.decide(threatContext(110,100,40,false,Action.DODGE),SETTINGS).action()==Action.DODGE,"Observed viable escape was ignored");
        var committed=TacticalContext.builder(110).target(ENEMY,true,false,6).actions(Action.DODGE).committedUntil(120)
                .threat(new TacticalContext.Threat("beam",100,40,true,false,false,false)).build();
        require(mind.decide(committed,SETTINGS).reason().equals("native_action_committed"),"Decision cancelled a committed native action");
        require(mind.decide(threatContext(150,100,20,false,Action.DODGE),SETTINGS).action()!=Action.DODGE,"Expired warning allowed retroactive evasion");
    }
    static void actualCapabilities() {
        var mind=new MonsterMind(SELF,SMART);
        require(mind.decide(threatContext(20,0,40,false),SETTINGS).action()==Action.CONTINUE_NATIVE,"Cognition fabricated a counter");
        require(mind.decide(threatContext(20,0,40,true,Action.DODGE,Action.RETREAT,Action.TAKE_COVER),SETTINGS).action()==Action.CONTINUE_NATIVE,
                "Soul-controlled creature freely moved");
        var armorOnly=TacticalContext.builder(20).target(ENEMY,true,false,3).actions(Action.CONTINUE_NATIVE)
                .threat(new TacticalContext.Threat("melee",0,30,true,true,false,false)).build();
        require(mind.decide(armorOnly,SETTINGS).action()!=Action.BLOCK,"Passive armor produced an active guard");
        var nativeGuard=TacticalContext.builder(20).target(ENEMY,true,false,3).actions(Action.BLOCK)
                .threat(new TacticalContext.Threat("melee",0,30,true,true,false,true)).build();
        require(mind.decide(nativeGuard,SETTINGS).action()==Action.BLOCK,"An actually available guard was ignored");
    }
    static void learningChangesResponse() {
        var experienced=new MonsterMind(SELF,SMART);
        var context=threatContext(110,100,40,false,Action.DODGE,Action.TAKE_COVER);
        require(experienced.decide(context,SETTINGS).action()==Action.DODGE,"Fresh creature knew an unobserved pattern");
        for(int i=1;i<=3;i++)require(experienced.observe(observation(i,SELF,ENEMY,i*20,Observation.Outcome.HIT),i*20,SETTINGS),"Valid exposure failed");
        require(experienced.knowledge(ENEMY,"beam",110,SETTINGS).orElseThrow().familiar(),"Repeated attacks did not build recognition");
        require(experienced.decide(context,SETTINGS).action()==Action.TAKE_COVER,"Repeated dangerous attacks did not influence choice");
        require(new MonsterMind(ALLY,SMART).decide(context,SETTINGS).action()==Action.DODGE,"Unrelated monster inherited private memories");
        require(experienced.decide(threatContext(110,100,40,false),SETTINGS).action()==Action.CONTINUE_NATIVE,"Learning supplied a missing defense");
        require(experienced.traits().equals(SMART),"Learning altered native-independent trait identity or granted stats");
    }
    static void communicatedKnowledge() {
        var sender=new MonsterMind(SELF,SMART);var receiver=new MonsterMind(ALLY,SMART);
        var direct=observation(1,SELF,ENEMY,20,Observation.Outcome.HIT);
        require(sender.observe(direct,20,SETTINGS),"Direct source failed");
        require(receiver.knowledge(ENEMY,"beam",20,SETTINGS).isEmpty(),"Knowledge teleported before communication");
        Observation report=sender.observationsForSharing(30,SETTINGS).getFirst().asReport(.8);
        require(receiver.observe(report,30,SETTINGS),"Delivered ally report failed");
        require(!receiver.observe(report,40,SETTINGS),"Same fact counted twice on repeated delivery");
        var knowledge=receiver.knowledge(ENEMY,"beam",40,SETTINGS).orElseThrow();
        require(knowledge.directExposures()==0&&knowledge.sourceId().equals(SELF),"Report became firsthand experience");
        require(receiver.learnedExposures()==0,"A report granted firsthand experience");
        require(receiver.observationsForSharing(40,SETTINGS).isEmpty(),"Unrestricted report forwarding duplicated provenance");
        require(report.observedTick()==20&&report.eventId().equals(direct.eventId()),"Report fabricated a new event/time");
    }
    static void replaySurvivesEviction()throws IOException {
        var settings=new IntelligenceSettings(IntelligenceSettings.Sophistication.ADVANCED,IntelligenceSettings.Retention.LIFETIME,8,8,16,16,10,2048,16);
        var mind=new MonsterMind(SELF,SMART);Observation original=observation(1,SELF,ENEMY,1,Observation.Outcome.HIT);
        for(int n=1;n<=40;n++)require(mind.observe(observation(n,SELF,ENEMY,n,Observation.Outcome.HIT),n,settings),"Ordered fact rejected");
        require(mind.receiptCount()==16&&mind.replayFloor()>=24,"Receipt bound lacks a replay watermark");
        long exposures=mind.learnedExposures();
        require(!mind.observe(original,50,settings),"Evicted fact relearned");
        var restored=decode(encode(mind));
        require(!restored.observe(original,60,settings)&&restored.learnedExposures()==exposures,"Reload lost replay protection");
        require(!restored.observe(observation(999,SELF,ENEMY,1,Observation.Outcome.HIT),60,settings),"A renamed stale event bypassed watermark");
    }
    static void retentionAndSearch() {
        var lifetime=SETTINGS.withRetention(IntelligenceSettings.Retention.LIFETIME);
        var mind=new MonsterMind(SELF,SMART);var event=observation(1,SELF,ENEMY,10,Observation.Outcome.HIT);
        mind.observe(event,10,lifetime);
        require(mind.knowledge(ENEMY,"beam",1_000_000,lifetime).isPresent(),"Lifetime salient knowledge disappeared");
        require(mind.target(ENEMY,1_000_000,lifetime).isEmpty(),"Lifetime knowledge became lifetime wall tracking");
        var encounter=SETTINGS.withRetention(IntelligenceSettings.Retention.ENCOUNTER);
        mind.advance(2_000,encounter);
        require(mind.knowledgeCount()==0&&mind.knowledge(ENEMY,"beam",2000,encounter).isEmpty(),"Shorter retention did not consolidate memory");
        require(!mind.observe(event,2_001,lifetime),"Retention change erased event receipts");
        require(!mind.observe(observation(2,SELF,ENEMY,2_002,Observation.Outcome.HIT),2_000,lifetime),"Future fact accepted after settings change");
    }
    static void boundedLifetimeMemory()throws IOException {
        var settings=SETTINGS.withRetention(IntelligenceSettings.Retention.LIFETIME);var mind=new MonsterMind(SELF,SMART);
        long tick=1;
        for(int enemy=0;enemy<40;enemy++)for(int cue=0;cue<20;cue++) {
            var observation=new Observation(new UUID(9,tick),new UUID(8,enemy),SELF,"attack_"+cue,Observation.Sense.VISUAL,
                    Observation.Outcome.SEEN,tick,POSITION,.8);
            require(mind.observe(observation,tick++,settings),"Fresh evidence failed at capacity");
        }
        require(mind.opponentCount()<=settings.maxOpponents()&&mind.knowledgeCount()<=settings.maxOpponents()*settings.maxCuesPerOpponent(),"Lifetime state grew without bound");
        require(mind.receiptCount()<=settings.maxReceipts()&&mind.observationsForSharing(tick,settings).size()<=settings.maxReports(),"Observation queues grew without bound");
        byte[] checkpoint=encode(mind);require(checkpoint.length<MonsterMind.MAX_SERIALIZED_BYTES,"Mind exceeded hard serialized ceiling");
        require(Arrays.equals(checkpoint,encode(decode(checkpoint))),"Checkpoint round trip changed canonical learned state");
    }
    static void codecRejectsMalformedState()throws IOException {
        var mind=new MonsterMind(SELF,SMART);mind.observe(observation(1,SELF,ENEMY,20,Observation.Outcome.HIT),20,SETTINGS);
        byte[] checkpoint=encode(mind);
        for(int length:List.of(0,4,8,30,checkpoint.length-1))expectIo(Arrays.copyOf(checkpoint,length),"Truncated checkpoint accepted");
        byte[] future=checkpoint.clone();future[7]=99;expectIo(future,"Unknown schema accepted");
        byte[] badMagic=checkpoint.clone();badMagic[0]=0;expectIo(badMagic,"Foreign checkpoint accepted");
        expectIllegal(()->new Observation(new UUID(4,5),ENEMY,SELF,"beam",Observation.Sense.VISUAL,Observation.Outcome.SEEN,20,POSITION,Double.NaN));
        expectIllegal(()->new Observation.Point(Double.NaN,64,0));
        expectIllegal(()->new IntelligenceSettings(IntelligenceSettings.Sophistication.EXTREME,IntelligenceSettings.Retention.LIFETIME,1000,8,128,16,10,2048,16));
    }
    static void moraleAndCommand() {
        var mind=new MonsterMind(SELF,SMART);double initial= mind.morale();
        mind.observe(observation(1,SELF,ENEMY,10,Observation.Outcome.ALLY_LOST),10,SETTINGS);
        require(mind.morale()<initial,"Witnessed ally death had no morale consequence");
        var wounded=TacticalContext.builder(30).target(ENEMY,true,false,5).condition(.05,.8).actions(Action.RETREAT).build();
        require(mind.decide(wounded,SETTINGS).action()==Action.RETREAT,"Critical condition ignored viable retreat");
        var succession=TacticalContext.builder(30).target(ENEMY,true,false,5).communication(true).leaderLost(true).actions(Action.RALLY).build();
        require(mind.decide(succession,SETTINGS).action()==Action.RALLY,"Capable surviving commander could not rally");
        var silenced=TacticalContext.builder(30).target(ENEMY,true,false,5).communication(false).leaderLost(true).actions(Action.RALLY).build();
        require(mind.decide(silenced,SETTINGS).action()!=Action.RALLY,"Rally ignored broken communication");
    }
    static void presetsRemainCapabilityBounded() {
        var mind=new MonsterMind(SELF,SMART);
        for(var preset:IntelligenceSettings.Sophistication.values()) {
            var settings=SETTINGS.withSophistication(preset);
            require(mind.decide(threatContext(20,0,40,false),settings).action()==Action.CONTINUE_NATIVE,"Difficulty granted unsupported counter");
            require(mind.decide(threatContext(0,0,40,false,Action.DODGE),settings).reason().equals("reaction_pending"),"Difficulty bypassed reaction time");
        }
        var flank=TacticalContext.builder(30).target(ENEMY,true,false,4).numbers(2,1).actions(Action.FLANK).build();
        require(mind.decide(flank,SETTINGS.withSophistication(IntelligenceSettings.Sophistication.BASIC)).action()==Action.CONTINUE_NATIVE,"Basic depth selected advanced coordination");
        require(mind.decide(flank,SETTINGS).action()==Action.FLANK,"Advanced depth did not enable legal coordination");
        var feint=TacticalContext.builder(80).target(ENEMY,true,false,4).actions(Action.FEINT).build();
        require(mind.decide(feint,SETTINGS).action()==Action.CONTINUE_NATIVE,"Advanced preset gained the deeper feint policy");
        require(mind.decide(feint,SETTINGS.withSophistication(IntelligenceSettings.Sophistication.REALISTIC)).action()==Action.FEINT,
                "Realistic preset did not select its supported deceptive opening");
        for(int i=1;i<=3;i++)mind.observe(observation(i,SELF,ENEMY,i*20,Observation.Outcome.HIT),i*20,SETTINGS);
        var counterplan=TacticalContext.builder(100).target(ENEMY,true,false,6).numbers(2,1).communication(true).actions(Action.RALLY)
                .threat(new TacticalContext.Threat("beam",100,40,false,false,false,false)).build();
        require(mind.decide(counterplan,SETTINGS.withSophistication(IntelligenceSettings.Sophistication.REALISTIC)).action()==Action.CONTINUE_NATIVE,
                "Realistic preset gained the extra learned group planning policy");
        require(mind.decide(counterplan,SETTINGS.withSophistication(IntelligenceSettings.Sophistication.EXTREME)).action()==Action.RALLY,
                "Extreme preset did not coordinate a genuinely learned response");
        require(new MonsterMind(SELF,SMART).decide(counterplan,SETTINGS.withSophistication(IntelligenceSettings.Sophistication.EXTREME)).action()!=Action.RALLY,
                "Extreme preset invented counter knowledge");
    }
    static void sightingRefreshDoesNotTrain()throws IOException {
        var mind=new MonsterMind(SELF,SMART);
        for(int tick=1;tick<=100;tick++) {
            var sighting=new MonsterMind.TargetMemory(ENEMY,new Observation.Point(tick,64,5),tick,Observation.Sense.VISUAL,1,SELF);
            require(mind.refreshTarget(sighting,tick,SETTINGS),"Fresh direct sighting failed");
        }
        require(mind.learnedExposures()==0&&mind.knowledgeCount()==0&&mind.receiptCount()==0,
                "Ordinary looking created attack expertise or consumed replay receipts");
        require(mind.target(ENEMY,100,SETTINGS).orElseThrow().position().x()==100,"Fresh sight did not update the known position");
        require(!mind.refreshTarget(new MonsterMind.TargetMemory(ENEMY,POSITION,99,Observation.Sense.VISUAL,1,SELF),101,SETTINGS),
                "An older sighting overwrote a newer position");
        require(!mind.refreshTarget(new MonsterMind.TargetMemory(ENEMY,POSITION,101,Observation.Sense.ALLY_REPORT,.8,ALLY),101,SETTINGS),
                "Report bypassed evidence receipts through position refresh");
        var restored=decode(encode(mind));
        require(restored.learnedExposures()==0&&restored.target(ENEMY,110,SETTINGS).orElseThrow().position().x()==100,
                "Saving/reloading a mere sighting invented experience or lost position");
    }
    static void unidentifiedImpact()throws IOException {
        var mind=new MonsterMind(SELF,SMART);double before= mind.morale();
        var impact=new Observation(new UUID(77,1),null,SELF,"native_damage",Observation.Sense.DAMAGE,
                Observation.Outcome.HIT,100,new Observation.Point(0,64,0),.45);
        require(mind.observe(impact,100,SETTINGS),"Actual unidentified impact was rejected");
        require(mind.morale()<before&&mind.learnedExposures()==1,"Felt damage had no own condition/experience consequence");
        require(mind.opponentCount()==0&&mind.knowledgeCount()==0&&mind.target(ENEMY,100,SETTINGS).isEmpty(),
                "Unidentified impact revealed hidden opponent identity or cue knowledge");
        require(mind.lastHeard(100).isEmpty()&&mind.observationsForSharing(100,SETTINGS).isEmpty(),
                "Impact was reused as a located sound or an identified report");
        require(!mind.observe(impact,101,SETTINGS)&&mind.learnedExposures()==1,"Impact callback replay granted extra experience");
        var restored=decode(encode(mind));
        require(!restored.observe(impact,110,SETTINGS)&&restored.learnedExposures()==1&&restored.opponentCount()==0,
                "Impact reload lost receipt or fabricated hidden identity");
        var context=TacticalContext.builder(110).target(ENEMY,false,false,0).actions(Action.SEARCH,Action.OBSERVE).build();
        require(restored.decide(context,SETTINGS).action()==Action.OBSERVE,"Unknown impact supplied an attacker search position");
    }
    private static TacticalContext threatContext(long now,long observed,int warning,boolean held,Action... legal) {
        return TacticalContext.builder(now).target(ENEMY,true,false,8).actions(legal)
                .threat(new TacticalContext.Threat("beam",observed,warning,true,false,false,held)).build();
    }
    private static Observation observation(long event,UUID observer,UUID opponent,long tick,Observation.Outcome outcome) {
        return new Observation(new UUID(7,event),opponent,observer,"beam",Observation.Sense.VISUAL,outcome,tick,POSITION,1);
    }
    private static byte[] encode(MonsterMind mind)throws IOException {
        var bytes=new ByteArrayOutputStream();mind.write(new DataOutputStream(bytes));return bytes.toByteArray();
    }
    private static MonsterMind decode(byte[] bytes)throws IOException {
        var input=new DataInputStream(new ByteArrayInputStream(bytes));var mind=MonsterMind.read(input);
        require(input.available()==0,"Unexpected trailing checkpoint bytes");return mind;
    }
    private static void expectIo(byte[] bytes,String reason) {
        try{decode(bytes);throw new AssertionError(reason);}catch(IOException expected){ }
    }
    private static void expectIllegal(Runnable action) {
        try{action.run();throw new AssertionError("Invalid public input accepted");}catch(IllegalArgumentException expected){ }
    }
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
