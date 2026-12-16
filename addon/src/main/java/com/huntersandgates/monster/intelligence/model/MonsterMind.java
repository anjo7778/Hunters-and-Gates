package com.huntersandgates.monster.intelligence.model;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static com.huntersandgates.monster.intelligence.model.TacticalContext.Action;

/**
 * A bounded, server-owned mind. It stores beliefs from authenticated adapter
 * observations and returns legal intents; it never reads a world or applies damage.
 */
public final class MonsterMind {
    public static final int SCHEMA=1, MAX_SHARED=24, MAX_COUNTER=65_535, MAX_SERIALIZED_BYTES=350_000;
    private static final int MAGIC=0x4847494d;
    private static final long REPORT_POSITION_TICKS=200;
    private static final long MAX_LEARNING=1_000_000_000L;
    public record Knowledge(UUID opponentId,String cue,int exposures,int directExposures,
            int hits,int dodges,int blocks,int failedCounters,double confidence,
            long firstObservedTick,long lastObservedTick,UUID sourceId) {
        public Knowledge {
            Objects.requireNonNull(opponentId);Objects.requireNonNull(sourceId);Observation.validateCue(cue);
            if(exposures<1||exposures>MAX_COUNTER||directExposures<0||directExposures>exposures
                    ||hits<0||hits>exposures||dodges<0||dodges>exposures||blocks<0||blocks>exposures
                    ||failedCounters<0||failedCounters>exposures||!fraction(confidence)
                    ||firstObservedTick<0||lastObservedTick<firstObservedTick)
                throw new IllegalArgumentException("Invalid learned knowledge");
        }
        public boolean directlyKnown(){return directExposures>0;}
        public boolean familiar(){return exposures>=3&&confidence>=.45;}
        /** Evidence-based preference only; this never changes a resistance or damage multiplier. */
        public boolean avoidBlocking(){return failedCounters>blocks&&hits>0;}
    }
    public record TargetMemory(UUID opponentId,Observation.Point position,long observedTick,
            Observation.Sense sense,double confidence,UUID sourceId) {
        public TargetMemory {
            Objects.requireNonNull(opponentId);Objects.requireNonNull(position);Objects.requireNonNull(sense);Objects.requireNonNull(sourceId);
            if(observedTick<0||!fraction(confidence)||confidence<=0)throw new IllegalArgumentException("Invalid target memory");
        }
        public double uncertaintyBlocks(long now) {
            long age=Math.max(0,now-observedTick);
            double initial=sense==Observation.Sense.AUDITORY?4:sense==Observation.Sense.ALLY_REPORT?2:0;
            return Math.min(32,initial+age*.08);
        }
    }
    private static final class Opponent {
        private TargetMemory target;
        private final Map<String,Knowledge> cues=new LinkedHashMap<>();
        private long lastTick(){return target==null?0:target.observedTick();}
    }
    private final UUID id;
    private final CognitionTraits traits;
    private final Map<UUID,Opponent> opponents=new LinkedHashMap<>();
    private final Map<UUID,Long> receipts=new LinkedHashMap<>();
    private final List<Observation> shareable=new ArrayList<>();
    private Observation anonymousSound;
    private long lastActivityTick,clock,replayFloor=-1,learnedExposures;
    private double morale;

    public MonsterMind(UUID id,CognitionTraits traits) {
        this.id=Objects.requireNonNull(id);this.traits=Objects.requireNonNull(traits);
        morale=baselineMorale();
    }
    public UUID id(){return id;}
    public CognitionTraits traits(){return traits;}
    public long learnedExposures(){return learnedExposures;}
    public long lastActivityTick(){return lastActivityTick;}
    public long clock(){return clock;}
    public long replayFloor(){return replayFloor;}
    public double morale(){return morale;}
    public int opponentCount(){return opponents.size();}
    public int receiptCount(){return receipts.size();}
    public int knowledgeCount(){return opponents.values().stream().mapToInt(o->o.cues.size()).sum();}

    /** Forget expired encounter detail while retaining the same individual, development and replay barrier.
     * The native owner calls this only after the complete encounter has exceeded its retention policy. */
    public MonsterMind dormantCopy(long now){
        if(now<clock)throw new IllegalArgumentException("Intelligence clock cannot rewind");
        var copy=new MonsterMind(id,traits);copy.clock=now;copy.lastActivityTick=lastActivityTick;
        copy.replayFloor=Math.max(replayFloor,clock);copy.learnedExposures=learnedExposures;copy.morale=morale;
        return copy;
    }
    public boolean isDormantSnapshot(){
        return opponents.isEmpty()&&receipts.isEmpty()&&shareable.isEmpty()&&anonymousSound==null
                &&replayFloor>=lastActivityTick;
    }

    /**
     * Refresh ordinary directly sensed position without inventing a new attack
     * exposure. Reports must enter observe() with their authentic event receipt.
     */
    public boolean refreshTarget(TargetMemory sighting,long now,IntelligenceSettings settings) {
        Objects.requireNonNull(sighting);Objects.requireNonNull(settings);
        if(now<clock||sighting.observedTick()>now||sighting.opponentId().equals(id)
                ||!sighting.sourceId().equals(id)||sighting.sense()==Observation.Sense.ALLY_REPORT
                ||sighting.confidence()<=0||settings.retention().expired(sighting.observedTick(),now))return false;
        Opponent previous=opponents.get(sighting.opponentId());
        if(previous!=null&&previous.target!=null&&sighting.observedTick()<previous.target.observedTick())return false;
        advance(now,settings);
        opponents.computeIfAbsent(sighting.opponentId(),ignored->new Opponent()).target=sighting;
        lastActivityTick=now;
        trimOpponents(settings);
        return true;
    }

    /**
     * Accepts a genuine observation once. Direct evidence must name this mind as
     * original observer. Reports keep their original identity/time, never a new
     * receipt assigned by the receiver. Late facts below an evicted receipt's
     * watermark are conservatively refused, preventing replay after eviction.
     */
    public boolean observe(Observation observation,long now,IntelligenceSettings settings) {
        Objects.requireNonNull(observation);Objects.requireNonNull(settings);
        if(now<clock||observation.observedTick()>now||observation.observedTick()<=replayFloor
                ||receipts.containsKey(observation.eventId())
                ||id.equals(observation.opponentId())
                ||settings.retention().expired(observation.observedTick(),now)
                ||observation.sense()!=Observation.Sense.ALLY_REPORT&&!observation.sourceId().equals(id)
                ||observation.sense()==Observation.Sense.ALLY_REPORT&&observation.sourceId().equals(id))return false;
        advance(now,settings);
        receipts.put(observation.eventId(),observation.observedTick());
        trimReceipts(settings.maxReceipts());
        lastActivityTick=now;
        if(observation.opponentId()==null) {
            if(observation.sense()==Observation.Sense.AUDITORY) {
                if(anonymousSound==null||observation.observedTick()>anonymousSound.observedTick())anonymousSound=observation;
            } else {
                // Feeling real damage is experience, but gives no attacker's identity or location.
                learnedExposures=Math.min(MAX_LEARNING,learnedExposures+1);
                morale=clamp(morale-.035);
            }
            return true;
        }
        Opponent opponent=opponents.computeIfAbsent(observation.opponentId(),ignored->new Opponent());
        TargetMemory target=opponent.target;
        // A delayed call can still teach a cue. Its already expired position must not
        // replace a usable sighting, even if the scout observed the opponent later.
        boolean keepPosition=observation.sense()==Observation.Sense.ALLY_REPORT
                &&now-observation.observedTick()>REPORT_POSITION_TICKS
                &&target(observation.opponentId(),now,settings).isPresent();
        if(!keepPosition&&(target==null||observation.observedTick()>target.observedTick()
                ||observation.observedTick()==target.observedTick()&&observation.confidence()>target.confidence()))
            opponent.target=new TargetMemory(observation.opponentId(),observation.position(),observation.observedTick(),
                    observation.sense(),observation.confidence(),observation.sourceId());
        Knowledge previous=opponent.cues.get(observation.cue());
        boolean direct=observation.sense()!=Observation.Sense.ALLY_REPORT;
        double evidence=observation.confidence()*(direct?.25+traits.memory()*.0025+traits.adaptability()*.002:.20);
        double confidence=previous==null?evidence:1-(1-previous.confidence())*(1-evidence);
        if(!direct)confidence=Math.min(.8,confidence);
        int exposures=previous==null?1:increment(previous.exposures());
        int directExposures=(previous==null?0:previous.directExposures());
        if(direct)directExposures=increment(directExposures);
        int hits=previous==null?0:previous.hits(),dodges=previous==null?0:previous.dodges();
        int blocks=previous==null?0:previous.blocks(),failed=previous==null?0:previous.failedCounters();
        switch(observation.outcome()) {
            case HIT -> {hits=increment(hits);if(direct)morale-=.035;}
            case DODGED -> {dodges=increment(dodges);if(direct)morale+=.015;}
            case BLOCKED -> {blocks=increment(blocks);if(direct)morale+=.015;}
            case FAILED_COUNTER -> {failed=increment(failed);if(direct)morale-=.02;}
            case ALLY_LOST -> morale-=direct?.10:.035;
            case ENEMY_WITHDREW -> morale+=direct?.03:.01;
            default -> { }
        }
        morale=clamp(morale);
        opponent.cues.put(observation.cue(),new Knowledge(observation.opponentId(),observation.cue(),exposures,
                directExposures,hits,dodges,blocks,failed,confidence,
                previous==null?observation.observedTick():Math.min(previous.firstObservedTick(),observation.observedTick()),
                previous==null?observation.observedTick():Math.max(previous.lastObservedTick(),observation.observedTick()),
                observation.sourceId()));
        if(direct) {
            learnedExposures=Math.min(MAX_LEARNING,learnedExposures+1);
            shareable.add(observation);
            trimShareable();
        }
        trimOpponents(settings);
        return true;
    }

    /** Consolidate under a changed setting without erasing replay receipts or giving fresh evidence. */
    public void advance(long now,IntelligenceSettings settings) {
        Objects.requireNonNull(settings);
        if(now<clock)throw new IllegalArgumentException("Intelligence clock cannot rewind");
        if(now>clock) {
            double recovery=Math.min(.1,(now-clock)/24000.0);
            double baseline=baselineMorale();morale+=Math.copySign(Math.min(Math.abs(baseline-morale),recovery),baseline-morale);
        }
        clock=now;
        for(Opponent opponent:opponents.values())
            opponent.cues.values().removeIf(k->settings.retention().expired(k.lastObservedTick(),now));
        opponents.values().removeIf(o->o.cues.isEmpty()&&(o.target==null||settings.retention().expired(o.target.observedTick(),now)));
        shareable.removeIf(o->settings.retention().expired(o.observedTick(),now));
        if(anonymousSound!=null&&now-anonymousSound.observedTick()>120)anonymousSound=null;
        trimOpponents(settings);trimReceipts(settings.maxReceipts());
    }

    public Optional<Knowledge> knowledge(UUID opponent,String cue,long now,IntelligenceSettings settings) {
        Objects.requireNonNull(settings);if(opponent==null||cue==null||now<0)return Optional.empty();
        Opponent known=opponents.get(opponent);if(known==null)return Optional.empty();
        Knowledge fact=known.cues.get(cue);
        if(fact==null||now<fact.lastObservedTick()||settings.retention().expired(fact.lastObservedTick(),now))return Optional.empty();
        long age=now-fact.lastObservedTick();
        double decay=settings.retention()==IntelligenceSettings.Retention.LIFETIME?1:
                Math.max(.2,1-.8*(double)age/settings.retention().ticks());
        return Optional.of(new Knowledge(fact.opponentId(),fact.cue(),fact.exposures(),fact.directExposures(),fact.hits(),
                fact.dodges(),fact.blocks(),fact.failedCounters(),fact.confidence()*decay,
                fact.firstObservedTick(),fact.lastObservedTick(),fact.sourceId()));
    }

    /** Last observed position only. Knowledge of attack habits can outlive positional usefulness. */
    public Optional<TargetMemory> target(UUID opponent,long now,IntelligenceSettings settings) {
        if(opponent==null||now<0)return Optional.empty();
        Opponent known=opponents.get(opponent);if(known==null||known.target==null)return Optional.empty();
        TargetMemory target=known.target;
        long horizon=switch(target.sense()) {
            case AUDITORY -> 120;case ALLY_REPORT -> REPORT_POSITION_TICKS;case DAMAGE -> 160;case VISUAL -> 200L+traits.memory()*3L;
        };
        if(now<target.observedTick()||now-target.observedTick()>horizon||settings.retention().expired(target.observedTick(),now))return Optional.empty();
        return Optional.of(target);
    }
    public Optional<Observation> lastHeard(long now) {
        return anonymousSound!=null&&now>=anonymousSound.observedTick()&&now-anonymousSound.observedTick()<=120
                ?Optional.of(anonymousSound):Optional.empty();
    }
    /** Only direct facts can be originated as a report; forwarding requires an explicit group owner. */
    public List<Observation> observationsForSharing(long now,IntelligenceSettings settings) {
        return shareable.stream().filter(o->o.observedTick()<=now&&!settings.retention().expired(o.observedTick(),now))
                .sorted(Comparator.comparingLong(Observation::observedTick).reversed().thenComparing(o->o.eventId().toString()))
                .limit(Math.min(MAX_SHARED,settings.maxReports())).toList();
    }

    public Decision decide(TacticalContext context,IntelligenceSettings settings) {
        Objects.requireNonNull(context);Objects.requireNonNull(settings);
        // An adapter may still hold the previous target after sight is lost. A familiar cue or
        // anonymous noise cannot identify it once the last perceived position has expired.
        if(context.targetId()!=null&&!context.visibleTarget()&&!context.heardTarget()
                &&target(context.targetId(),context.now(),settings).isEmpty())
            context=context.withoutTarget();
        int reaction=traits.reactionTicks(learnedExposures);
        if(context.now()<clock)return decision(Action.CONTINUE_NATIVE,context,reaction,0,"clock_rewound");
        if(context.now()<context.committedUntil())return decision(Action.CONTINUE_NATIVE,context,reaction,1,"native_action_committed");
        boolean advanced=settings.sophistication()!=IntelligenceSettings.Sophistication.BASIC;
        TacticalContext.Threat threat=context.threat();
        Knowledge known=threat==null?null:knowledge(context.targetId(),threat.cue(),context.now(),settings).orElse(null);
        double confidence=known==null?.25:known.confidence();
        if(threat!=null&&threat.threatensSelf()) {
            long noticed=context.now()-threat.observedAt();
            if(noticed<reaction)return decision(Action.CONTINUE_NATIVE,context,reaction,confidence,"reaction_pending");
            if(noticed<=threat.warningTicks()) {
                if(advanced&&traits.intelligence()>=45&&threat.interruptible()&&context.visibleTarget()
                        &&context.distance()<=context.attackReach()&&context.can(Action.INTERRUPT))
                    return decision(Action.INTERRUPT,context,reaction,confidence,"observed_cast_opening");
                if(threat.blockable()&&context.can(Action.BLOCK)&&(known==null||!known.avoidBlocking())
                        &&(threat.movementConstrained()||traits.discipline()>traits.creativity()))
                    return decision(Action.BLOCK,context,reaction,confidence,"available_native_guard");
                if(!threat.movementConstrained()) {
                    if(advanced&&traits.adaptability()>=25&&traits.intelligence()>=20&&known!=null&&known.familiar()&&context.can(Action.TAKE_COVER))
                        return decision(Action.TAKE_COVER,context,reaction,confidence,"learned_danger_seek_cover");
                    if(context.can(Action.DODGE))return decision(Action.DODGE,context,reaction,confidence,"observed_attack_escape_lane");
                    if(context.can(Action.TAKE_COVER))return decision(Action.TAKE_COVER,context,reaction,confidence,"observed_attack_cover");
                    if(context.can(Action.RETREAT)&&traits.selfPreservation()>=30)
                        return decision(Action.RETREAT,context,reaction,confidence,"observed_attack_withdraw");
                }
                if(threat.blockable()&&context.can(Action.BLOCK))return decision(Action.BLOCK,context,reaction,confidence,"only_supported_defense");
                return decision(Action.CONTINUE_NATIVE,context,reaction,confidence,"no_viable_counter");
            }
        }
        double pressure=Math.max(0,context.observedEnemies()-context.allies()-1)*.035;
        double effectiveMorale=clamp(morale-pressure-(context.leaderLost()?.12:0));
        double retreatAt=.12+traits.selfPreservation()*.003-traits.courage()*.0015;
        boolean mobilityBlocked=threat!=null&&threat.movementConstrained();
        if(!mobilityBlocked&&context.can(Action.RETREAT)&&(context.healthFraction()<retreatAt
                ||effectiveMorale<.22&&traits.selfPreservation()>traits.courage()))
            return decision(Action.RETREAT,context,reaction,.75,"condition_or_morale_withdrawal");
        if(!context.visibleTarget()) {
            boolean knowsPosition=context.targetId()!=null||lastHeard(context.now()).isPresent();
            if(knowsPosition&&!mobilityBlocked&&context.can(Action.SEARCH))
                return decision(Action.SEARCH,context,reaction,.35,"search_last_observation");
            return decision(context.can(Action.OBSERVE)?Action.OBSERVE:Action.CONTINUE_NATIVE,context,reaction,0,"no_current_target_knowledge");
        }
        if(context.resourceFraction()<.15&&context.can(Action.RECOVER)&&threat==null)
            return decision(Action.RECOVER,context,reaction,.7,"conserve_native_resources");
        if(!advanced)return decision(Action.CONTINUE_NATIVE,context,reaction,.4,"basic_native_tactics");
        if(context.allyInDanger()&&traits.cooperation()>=50&&traits.courage()>=35&&context.can(Action.PROTECT_ALLY)&&!mobilityBlocked)
            return decision(Action.PROTECT_ALLY,context,reaction,.65,"protect_observed_ally");
        if(context.leaderLost()&&context.communicationAvailable()&&traits.leadership()>=55&&traits.cooperation()>=40&&context.can(Action.RALLY))
            return decision(Action.RALLY,context,reaction,.6,"local_command_succession");
        if(context.objectiveThreatened()&&traits.discipline()>=45&&context.can(Action.REPOSITION)&&!mobilityBlocked)
            return decision(Action.REPOSITION,context,reaction,.65,"defend_known_objective");
        if(settings.sophistication()==IntelligenceSettings.Sophistication.EXTREME&&context.allies()>1
                &&context.communicationAvailable()&&traits.cooperation()>=65&&traits.leadership()>=55
                &&known!=null&&known.familiar()&&context.can(Action.RALLY))
            return decision(Action.RALLY,context,reaction,confidence,"coordinate_learned_response");
        if(context.can(Action.KITE)&&context.distance()<context.attackReach()+2&&traits.intelligence()>=30&&!mobilityBlocked)
            return decision(Action.KITE,context,reaction,.6,"preserve_supported_ranged_spacing");
        long choice=Math.floorMod(id.getLeastSignificantBits()^context.now()/80,8);
        if(traits.intelligence()>=35&&traits.creativity()>=35&&!mobilityBlocked) {
            if(settings.sophistication().ordinal()>=IntelligenceSettings.Sophistication.REALISTIC.ordinal()
                    &&traits.intelligence()>=55&&choice==0&&context.can(Action.FEINT))
                return decision(Action.FEINT,context,reaction,.5,"supported_feint_opening");
            if(context.allies()>0&&context.can(Action.FLANK))return decision(Action.FLANK,context,reaction,.6,"coordinate_visible_flank");
            if(choice<2&&context.can(Action.AMBUSH))return decision(Action.AMBUSH,context,reaction,.45,"supported_ambush_position");
        }
        return decision(Action.CONTINUE_NATIVE,context,reaction,.5,"native_attack_opportunity");
    }
    private Decision decision(Action action,TacticalContext context,int reaction,double confidence,String reason) {
        if(!context.can(action))throw new IllegalStateException("Decision selected an unavailable action");
        return new Decision(action,context.targetId(),clamp(confidence),reaction,reason);
    }
    private double baselineMorale(){return .35+traits.courage()*.005;}
    private static int increment(int value){return Math.min(MAX_COUNTER,value+1);}
    private static double clamp(double value){return Math.max(0,Math.min(1,value));}
    private static boolean fraction(double value){return Double.isFinite(value)&&value>=0&&value<=1;}
    private void trimOpponents(IntelligenceSettings settings) {
        for(Opponent opponent:opponents.values())while(opponent.cues.size()>settings.maxCuesPerOpponent()) {
            String key=opponent.cues.entrySet().stream().min(Comparator
                    .<Map.Entry<String,Knowledge>>comparingLong(e->e.getValue().lastObservedTick())
                    .thenComparing(Map.Entry::getKey)).orElseThrow().getKey();opponent.cues.remove(key);
        }
        while(opponents.size()>settings.maxOpponents()) {
            UUID oldest=opponents.entrySet().stream().min(Comparator
                    .<Map.Entry<UUID,Opponent>>comparingLong(e->e.getValue().lastTick())
                    .thenComparing(e->e.getKey().toString())).orElseThrow().getKey();opponents.remove(oldest);
        }
    }
    private void trimReceipts(int maximum) {
        while(receipts.size()>maximum) {
            var oldest=receipts.entrySet().stream().min(Comparator.<Map.Entry<UUID,Long>>comparingLong(Map.Entry::getValue)
                    .thenComparing(e->e.getKey().toString())).orElseThrow();
            replayFloor=Math.max(replayFloor,oldest.getValue());receipts.remove(oldest.getKey());
        }
    }
    private void trimShareable() {
        shareable.sort(Comparator.comparingLong(Observation::observedTick).thenComparing(o->o.eventId().toString()));
        while(shareable.size()>MAX_SHARED)shareable.removeFirst();
    }

    public void write(DataOutput out) throws IOException {
        out.writeInt(MAGIC);out.writeInt(SCHEMA);writeUuid(out,id);writeTraits(out,traits);
        out.writeLong(clock);out.writeLong(lastActivityTick);out.writeLong(replayFloor);out.writeLong(learnedExposures);out.writeDouble(morale);
        out.writeByte(opponents.size());
        for(var entry:opponents.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
            writeUuid(out,entry.getKey());Opponent opponent=entry.getValue();TargetMemory target=opponent.target;
            out.writeBoolean(target!=null);
            if(target!=null){writePoint(out,target.position());out.writeLong(target.observedTick());out.writeByte(target.sense().ordinal());out.writeDouble(target.confidence());writeUuid(out,target.sourceId());}
            out.writeByte(opponent.cues.size());
            for(var cue:opponent.cues.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
                writeCue(out,cue.getKey());Knowledge k=cue.getValue();
                out.writeInt(k.exposures());out.writeInt(k.directExposures());out.writeInt(k.hits());out.writeInt(k.dodges());out.writeInt(k.blocks());out.writeInt(k.failedCounters());
                out.writeDouble(k.confidence());out.writeLong(k.firstObservedTick());out.writeLong(k.lastObservedTick());writeUuid(out,k.sourceId());
            }
        }
        out.writeShort(receipts.size());
        for(var entry:receipts.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {writeUuid(out,entry.getKey());out.writeLong(entry.getValue());}
        out.writeByte(shareable.size());for(Observation observation:shareable)writeObservation(out,observation);
        out.writeBoolean(anonymousSound!=null);if(anonymousSound!=null)writeObservation(out,anonymousSound);
    }
    public static MonsterMind read(DataInput in) throws IOException {
        try {
            if(in.readInt()!=MAGIC||in.readInt()!=SCHEMA)throw new IOException("Unsupported monster intelligence schema");
            MonsterMind mind=new MonsterMind(readUuid(in),readTraits(in));
            mind.clock=in.readLong();mind.lastActivityTick=in.readLong();mind.replayFloor=in.readLong();mind.learnedExposures=in.readLong();mind.morale=in.readDouble();
            if(mind.clock<0||mind.lastActivityTick<0||mind.lastActivityTick>mind.clock||mind.replayFloor< -1||mind.replayFloor>mind.clock
                    ||mind.learnedExposures<0||mind.learnedExposures>MAX_LEARNING||!fraction(mind.morale))throw new IOException("Invalid intelligence clock or condition");
            int count=bounded(in.readUnsignedByte(),IntelligenceSettings.HARD_OPPONENTS,"opponents");
            for(int n=0;n<count;n++) {
                UUID opponentId=readUuid(in);Opponent opponent=new Opponent();
                if(opponentId.equals(mind.id))throw new IOException("Mind cannot be its own opponent");
                if(in.readBoolean())opponent.target=new TargetMemory(opponentId,readPoint(in),in.readLong(),enumAt(Observation.Sense.values(),in.readUnsignedByte()),in.readDouble(),readUuid(in));
                if(opponent.target!=null&&(opponent.target.observedTick()>mind.clock
                        ||opponent.target.sense()!=Observation.Sense.ALLY_REPORT&&!opponent.target.sourceId().equals(mind.id)
                        ||opponent.target.sense()==Observation.Sense.ALLY_REPORT&&opponent.target.sourceId().equals(mind.id)))
                    throw new IOException("Future or unauthenticated target memory");
                int cues=bounded(in.readUnsignedByte(),IntelligenceSettings.HARD_CUES,"cues");
                for(int c=0;c<cues;c++) {
                    String cue=readCue(in);
                    Knowledge knowledge=new Knowledge(opponentId,cue,in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readDouble(),in.readLong(),in.readLong(),readUuid(in));
                    if(knowledge.lastObservedTick()>mind.clock||opponent.cues.put(cue,knowledge)!=null)throw new IOException("Future or duplicate cue");
                }
                if(opponent.target==null||mind.opponents.put(opponentId,opponent)!=null)throw new IOException("Missing target or duplicate opponent");
            }
            int receipts=bounded(in.readUnsignedShort(),IntelligenceSettings.HARD_RECEIPTS,"receipts");
            for(int n=0;n<receipts;n++) {
                UUID event=readUuid(in);long tick=in.readLong();
                if(tick<0||tick>mind.clock||mind.receipts.put(event,tick)!=null)throw new IOException("Invalid or duplicate receipt");
            }
            int shared=bounded(in.readUnsignedByte(),MAX_SHARED,"shared observations");
            for(int n=0;n<shared;n++) {
                Observation observation=readObservation(in);
                if(observation.observedTick()>mind.clock||observation.opponentId()==null||!observation.sourceId().equals(mind.id)
                        ||observation.sense()==Observation.Sense.ALLY_REPORT||mind.shareable.stream().anyMatch(o->o.eventId().equals(observation.eventId())))
                    throw new IOException("Invalid shareable evidence");
                mind.shareable.add(observation);
            }
            if(in.readBoolean()) {
                mind.anonymousSound=readObservation(in);
                if(mind.anonymousSound.observedTick()>mind.clock||mind.anonymousSound.opponentId()!=null
                        ||mind.anonymousSound.sense()!=Observation.Sense.AUDITORY||!mind.anonymousSound.sourceId().equals(mind.id))
                    throw new IOException("Invalid anonymous sound");
            }
            long retainedDirect=mind.opponents.values().stream().flatMap(o->o.cues.values().stream()).mapToLong(Knowledge::directExposures).sum();
            if(retainedDirect>mind.learnedExposures)throw new IOException("Learned experience contradicts retained direct evidence");
            return mind;
        }catch(IllegalArgumentException|NullPointerException exception){throw new IOException("Malformed monster intelligence",exception);}
    }
    public static void writeObservation(DataOutput out,Observation o)throws IOException {
        writeUuid(out,o.eventId());out.writeBoolean(o.opponentId()!=null);if(o.opponentId()!=null)writeUuid(out,o.opponentId());
        writeUuid(out,o.sourceId());writeCue(out,o.cue());out.writeByte(o.sense().ordinal());out.writeByte(o.outcome().ordinal());
        out.writeLong(o.observedTick());writePoint(out,o.position());out.writeDouble(o.confidence());
    }
    public static Observation readObservation(DataInput in)throws IOException {
        try {
            UUID event=readUuid(in),opponent=in.readBoolean()?readUuid(in):null,source=readUuid(in);
            return new Observation(event,opponent,source,readCue(in),enumAt(Observation.Sense.values(),in.readUnsignedByte()),
                    enumAt(Observation.Outcome.values(),in.readUnsignedByte()),in.readLong(),readPoint(in),in.readDouble());
        }catch(IllegalArgumentException|NullPointerException exception){throw new IOException("Invalid serialized observation",exception);}
    }
    private static void writeTraits(DataOutput out,CognitionTraits t)throws IOException {
        for(int value:new int[]{t.intelligence(),t.perception(),t.reaction(),t.memory(),t.adaptability(),t.creativity(),t.discipline(),t.courage(),t.selfPreservation(),t.leadership(),t.experience(),t.cooperation()})out.writeByte(value);
        out.writeByte(t.personality().ordinal());
    }
    private static CognitionTraits readTraits(DataInput in)throws IOException {
        return new CognitionTraits(in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),
                in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),
                enumAt(CognitionTraits.Personality.values(),in.readUnsignedByte()));
    }
    private static void writePoint(DataOutput out,Observation.Point point)throws IOException {out.writeDouble(point.x());out.writeDouble(point.y());out.writeDouble(point.z());}
    private static Observation.Point readPoint(DataInput in)throws IOException {return new Observation.Point(in.readDouble(),in.readDouble(),in.readDouble());}
    private static void writeUuid(DataOutput out,UUID id)throws IOException {out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private static UUID readUuid(DataInput in)throws IOException {return new UUID(in.readLong(),in.readLong());}
    private static void writeCue(DataOutput out,String cue)throws IOException {byte[] bytes=cue.getBytes(StandardCharsets.UTF_8);out.writeShort(bytes.length);out.write(bytes);}
    private static String readCue(DataInput in)throws IOException {
        int length=bounded(in.readUnsignedShort(),512,"cue bytes");byte[] bytes=new byte[length];in.readFully(bytes);
        String cue=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        Observation.validateCue(cue);return cue;
    }
    private static int bounded(int value,int max,String label)throws IOException {if(value<0||value>max)throw new IOException("Too many "+label);return value;}
    private static <T>T enumAt(T[] values,int index)throws IOException {if(index<0||index>=values.length)throw new IOException("Unknown intelligence enum value");return values[index];}
}
