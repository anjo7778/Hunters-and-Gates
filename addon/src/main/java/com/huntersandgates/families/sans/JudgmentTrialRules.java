package com.huntersandgates.families.sans;

import java.util.*;

/** Server-owned ordered challenge accounting. No command, player packet, XP, job or Authority grant. */
public final class JudgmentTrialRules {
    public static final int ALL_MASTER_BRANCHES=0b111111;
    public enum Chamber { BONES, ARSENAL, ENDURANCE, SPACE, SOUL, COLOSSUS }
    public enum Kind { GUARDIAN_DEFEAT, PAID_TECHNIQUE, MELEE_HIT, GUARD, DUELIST_DEFEAT, ACTIVE_TICK, WAVE_CLEAR,
        SEAL, SAFE_EVASION, SOUL_OUTCOME, BOSS_PHASE, BOSS_DEFEAT }
    public enum Stage { UNCLAIMED, SOUL_WARDEN, SOVEREIGN_OF_JUDGMENT, ABSOLUTE_JUDGMENT }
    private JudgmentTrialRules(){}
    /** Inputs must come from the real native quest owner and completed server-owned trial evidence. */
    public static boolean mayRequestNativeJob(boolean ownsSans,boolean nativeSystem,boolean vacantJob,
            boolean selectionPending,boolean nativePointsMet,int level,int nativeJobLevel,boolean judgmentComplete){
        return ownsSans&&nativeSystem&&vacantJob&&selectionPending&&nativePointsMet
                &&nativeJobLevel>=1&&level>=nativeJobLevel&&judgmentComplete;
    }
    /** Job evolution is a projection of the same native Soul Warden identity, never another job. */
    public static Stage stage(boolean ownsNativeSoulWarden,boolean nativeJobFinished,int level,
            int masterBranchMask,boolean earnedTranscendent,boolean transcendenceTrial,boolean nativeAuthorityAttuned,boolean authorityTrial){
        if(!ownsNativeSoulWarden||!nativeJobFinished)return Stage.UNCLAIMED;
        if(level<100||masterBranchMask!=ALL_MASTER_BRANCHES||!earnedTranscendent||!transcendenceTrial)return Stage.SOUL_WARDEN;
        return nativeAuthorityAttuned&&authorityTrial?Stage.ABSOLUTE_JUDGMENT:Stage.SOVEREIGN_OF_JUDGMENT;
    }
    /** Each witness is emitted only by the corresponding server encounter. Identities and stage are bound to the attempt. */
    record Witness(UUID owner,UUID attempt,Chamber chamber,Kind kind,UUID source,long tick,String detail){}
    static final class Attempt {
        private final UUID owner,id;
        private int chamber;
        private final Map<Kind,Set<UUID>> witnesses=new EnumMap<>(Kind.class);
        private final Set<String> techniques=new HashSet<>();
        private long lastTick=-1;
        private int activeTicks;
        Attempt(UUID owner,UUID id){this(owner,id,0);}
        /** Only a trusted, validated durable checkpoint may invoke resume. Unfinished chamber evidence restarts. */
        static Attempt resume(UUID owner,UUID id,int completedChambers){return new Attempt(owner,id,completedChambers);}
        private Attempt(UUID owner,UUID id,int completed){
            this.owner=Objects.requireNonNull(owner);this.id=Objects.requireNonNull(id);
            if(completed<0||completed>Chamber.values().length)throw new IllegalArgumentException("Invalid checkpoint");chamber=completed;
        }
        int checkpoint(){return chamber;}
        boolean complete(){return chamber==Chamber.values().length;}
        Chamber chamber(){return complete()?null:Chamber.values()[chamber];}
        boolean accept(Witness w){
            if(w==null||complete()||!owner.equals(w.owner())||!id.equals(w.attempt())||w.chamber()!=chamber()
                    ||w.kind()==null||w.tick()<0||!allowed(w.kind()))return false;
            if(w.kind()==Kind.ACTIVE_TICK){
                if(w.tick()<=lastTick||activeTicks>=1800)return false;
                lastTick=w.tick();activeTicks++;
            }else if(w.kind()==Kind.PAID_TECHNIQUE){
                if(w.detail()==null||!Set.of("bone_barrage","sans_bone_lance","sans_bone_spikes","sans_bone_prison","sans_bone_wall").contains(w.detail()))return false;
                if(!techniques.add(w.detail()))return false;
            }else{
                if(w.source()==null)return false;
                var seen=witnesses.computeIfAbsent(w.kind(),k->new HashSet<>());
                if(seen.size()>=32||!seen.add(w.source()))return false;
            }
            if(satisfied()){chamber++;witnesses.clear();techniques.clear();activeTicks=0;lastTick=-1;}
            return true;
        }
        private boolean allowed(Kind kind){return switch(chamber()){
            case BONES -> kind==Kind.GUARDIAN_DEFEAT||kind==Kind.PAID_TECHNIQUE;
            case ARSENAL -> kind==Kind.MELEE_HIT||kind==Kind.GUARD||kind==Kind.DUELIST_DEFEAT;
            case ENDURANCE -> kind==Kind.ACTIVE_TICK||kind==Kind.WAVE_CLEAR;
            case SPACE -> kind==Kind.SEAL||kind==Kind.SAFE_EVASION;
            case SOUL -> kind==Kind.GUARDIAN_DEFEAT||kind==Kind.SOUL_OUTCOME;
            case COLOSSUS -> kind==Kind.BOSS_PHASE||kind==Kind.BOSS_DEFEAT;
        };}
        private int count(Kind kind){return witnesses.getOrDefault(kind,Set.of()).size();}
        private boolean satisfied(){return switch(chamber()){
            case BONES -> count(Kind.GUARDIAN_DEFEAT)>=8&&techniques.size()>=3;
            case ARSENAL -> count(Kind.MELEE_HIT)>=12&&count(Kind.GUARD)>=3&&count(Kind.DUELIST_DEFEAT)>=1;
            case ENDURANCE -> activeTicks>=1800&&count(Kind.WAVE_CLEAR)>=3;
            case SPACE -> count(Kind.SEAL)>=4&&count(Kind.SAFE_EVASION)>=4;
            case SOUL -> count(Kind.GUARDIAN_DEFEAT)>=3&&count(Kind.SOUL_OUTCOME)>=3;
            case COLOSSUS -> count(Kind.BOSS_PHASE)>=3&&count(Kind.BOSS_DEFEAT)>=1;
        };}
    }
}
