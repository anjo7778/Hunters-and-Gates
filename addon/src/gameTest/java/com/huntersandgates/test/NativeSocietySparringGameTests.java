package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.NativeDisciplineTalents;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.society.NativeSparringReceipt;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentArena;
import com.huntersandgates.tournament.TournamentCodec;
import com.huntersandgates.tournament.TournamentSavedData;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Disclosed initial prerequisites: two original continued Fire owners, funded
 * compatible instructor, ordinary country/license/venue enrollment. No measured
 * XP, talent source, payment, hit, fatigue recovery or cooldown is manufactured.
 * The bounded terminal input is an ordinary collision-checked NPC ring-out;
 * this holder makes no movement/pathfinding acceptance claim.
 */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietySparringGameTests {
    private enum Journey { EARNED, PAUSED, OWNER }
    private static final Map<LivingEntity, Fixture> ACTORS = new IdentityHashMap<>();
    private static final ThreadLocal<ObservedHit> HIT = new ThreadLocal<>();
    private static final ThreadLocal<ObservedCast> CAST = new ThreadLocal<>();
    private static final NativeDisciplineTalents.Discipline ARCANE = NativeDisciplineTalents.Discipline.ARCANE;

    @GameTest(template="empty", batch="native_sparring_earned", timeoutTicks=14_000)
    public static void originalReciprocalPaidFirePracticeImprovesLaterPaidArcaneLessonAndReopens(GameTestHelper helper) {
        run(helper, Journey.EARNED);
    }
    @GameTest(template="empty", batch="native_sparring_paused", timeoutTicks=14_000)
    public static void pausedOriginalPracticeIsConsumedWithoutBankingOrTerminalReplay(GameTestHelper helper) {
        run(helper, Journey.PAUSED);
    }
    @GameTest(template="empty", batch="native_sparring_owner", timeoutTicks=16_000)
    public static void actuallyObservedReplacedOwnerCannotReviveButFreshNativeMatchCanLearn(GameTestHelper helper) {
        run(helper, Journey.OWNER);
    }

    private static void run(GameTestHelper helper, Journey journey) {
        var fixture = new Fixture(helper, journey);
        PvpBatchFixture.observe(helper, false, fixture::close);
        try { fixture.prepare(); } catch (Throwable failure) { fixture.failed(failure); }
        helper.onEachTick(() -> {
            if (fixture.closed || !fixture.ready) return;
            try { fixture.tick(); } catch (Throwable failure) { fixture.failed(failure); }
        });
    }

    /** Test-only observer: the original method and the production observer remain independent. */
    public static final class ObservedHit {
        private final ObservedHit parent;
        private final Fixture fixture;
        private final LivingEntity actor, target;
        private final PowerEngine.StepLease lease;
        private final CompoundTag row;
        private ObservedHit(ObservedHit parent, Fixture fixture, LivingEntity actor, LivingEntity target,
                            PowerEngine.StepLease lease, CompoundTag row) {
            this.parent=parent; this.fixture=fixture; this.actor=actor; this.target=target; this.lease=lease; this.row=row;
        }
    }
    public static final class ObservedCast {
        private final ObservedCast parent;
        private final Fixture fixture;
        private final HunterEntity actor;
        private final CompoundTag row;
        private ObservedCast(ObservedCast parent,Fixture fixture,HunterEntity actor,CompoundTag row){
            this.parent=parent;this.fixture=fixture;this.actor=actor;this.row=row;
        }
    }
    public static ObservedCast beforeManagedCast(HunterEntity actor,PowerCatalog.Ability ability,Object nativeOwner){
        var fixture=ACTORS.get(actor);var row=new CompoundTag();
        try { if(fixture!=null&&fixture.ready&&TournamentService.participating(actor)){
            fixture.arm(); // Before the original invocation captures its read-only receipt audience.
            row.putString("ability",ability.id());row.putLong("game_time",fixture.now());row.putInt("round",fixture.round);
            row.put("body_before",actor.saveWithoutId(new CompoundTag()));
            var profile=fixture.profile(actor);row.putBoolean("exact_native_owner",nativeOwner==profile);
            if(profile!=null)row.put("profile_before",profile.save());
        }} catch(RuntimeException|AssertionError failure){if(fixture!=null)fixture.observationFailed(failure);}
        var result=new ObservedCast(CAST.get(),fixture,actor,row);CAST.set(result);return result;
    }
    public static void afterManagedCast(ObservedCast cast,boolean returned){
        if(cast==null)return;if(CAST.get()!=cast){CAST.remove();if(cast.fixture!=null)cast.fixture.observationFailed(new IllegalStateException("Native cast diagnostic nesting changed"));return;}
        if(cast.parent==null)CAST.remove();else CAST.set(cast.parent);
        if(cast.fixture==null||cast.row.isEmpty())return;
        try {
        cast.row.putBoolean("returned",returned);cast.row.put("body_after",cast.actor.saveWithoutId(new CompoundTag()));
        var profile=cast.fixture.profile(cast.actor);if(profile!=null)cast.row.put("profile_after",profile.save());
        if(returned||cast.row.hasUUID("cast")){
            if(cast.fixture.casts.size()>=128)throw new IllegalStateException("Bounded native invocation evidence exhausted");
            cast.fixture.casts.add(cast.row);
        }} catch(RuntimeException|AssertionError failure){cast.fixture.observationFailed(failure);}
    }
    public static ObservedHit beforeTypedHit(LivingEntity actor, LivingEntity target, float input,
                                             PowerCatalog.Step step, PowerEngine.StepLease lease) {
        var fixture=ACTORS.get(actor);
        var row=new CompoundTag();
        try { if (fixture!=null && ACTORS.get(target)==fixture && lease!=null) {
            row.putLong("game_time", fixture.now()); row.putUUID("actor", actor.getUUID()); row.putUUID("target", target.getUUID());
            row.putString("ability", lease.abilityId()); row.putString("operator", step.type().name()); row.putFloat("input", input);
            if (lease.nativeCastIdentity()!=null) row.putUUID("cast", lease.nativeCastIdentity());
            row.put("target_before", target.saveWithoutId(new CompoundTag()));
            fixture.invalidateOwnerIfDue(actor, target, input, step, lease);
        }} catch(RuntimeException|AssertionError failure){if(fixture!=null)fixture.observationFailed(failure);}
        var result=new ObservedHit(HIT.get(),fixture,actor,target,lease,row); HIT.set(result); return result;
    }
    public static void actualHealthWrite(LivingEntity target, DamageSource source, float before, float after) {
        var frame=HIT.get();
        if(frame==null || frame.fixture==null || frame.target!=target || source.getEntity()!=frame.actor || frame.row.isEmpty())return;
        try {
        var row=new CompoundTag(); row.putFloat("before",before); row.putFloat("after",after);
        row.putUUID("source_actor",frame.actor.getUUID()); row.putLong("game_time",frame.fixture.now());
        var writes=frame.row.getList("actual_hp_writes",10); writes.add(row); frame.row.put("actual_hp_writes",writes);
        } catch(RuntimeException|AssertionError failure){frame.fixture.observationFailed(failure);}
    }
    public static void afterTypedHit(ObservedHit hit, boolean returned) {
        if(hit==null)return;
        if(HIT.get()!=hit){HIT.remove();if(hit.fixture!=null)hit.fixture.observationFailed(new IllegalStateException("Native sparring diagnostic nesting changed"));return;}
        if(hit.parent==null)HIT.remove();else HIT.set(hit.parent);
        if(hit.fixture==null || hit.row.isEmpty())return;
        try {
        hit.row.putBoolean("returned",returned); hit.row.put("target_after",hit.target.saveWithoutId(new CompoundTag()));
        if(hit.fixture.hits.size()>=512)throw new IllegalStateException("Bounded native sparring hit proof exhausted");
        hit.fixture.hits.add(hit.row);
        } catch(RuntimeException|AssertionError failure){hit.fixture.observationFailed(failure);}
    }
    /** Read the actual original begin-call arguments only after it installed a real bout. */
    public static void actualBoutBegan(MinecraftServer server,TournamentState.Event event,TournamentState.Match match,long tick){
        var seen=java.util.Collections.newSetFromMap(new IdentityHashMap<Fixture,Boolean>());
        for(var fixture:ACTORS.values()){
            if(!seen.add(fixture)||fixture.closed||!fixture.ready||fixture.server!=server||!event.id().equals(fixture.eventId)
                    ||!TournamentService.opponents(fixture.first(),fixture.second()))continue;
            try{
                var row=new CompoundTag();row.putUUID("event",event.id());row.putUUID("match",match.id());row.putLong("started_tick",tick);
                row.putLong("observed_tick",fixture.now());row.putLong("cycle",fixture.cycle());row.putInt("round",fixture.round);
                row.putUUID("first",match.first());row.putUUID("second",match.second());
                row.putUUID("first_body",match.first().equals(fixture.firstProfile().hunterId)?fixture.first().getUUID():fixture.second().getUUID());
                row.putUUID("second_body",match.second().equals(fixture.secondProfile().hunterId)?fixture.second().getUUID():fixture.first().getUUID());
                var policy=EvolutionPolicyServer.snapshot(server).policy();row.putLong("evolution_revision",policy.revision());
                row.putBoolean("growth",policy.npcGrowth());row.putBoolean("talents",policy.npcTalents());
                row.putString("tournament",TournamentCodec.write(fixture.arena.state));
                if(fixture.admissions.size()>=2)throw new IllegalStateException("Unexpected extra original bout admission");
                fixture.admissions.add(row);
            }catch(RuntimeException|AssertionError failure){fixture.observationFailed(failure);}
        }
    }
    /** Observe the actual successful original state.resolve return, before any learned receipt is issued. */
    public static void actualOriginalResolution(TournamentState state,UUID event,UUID match,long tick){
        var seen=java.util.Collections.newSetFromMap(new IdentityHashMap<Fixture,Boolean>());
        for(var fixture:ACTORS.values()){
            if(!seen.add(fixture)||fixture.closed||!fixture.ready||fixture.arena.state!=state||!event.equals(fixture.eventId))continue;
            try{
                var row=new CompoundTag();row.putUUID("event",event);row.putUUID("match",match);row.putLong("resolved_tick",tick);
                row.putLong("observed_tick",fixture.now());row.putLong("cycle",fixture.cycle());row.putString("tournament",TournamentCodec.write(state));
                if(fixture.resolutions.size()>=2)throw new IllegalStateException("Unexpected extra original terminal observation");
                fixture.resolutions.add(row);
            }catch(RuntimeException|AssertionError failure){fixture.observationFailed(failure);}
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper; final Journey journey; final MinecraftServer server; final ServerLevel level;
        final NativeSocietyLifeGameTests.Fixture lifeBase;
        final NativeSocietyTournamentGameTests.Fixture arena;
        final Map<EvolutionPolicy.Feature,Boolean> priorOptions=new EnumMap<>(EvolutionPolicy.Feature.class);
        final List<SocietyHunterProfile> profiles=new ArrayList<>(); final List<HunterEntity> bodies=new ArrayList<>();
        final List<NativeCastCommits.Subscription> watches=new ArrayList<>();
        final Map<UUID,NativeCastCommits.Receipt> payments=new LinkedHashMap<>();
        final Consumer<EntityTickEvent.Pre> selectedInput=this::selectedInput;
        final Map<HunterEntity,Long> selectedInputTicks=new IdentityHashMap<>();
        final ListTag paid=new ListTag(),hits=new ListTag(),phases=new ListTag(),inputs=new ListTag(),casts=new ListTag(),admissions=new ListTag(),resolutions=new ListTag();
        final CompoundTag proof=new CompoundTag();
        final Path directory;
        SocietyHunterProfile teacher;
        UUID eventId,matchId; long began=-1,terminal=-1,watchUntil,pausedAt=-1;
        int phase,round,selectedRequests; boolean ready,closed,completed,ownerObserved,inOwnerProbe,ownerRestored,ringInput,inputRegistered;
        NativeGrowthState firstGrowth,secondGrowth;
        Throwable observationFailure;

        Fixture(GameTestHelper helper,Journey journey) {
            this.helper=helper;this.journey=journey;level=helper.getLevel();server=level.getServer();
            lifeBase=new NativeSocietyLifeGameTests.Fixture(helper);
            try {
                var city=CountryServer.data(server).state().country(0).cities().getFirst();
                // Original Level.getHeight returns minBuildHeight for an unloaded column.
                // Load only this actual capital chunk before observing its real surface;
                // the existing venue fixture still owns all construction and survey checks.
                level.getChunk(city.x()>>4,city.z()>>4);
                int height=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,city.x(),city.z());
                helper.assertTrue(level.hasChunk(city.x()>>4,city.z()>>4)
                                &&height>=level.getMinBuildHeight()+2&&height+7<level.getMaxBuildHeight(),
                        "The loaded original capital surface fits the unchanged arena build margins: x="+city.x()
                                +", z="+city.z()+", height="+height+", min="+level.getMinBuildHeight()+", max="+level.getMaxBuildHeight());
                arena=new NativeSocietyTournamentGameTests.Fixture(helper,0,new BlockPos(city.x(),height,city.z()));
            } catch(RuntimeException|Error failure) {
                // The outer fixture is not yet registered with its failure cleanup owner.
                lifeBase.close();throw failure;
            }
            arena.services.life().settings(false,false);
            for(var feature:List.of(EvolutionPolicy.Feature.NPC_GROWTH,EvolutionPolicy.Feature.NPC_TALENTS,EvolutionPolicy.Feature.NPC_SYSTEMS))
                priorOptions.put(feature,EvolutionPolicyServer.enabled(server,feature));
            option(EvolutionPolicy.Feature.NPC_GROWTH,true);option(EvolutionPolicy.Feature.NPC_TALENTS,true);option(EvolutionPolicy.Feature.NPC_SYSTEMS,false);
            directory=Path.of("native-sparring-proof",journey.name().toLowerCase(java.util.Locale.ROOT)+"-"+UUID.randomUUID()).toAbsolutePath();
            proof.putInt("schema",1);proof.putString("journey",journey.name());proof.putString("catalogue_sha256",PowerCatalog.fingerprint());
        }
        void prepare() {
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityTickEvent.Pre.class,selectedInput);inputRegistered=true;
            arena.prepareThen(()->{
                teacher=profile("Native ARCANE instructor",40,100,false);
                profile("Native paid Fire participant A",35,500,true);
                profile("Native paid Fire participant B",35,500,true);
                check(LifeService.changeCareer(server,teacher.hunterId,LifeState.Career.INSTRUCTOR),"Original instructor career admission");
                for(int i=1;i<3;i++)check(LifeService.requestMentor(server,profiles.get(i).hunterId,teacher.hunterId),"Original compatible mentor and native level gap");
                firstGrowth=growth(firstProfile());secondGrowth=growth(secondProfile());
                proof.put("initial_first",firstProfile().save());proof.put("initial_second",secondProfile().save());proof.put("initial_teacher",teacher.save());
                ready=true;open();
            });
        }
        SocietyHunterProfile profile(String name,int nativeLevel,long gold,boolean physical) {
            var p=new SocietyHunterProfile(UUID.randomUUID(),null,name,"E",physical?"Fighter":"Mage");
            p.level=nativeLevel;p.potential=100;p.ambition=80;p.discipline=80;p.awakeningPower=100;p.powerCeiling=500;
            p.marketGold=gold;p.combatFatigue=0;p.markIndependent();HunterProgressionRules.recalculatePower(p);
            arena.nativeData.putHunterProfile(p);profiles.add(p);
            var life=arena.services.life();long cycle=cycle();
            life.enroll(p.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.ARCANE,"Practice original Fire techniques",false,24,false,cycle,0,0);
            life.observe(p.hunterId,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);
            var countries=CountryServer.data(server).state();countries.enroll(p.hunterId,false,p.country,arena.arena.x(),arena.arena.z(),true,null,cycle);
            arena.services.civic().observe(p.hunterId,false,p.name,0,"E",CivicState.LicenseStatus.ACTIVE,cycle);
            NativeSocietyGrowthBridge.enroll(p);var original=growth(p);
            check(original!=null,"Original registered profile growth exists");
            var continued=original.enableEvolution(p.level,p.xp,p.power,p.trainingSessions,p.raids,p.wins);
            var tag=p.save();tag.put(NativeGrowthCodec.TAG_KEY,NativeGrowthCodec.write(continued));NativeSocietyGrowthBridge.readProfile(p,tag);
            check(growth(p).evolution().talents()==null,"Controlled initial continuation has no talent source or learned practice");
            if(physical){
                var body=(HunterEntity)SololevelingModEntities.HUNTER.get().create(level);check(body!=null,"Original Hunter factory");
                body.setPos(arena.arena.x()+.5+(bodies.isEmpty()?-3:3),arena.arena.y(),arena.arena.z()+4.5);
                body.setNoGravity(false);body.setNoAi(false);body.setTarget(null);
                p.presenceAnchored=true;p.presenceAmbient=false;p.presenceEntityId=body.getUUID();p.presenceGroupId=UUID.randomUUID();
                p.presenceX=body.getX();p.presenceY=body.getY();p.presenceZ=body.getZ();p.presenceLastSeenTick=now();p.presenceExpiresTick=0;
                HunterPresenceManager.syncIdentity(p,body,now());body.getPersistentData().putString("huntersgates_family_v1","fire");
                for(var slot:EquipmentSlot.values())body.setItemSlot(slot,ItemStack.EMPTY);
                check(level.addFreshEntity(body),"Native body joined its actually ticking venue");NativePowerStorage.ensure(body);SocietyPowerAccess.portfolio(body);
                check(NativeSocietyPowerBridge.eligible(body)&&NativeSocietyPowerBridge.portfolio(body).orElseThrow().owns("fire"),"Original live paid Fire owner is eligible");
                bodies.add(body);ACTORS.put(body,this);
            }
            return p;
        }
        void open() {
            phase=0;began=-1;terminal=-1;ringInput=false;pausedAt=-1;payments.clear();closeWatches();
            long before=arena.state.revision();var site=arena.state.arenas().getFirst();
            action("tournament_create",site.id().toString(),"training open S");
            var events=arena.state.events().stream().filter(e->e.active()&&e.arena().equals(arena.arena)).toList();
            check(events.size()==1&&arena.state.revision()>before,"Public owner create produced exactly one real TRAINING event");eventId=events.getFirst().id();arena.eventId=eventId;
            action("tournament_enroll",eventId.toString(),firstProfile().hunterId.toString());
            action("tournament_enroll",eventId.toString(),secondProfile().hunterId.toString());
            snapshot("registration-"+round);action("tournament_start",eventId.toString(),"");
        }
        void action(String verb,String target,String value){
            var old=server.getSingleplayerProfile();server.setSingleplayerProfile(arena.player.player.getGameProfile());
            try{var result=TournamentService.action(arena.player.player,verb,target,value);check(result.ok(),verb+": "+result.message());}
            finally{server.setSingleplayerProfile(old);}
        }
        void selectedInput(EntityTickEvent.Pre event){
            if(closed||!ready||observationFailure!=null||phase!=1||!(event.getEntity() instanceof HunterEntity body)
                    ||ACTORS.get(body)!=this||body.level()!=level||level.getEntity(body.getUUID())!=body)return;
            try{
                if(!TournamentService.participating(body)||!TournamentService.opponents(first(),second())
                        ||journey==Journey.OWNER&&round==0&&ownerObserved)return;
                // This is one disclosed input before the same original actor's real tick.
                // Its existing bridge still owns selection admission, native target,
                // fatigue, global/ability deadlines, payment and every actual defense.
                // Flame Front is selected first; no canceled pulse/projectile is useful.
                String wanted=!useful(body,"fire_2")?"fire_2":!useful(body,"fire_1")?"fire_1":null;
                long tick=now();
                if(wanted==null||selectedInputTicks.getOrDefault(body,-1L)==tick
                        ||!NativePowerStorage.state(body).map(s->s.ready(wanted,tick)).orElse(false)
                        ||body.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)>tick)return;
                if(selectedRequests>=128)throw new IllegalStateException("Bounded original selected practice requests exhausted");
                selectedRequests++;selectedInputTicks.put(body,tick);
                PowerEngine.castNpc(body,PowerCatalog.get().abilities().get(wanted));
            }catch(RuntimeException|AssertionError failure){observationFailed(failure);}
        }
        void tick(){
            if(observationFailure!=null)throw new IllegalStateException("A read-only native observation failed",observationFailure);
            check(first().isAlive()&&second().isAlive()&&!first().isRemoved()&&!second().isRemoved(),"Both original native contestants remain alive and present");
            var event=event();
            if(phase==0){
                if(!TournamentService.participating(first())){check(now()-event.startedTick()<=120,"Real original countdown starts within its native cadence");return;}
                check(TournamentService.opponents(first(),second()),"Original bout owns reciprocal native targets");
                var match=event.matches().stream().filter(m->!m.resolved()).findFirst().orElseThrow();matchId=match.id();
                began=now();phase=1;arm();snapshot("started-"+round);
            }
            if(phase==1){
                if(!TournamentService.participating(first())){terminal();return;}
                arm();
                if(journey==Journey.OWNER&&round==0&&ownerObserved){
                    check(ownerRestored,"Only the fixture-owned replacement is restored in finally");
                    TournamentService.cancel(server,eventId);check(!TournamentService.participating(first()),"Original cancellation ends the invalidated attempt");
                    unchangedLearning("Observed replaced owner cancellation");snapshot("owner-retired");phase=3;terminal=now();return;
                }
                if(reciprocal()&&now()-began>=NativeSparringReceipt.MIN_TICKS){
                    if(journey==Journey.PAUSED&&pausedAt<0){option(EvolutionPolicy.Feature.NPC_TALENTS,false);pausedAt=now();snapshot("paused");return;}
                    if(journey==Journey.PAUSED&&now()<=pausedAt)return;
                    if(journey==Journey.PAUSED&&!EvolutionPolicyServer.npcTalentsEnabled(server)){option(EvolutionPolicy.Feature.NPC_TALENTS,true);snapshot("restored-option");}
                    if(!ringInput)ringOut();
                }
                check(now()-began<2_400,"Genuine reciprocal paid Fire techniques complete before the original timeout; "+diagnostic());
            }else if(phase==2){
                check(now()-terminal<=1_200,"Original medical and fatigue recovery completes within the bounded fixture");
                if(now()-terminal<event.rules().recoveryTicks()||TournamentService.reserved(firstProfile().hunterId)||TournamentService.reserved(secondProfile().hunterId))return;
                if(firstProfile().combatFatigue>75||teacher.combatFatigue>85)return;
                if(journey==Journey.EARNED)lesson();
                reopen();snapshot("reopened");completed=true;save();close();helper.succeed();
            }else if(phase==3){
                check(now()-terminal<=1_200,"Fresh match waits only original readiness/fatigue");
                if(now()-terminal<200||TournamentService.reserved(firstProfile().hunterId)||TournamentService.reserved(secondProfile().hunterId))return;
                round=1;open();
            }
        }
        void arm(){
            if(!watches.isEmpty()&&now()<watchUntil-40)return;closeWatches();watchUntil=now()+200;
            for(var body:bodies){var watch=NativeCastCommits.observe(body,200,()->!closed&&level.getEntity(body.getUUID())==body,receipt->{try{payment(receipt);}catch(RuntimeException|AssertionError failure){observationFailed(failure);}}).orElse(null);
                check(watch!=null,"Read-only native cast diagnostic watches are admitted");watches.add(watch);}
        }
        void payment(NativeCastCommits.Receipt receipt){
            if(payments.size()>=128)throw new IllegalStateException("Bounded native payment observations exhausted");
            payments.put(receipt.eventId(),receipt);var row=new CompoundTag();
            var invocation=CAST.get();if(invocation!=null&&invocation.fixture==this&&invocation.actor.getUUID().equals(receipt.actorId()))invocation.row.putUUID("cast",receipt.eventId());
            row.putUUID("cast",receipt.eventId());row.putUUID("actor",receipt.actorId());row.putUUID("session",receipt.castSession());
            row.putString("ability",receipt.abilityId());row.putString("holder",receipt.holder().key());row.putString("kind",receipt.paymentKind().name());
            row.putInt("paid",receipt.paidAmount());row.putLong("tick",receipt.tick());row.putLong("revision",receipt.policyRevision());
            row.putString("catalogue_sha256",receipt.catalogueFingerprint());row.putBoolean("borrowed",receipt.borrowed());row.putInt("round",round);
            var actor=bodies.stream().filter(b->b.getUUID().equals(receipt.actorId())).findFirst().orElseThrow();
            row.put("native_body_after",actor.saveWithoutId(new CompoundTag()));row.put("native_profile_after",profile(actor).save());paid.add(row);
        }
        boolean useful(HunterEntity actor,String ability){
            for(int i=0;i<hits.size();i++){
                var row=hits.getCompound(i);if(!row.hasUUID("cast")||!row.getUUID("actor").equals(actor.getUUID())||!row.getString("ability").equals(ability)||!row.getBoolean("returned"))continue;
                var payment=payments.get(row.getUUID("cast"));if(payment==null||payment.paidAmount()<=0||payment.borrowed()||payment.paymentKind()!=NativeCastCommits.PaymentKind.MANAGED_FATIGUE)continue;
                var writes=row.getList("actual_hp_writes",10);
                if(writes.size()==1){var write=writes.getCompound(0);if(write.getFloat("after")>=1&&(double)write.getFloat("before")-write.getFloat("after")>=1)return true;}
            }
            return false;
        }
        boolean reciprocal(){return useful(first(),"fire_1")&&useful(first(),"fire_2")&&useful(second(),"fire_1")&&useful(second(),"fire_2");}
        void ringOut(){
            var actor=first();Vec3 from=actor.position();Vec3 destination=new Vec3(arena.arena.x()+arena.arena.radius()+1.5,from.y,from.z);
            check(TournamentArena.safeSpot(level,destination),"Declared terminal ring-out input has actual loaded support and clear body space");
            Vec3 requested=destination.subtract(from);var row=new CompoundTag();row.putString("kind","controlled_original_ring_out");row.putLong("game_time",now());
            row.put("body_before",actor.saveWithoutId(new CompoundTag()));row.putDouble("request_x",requested.x);row.putDouble("request_y",requested.y);row.putDouble("request_z",requested.z);
            actor.move(MoverType.SELF,requested);row.put("body_after",actor.saveWithoutId(new CompoundTag()));inputs.add(row);
            check(actor.position().distanceToSqr(destination)<1e-8&&!TournamentArena.ring(arena.arena,actor),"Original collision movement actually crossed the ring; no result/pathfinding claim is inferred");ringInput=true;
        }
        void terminal(){
            var match=event().matches().stream().filter(m->m.id().equals(matchId)).findFirst().orElseThrow();
            check(match.resolved()&&match.contested()&&match.outcome()!=TournamentState.Outcome.DISQUALIFICATION,"Original terminal match remains contested and nonlethal");
            check(reciprocal()&&now()-began>=40,"An early or one-sided natural result cannot qualify this reciprocal acceptance fixture; "+diagnostic());
            var a=growth(firstProfile());var b=growth(secondProfile());long expected=journey==Journey.PAUSED?0:1;
            for(var pair:List.of(new NativeGrowthState[]{firstGrowth,a},new NativeGrowthState[]{secondGrowth,b})){
                var before=pair[0];var after=pair[1];var talents=after.evolution().talents();
                check(talents!=null&&talents.lastSparring()!=null&&talents.lastSparring().match().equals(match.id())
                        &&talents.lastSparring().tournament().equals(eventId)&&talents.disciplines().get(ARCANE).earnedPermille()==expected,
                        "Only the exact terminal original receipt supplies this prospective ARCANE improvement");
                check(before.evolution().progress().equals(after.evolution().progress())&&before.sequence()==after.sequence()
                        &&before.trainingSessions()==after.trainingSessions()&&before.raids()==after.raids()&&before.wins()==after.wins(),
                        "Sparring changes no canonical XP, original progression counters or reward sequence");
                for(var discipline:NativeDisciplineTalents.Discipline.values())if(discipline!=ARCANE)check(talents.disciplines().get(discipline).earnedPermille()==0,"No unrelated talent award");
            }
            var saved=TournamentCodec.write(arena.state);var beforeA=NativeGrowthCodec.write(a);var beforeB=NativeGrowthCodec.write(b);
            var retry=TournamentService.start(server,eventId);
            var replay=new CompoundTag();replay.putLong("game_time",now());replay.putBoolean("returned",retry.ok());replay.putString("original_message",retry.message());
            replay.putString("tournament_before",saved);replay.putString("tournament_after",TournamentCodec.write(arena.state));
            replay.put("first_before",beforeA.copy());replay.put("second_before",beforeB.copy());
            replay.put("first_after",NativeGrowthCodec.write(growth(firstProfile())));replay.put("second_after",NativeGrowthCodec.write(growth(secondProfile())));proof.put("terminal_retry",replay);
            check(!retry.ok()&&saved.equals(TournamentCodec.write(arena.state))&&beforeA.equals(NativeGrowthCodec.write(growth(firstProfile())))&&beforeB.equals(NativeGrowthCodec.write(growth(secondProfile()))),"Actual terminal restart request cannot replay the completed match");
            terminal=now();phase=2;snapshot("terminal");closeWatches();
        }
        void lesson(){
            var p=firstProfile();var before=growth(p);var sourceCycle=cycle();long fee=5L+Math.clamp(teacher.level,1,100);
            var row=new CompoundTag();row.putLong("cycle",sourceCycle);row.putLong("game_time",now());row.put("pupil_before",p.save());row.put("teacher_before",teacher.save());
            long raw=HunterProgressionRules.trainingXp(1,new Random(p.hunterId.getMostSignificantBits()^teacher.hunterId.getLeastSignificantBits()^sourceCycle));
            var talents=before.evolution().talents();int efficiency=talents.efficiency(before.evolution().efficiencyPermille(),ARCANE);
            int unpracticed=NativeDisciplineTalents.enroll(p.hunterId).efficiency(before.evolution().efficiencyPermille(),ARCANE);
            long gold=p.marketGold,teacherGold=teacher.marketGold,training=p.trainingSessions;int fatigue=p.combatFatigue,teacherFatigue=teacher.combatFatigue;
            check(efficiency>unpracticed,"This declared starting aptitude has a representable subsequent lesson benefit");
            check(LifeService.trainAtAcademy(server,p.hunterId),"Original funded compatible ARCANE academy lesson after native medical release");
            var after=growth(p);check(after.evolution().progress().equals(before.evolution().progress().award(raw,efficiency))
                    &&!after.evolution().progress().equals(before.evolution().progress().award(raw,unpracticed)),"One native source award consumes the previously earned ARCANE rate including exact fractional XP");
            check(p.marketGold==gold-fee&&teacher.marketGold==teacherGold+fee&&p.combatFatigue==fatigue+8&&teacher.combatFatigue==teacherFatigue+2
                    &&p.trainingSessions==training+1&&after.trainingSessions()==training+1,"Original tuition, both fatigue costs and one training checkpoint settle once");
            check(after.evolution().talents().lastSparring().equals(talents.lastSparring()),"The later original lesson preserves the completed sparring source");
            row.put("pupil_after",p.save());row.put("teacher_after",teacher.save());proof.put("lesson",row);snapshot("lesson");
        }
        void invalidateOwnerIfDue(LivingEntity actor,LivingEntity target,float input,PowerCatalog.Step step,PowerEngine.StepLease lease){
            if(journey!=Journey.OWNER||round!=0||ownerObserved||inOwnerProbe||phase!=1||!(actor instanceof HunterEntity body))return;
            var original=profile(body);if(original==null)return;inOwnerProbe=true;
            var replacement=SocietyHunterProfile.load(original.save().copy());
            var row=new CompoundTag();row.putString("kind","observed_native_profile_replacement");row.putLong("game_time",now());row.putUUID("actor",actor.getUUID());row.put("before",original.save());
            try{
                arena.nativeData.putHunterProfile(replacement);row.putBoolean("current_replacement",arena.nativeData.getHunterProfile(original.hunterId)==replacement);row.putBoolean("different_instance",replacement!=original);
                check(arena.nativeData.getHunterProfile(original.hunterId)==replacement&&replacement!=original,"Actual original registry replacement is present");
                // This actual typed API observation has zero input: it can retire
                // the stale learning witness without manufacturing another hit.
                boolean returned=PowerTargets.hit(actor,target,0F,step,lease);row.putBoolean("nested_returned",returned);row.putFloat("nested_input",0F);row.put("replacement",replacement.save());
                check(!returned,"Original zero-input typed operation produces no hit while the replacement is actually observed");ownerObserved=true;
            }finally{
                if(arena.nativeData.getHunterProfile(original.hunterId)==replacement)arena.nativeData.putHunterProfile(original);
                ownerRestored=arena.nativeData.getHunterProfile(original.hunterId)==original;row.putBoolean("restored",ownerRestored);row.put("after",original.save());
                inputs.add(row);inOwnerProbe=false;
            }
        }
        void unchangedLearning(String reason){
            check(firstGrowth.equals(growth(firstProfile()))&&secondGrowth.equals(growth(secondProfile())),reason+" cannot issue XP, talent or a completed practice source");
        }
        @SuppressWarnings("unchecked") void reopen(){
            try{
                Files.createDirectories(directory.resolve("original-owner"));var registry=level.registryAccess();
                var writer=new DimensionDataStorage(directory.resolve("original-owner").toFile(),DataFixers.getDataFixer(),registry);
                arena.nativeData.setDirty();writer.set("hunter_society",arena.nativeData);writer.set(TournamentSavedData.NAME,TournamentService.data(server));
                TournamentService.data(server).setDirty();writer.save();IOUtilities.waitUntilIOWorkerComplete();
                var member=HunterSocietySavedData.class.getDeclaredField("FACTORY");member.setAccessible(true);
                var factory=(SavedData.Factory<HunterSocietySavedData>)member.get(null);
                var reader=new DimensionDataStorage(directory.resolve("original-owner").toFile(),DataFixers.getDataFixer(),registry);
                var nativeReload=reader.get(factory,"hunter_society");check(nativeReload!=null,"Original native file factory reopens the actual Society owner");
                for(var p:profiles){var loaded=nativeReload.getHunterProfile(p.hunterId);check(loaded!=null&&loaded!=p&&p.hunterId.equals(loaded.hunterId)
                        &&growth(p).equals(growth(loaded))&&p.trainingSessions==loaded.trainingSessions&&p.marketGold==loaded.marketGold&&p.combatFatigue==loaded.combatFatigue,
                        "Original native file retains identity, canonical XP, terminal source and original paid resources");}
                proof.put("native_reopened_first",nativeReload.getHunterProfile(firstProfile().hunterId).save());
                proof.put("native_reopened_second",nativeReload.getHunterProfile(secondProfile().hunterId).save());
                proof.put("native_reopened_teacher",nativeReload.getHunterProfile(teacher.hunterId).save());
                var tournamentReload=reader.get(new SavedData.Factory<>(()->new TournamentSavedData(new TournamentState()),TournamentSavedData::load,null),TournamentSavedData.NAME);
                check(tournamentReload!=null&&tournamentReload.healthy()&&TournamentCodec.write(arena.state).equals(TournamentCodec.write(tournamentReload.state())),"The original tournament file factory retains its exact terminal record");
                proof.putString("reopened_tournament",TournamentCodec.write(tournamentReload.state()));
            }catch(Exception error){throw new IllegalStateException("Native sparring original-file reopen failed",error);}
        }
        void snapshot(String name){var row=new CompoundTag();row.putString("phase",name);row.putLong("game_time",now());row.putLong("cycle",cycle());
            row.putString("tournament",TournamentCodec.write(arena.state));row.put("first",firstProfile().save());row.put("second",secondProfile().save());row.put("teacher",teacher.save());
            row.put("first_body",first().saveWithoutId(new CompoundTag()));row.put("second_body",second().saveWithoutId(new CompoundTag()));
            var policy=EvolutionPolicyServer.snapshot(server);row.putLong("evolution_revision",policy.policy().revision());row.putBoolean("talents",policy.policy().npcTalents());row.putBoolean("growth",policy.policy().npcGrowth());
            phases.add(row);save();}
        void save(){try{Files.createDirectories(directory);proof.putBoolean("completed",completed);proof.put("payments",paid.copy());proof.put("casts",casts.copy());proof.put("hits",hits.copy());proof.put("phases",phases.copy());proof.put("inputs",inputs.copy());proof.put("admissions",admissions.copy());proof.put("terminal_resolutions",resolutions.copy());NbtIo.writeCompressed(proof,directory.resolve("proof.nbt"));}
            catch(Exception error){throw new IllegalStateException("Cannot retain original sparring evidence",error);}}
        void option(EvolutionPolicy.Feature feature,boolean enabled){var selected=EvolutionPolicyServer.snapshot(server).policy();if(selected.enabled(feature)!=enabled)EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4),selected.revision(),feature,enabled);}
        void closeWatches(){for(var watch:watches)watch.close();watches.clear();}
        long now(){return level.getGameTime();} long cycle(){return arena.nativeData.getSimulationCycle();}
        HunterEntity first(){return bodies.get(0);}HunterEntity second(){return bodies.get(1);}
        SocietyHunterProfile firstProfile(){return profiles.get(1);}SocietyHunterProfile secondProfile(){return profiles.get(2);}
        SocietyHunterProfile profile(HunterEntity body){return HunterPresenceManager.profileFor(arena.nativeData,body);}
        TournamentState.Event event(){return arena.state.event(eventId);}
        void check(boolean value,String message){helper.assertTrue(value,message);}
        String diagnostic(){return "time="+now()+" began="+began+" round="+round+" selectedRequests="+selectedRequests+" paid="+payments.size()+" hits="+hits.size()+" health="+first().getHealth()+","+second().getHealth()+" distance="+first().distanceTo(second());}
        void observationFailed(Throwable failure){if(observationFailure==null)observationFailure=failure;}
        void failed(Throwable failure){try{proof.putString("failure",failure.toString());save();}catch(Throwable secondary){failure.addSuppressed(secondary);}try{close();}catch(Throwable secondary){failure.addSuppressed(secondary);}if(failure instanceof Error error)throw error;throw failure instanceof RuntimeException runtime?runtime:new IllegalStateException(failure);}
        @Override public void close(){if(closed)return;closed=true;if(inputRegistered){NeoForge.EVENT_BUS.unregister(selectedInput);inputRegistered=false;}closeWatches();for(var body:bodies){ACTORS.remove(body);PowerCombat.clear(body);body.discard();}
            for(var p:profiles)arena.nativeData.allHunterProfiles().removeIf(value->value.hunterId.equals(p.hunterId));
            PvpBatchFixture.cleanupAll(arena::close,lifeBase::close,()->priorOptions.forEach(this::option));arena.nativeData.setDirty();}
    }
    private static NativeGrowthState growth(SocietyHunterProfile profile){return ((NativeGrowthCarrier)(Object)profile).hg$getGrowth();}
}
