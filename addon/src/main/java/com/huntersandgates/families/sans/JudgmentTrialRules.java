package com.huntersandgates.families.sans;

import java.util.*;
import static com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;

/** Bounded server witnesses, ordered rooms and independent durable trial certificates. */
public final class JudgmentTrialRules {
    public static final int ALL_MASTER_BRANCHES=0b111111;
    public enum Chamber { BONES, ARSENAL, ENDURANCE, SPACE, SOUL, COLOSSUS, BLASTERS, OSTEOFORGE, VITALITY,
        RESTRAINT, RESISTANCE, COORDINATION, COMMAND }
    public enum Kind { GUARDIAN_DEFEAT, PAID_TECHNIQUE, MELEE_HIT, GUARD, DUELIST_DEFEAT, ACTIVE_TICK, WAVE_CLEAR,
        SEAL, SAFE_EVASION, SOUL_OUTCOME, BOSS_PHASE, BOSS_DEFEAT, HAZARD_EVASION, FORMATION_OUTCOME,
        COLOSSUS_SECOND, COLOSSUS_OUTCOME, ROOM_CLEAR, CHANNEL_INTERRUPT, WEAPON_HIT, SAFE_SWITCH, WOUND_HEAL,
        ROOT_OUTCOME, SANCTUARY, ATTEMPT_ROOT, PERSONAL_SECOND, PERSONAL_OUTCOME }
    public enum Stage { UNCLAIMED, SOUL_WARDEN, SOVEREIGN_OF_JUDGMENT, ABSOLUTE_JUDGMENT, GOD_OF_JUDGMENT }
    private static final List<Chamber> FIRST=List.of(Chamber.BONES,Chamber.ARSENAL,Chamber.ENDURANCE,Chamber.SPACE,Chamber.SOUL,Chamber.COLOSSUS);
    private static final List<Chamber> TRANSCENDENT=List.of(Chamber.BONES,Chamber.BLASTERS,Chamber.SOUL,Chamber.SPACE,Chamber.OSTEOFORGE,Chamber.VITALITY,Chamber.COLOSSUS);
    private static final List<Chamber> AUTHORITY=List.of(Chamber.RESTRAINT,Chamber.RESISTANCE,Chamber.COORDINATION,Chamber.COLOSSUS);
    private static final List<Chamber> ASCENSION=List.of(Chamber.COMMAND,Chamber.RESISTANCE,Chamber.COLOSSUS);
    private JudgmentTrialRules(){}
    private static List<Chamber> rooms(Trial trial){return switch(trial){
        case JOB_CHANGE -> FIRST;case TRANSCENDENCE -> TRANSCENDENT;case AUTHORITY -> AUTHORITY;case ASCENSION -> ASCENSION;
    };}
    public static int chamberCount(Trial trial){return rooms(Objects.requireNonNull(trial)).size();}
    static boolean withinAttempt(Trial trial,long started,long now){
        return trial!=null&&started>=0&&now>=started&&(trial!=Trial.ASCENSION||now-started<12000);
    }
    public static boolean mayRequestNativeJob(boolean ownsSans,boolean nativeSystem,boolean vacantJob,
            boolean selectionPending,boolean nativePointsMet,int level,int nativeJobLevel,boolean judgmentComplete){
        return ownsSans&&nativeSystem&&vacantJob&&selectionPending&&nativePointsMet&&nativeJobLevel>=1&&level>=nativeJobLevel&&judgmentComplete;
    }
    public static Stage stage(boolean ownsNativeSoulWarden,boolean nativeJobFinished,int level,
            int masterBranchMask,boolean earnedTranscendent,boolean transcendenceTrial,boolean nativeAuthorityAttuned,boolean authorityTrial){
        if(!ownsNativeSoulWarden||!nativeJobFinished)return Stage.UNCLAIMED;
        if(level<100||masterBranchMask!=ALL_MASTER_BRANCHES||!earnedTranscendent||!transcendenceTrial)return Stage.SOUL_WARDEN;
        return nativeAuthorityAttuned&&authorityTrial?Stage.ABSOLUTE_JUDGMENT:Stage.SOVEREIGN_OF_JUDGMENT;
    }
    static boolean identity(UUID id){return id!=null&&(id.getMostSignificantBits()!=0||id.getLeastSignificantBits()!=0);}
    record Witness(UUID owner,UUID attempt,Chamber chamber,Kind kind,UUID source,long tick,String detail,UUID target){
        Witness(UUID owner,UUID attempt,Chamber chamber,Kind kind,UUID source,long tick,String detail){this(owner,attempt,chamber,kind,source,tick,detail,source);}
    }
    static final class Attempt {
        private final UUID owner,id;private final Trial trial;private final int initialCheckpoint;
        private int chamber;private final Map<Kind,Set<UUID>> witnesses=new EnumMap<>(Kind.class);
        private final Set<String> techniques=new HashSet<>(),roots=new HashSet<>(),branches=new HashSet<>();
        private final Set<String> attemptRoots=new HashSet<>(),attemptBranches=new HashSet<>();
        private final Set<UUID> attemptOutcomes=new HashSet<>();
        private final Set<UUID> formationTargets=new HashSet<>(),personalTargets=new HashSet<>();private final Map<String,Integer> forms=new HashMap<>();
        private int personalSeconds;private long lastPersonalSecond=-1;
        private final Map<Kind,Long> lastKind=new EnumMap<>(Kind.class);
        private long lastTick=-1,lastWitnessTick=-1,lastColossusSecond=-1,lastAttemptTick=-1;
        private int activeTicks,bossPhases,colossusSeconds;private UUID boss,colossus;private boolean bossDefeated;
        Attempt(UUID owner,UUID id){this(owner,id,Trial.JOB_CHANGE,0);}
        static Attempt resume(UUID owner,UUID id,int completed){return new Attempt(owner,id,Trial.JOB_CHANGE,completed);}
        static Attempt resume(UUID owner,UUID id,Trial trial,int completed){return new Attempt(owner,id,trial,completed);}
        private Attempt(UUID owner,UUID id,Trial trial,int completed){
            if(!identity(owner)||!identity(id)||owner.equals(id))throw new IllegalArgumentException("Invalid trial identity");
            this.owner=owner;this.id=id;this.trial=Objects.requireNonNull(trial);
            if(completed<0||completed>chamberCount(trial))throw new IllegalArgumentException("Invalid checkpoint");
            chamber=initialCheckpoint=completed;
        }
        Trial trial(){return trial;} UUID owner(){return owner;} UUID id(){return id;}
        int checkpoint(){return chamber;} boolean advancedFrom(int checkpoint){return initialCheckpoint==checkpoint&&chamber==checkpoint+1;}
        boolean complete(){return chamber==chamberCount(trial);} Chamber chamber(){return complete()?null:rooms(trial).get(chamber);}
        int count(Kind kind){return witnesses.getOrDefault(kind,Set.of()).size();}
        int combatTicks(){return activeTicks;} int colossusSeconds(){return colossusSeconds;}
        int personalSeconds(){return personalSeconds;}
        int rootCount(){return roots.size();} int branchCount(){return branches.size();}
        int attemptRootCount(){return attemptRoots.size();} int attemptBranchCount(){return attemptBranches.size();}
        long completedAt(){return complete()?lastAttemptTick:-1;}
        /** Continuous trials carry earned live evidence, never reconstruct it from a saved room number. */
        Attempt continueAfterCheckpoint(){
            if(!trial.continuous()||complete()||!advancedFrom(initialCheckpoint))throw new IllegalStateException("No continuous room transition");
            var next=new Attempt(owner,id,trial,chamber);
            next.attemptRoots.addAll(attemptRoots);next.attemptBranches.addAll(attemptBranches);next.attemptOutcomes.addAll(attemptOutcomes);
            next.lastAttemptTick=lastAttemptTick;
            return next;
        }
        int techniqueCount(){return techniques.size();} int formHits(String form){return forms.getOrDefault(form,0);}
        boolean accept(Witness w){
            if(w==null||complete()||!owner.equals(w.owner())||!id.equals(w.attempt())||w.chamber()!=chamber()
                    ||w.kind()==null||w.tick()<0||w.tick()<lastWitnessTick||w.tick()<lastAttemptTick||!allowed(w.kind()))return false;
            if(trial!=Trial.JOB_CHANGE&&Set.of(Kind.PAID_TECHNIQUE,Kind.SOUL_OUTCOME,Kind.FORMATION_OUTCOME,Kind.COLOSSUS_OUTCOME,
                    Kind.WEAPON_HIT,Kind.GUARD,Kind.SAFE_SWITCH,Kind.WOUND_HEAL,Kind.ROOT_OUTCOME,Kind.ATTEMPT_ROOT,Kind.PERSONAL_OUTCOME).contains(w.kind())
                    &&lastKind.containsKey(w.kind())&&w.tick()-lastKind.get(w.kind())<20)return false;
            if(w.kind()==Kind.ACTIVE_TICK){
                if(w.tick()<=lastTick||activeTicks>=12000)return false;lastTick=w.tick();activeTicks++;
            }else if(w.kind()==Kind.PERSONAL_SECOND){
                if(!owner.equals(w.source())||personalSeconds>=20||lastPersonalSecond>=0&&w.tick()-lastPersonalSecond<20)return false;
                lastPersonalSecond=w.tick();personalSeconds++;
            }else if(w.kind()==Kind.COLOSSUS_SECOND){
                if(!identity(w.source())||colossus!=null&&!colossus.equals(w.source())||colossusSeconds>=20
                        ||lastColossusSecond>=0&&w.tick()-lastColossusSecond<20)return false;
                colossus=w.source();lastColossusSecond=w.tick();colossusSeconds++;
            }else if(w.kind()==Kind.BOSS_PHASE){
                if(!identity(w.source())||bossPhases>=3||!Objects.equals(w.detail(),"phase_"+(bossPhases+1))
                        ||boss!=null&&!boss.equals(w.source()))return false;
                boss=w.source();bossPhases++;
            }else if(w.kind()==Kind.BOSS_DEFEAT){
                if(bossPhases!=3||bossDefeated||!Objects.equals(boss,w.source()))return false;bossDefeated=true;
            }else{
                if(!identity(w.source()))return false;
                var seen=witnesses.computeIfAbsent(w.kind(),k->new HashSet<>());
                if(seen.size()>=64||seen.contains(w.source()))return false;
                if(w.kind()==Kind.PERSONAL_OUTCOME){
                    if(!identity(w.target())||w.detail()==null||!Set.of("bone","soul","spatial","osteoforge").contains(w.detail()))return false;
                    personalTargets.add(w.target());
                }else if(w.kind()==Kind.PAID_TECHNIQUE){
                    if(w.detail()==null||!bone(w.detail())||trial==Trial.JOB_CHANGE&&techniques.contains(w.detail()))return false;
                    techniques.add(w.detail());
                }else if(w.kind()==Kind.FORMATION_OUTCOME){
                    if(!identity(w.target()))return false;formationTargets.add(w.target());
                }else if(w.kind()==Kind.COLOSSUS_OUTCOME){
                    UUID body;try{body=UUID.fromString(w.detail());}catch(RuntimeException invalid){return false;}
                    if(!identity(body)||colossus!=null&&!colossus.equals(body))return false;colossus=body;
                }else if(w.kind()==Kind.WEAPON_HIT){
                    if(!Set.of("spear","staff","eclipse").contains(w.detail()))return false;
                    forms.merge(w.detail(),1,Integer::sum);
                }else if(w.kind()==Kind.ROOT_OUTCOME||w.kind()==Kind.ATTEMPT_ROOT){
                    if(w.detail()==null)return false;String[] p=w.detail().split(":",-1);
                    if(p.length!=2||!p[0].matches("[a-z][a-z0-9_]{0,79}")||SansV2Powers.retired(p[0])||!Set.of("bone","blaster","soul","spatial","osteoforge","vitality").contains(p[1]))return false;
                    if(w.kind()==Kind.ROOT_OUTCOME&&trial==Trial.AUTHORITY&&chamber()==Chamber.RESISTANCE&&p[1].equals("soul"))return false;
                    if(w.kind()==Kind.ATTEMPT_ROOT){
                        if(attemptOutcomes.size()>=512||!attemptOutcomes.add(w.source()))return false;
                        attemptRoots.add(p[0]);attemptBranches.add(p[1]);
                    }else{roots.add(p[0]);branches.add(p[1]);}
                }else if(w.kind()==Kind.WAVE_CLEAR){
                    if(seen.size()>=3||!Objects.equals(w.detail(),"wave_"+(seen.size()+1)))return false;
                }
                seen.add(w.source());
            }
            lastWitnessTick=lastAttemptTick=w.tick();lastKind.put(w.kind(),w.tick());
            if(satisfied()){chamber++;clear();}
            return true;
        }
        private static boolean bone(String id){return Set.of("bone_barrage","sans_bone_lance","sans_bone_spikes","sans_bone_prison","sans_bone_wall",
                "sans_bone_wave","sans_bone_storm","sans_blue_bones","sans_orange_bones","sans_bone_fortress","sans_bone_cage").contains(id);}
        private void clear(){lastKind.clear();witnesses.clear();techniques.clear();roots.clear();branches.clear();formationTargets.clear();forms.clear();
            activeTicks=0;lastTick=lastWitnessTick=lastColossusSecond=lastPersonalSecond=-1;personalSeconds=0;personalTargets.clear();boss=colossus=null;bossPhases=colossusSeconds=0;bossDefeated=false;}
        private boolean allowed(Kind kind){if(kind==Kind.ATTEMPT_ROOT)return trial==Trial.ASCENSION;return switch(chamber()){
            case BONES -> kind==Kind.GUARDIAN_DEFEAT||kind==Kind.PAID_TECHNIQUE||trial!=Trial.JOB_CHANGE&&kind==Kind.HAZARD_EVASION;
            case ARSENAL -> kind==Kind.MELEE_HIT||kind==Kind.GUARD||kind==Kind.DUELIST_DEFEAT;
            case ENDURANCE -> kind==Kind.ACTIVE_TICK||kind==Kind.WAVE_CLEAR;
            case SPACE -> kind==Kind.SEAL||kind==Kind.SAFE_EVASION||trial!=Trial.JOB_CHANGE&&kind==Kind.GUARD;
            case SOUL -> kind==Kind.GUARDIAN_DEFEAT||kind==Kind.SOUL_OUTCOME||trial!=Trial.JOB_CHANGE&&kind==Kind.CHANNEL_INTERRUPT;
            case COLOSSUS -> kind==Kind.BOSS_PHASE||kind==Kind.BOSS_DEFEAT||trial!=Trial.JOB_CHANGE&&(kind==Kind.ACTIVE_TICK||kind==Kind.ROOT_OUTCOME);
            case BLASTERS -> Set.of(Kind.FORMATION_OUTCOME,Kind.PERSONAL_SECOND,Kind.PERSONAL_OUTCOME,Kind.ROOM_CLEAR).contains(kind);
            case OSTEOFORGE -> Set.of(Kind.WEAPON_HIT,Kind.GUARD,Kind.SAFE_SWITCH,Kind.DUELIST_DEFEAT).contains(kind);
            case VITALITY -> kind==Kind.ACTIVE_TICK||kind==Kind.WAVE_CLEAR||kind==Kind.WOUND_HEAL;
            case RESTRAINT -> Set.of(Kind.ACTIVE_TICK,Kind.GUARDIAN_DEFEAT,Kind.ROOT_OUTCOME,Kind.SANCTUARY).contains(kind);
            case RESISTANCE -> Set.of(Kind.ACTIVE_TICK,Kind.GUARDIAN_DEFEAT,Kind.SOUL_OUTCOME,Kind.ROOT_OUTCOME,Kind.SAFE_EVASION,Kind.WOUND_HEAL).contains(kind);
            case COORDINATION,COMMAND -> Set.of(Kind.ACTIVE_TICK,Kind.WAVE_CLEAR,Kind.ROOT_OUTCOME,Kind.GUARD,Kind.PERSONAL_SECOND,Kind.PERSONAL_OUTCOME,Kind.MELEE_HIT,Kind.FORMATION_OUTCOME).contains(kind);
        };}
        boolean objectivesBeforeDefeat(){return switch(chamber()){
            case BONES -> trial==Trial.JOB_CHANGE?techniques.size()>=3:techniques.size()>=2&&count(Kind.PAID_TECHNIQUE)>=6&&count(Kind.HAZARD_EVASION)>=3;
            case ARSENAL -> count(Kind.MELEE_HIT)>=12&&count(Kind.GUARD)>=3;
            case SPACE -> count(Kind.SEAL)>=4&&count(Kind.SAFE_EVASION)>=4&&(trial==Trial.JOB_CHANGE||count(Kind.GUARD)>=2);
            case SOUL -> count(Kind.SOUL_OUTCOME)>=3&&(trial==Trial.JOB_CHANGE||count(Kind.CHANNEL_INTERRUPT)>=1);
            case BLASTERS -> count(Kind.FORMATION_OUTCOME)>=3&&formationTargets.size()>=2&&personalSeconds>=20&&count(Kind.PERSONAL_OUTCOME)>=6&&personalTargets.size()>=3;
            case OSTEOFORGE -> forms.getOrDefault("spear",0)>=2&&forms.getOrDefault("staff",0)>=2&&forms.getOrDefault("eclipse",0)>=2&&count(Kind.GUARD)>=2&&count(Kind.SAFE_SWITCH)>=2;
            case VITALITY -> activeTicks>=1200&&count(Kind.WOUND_HEAL)>=2;
            case COLOSSUS -> trial==Trial.JOB_CHANGE||trial==Trial.AUTHORITY
                    ||trial==Trial.TRANSCENDENCE&&activeTicks>=2400&&roots.size()>=4&&branches.size()>=3
                    ||trial==Trial.ASCENSION&&activeTicks>=1200&&attemptRoots.size()>=3&&attemptBranches.size()>=2;
            case ENDURANCE -> activeTicks>=1800;
            case RESTRAINT -> activeTicks>=1200&&branches.size()>=2&&count(Kind.SANCTUARY)>=2;
            case RESISTANCE -> activeTicks>=1200&&count(Kind.SOUL_OUTCOME)>=3
                    &&(trial==Trial.ASCENSION?count(Kind.SAFE_EVASION)>=3&&count(Kind.WOUND_HEAL)>=2:count(Kind.ROOT_OUTCOME)>=3);
            case COORDINATION -> activeTicks>=1200&&count(Kind.ROOT_OUTCOME)>=6&&branches.size()>=3&&count(Kind.GUARD)>=2&&personalSeconds>=20;
            case COMMAND -> activeTicks>=1200&&count(Kind.MELEE_HIT)>=3&&count(Kind.FORMATION_OUTCOME)>=3&&count(Kind.PERSONAL_OUTCOME)>=6&&personalTargets.size()>=3;
        };}
        private boolean satisfied(){return switch(chamber()){
            case BONES -> objectivesBeforeDefeat()&&count(Kind.GUARDIAN_DEFEAT)>=(trial==Trial.JOB_CHANGE?8:3);
            case ARSENAL,OSTEOFORGE -> objectivesBeforeDefeat()&&count(Kind.DUELIST_DEFEAT)>=1;
            case ENDURANCE -> objectivesBeforeDefeat()&&count(Kind.WAVE_CLEAR)>=3;
            case SPACE -> objectivesBeforeDefeat();
            case SOUL,RESISTANCE -> objectivesBeforeDefeat()&&count(Kind.GUARDIAN_DEFEAT)>=3;
            case COLOSSUS -> objectivesBeforeDefeat()&&bossPhases==3&&bossDefeated;
            case BLASTERS -> objectivesBeforeDefeat()&&count(Kind.ROOM_CLEAR)>=1;
            case VITALITY,COORDINATION -> objectivesBeforeDefeat()&&count(Kind.WAVE_CLEAR)>=2;
            case RESTRAINT -> objectivesBeforeDefeat()&&count(Kind.GUARDIAN_DEFEAT)>=4;
            case COMMAND -> objectivesBeforeDefeat()&&count(Kind.WAVE_CLEAR)>=3;
        };}
    }
}
