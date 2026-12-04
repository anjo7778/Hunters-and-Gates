package com.huntersandgates.test;

import com.google.gson.Gson;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.TimberService;
import com.huntersandgates.society.commerce.TimberState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.combat.HunterTacticalCombatGoal;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Controlled native stimuli, not a reconstruction of an unrecorded CI stop.
 * The original selector, RNG, navigation, work ticks and finite inputs remain.
 * No observer invokes a goal, service tick, path update, clock or settlement.
 * Combat is an additional preemption-only control; the original two cases
 * separately retain their complete harvest/replay/callback coverage. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyTimberMovementGameTests {
    private NativeSocietyTimberMovementGameTests(){}

    @GameTest(template="empty",batch="huntersgates_native_timber_idle_stroll",timeoutTicks=1000)
    public static void originalIdleStrollCannotReplaceValidTimberChop(GameTestHelper helper)throws Exception{
        run(helper,false);
    }

    @GameTest(template="empty",batch="huntersgates_native_timber_combat_preemption",timeoutTicks=1000)
    public static void originalTacticalCombatKeepsItsReplacementPathWhenTimberStops(GameTestHelper helper)throws Exception{
        run(helper,true);
    }

    private static void run(GameTestHelper helper,boolean combat)throws Exception{
        var probe=new Probe(helper,combat);boolean armed=false;
        try{
            probe.install();
            helper.onEachTick(probe::testTick);
            NativeSocietyTimberGameTests.collectorWalksChopsAndListsFiniteOriginalOak(helper,false,probe::verifyCompletion);
            armed=true;
        }finally{if(!armed)probe.close();}
    }

    private record Snapshot(int bodyTick,long worldTick,Object work,Path workPath,Path nativePath,
            Map<String,Object> workPathValues,Map<String,Object> nativePathValues,
            boolean navigationDone,boolean nativeIdentity,boolean aiEnabled,String target,boolean eligibleProjection,
            String damageSourceRaw,long damageStamp,boolean currentAuthority,boolean exactCountry,double rootDistanceSquared,
            Map<String,Object> binding,boolean exactTool,
            boolean exactJobCell,boolean safeCell,boolean originalOak,boolean capacity,boolean inReach,
            long deadline,long strikeAt,long retry,int remaining,int outputs,int axeDamage,long gold,
            boolean idleRunning,boolean combatRunning,boolean higherMovement,boolean triggerPending,Vec3 position,String hand,
            List<String> goals){
        boolean permissionAndToolValid(){
            return nativeIdentity&&aiEnabled&&eligibleProjection&&currentAuthority&&exactCountry
                    &&rootDistanceSquared>=0&&rootDistanceSquared<=12*12&&exactTool&&exactJobCell&&safeCell&&originalOak&&capacity;
        }
        Map<String,Object> values(){
            var row=new LinkedHashMap<String,Object>();
            row.put("body_tick",bodyTick);row.put("world_tick",worldTick);row.put("work",identity(work));
            row.put("work_path",workPathValues);row.put("native_path",nativePathValues);
            row.put("navigation_done",navigationDone);row.put("native_identity",nativeIdentity);row.put("ai_enabled",aiEnabled);
            row.put("target",target);row.put("eligibility_sufficient_projection",eligibleProjection);
            row.put("eligibility_scope","passive source projection; not an observed eligible() return; requires no power control/state entries");
            row.put("damage_source_raw",damageSourceRaw);row.put("damage_stamp",damageStamp);row.put("current_authority",currentAuthority);
            row.put("job_country_matches_residence",exactCountry);row.put("root_distance_squared",rootDistanceSquared);row.put("binding",binding);
            row.put("exact_tool",exactTool);row.put("exact_job_cell",exactJobCell);row.put("safe_cell",safeCell);
            row.put("original_oak",originalOak);row.put("capacity",capacity);row.put("in_reach",inReach);
            row.put("deadline",deadline);row.put("strike_at",strikeAt);row.put("retry",retry);
            row.put("remaining",remaining);row.put("outputs",outputs);row.put("axe_damage",axeDamage);row.put("gold",gold);
            row.put("idle_running",idleRunning);row.put("combat_running",combatRunning);
            row.put("higher_priority_move_running",higherMovement);row.put("trigger_pending",triggerPending);
            row.put("position",List.of(position.x,position.y,position.z));row.put("hand",hand);row.put("goals",goals);
            return row;
        }
    }

    private static final class Probe {
        private static final Gson JSON=new Gson();
        private static final boolean BASELINE=Boolean.getBoolean("huntersgates.timberMovementBaseline");
        private final GameTestHelper helper;
        private final boolean combat;
        private final Field active,retry,forceTrigger,persistentTags,savedDataCache,countryOwners,damageSource,damageStamp,powerStates,powerControls;
        private final Method ownedAxe,safeCell,capacity,inReach;
        private final Consumer<EntityTickEvent.Post> beforeListener=this::before;
        private final Consumer<EntityTickEvent.Post> afterListener=this::after;
        private HunterEntity body;
        private SocietyHunterProfile profile;
        private HunterSocietySavedData data;
        private CommerceState state;
        private WrappedGoal idle;
        private Vec3 origin;
        private UUID axe;
        private Husk threat;
        private Snapshot before,last,armed,preempted,stopped,idleResumed,combatBefore,combatAfter;
        private boolean closed,interruptionObserved,stimulusRequested,survivedStimulus;
        private String error;
        private int sequence;

        Probe(GameTestHelper helper,boolean combat)throws Exception{
            this.helper=helper;this.combat=combat;
            active=field(TimberService.class,"ACTIVE");retry=field(TimberService.class,"RETRY");
            forceTrigger=field(RandomStrollGoal.class,"forceTrigger");
            persistentTags=field(Entity.class,"persistentData");savedDataCache=field(DimensionDataStorage.class,"cache");
            countryOwners=field(CountryServer.class,"ACTIVE");damageSource=field(LivingEntity.class,"lastDamageSource");
            damageStamp=field(LivingEntity.class,"lastDamageStamp");powerStates=field(PowerOperations.class,"STATES");
            powerControls=field(PowerOperations.class,"CONTROLS");
            ownedAxe=method("ownedAxe",HunterEntity.class,CommerceState.class,SocietyHunterProfile.class);
            safeCell=method("safeCell",ServerLevel.class,BlockPos.class);
            capacity=method("capacity",CommerceState.class,TimberState.Job.class,TimberState.Cell.class);
            inReach=method("inReach",HunterEntity.class,BlockPos.class);
        }
        void install(){
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,EntityTickEvent.Post.class,beforeListener);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityTickEvent.Post.class,afterListener);
            helper.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo info){}
                @Override public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
                @Override public void testFailed(GameTestInfo info,GameTestRunner runner){
                    if(combat?combatAfter==null:stopped==null)log("not_reproduced_test_failed",armed,last);
                    close();
                }
                @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close();}
            });
        }
        void close(){
            if(closed)return;closed=true;
            NeoForge.EVENT_BUS.unregister(beforeListener);NeoForge.EVENT_BUS.unregister(afterListener);
            if(threat!=null)threat.discard();
        }
        private void before(EntityTickEvent.Post event){
            if(closed||event.getEntity().level().isClientSide)return;
            try{
                if(body==null&&event.getEntity() instanceof HunterEntity candidate){
                    if(persistentTags.get(candidate)==null)return;
                    var cached=((Map<?,?>)savedDataCache.get(candidate.level().getServer().overworld().getDataStorage())).get("hunter_society");
                    if(!(cached instanceof HunterSocietySavedData candidateData))return;
                    var carrier=(SocietyServicesCarrier)(Object)candidateData;
                    if(carrier.hg$getQuarantinedServices()!=null||carrier.hg$getServices()==null)return;
                    var candidateProfile=HunterPresenceManager.profileFor(candidateData,candidate);
                    if(candidateProfile==null||!"HG original timber collector".equals(candidateProfile.name)
                            ||!candidateProfile.presenceAnchored||!candidate.getUUID().equals(candidateProfile.presenceEntityId))return;
                    body=candidate;profile=candidateProfile;data=candidateData;
                    state=carrier.hg$getServices().commerce();origin=body.position();
                    idle=body.goalSelector.getAvailableGoals().stream()
                            .filter(goal->goal.getPriority()==7&&goal.getGoal().getClass()==RandomStrollGoal.class)
                            .findFirst().orElseThrow();
                    log("bound",null,null);
                }
                if(event.getEntity()!=body)return;
                before=snapshot();
                if(stimulusRequested&&!combat&&before.work()==armed.work()&&before.idleRunning()
                        &&before.nativePath()!=null&&before.nativePath().canReach()&&!before.navigationDone()
                        &&before.nativePath()!=before.workPath()&&before.worldTick()<before.strikeAt()
                        &&!before.higherMovement()&&before.permissionAndToolValid()){
                    preempted=before;log("original_idle_path_before_timber_tick",before,null);
                }
                if(stimulusRequested&&combat&&before.work()==armed.work()&&before.combatRunning()&&before.nativePath()!=null
                        &&before.nativePath().canReach()&&!before.navigationDone()
                        &&before.nativePath()!=armed.nativePath()&&body.getTarget()==threat&&threat.isAlive()){
                    combatBefore=before;
                }
            }catch(Exception|AssertionError|LinkageError failure){observerFailure(failure);}
        }
        private void after(EntityTickEvent.Post event){
            if(closed||event.getEntity()!=body||before==null)return;
            try{
                var after=snapshot();
                if(!interruptionObserved&&before.work()!=null&&after.work()==null
                        &&body.getMainHandItem().isEmpty()&&persistentTags.get(body) instanceof CompoundTag tags
                        &&!tags.hasUUID("huntersgates:commerce_owned_view")
                        &&after.remaining()==3&&after.outputs()==0&&after.axeDamage()==0){
                    interruptionObserved=true;log("initial_empty_hand_interruption",before,after);
                }
                if(preempted==before&&after.work()==null&&after.retry()==after.worldTick()+100
                        &&after.nativePath()==before.nativePath()&&after.remaining()==before.remaining()
                        &&after.outputs()==before.outputs()&&after.axeDamage()==before.axeDamage()){
                    stopped=after;log("original_stop_after_idle_path_replacement",before,after);
                }
                if(stimulusRequested&&!combat&&after.outputs()>0&&after.work()==null&&after.idleRunning()
                        &&after.nativePath()!=null&&after.nativePath().canReach()&&!after.navigationDone()&&idleResumed==null){
                    idleResumed=after;log("original_idle_resumed_after_work",before,after);
                }
                if(stimulusRequested&&!combat&&!survivedStimulus&&before.work()==armed.work()
                        &&after.work()==null&&after.outputs()>before.outputs()){
                    survivedStimulus=true;
                    // On an uncorrected source, this is NOT_REPRODUCED unless
                    // another recorded strike shows the exact failing chain.
                    // A trigger never certifies that canUse chose a candidate.
                    log("work_survived_stimulus_no_active_idle_path_observed",before,after);
                }
                if(combatBefore==before&&after.work()==null&&after.nativePath()==before.nativePath()
                        &&after.combatRunning()&&!after.navigationDone()&&after.remaining()==3&&after.outputs()==0
                        &&after.nativeIdentity()&&after.aiEnabled()&&body.getTarget()==threat&&threat.isAlive()
                        &&after.retry()==after.worldTick()+100&&after.axeDamage()==0&&after.gold()==armed.gold()){
                    combatAfter=after;log("original_combat_route_survives_timber_stop",before,after);
                }
                if(after.bodyTick()%20==0||last!=null&&after.outputs()!=last.outputs())log("sample",before,after);
                last=after;
            }catch(Exception|AssertionError|LinkageError failure){observerFailure(failure);}
        }
        /** All assertion failures and stimuli occur in a proper GameTest
         * callback. Entity-event observers only retain raw evidence/errors. */
        void testTick(){
            if(closed)return;
            helper.assertTrue(error==null,"Timber movement observer failed: "+error);
            if(stopped!=null)helper.fail("Native idle-stroll preemption reproduced before the original timber stop: "
                    +JSON.toJson(Map.of("before",preempted.values(),"after",stopped.values())));
            if(BASELINE&&!combat&&survivedStimulus){
                log("not_reproduced",armed,last);
                helper.fail("NOT_REPRODUCED: the baseline chop matured without an accepted active native idle path and the matching original stop");
            }
            if(body==null)return;
            try{
                var now=snapshot();
                boolean validWork=now.work()!=null&&now.permissionAndToolValid()
                        &&(now.workPath()!=null?now.worldTick()<=now.deadline()&&now.nativePath()==now.workPath()
                        :now.worldTick()<=now.strikeAt()&&now.navigationDone()&&now.inReach());
                if(!stimulusRequested&&interruptionObserved&&validWork
                        &&now.remaining()==3&&now.outputs()==0&&now.axeDamage()==0&&!idle.isRunning()&&!now.higherMovement()){
                    if(combat){
                        if(now.workPath()==null||now.nativePath()!=now.workPath()||now.navigationDone()
                                ||body.position().distanceToSqr(origin)<=.04
                                ||((body.tickCount+body.getId()+1)&1)!=0)return;
                        var hostile=EntityType.HUSK.create((ServerLevel)body.level());
                        helper.assertTrue(hostile!=null,"The native combat control creates a real hostile body");
                        hostile.setPos(Vec3.atBottomCenterOf(BlockPos.containing(origin).east(4).south(2)));
                        threat=hostile;
                        helper.assertTrue(((ServerLevel)body.level()).addFreshEntity(hostile),"The hostile is admitted by the native entity manager");
                        armed=now;stimulusRequested=true;body.setTarget(hostile);
                        log("real_hostile_requested",now,null);
                    }else{
                        if(now.workPath()!=null||!now.navigationDone()||now.strikeAt()-now.worldTick()<20)return;
                        armed=now;stimulusRequested=true;
                        ((RandomStrollGoal)idle.getGoal()).trigger();
                        log("original_idle_trigger_requested",now,snapshot());
                    }
                }
                if(combatAfter!=null){verifyCompletion();helper.succeed();}
                else if(stimulusRequested&&now.bodyTick()>armed.bodyTick()&&now.work()==null&&now.outputs()==0){
                    helper.fail("NOT_REPRODUCED: work ended without the required complete native selector/path/stop witness; "
                            +JSON.toJson(now.values()));
                }
            }catch(RuntimeException|Error failure){throw failure;}
            catch(Exception failure){throw new IllegalStateException("Timber movement control could not inspect the actual native state",failure);}
        }
        void verifyCompletion(){
            helper.assertTrue(error==null,"Timber movement observer failed: "+error);
            if(BASELINE&&!combat){
                log("not_reproduced",armed,last);
                helper.fail("NOT_REPRODUCED: baseline completion cannot substitute for the required accepted idle-path-to-original-stop witness");
            }
            helper.assertTrue(interruptionObserved&&stimulusRequested&&armed!=null,
                    "NOT_REPRODUCED: the exact original interruption and a valid native movement stimulus must be observed");
            if(combat){
                helper.assertTrue(combatBefore!=null&&combatAfter!=null&&combatAfter.bodyTick()>armed.bodyTick()
                                &&combatAfter.nativePath()==combatBefore.nativePath()&&combatAfter.nativePath()!=armed.nativePath()
                                &&combatAfter.combatRunning()&&combatAfter.work()==null&&combatAfter.remaining()==3
                                &&combatAfter.nativeIdentity()&&combatAfter.aiEnabled()&&combatAfter.target().equals(threat.getUUID().toString())
                                &&combatAfter.outputs()==0&&combatAfter.axeDamage()==0&&combatAfter.gold()==armed.gold(),
                        "The real priority-two native combat goal preempts timber and retains its own reachable path without wood, wear or payment");
            }else{
                helper.assertTrue(preempted==null&&stopped==null,
                        "A requested ordinary idle stroll cannot displace a current validated chop before its native strike");
                helper.assertTrue(idleResumed!=null&&idleResumed.bodyTick()>armed.bodyTick()
                                &&idleResumed.nativePath()!=null&&idleResumed.nativePath().canReach()&&!idleResumed.navigationDone(),
                        "NOT_REPRODUCED: the original requested idle goal must actually resume with its own accepted reachable native path after work releases");
            }
            log("movement_control_complete",armed,combat?combatAfter:idleResumed);
        }
        private Snapshot snapshot()throws Exception{
            var level=(ServerLevel)body.level();var server=level.getServer();
            var tags=(CompoundTag)persistentTags.get(body);
            var authorityEntry=((Map<?,?>)savedDataCache.get(server.overworld().getDataStorage())).get("hunter_society");
            var carrier=authorityEntry instanceof HunterSocietySavedData nativeData?(SocietyServicesCarrier)(Object)nativeData:null;
            var services=carrier==null||carrier.hg$getQuarantinedServices()!=null?null:carrier.hg$getServices();
            boolean authority=authorityEntry==data&&services!=null&&services.commerce()==state;
            var countries=((Map<?,?>)countryOwners.get(null)).get(server) instanceof CountrySavedData known?known:null;
            Object rawDamage=damageSource.get(body);long rawDamageStamp=damageStamp.getLong(body);
            Object work=((Map<?,?>)active.get(null)).get(body);
            var job=state.timber().forWorker(profile.hunterId);
            var citizen=countries==null||!countries.healthy()?null:countries.state().citizen(profile.hunterId);
            var root=job==null?null:job.original().getFirst();
            double rootDistance=root==null?-1:body.distanceToSqr(Vec3.atBottomCenterOf(new BlockPos(root.x(),root.y(),root.z())));
            Path expected=work==null?null:(Path)value(work,"path");
            var next=work==null?job==null?null:job.next():(TimberState.Cell)value(work,"cell");
            if(work!=null)axe=(UUID)value(work,"tool");
            var binding=new LinkedHashMap<String,Object>();
            binding.put("current_job",job==null?"":job.id().toString());binding.put("work_job",work==null?"":value(work,"job").toString());
            binding.put("tool",axe==null?"":axe.toString());binding.put("cell",next==null?List.of():List.of(next.x(),next.y(),next.z()));
            binding.put("root",root==null?List.of():List.of(root.x(),root.y(),root.z()));
            binding.put("job_country",job==null?-1:job.country());binding.put("residence",citizen==null?-1:citizen.residence());
            var lot=axe==null?null:state.lot(axe);
            var held=work==null||tags==null?null:(CommerceState.Lot)ownedAxe.invoke(null,body,state,profile);
            boolean exactTool=work!=null&&held!=null&&held.id.equals(value(work,"tool"))
                    &&ItemStack.matches((ItemStack)value(work,"original"),body.getMainHandItem());
            BlockPos target=next==null?null:new BlockPos(next.x(),next.y(),next.z());
            boolean cached=target!=null&&level.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4)!=null;
            boolean safe=authority&&cached&&safeCellWithoutMutation(level,target);
            int outputs=(int)state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(profile.hunterId))
                    &&ItemStack.parseOptional(server.registryAccess(),l.stack).is(Items.OAK_LOG)).count();
            long retryAt=((Map<?,?>)retry.get(null)).get(body) instanceof Long number?number:-1;
            Path actual=body.getNavigation().getPath();
            return new Snapshot(body.tickCount,level.getGameTime(),work,expected,actual,path(expected),path(actual),body.getNavigation().isDone(),
                    body.isAlive()&&!body.isRemoved()&&level.getEntity(body.getUUID())==body
                            &&body.getUUID().equals(profile.presenceEntityId)&&data.getHunterProfile(profile.hunterId)==profile
                            &&tags!=null&&HunterPresenceManager.profileFor(data,body)==profile,!body.isNoAi(),
                    body.getTarget()==null?"":body.getTarget().getUUID().toString(),
                    authority&&passiveEligibility(level,tags,services,countries,rawDamage,rawDamageStamp),
                    rawDamage==null?"":rawDamage.toString(),rawDamageStamp,authority,
                    job!=null&&citizen!=null&&job.country()==citizen.residence(),rootDistance,Map.copyOf(binding),exactTool,
                    work!=null&&job!=null&&job.id().equals(value(work,"job"))&&next.equals(job.next()),safe,
                    cached&&level.getBlockState(target).equals(Blocks.OAK_LOG.defaultBlockState()),
                    job!=null&&next!=null&&(Boolean)capacity.invoke(null,state,job,next),
                    safe&&reachWithoutLoading(level,target),work==null?-1:(Long)value(work,"deadline"),
                    work==null?-1:(Long)value(work,"strikeAt"),retryAt,job==null?0:job.remaining().size(),outputs,
                    lot==null?-1:ItemStack.parseOptional(server.registryAccess(),lot.stack).getDamageValue(),profile.marketGold,
                    idle.isRunning(),body.goalSelector.getAvailableGoals().stream()
                            .anyMatch(goal->goal.getPriority()==2&&goal.getGoal() instanceof HunterTacticalCombatGoal&&goal.isRunning()),
                    body.goalSelector.getAvailableGoals().stream()
                            .anyMatch(goal->goal.getPriority()<7&&goal.isRunning()&&goal.getFlags().contains(Goal.Flag.MOVE)),
                    forceTrigger.getBoolean(idle.getGoal()),body.position(),body.getMainHandItem().toString(),
                    body.goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning)
                            .map(goal->goal.getPriority()+":"+goal.getGoal().getClass().getName()+goal.getGoal().getFlags()).toList());
        }
        /** Sufficient projection of the pinned eligible() predicate. In
         * particular, reading a damage source never calls its clearing getter.
         * The extra empty-power-state condition avoids invoking lease getters. */
        private boolean passiveEligibility(ServerLevel level,CompoundTag tags,SocietyServicesState services,
                                           CountrySavedData countries,Object rawDamage,long rawDamageStamp)throws Exception{
            if(tags==null||services==null||countries==null||!countries.healthy()
                    ||level!=level.getServer().overworld()||!level.getServer().isSameThread()
                    ||!body.isAlive()||body.isRemoved()||body.isNoAi()||body.getTarget()!=null||!body.onGround()
                    ||body.isPassenger()||body.isOnFire()||body.isInWater()
                    ||rawDamage!=null&&level.getGameTime()-rawDamageStamp<=40
                    ||!HunterPresenceManager.isSocietyCombatant(body)||!tags.getString("huntersgates_summoner").isEmpty()
                    ||TournamentService.protectedEntity(body)||TournamentSuppression.limited(body))return false;
            Object powers=((Map<?,?>)powerStates.get(null)).get(body);
            if(powers!=null&&(!(powers instanceof List<?> list)||!list.isEmpty())
                    ||((Map<?,?>)powerControls.get(null)).containsKey(body))return false;
            if(profile.canonical||profile.hunterId==null||data.getHunterProfile(profile.hunterId)!=profile
                    ||HunterPresenceManager.profileFor(data,body)!=profile||!body.getUUID().equals(profile.presenceEntityId)
                    ||level.getEntity(body.getUUID())!=body||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested
                    ||profile.injuryDaysRemaining>0||!profile.isOperationallyIdle()||profile.hasIndependentWorldActivity()
                    ||profile.hasActivePublicContractReservation(level.getGameTime())
                    ||state.contracts().stream().anyMatch(c->c.kind==CommerceState.ContractKind.SECURITY
                    &&c.status==CommerceState.ContractStatus.ACTIVE&&profile.hunterId.equals(c.specialist)))return false;
            var person=services.life().person(profile.hunterId);var citizen=countries.state().citizen(profile.hunterId);
            if(person==null||!person.active()||person.dead()||person.career()!=LifeState.Career.MATERIAL_COLLECTOR
                    ||citizen==null||person.country()!=citizen.residence()
                    ||countries.state().countryAt(body.getX(),body.getZ())!=citizen.residence())return false;
            var journey=services.cityLife().hunterJourney(profile.hunterId);
            return journey==null||journey.terminal();
        }
        private boolean safeCellWithoutMutation(ServerLevel level,BlockPos target)throws Exception{
            for(int x=(target.getX()-1)>>4;x<=(target.getX()+1)>>4;x++)
                for(int z=(target.getZ()-1)>>4;z<=(target.getZ()+1)>>4;z++)
                    if(level.getChunkSource().getChunkNow(x,z)==null)return false;
            var chunk=level.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4);
            var entity=chunk.getBlockEntities().get(target);
            if(chunk.getBlockEntityNbt(target)!=null||entity!=null&&entity.isRemoved()
                    ||entity==null&&chunk.getBlockState(target).hasBlockEntity())return false;
            return (Boolean)safeCell.invoke(null,level,target);
        }
        private boolean reachWithoutLoading(ServerLevel level,BlockPos target)throws Exception{
            var eye=body.getEyePosition();if(eye.distanceToSqr(Vec3.atCenterOf(target))>3.5*3.5)return false;
            var from=BlockPos.containing(eye);
            for(int x=Math.min(from.getX(),target.getX())>>4;x<=Math.max(from.getX(),target.getX())>>4;x++)
                for(int z=Math.min(from.getZ(),target.getZ())>>4;z<=Math.max(from.getZ(),target.getZ())>>4;z++)
                    if(level.getChunkSource().getChunkNow(x,z)==null)return false;
            return (Boolean)inReach.invoke(null,body,target);
        }
        private void observerFailure(Throwable failure){
            if(error==null){error=failure.toString();log("observer_error",before,last);}
        }
        private void log(String phase,Snapshot before,Snapshot after){
            if(sequence>=128){if(error==null)error="Bounded timber movement evidence limit reached";return;}
            var row=new LinkedHashMap<String,Object>();row.put("sequence",++sequence);
            row.put("diagnostic_only",true);row.put("baseline",BASELINE);
            row.put("mode",combat?"native_combat":"native_idle_stroll");row.put("phase",phase);
            row.put("body",body==null?"":body.getUUID().toString());row.put("profile",profile==null?"":profile.hunterId.toString());
            row.put("threat",threat==null?"":threat.getUUID().toString());
            row.put("before",before==null?null:before.values());row.put("after",after==null?null:after.values());
            com.mojang.logging.LogUtils.getLogger().info("HG_TIMBER_MOVEMENT_OBSERVATION {}",JSON.toJson(row));
        }
    }
    private static Field field(Class<?> type,String name)throws Exception{
        var field=type.getDeclaredField(name);field.setAccessible(true);return field;
    }
    private static Method method(String name,Class<?>... types)throws Exception{
        var method=TimberService.class.getDeclaredMethod(name,types);method.setAccessible(true);return method;
    }
    private static Object value(Object record,String name)throws Exception{
        var method=record.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(record);
    }
    private static String identity(Object object){return object==null?"":Integer.toHexString(System.identityHashCode(object));}
    private static Map<String,Object> path(Path path){
        if(path==null)return Map.of();
        var target=path.getTarget();
        return Map.of("identity",identity(path),"reachable",path.canReach(),"done",path.isDone(),
                "nodes",path.getNodeCount(),"next_node",path.getNextNodeIndex(),"target",List.of(target.getX(),target.getY(),target.getZ()));
    }
}
