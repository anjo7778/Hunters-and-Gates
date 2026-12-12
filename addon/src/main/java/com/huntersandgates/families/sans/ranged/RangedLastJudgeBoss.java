package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEntities;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.NewControlAdmission;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.UncappedStatChannels;
import com.huntersandgates.policy.JudgmentAscension;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Private authored opponent, never a player or Society career. Every source
 * belongs to the exact original trial permit and a positive debit from that
 * real body's finite reserve. These debits are deliberately not native player
 * receipts and cannot qualify progression, Copy or Authority. Native damage,
 * collision, cooldowns, movement and ordinary death remain their owners. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedLastJudgeBoss {
    private static final RangedCapacityLedger.Limits LIMITS=new RangedCapacityLedger.Limits(
            RangedLastJudgeRules.BLASTER_POINTS,RangedLastJudgeRules.BONE_POINTS);
    private static final int WHITE=0xe6f8ff,BLUE=0x55ccff,ORANGE=0xffa33a,PURPLE=0x9977ff;
    private static final Set<RangedLegacyRoutes.Destination> OFFENSE=Set.of(
            RangedLegacyRoutes.Destination.GASTER_DOMINION,RangedLegacyRoutes.Destination.BONE_DOMINION);
    private static final IdentityHashMap<ServerPlayer,Set<State>> EVASION_WATCHES=new IdentityHashMap<>();
    private RangedLastJudgeBoss(){}
    public static boolean supportsBaseline(int baseline){return RangedLastJudgeRules.opponent(baseline).isPresent();}
    public static Mob create(ServerLevel level){return level==null||!level.getServer().isSameThread()?null:PowerEntities.LAST_JUDGE.get().create(level);}
    public static boolean initialize(RangedJudgmentOpponentPermit permit){
        if(permit==null||!(permit.boss() instanceof RangedLastJudgeBossEntity boss)||boss.engine!=null
                ||!supportsBaseline(permit.baseline())||!boss.initializeResource(permit))return false;
        boss.engine=new State(permit,boss);return true;
    }
    public static void tick(RangedJudgmentOpponentPermit permit){
        var state=state(permit);if(state!=null)state.tick();
    }
    public static void close(RangedJudgmentOpponentPermit permit){
        var state=state(permit);if(state!=null)state.close();
    }
    private static State state(RangedJudgmentOpponentPermit permit){
        if(permit==null||!(permit.boss() instanceof RangedLastJudgeBossEntity boss)||boss.engine==null
                ||boss.engine.permit!=permit||!boss.owns(permit)||boss.getServer()==null||!boss.getServer().isSameThread())return null;
        return boss.engine;
    }
    public record PaidAction(int nativeTick,String action,int amount,int remaining,int activeSources){}
    public record Observation(UUID boss,UUID attempt,String phase,int remaining,int spent,int paidActions,
            int sources,int blasterPoints,int bonePoints,int actualHits,double actualDamage,int paidEvades,
            boolean manifested,boolean domain,boolean closed,List<PaidAction> recentPaidActions){}
    /** Read-only original state, including after cleanup. No writer accepts it. */
    public static Optional<Observation> observe(RangedJudgmentOpponentPermit permit){
        var s=state(permit);if(s==null)return Optional.empty();var occupied=s.capacity.occupied();
        return Optional.of(new Observation(s.boss.getUUID(),permit.attempt(),s.phase.name(),s.boss.remainingReserve(),
                s.boss.spentReserve(),s.boss.paidActions(),s.sources.size(),occupied.blasters(),occupied.bones(),s.hits,s.damage,s.evades,
                s.aura(RangedLastJudgeRules.Action.MANIFESTATION)!=null,s.aura(RangedLastJudgeRules.Action.DOMAIN)!=null,
                s.closed,List.copyOf(s.recent)));
    }

    /** Defense-only live original geometry. Its private constructor and source
     * binding prevent a copied observation from creating attack or cast rights. */
    public static final class Threat {
        private final Source source;private final int nativeTick;private final Vec3 origin;
        private final List<RangedThreatTrajectory.Segment> segments;private final BooleanSupplier unconsumed;
        private final Ray originalRay;
        private Threat(Source source,int tick,Vec3 origin,List<RangedThreatTrajectory.Segment> segments,BooleanSupplier unconsumed){
            this(source,tick,origin,segments,unconsumed,null);
        }
        private Threat(Source source,int tick,Vec3 origin,List<RangedThreatTrajectory.Segment> segments,BooleanSupplier unconsumed,Ray originalRay){
            this.source=source;nativeTick=tick;this.origin=origin;this.segments=List.copyOf(segments);this.unconsumed=unconsumed;this.originalRay=originalRay;
        }
        public Vec3 origin(){return origin;}
        public List<RangedThreatTrajectory.Segment> segments(){return segments;}
        public UUID originalBody(){return source.state.boss.getUUID();}
        public boolean current(ServerPlayer observer){var s=source.state;return observer==s.player&&s.live()&&source.active()
                &&s.level.getServer().getTickCount()==nativeTick&&s.level.getEntity(s.boss.getUUID())==s.boss&&unconsumed.getAsBoolean();}
    }
    public static List<Threat> threats(ServerPlayer observer,RangedLastJudgeBossEntity boss){
        if(observer==null||boss==null||boss.engine==null||observer!=boss.engine.player||!boss.engine.live())return List.of();
        var result=new ArrayList<Threat>();int now=boss.getServer().getTickCount();
        for(var source:boss.engine.sources.values())if(source.active())source.forecast(now,result);
        return List.copyOf(result);
    }

    /** One native movement and one original paid ray, privately joined only
     * while both owners are current. Diagnostic DTOs and UUIDs are not inputs. */
    static void paidEvasion(RangedShortcutController.PaidEvasion movement){
        if(movement==null||!movement.current(movement.owner())||movement.threats().size()>32
                ||!RangedJudgmentEvasionRules.noLoss(movement.health(),movement.absorption(),movement.owner().getHealth(),movement.owner().getAbsorptionAmount()))return;
        for(var threat:movement.threats()){
            var state=threat.source.state;
            // Baseline1 remains the original Last Judge encounter. Only the
            // separately owned later-trial permit can consume this history.
            if(!(state.permit instanceof RangedAscensionTrials.EnemyPermit)||threat.originalRay==null
                    ||threat.originalRay.evasionCertified||!threat.current(movement.owner())
                    ||threat.segments.stream().noneMatch(s->s.intersects(movement.before())))continue;
            state.trackEvasion(movement,threat);
        }
    }
    private static final class PendingEvasion {
        final State state;final RangedShortcutController.PaidEvasion movement;final Threat threat;
        int attackedTick=-1;long attackedAt=-1;boolean damaged;
        PendingEvasion(State state,RangedShortcutController.PaidEvasion movement,Threat threat){this.state=state;this.movement=movement;this.threat=threat;}
        boolean intact(){return !damaged&&state.live()&&state.permit instanceof RangedAscensionTrials.EnemyPermit
                &&PowerCombat.isCurrentSession(state.player,movement.session())
                &&RangedJudgmentEvasionRules.noLoss(movement.health(),movement.absorption(),state.player.getHealth(),state.player.getAbsorptionAmount());}
    }
    /** Published only by a still-current original opponent after its paid ray
     * really fired and a later native tick confirmed the actual miss. Retaining
     * this readout cannot replay it: currentness exists only in one owner call. */
    public static final class ResolvedEvasion {
        private final PendingEvasion original;private final JudgmentAscension.Evasion history;private final int tick;
        private ResolvedEvasion(PendingEvasion original){
            this.original=original;var movement=original.movement;var state=original.state;tick=state.now();
            history=new JudgmentAscension.Evasion(UUID.randomUUID(),original.threat.originalRay.hazard,state.boss.getUUID(),
                    movement.source(),movement.cast(),movement.mana(),original.threat.source.paid.amount,
                    movement.at(),original.attackedAt,state.level.getServer().overworld().getGameTime(),movement.distance());
        }
        public boolean current(ServerPlayer owner){return owner==original.state.player&&original.state.publishingEvasion==this
                &&tick==owner.server.getTickCount()&&original.intact();}
        public Mob attacker(){return original.state.boss;}
        public JudgmentAscension.Evasion history(){return history;}
    }
    /** Damage is observed, never cancelled or modified. A later heal cannot
     * hide an actual health/absorption loss between the paid step and resolve. */
    @SubscribeEvent public static void evasionDamage(LivingDamageEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer owner)||!owner.server.isSameThread())return;
        float damage=event.getNewDamage(),absorbed=event.getReduction(DamageContainer.Reduction.ABSORPTION);
        if(damage==0&&absorbed==0)return;
        RangedShortcutController.observedEvasionDamage(owner);
        var states=EVASION_WATCHES.get(owner);if(states!=null)for(var state:List.copyOf(states))
            for(var pending:state.evasions)pending.damaged=true;
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        EVASION_WATCHES.keySet().removeIf(owner->owner.server==event.getServer());
    }

    static final class State {
        final RangedJudgmentOpponentPermit permit;final RangedLastJudgeBossEntity boss;
        final RangedLastJudgeRules.Opponent fixed;
        final ServerPlayer player;final ServerLevel level;final RangedCapacityLedger capacity;
        final Map<UUID,Source> sources=new LinkedHashMap<>();final Deque<PaidAction> recent=new ArrayDeque<>();
        final List<PendingEvasion> evasions=new ArrayList<>();ResolvedEvasion publishingEvasion;
        final ServerBossEvent bar=new ServerBossEvent(Component.literal("The Last Judge"),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
        RangedLastJudgeRules.Phase phase=RangedLastJudgeRules.Phase.JUDGMENT;
        NativeCastCommits.Subscription watch;int watchUntil,lastTick=-1,nextAction,rotation,hits,evades;
        int authorityRetry,persistentRetry,gateRetry,nextUpkeep;boolean closed,evadeRequested;double damage,translation;
        Vec3 previousPosition;
        State(RangedJudgmentOpponentPermit permit,RangedLastJudgeBossEntity boss){
            this.permit=permit;this.boss=boss;player=permit.challenger();level=(ServerLevel)boss.level();
            fixed=RangedLastJudgeRules.opponent(permit.baseline()).orElseThrow();
            capacity=new RangedCapacityLedger(boss.getUUID(),permit.attempt());previousPosition=player.position();
            if(permit instanceof RangedAscensionTrials.EnemyPermit later)
                nextAction=Math.addExact(level.getServer().getTickCount(),RangedLastJudgeRules.openingDelay(later.baseline(),later.originalSlot()));
        }
        boolean live(){return !closed&&boss.engine==this&&boss.canAct(permit)&&player.level()==level
                &&player.isAlive()&&!player.isRemoved()&&!player.isSpectator()&&!player.getAbilities().instabuild
                &&level.getEntity(boss.getUUID())==boss&&level.getServer().getPlayerList().getPlayer(player.getUUID())==player;}
        boolean visible(){return live()&&boss.distanceToSqr(player)<=48*48&&PowerCombat.hasLoadedLineOfSight(boss,player);}
        int now(){return level.getServer().getTickCount();}
        void trackEvasion(RangedShortcutController.PaidEvasion movement,Threat threat){
            if(!live()||evasions.size()>=32||evasions.stream().anyMatch(e->e.threat.originalRay==threat.originalRay&&e.movement.cast().equals(movement.cast())))return;
            var watching=EVASION_WATCHES.get(player);
            if(watching==null){if(EVASION_WATCHES.size()>=64)return;watching=Collections.newSetFromMap(new IdentityHashMap<>());EVASION_WATCHES.put(player,watching);}
            if(!watching.contains(this)&&watching.size()>=8)return;
            watching.add(this);evasions.add(new PendingEvasion(this,movement,threat));
        }
        void unwatchIfEmpty(){
            if(!evasions.isEmpty())return;var watching=EVASION_WATCHES.get(player);
            if(watching!=null){watching.remove(this);if(watching.isEmpty())EVASION_WATCHES.remove(player);}
        }
        void resolveRay(Source source,Ray ray,int now){
            var candidates=evasions.stream().filter(e->e.threat.source==source&&e.threat.originalRay==ray&&e.attackedTick<0).toList();
            if(candidates.isEmpty()||!ray.fired||ray.evasionCertified||!source.active())return;
            // Extra evidence geometry is read only and uses the same bounded
            // native work owner. No trace is performed for baseline1 or when
            // no genuine paid player movement is awaiting this exact ray.
            var trace=RangedLoadedBeamTrace.clip(boss,ray.from,ray.to,ray.width).trace().orElse(null);
            for(var candidate:candidates){
                if(trace==null||!candidate.intact()||!RangedJudgmentEvasionRules.firingWindow(candidate.movement.tick(),now)
                        ||candidate.threat.segments.stream().noneMatch(s->candidate.threat.nativeTick+s.afterTicks()==now)
                        ||!RangedJudgmentEvasionRules.actualMiss(trace.start(),trace.end(),trace.width(),candidate.movement.before(),candidate.movement.after(),player.getBoundingBox())){
                    evasions.remove(candidate);continue;
                }
                candidate.attackedTick=now;candidate.attackedAt=level.getServer().overworld().getGameTime();
            }
            unwatchIfEmpty();
        }
        void verifyEvasions(int now){
            for(var candidate:List.copyOf(evasions)){
                if(!candidate.intact()||candidate.threat.originalRay.evasionCertified){evasions.remove(candidate);continue;}
                if(candidate.attackedTick<0){
                    if(!candidate.threat.source.active()||candidate.threat.originalRay.fired
                            ||!RangedJudgmentEvasionRules.firingWindow(candidate.movement.tick(),now))evasions.remove(candidate);
                    continue;
                }
                if(now==candidate.attackedTick)continue;
                if(!RangedJudgmentEvasionRules.verificationWindow(candidate.attackedTick,now)
                        ||level.getServer().overworld().getGameTime()<=candidate.attackedAt){evasions.remove(candidate);continue;}
                evasions.remove(candidate);candidate.threat.originalRay.evasionCertified=true;
                var witness=new ResolvedEvasion(candidate);publishingEvasion=witness;
                try{RangedAscensionTrials.evasionOutcome(player,witness);}finally{publishingEvasion=null;}
            }
            unwatchIfEmpty();
        }
        void tick(){
            if(closed)return;if(!permit.current()){close();return;}if(!permit.mayAct())return;
            if(!live()){close();return;}int now=now();if(now==lastTick)return;if(now<lastTick){close();return;}lastTick=now;
            verifyEvasions(now);
            capacity.tick(now);translation=player.position().distanceToSqr(previousPosition);previousPosition=player.position();
            phase=RangedLastJudgeRules.phase(fixed.baseline(),phase,boss.getHealth(),boss.getMaxHealth(),boss.remainingReserve());
            bar.addPlayer(player);bar.setProgress(Math.max(0,Math.min(1,boss.getHealth()/boss.getMaxHealth())));
            bar.setName(Component.literal(fixed.name()+" — "+phase.name().replace('_',' ')));
            if(phase==RangedLastJudgeRules.Phase.EXHAUSTION)for(var source:new ArrayList<>(sources.values()))
                if(source instanceof Aura)source.retire();
            upkeep();
            for(var source:new ArrayList<>(sources.values()))if(!source.active()||!source.tick(now))source.retire();
            if(!live()){close();return;}
            if(now>=watchUntil){
                if(watch!=null)watch.close();watchUntil=now+100;
                watch=NativeCastCommits.observe(player,120,this::visible,receipt->{
                    if(receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipt.paidAmount()>0&&!receipt.borrowed()
                            &&receipt.actorId().equals(player.getUUID())&&receipt.level()==level
                            &&RangedLegacyRoutes.route(receipt.abilityId()).map(r->OFFENSE.contains(r.destination())).orElse(false))evadeRequested=true;
                }).orElse(null);
            }
            boss.setTarget(player);boss.getLookControl().setLookAt(player,30,30);
            if(now%10==0){double distance=boss.distanceToSqr(player);if(distance>18*18)boss.getNavigation().moveTo(player,.8);
                else if(distance<8*8){var away=boss.position().subtract(player.position()).multiply(1,0,1);
                    if(away.lengthSqr()>1e-8){var destination=boss.position().add(away.normalize().scale(3));
                        if(RangedJobTrial.inside(destination))boss.getNavigation().moveTo(destination.x,destination.y,destination.z,.8);}}
                else boss.getNavigation().stop();}
            if(evadeRequested){evadeRequested=false;if(visible())evade();}
            if(now>=nextAction&&visible()){
                nextAction=now+RangedLastJudgeRules.interval(phase);request();
            }
            if(!live()){close();return;}
            var cues=new ArrayList<RangedLastJudgeBossEntity.Cue>();for(var source:sources.values())source.cues(now,cues);
            if(cues.size()>RangedLastJudgeRules.MAX_CUES){close();return;}boss.publish(cues);
        }
        void request(){
            int phaseIndex=phase.ordinal();boolean conserving=phase==RangedLastJudgeRules.Phase.EXHAUSTION;
            if(!conserving&&phaseIndex>=3&&now()>=authorityRetry){authorityRetry=now()+60;
                if(aura(RangedLastJudgeRules.Action.MANIFESTATION)==null&&boss.remainingReserve()>=fixed.capacity()*.35
                        &&auraRequest(RangedLastJudgeRules.Action.MANIFESTATION))return;
                if(aura(RangedLastJudgeRules.Action.DOMAIN)==null&&boss.remainingReserve()>=fixed.capacity()*.45
                        &&auraRequest(RangedLastJudgeRules.Action.DOMAIN))return;}
            if(!conserving&&phaseIndex>=4&&now()>=gateRetry){gateRetry=now()+80;
                if(sources.values().stream().noneMatch(s->s instanceof Gate)&&boss.remainingReserve()>=fixed.capacity()*.4&&gate())return;}
            int turn=rotation++%(phaseIndex==0||conserving?2:6);
            if(turn==0||turn==3){beam(!conserving&&phaseIndex>=2&&turn==3,false);return;}
            if(turn==2&&!conserving){gravity();return;}
            if(turn==4&&!conserving&&phaseIndex>=2&&now()>=persistentRetry){persistentRetry=now()+80;
                if(sources.values().stream().noneMatch(s->s.paid.action==RangedLastJudgeRules.Action.PERSISTENT)
                        &&boss.remainingReserve()>=fixed.capacity()*.3&&beam(false,true))return;}
            bones(conserving?2:phaseIndex>=2?4:3,phaseIndex>0&&!conserving);
        }
        RangedLastJudgeBossEntity.Debit pay(UUID id,RangedLastJudgeRules.Action action,int amount){
            var paid=boss.debit(permit,id,action,amount);if(paid!=null){
                if(recent.size()>=64)recent.removeFirst();recent.addLast(new PaidAction(now(),action.name(),amount,boss.remainingReserve(),sources.size()));
            }return paid;
        }
        Source accept(RangedLastJudgeRules.Action action,int amount,int blasters,int bones,SourceFactory factory){
            if(!live()||sources.size()>=RangedLastJudgeRules.MAX_SOURCES||amount<1)return null;
            UUID id=UUID.randomUUID();var reservation=(blasters+bones==0?capacity.reserveUtility(UUID.randomUUID(),id,LIMITS,now()):
                    capacity.reserve(UUID.randomUUID(),id,blasters,bones,LIMITS,now())).orElse(null);if(reservation==null)return null;
            var paid=pay(id,action,amount);if(paid==null){capacity.abort(reservation);return null;}
            var lease=capacity.commit(reservation,LIMITS,now()).orElse(null);if(lease==null)return null;
            Source source=factory.create(paid,lease);if(source==null||!source.active()){capacity.release(lease);return null;}
            sources.put(id,source);return source;
        }
        Vec3 aim(){return player.getBoundingBox().getCenter();}
        Vec3 origin(int lane){
            var domain=aura(RangedLastJudgeRules.Action.DOMAIN);
            if(domain!=null&&player.distanceToSqr(domain.center)<=16*16){double angle=(rotation+lane)*Math.PI/3;
                var point=domain.center.add(Math.cos(angle)*6,2.5,Math.sin(angle)*6);
                if(PowerCombat.hasLoadedLineOfSight(boss,player)&&RangedJobTrial.inside(point))return point;}
            var direction=aim().subtract(boss.getEyePosition()).normalize();var side=new Vec3(-direction.z,0,direction.x);
            return boss.getEyePosition().add(0,.55,0).add(side.scale(lane*.65));
        }
        Ray ray(Vec3 from,Vec3 target,boolean titan,int fire){
            // A wide Titan's centre stays above the supporting floor. Its
            // actual lower edge still overlaps a grounded body; terrain keeps
            // clipping the complete four-block diameter normally.
            var direction=target.add(0,titan?1.3:0,0).subtract(from);if(direction.lengthSqr()<1e-8)return null;
            // The paid charge locks its aim. Native player movement can leave it.
            var end=from.add(direction.normalize().scale(Math.min(48,direction.length()+4)));double width=titan?4:1.2;
            var trace=RangedLoadedBeamTrace.clip(boss,from,end,width).trace().orElse(null);
            if(trace==null||trace.end().distanceToSqr(from)<.01)return null;
            return new Ray(from,trace.end(),width,fire,(float)(UncappedStatChannels.legacyMagic(6,fixed.output())*(titan?2.5:1)));
        }
        boolean beam(boolean titan,boolean persistent){
            int pulses=persistent?3:1,charge=titan?24:12;var rays=new ArrayList<Ray>();var from=origin(0);var aim=aim();
            for(int i=0;i<pulses;i++){var ray=ray(from,aim,titan,now()+charge+i*32);if(ray==null)return false;rays.add(ray);}
            var action=persistent?RangedLastJudgeRules.Action.PERSISTENT:RangedLastJudgeRules.Action.GASTER;
            int price=RangedLastJudgeRules.quote(fixed.baseline(),action,pulses*(titan?3:1),fixed.output());
            return accept(action,price,titan?3:1,0,(paid,lease)->new Beams(this,paid,lease,rays))!=null;
        }
        RangedBoneProgram.Program boneProgram(int count,boolean colored,Vec3 feet,Vec3 eye,int quote){
            var target=new RangedBoneProgram.Target(player.getUUID(),player.position(),aim(),Vec3.ZERO);
            var color=colored?(rotation%2==0?RangedBoneProgram.Color.BLUE:RangedBoneProgram.Color.ORANGE):RangedBoneProgram.Color.WHITE;
            return RangedBoneProgram.layout(feet,eye,aim().subtract(eye),RangedPreferences.BonePattern.BARRAGE,
                    Collections.nCopies(count,RangedBoneProgram.Kind.STANDARD),Collections.nCopies(count,color),Collections.nCopies(count,target),
                    fixed.output(),quote);
        }
        boolean bones(int count,boolean colored){
            int quote=RangedLastJudgeRules.quote(fixed.baseline(),RangedLastJudgeRules.Action.BONES,count,fixed.output());
            var program=boneProgram(count,colored,boss.position(),origin(1),quote);
            return accept(RangedLastJudgeRules.Action.BONES,quote,0,count,(paid,lease)->new Bones(this,paid,lease,program,now()))!=null;
        }
        boolean gravity(){
            var center=player.position();int quote=RangedLastJudgeRules.quote(fixed.baseline(),RangedLastJudgeRules.Action.GRAVITY,1,fixed.output());
            return accept(RangedLastJudgeRules.Action.GRAVITY,quote,0,0,(paid,lease)->new Gravity(this,paid,lease,center,now()+20))!=null;
        }
        Aura aura(RangedLastJudgeRules.Action action){return sources.values().stream().filter(s->s instanceof Aura&&s.paid.action==action&&s.active()).map(s->(Aura)s).findFirst().orElse(null);}
        boolean auraRequest(RangedLastJudgeRules.Action action){
            int quote=RangedLastJudgeRules.quote(fixed.baseline(),action,1,fixed.output());
            boolean first=sources.values().stream().noneMatch(s->s instanceof Aura);
            boolean accepted=accept(action,quote,0,0,(paid,lease)->new Aura(this,paid,lease,boss.position()))!=null;
            if(accepted&&first)nextUpkeep=now()+20;return accepted;
        }
        void upkeep(){
            var active=sources.values().stream().filter(s->s instanceof Aura&&s.active()).toList();
            if(active.isEmpty()||now()<nextUpkeep)return;nextUpkeep=now()+40;
            // A single positive native-clock debit funds precisely the actual
            // live aura count. Failure closes both; no resource is restored.
            int quote=RangedLastJudgeRules.quote(fixed.baseline(),RangedLastJudgeRules.Action.UPKEEP,active.size(),fixed.output());
            if(pay(UUID.randomUUID(),RangedLastJudgeRules.Action.UPKEEP,quote)==null)for(var source:active)source.retire();
        }
        boolean gate(){
            int quote=RangedLastJudgeRules.quote(fixed.baseline(),RangedLastJudgeRules.Action.GATE,1,fixed.output());
            var rays=new ArrayList<Ray>();var bones=new ArrayList<TimedBones>();var center=boss.position();
            for(int i=0;i<4;i++){
                double angle=i*Math.PI/2;var origin=center.add(Math.cos(angle)*5,3,Math.sin(angle)*5);int start=now()+i*16;
                var ray=ray(origin,aim(),i>=2,start+(i>=2?32:24));if(ray==null)return false;rays.add(ray);
                var program=boneProgram(3,true,origin.add(0,-1.5,0),origin,quote);bones.add(new TimedBones(program,start+16));
            }
            // All four waves occupy their complete fixed workload up front.
            return accept(RangedLastJudgeRules.Action.GATE,quote,8,12,(paid,lease)->new Gate(this,paid,lease,center,rays,bones))!=null;
        }
        void evade(){
            var toward=player.position().subtract(boss.position()).multiply(1,0,1);if(toward.lengthSqr()<1e-8)return;
            var side=new Vec3(-toward.z,0,toward.x).normalize().scale(.8*(rotation%2==0?1:-1));
            var motion=boss.getDeltaMovement().add(side);var destination=boss.position().add(side.scale(3));
            if(!Double.isFinite(motion.lengthSqr())||motion.lengthSqr()>9||!RangedJobTrial.inside(destination)
                    ||RangedLoadedSpace.inspect(boss,boss.getBoundingBox().minmax(boss.getBoundingBox().move(side.scale(3))))!=RangedLoadedSpace.Result.CLEAR)return;
            int quote=RangedLastJudgeRules.quote(fixed.baseline(),RangedLastJudgeRules.Action.EVASION,1,fixed.output());
            var paid=pay(UUID.randomUUID(),RangedLastJudgeRules.Action.EVASION,quote);if(paid==null||!boss.funded(permit,paid))return;
            boss.getNavigation().stop();boss.setDeltaMovement(motion);boss.hurtMarked=true;evades++;
        }
        void hit(Source source,Vec3 from,Vec3 to,double width,float amount){
            if(!source.active()||!live()||!Float.isFinite(amount)||amount<=0||!RangedBeamGeometry.intersects(from,to,width,player.getBoundingBox()))return;
            var clipped=RangedLoadedBeamTrace.clip(boss,from,to,width).trace().orElse(null);
            if(clipped==null||!RangedBeamGeometry.intersects(clipped.start(),clipped.end(),clipped.width(),player.getBoundingBox()))return;
            double multiplier=1;if(aura(RangedLastJudgeRules.Action.MANIFESTATION)!=null)multiplier+=.25;
            var domain=aura(RangedLastJudgeRules.Action.DOMAIN);if(domain!=null&&player.distanceToSqr(domain.center)<=256)multiplier+=.15;
            float before=player.getHealth()+player.getAbsorptionAmount();
            if(player.hurt(boss.damageSources().indirectMagic(boss,boss),(float)(amount*Math.min(1.5,multiplier)))){
                double actual=Math.max(0,before-player.getHealth()-player.getAbsorptionAmount());if(actual>0){hits++;damage+=actual;}
            }
        }
        void close(){
            if(closed)return;closed=true;if(watch!=null){watch.close();watch=null;}
            evasions.clear();publishingEvasion=null;unwatchIfEmpty();
            for(var source:new ArrayList<>(sources.values()))source.retire();capacity.close();bar.removeAllPlayers();boss.closeResource(permit);
        }
    }
    private interface SourceFactory {Source create(RangedLastJudgeBossEntity.Debit paid,RangedCapacityLedger.Lease lease);}
    private abstract static class Source {
        final State state;final RangedLastJudgeBossEntity.Debit paid;final RangedCapacityLedger.Lease lease;boolean retired;
        Source(State s,RangedLastJudgeBossEntity.Debit paid,RangedCapacityLedger.Lease lease){state=s;this.paid=paid;this.lease=lease;}
        boolean active(){return !retired&&state.live()&&state.boss.funded(state.permit,paid)&&lease.active();}
        abstract boolean tick(int now);abstract void cues(int now,List<RangedLastJudgeBossEntity.Cue> result);
        void forecast(int now,List<Threat> result){}
        void retire(){if(retired)return;retired=true;state.sources.remove(paid.source,this);state.capacity.release(lease);}
        void rayTick(Ray ray,int now){if(!ray.fired&&now>=ray.fire){ray.fired=true;state.hit(this,ray.from,ray.to,ray.width,ray.damage);state.resolveRay(this,ray,now);}}
        void rayCue(Ray ray,int now,List<RangedLastJudgeBossEntity.Cue> result){if(now<=ray.fire+8)
            result.add(new RangedLastJudgeBossEntity.Cue(0,ray.from,ray.to,ray.width,WHITE,now>=ray.fire));}
        void rayThreat(Ray ray,int now,List<Threat> result){int after=ray.fire-now;if(!ray.fired&&after>=1&&after<=4)
            result.add(new Threat(this,now,ray.from,List.of(new RangedThreatTrajectory.Segment(after,ray.from,ray.to,ray.width)),()->!ray.fired,ray));}
        void boneTick(TimedBones timed,int now){
            int age=now-timed.start;if(age<0)return;
            for(var bone:timed.program.bones())if(!timed.done.get(bone.id())&&age>=bone.fireTick()){
                if(age>=bone.lastTick()){timed.done.set(bone.id());continue;}
                var from=bone.baseAt(Math.max(bone.fireTick(),age-1));var to=bone.tipAt(age);double width=bone.kind().radius*2;
                var clip=RangedLoadedBeamTrace.clip(state.boss,from,to,width).trace().orElse(null);
                if(clip==null){timed.done.set(bone.id());continue;}
                if(RangedBoneProgram.condition(bone.color(),state.translation)
                        &&RangedBeamGeometry.intersects(clip.start(),clip.end(),width,state.player.getBoundingBox())){
                    timed.done.set(bone.id());state.hit(this,clip.start(),clip.end(),width,timed.program.nativeDamage(bone));
                }else if(clip.obstructed())timed.done.set(bone.id());
            }
        }
        void boneCues(TimedBones timed,int now,List<RangedLastJudgeBossEntity.Cue> result){
            int age=now-timed.start;if(age<0)return;
            for(var bone:timed.program.bones())if(!timed.done.get(bone.id())&&age<bone.lastTick())
                result.add(new RangedLastJudgeBossEntity.Cue(1,bone.baseAt(age),bone.tipAt(age),bone.kind().radius*2,color(bone.color()),age>=bone.fireTick()));
        }
        void boneThreats(TimedBones timed,int now,List<Threat> result){
            int age=now-timed.start;if(age<0)return;
            for(var bone:timed.program.bones())if(!timed.done.get(bone.id())&&RangedBoneProgram.condition(bone.color(),state.translation)){
                var segments=new ArrayList<RangedThreatTrajectory.Segment>();
                for(int i=1;i<=4;i++)if(age+i>=bone.fireTick()&&age+i<bone.lastTick())segments.add(new RangedThreatTrajectory.Segment(i,
                        bone.baseAt(Math.max(bone.fireTick(),age+i-1)),bone.tipAt(age+i),bone.kind().radius*2));
                if(!segments.isEmpty())result.add(new Threat(this,now,bone.baseAt(age),segments,
                        ()->!timed.done.get(bone.id())&&RangedBoneProgram.condition(bone.color(),state.translation)));
            }
        }
    }
    private static int color(RangedBoneProgram.Color color){return switch(color){case WHITE->WHITE;case BLUE->BLUE;case ORANGE->ORANGE;};}
    private static final class Ray {
        final Vec3 from,to;final double width;final int fire;final float damage;final UUID hazard=UUID.randomUUID();boolean fired,evasionCertified;
        Ray(Vec3 from,Vec3 to,double width,int fire,float damage){this.from=from;this.to=to;this.width=width;this.fire=fire;this.damage=damage;}
    }
    private static final class TimedBones {
        final RangedBoneProgram.Program program;final int start;final BitSet done=new BitSet();
        TimedBones(RangedBoneProgram.Program program,int start){this.program=program;this.start=start;}
        boolean finished(int now){return done.cardinality()>=program.bones().size()||now>=start+program.expiresAtTick();}
    }
    private static final class Beams extends Source {
        final List<Ray> rays;
        Beams(State s,RangedLastJudgeBossEntity.Debit paid,RangedCapacityLedger.Lease lease,List<Ray> rays){super(s,paid,lease);this.rays=List.copyOf(rays);}
        boolean tick(int now){for(var ray:rays)rayTick(ray,now);return rays.stream().anyMatch(r->now<=r.fire+8);}
        void cues(int now,List<RangedLastJudgeBossEntity.Cue> result){for(var ray:rays)rayCue(ray,now,result);}
        void forecast(int now,List<Threat> result){for(var ray:rays)rayThreat(ray,now,result);}
    }
    private static final class Bones extends Source {
        final TimedBones timed;
        Bones(State s,RangedLastJudgeBossEntity.Debit paid,RangedCapacityLedger.Lease lease,RangedBoneProgram.Program program,int start){super(s,paid,lease);timed=new TimedBones(program,start);}
        boolean tick(int now){boneTick(timed,now);return !timed.finished(now);}
        void cues(int now,List<RangedLastJudgeBossEntity.Cue> result){boneCues(timed,now,result);}
        void forecast(int now,List<Threat> result){boneThreats(timed,now,result);}
    }
    private static final class Gravity extends Source {
        final Vec3 center;final int fire;boolean applied;
        Gravity(State s,RangedLastJudgeBossEntity.Debit paid,RangedCapacityLedger.Lease lease,Vec3 center,int fire){super(s,paid,lease);this.center=center;this.fire=fire;}
        boolean tick(int now){
            if(now>=fire&&!applied){applied=true;var player=state.player;
                if(active()&&player.position().distanceToSqr(center)<=1.6*1.6&&!NewControlAdmission.immune(player)
                        &&!player.isPassenger()&&!player.isVehicle()&&!player.noPhysics&&!PowerOperations.externalMotionBlocked(player)){
                    var away=player.position().subtract(state.boss.position()).multiply(1,0,1);
                    var trace=RangedLoadedBeamTrace.clip(state.boss,center.add(0,.8,0),player.getBoundingBox().getCenter(),.05).trace().orElse(null);
                    if(away.lengthSqr()>1e-8&&trace!=null&&!trace.obstructed()){
                        var direction=away.normalize();player.knockback(.6,-direction.x,-direction.z);player.hurtMarked=true;
                    }
                }
            }return now<fire+4;
        }
        void cues(int now,List<RangedLastJudgeBossEntity.Cue> result){result.add(new RangedLastJudgeBossEntity.Cue(2,center,center,1.6,BLUE,now>=fire));}
        void forecast(int now,List<Threat> result){int after=fire-now;if(!applied&&after>=1&&after<=4)result.add(new Threat(this,now,center,
                List.of(new RangedThreatTrajectory.Segment(after,center.add(0,.8,0),center.add(0,1,0),3.2)),()->!applied));}
    }
    private static final class Aura extends Source {
        final Vec3 center;
        Aura(State s,RangedLastJudgeBossEntity.Debit paid,RangedCapacityLedger.Lease lease,Vec3 center){super(s,paid,lease);this.center=center;}
        boolean tick(int now){return true;}
        void cues(int now,List<RangedLastJudgeBossEntity.Cue> result){boolean manifestation=paid.action==RangedLastJudgeRules.Action.MANIFESTATION;
            var origin=manifestation?state.boss.position():center;result.add(new RangedLastJudgeBossEntity.Cue(manifestation?4:3,origin,origin,manifestation?.85:16,PURPLE,true));}
    }
    private static final class Gate extends Source {
        final Vec3 center;final List<Ray> rays;final List<TimedBones> bones;
        Gate(State s,RangedLastJudgeBossEntity.Debit paid,RangedCapacityLedger.Lease lease,Vec3 center,List<Ray> rays,List<TimedBones> bones){super(s,paid,lease);this.center=center;this.rays=List.copyOf(rays);this.bones=List.copyOf(bones);}
        boolean tick(int now){for(var ray:rays)rayTick(ray,now);for(var group:bones)boneTick(group,now);
            return rays.stream().anyMatch(r->now<=r.fire+8)||bones.stream().anyMatch(b->!b.finished(now));}
        void cues(int now,List<RangedLastJudgeBossEntity.Cue> result){
            for(var ray:rays){rayCue(ray,now,result);if(now<=ray.fire+8)result.add(new RangedLastJudgeBossEntity.Cue(5,ray.from,ray.from,1.5,PURPLE,now>=ray.fire));}
            for(var group:bones)boneCues(group,now,result);
        }
        void forecast(int now,List<Threat> result){for(var ray:rays)rayThreat(ray,now,result);for(var group:bones)boneThreats(group,now,result);}
    }
}
