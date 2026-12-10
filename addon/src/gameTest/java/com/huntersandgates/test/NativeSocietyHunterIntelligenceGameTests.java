package com.huntersandgates.test;

import com.huntersandgates.country.*;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.hunter.*;
import com.huntersandgates.monster.intelligence.model.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.life.*;
import com.nexshey.huntersociety.data.*;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.*;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Optional Society integration: actual transformed identity, native observations, return and paid lesson owners. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyHunterIntelligenceGameTests {
    private static final String BATCH="hunter_intelligence_native";
    private NativeSocietyHunterIntelligenceGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void hunterKnowledgeNativeProfilePersistenceAndReplacement(GameTestHelper helper){
        var data=HunterSocietySavedData.get(helper.getLevel().getServer().overworld());
        var profile=new SocietyHunterProfile(UUID.randomUUID(),null,"Knowledge codec fixture","E","Fighter");
        profile.level=1;profile.potential=50;profile.awakeningPower=100;profile.powerCeiling=500;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        try{
            var knowledge=NativeHunterKnowledgeStorage.getOrCreate(profile);
            helper.assertTrue(knowledge!=null,"The transformed native profile owns the knowledge attachment");
            UUID event=UUID.randomUUID();var fact=new Observation(event,UUID.randomUUID(),profile.hunterId,"fixture:observed",Observation.Sense.VISUAL,
                    Observation.Outcome.SEEN,0,new Observation.Point(0,64,0),.8);
            helper.assertTrue(knowledge.observe(fact,null,0,IntelligenceSettings.defaults()),"A real-shaped observation is held on this native identity");
            CompoundTag saved=profile.save();var restored=SocietyHunterProfile.load(saved);
            helper.assertTrue(Arrays.equals(knowledge.encode(),NativeHunterKnowledgeStorage.find(restored).encode()),
                    "Native save/load preserves the original bounded knowledge bytes");
            helper.assertTrue(restored.rank.equals(profile.rank)&&restored.power==profile.power&&restored.xp==profile.xp,
                    "Initialized native rank/power/XP survive independently: "+profile.rank+"/"+profile.power+"/"+profile.xp
                            +" -> "+restored.rank+"/"+restored.power+"/"+restored.xp);
            var replacement=new SocietyHunterProfile(profile.hunterId,null,profile.name,profile.rank,profile.hunterClass);data.putHunterProfile(replacement);
            helper.assertTrue(Arrays.equals(knowledge.encode(),NativeHunterKnowledgeStorage.find(replacement).encode()),
                    "Native same-identity replacement cannot reroll or erase learned facts");
            byte[] invalid=saved.getByteArray(NativeHunterKnowledgeStorage.KEY);invalid[7]=99;saved.putByteArray(NativeHunterKnowledgeStorage.KEY,invalid);
            var quarantined=SocietyHunterProfile.load(saved);
            helper.assertTrue(NativeHunterKnowledgeStorage.find(quarantined)==null&&NativeHunterKnowledgeStorage.getOrCreate(quarantined)==null
                    &&Arrays.equals(quarantined.save().getByteArray(NativeHunterKnowledgeStorage.KEY),invalid),
                    "Unknown knowledge schema is retained exactly and cannot be overwritten by new learning");
        }finally{var current=data.getHunterProfile(profile.hunterId);if(current!=null)data.allHunterProfiles().remove(current);data.setDirty();}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void hunterKnowledgeSharedCueHonorsActualWallAndDamage(GameTestHelper helper){
        try(var fixture=new Fixture(helper)){
            var p=fixture.hunter("Native monster observer",10,100);var body=fixture.body(p);var enemy=fixture.enemy();
            helper.assertTrue(NativeHunterIntelligence.canObserve(body,enemy),"Visible native hostile is within actual Hunter senses");
            fixture.wall(true);
            MonsterIntelligenceRuntime.observeAttack(enemy,enemy,"fixture:occluded",new Vec3(0,0,-1),8,.5,10);
            helper.assertTrue(NativeHunterKnowledgeStorage.find(p)==null,"An actual wall prevents the shared public cue from becoming Hunter knowledge");
            fixture.wall(false);
            MonsterIntelligenceRuntime.observeAttack(enemy,enemy,"fixture:visible",new Vec3(0,0,-1),8,.5,10);
            var knowledge=NativeHunterKnowledgeStorage.find(p);long tick=fixture.server.overworld().getGameTime();
            helper.assertTrue(knowledge!=null&&knowledge.facts(tick,fixture.config).size()==1
                    &&knowledge.facts(tick,fixture.config).getFirst().observation().sourceId().equals(p.hunterId),
                    "The same committed runtime cue records this actual Hunter's original witness identity once");
            MonsterIntelligenceRuntime.observeAttack(enemy,enemy,"fixture:visible",new Vec3(0,0,-1),8,.5,10);
            helper.assertTrue(knowledge.facts(tick,fixture.config).size()==1,"Repeated callback cannot create another exposure");
            float health=body.getHealth();helper.assertTrue(body.hurt(helper.getLevel().damageSources().generic(),1)&&body.getHealth()<health,
                    "The existing native damage owner applies the actual nonfatal hit");
            helper.assertTrue(knowledge.facts(tick,fixture.config).stream().anyMatch(f->f.observation().sense()==Observation.Sense.DAMAGE
                    &&f.observation().outcome()==Observation.Outcome.HIT),"A real post-damage event adds factual outcome evidence");
            helper.assertTrue(knowledge.reports(tick,fixture.config).isEmpty(),"Field observations stay private before survivor or academy debrief");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void hunterKnowledgeWaitsForNativeOutcomeAndActualReturn(GameTestHelper helper){
        try(var fixture=new Fixture(helper)){
            var p=fixture.hunter("Returning monster witness",20,100);var body=fixture.body(p);var enemy=fixture.enemy();
            UUID operation=UUID.randomUUID();long tick=fixture.server.overworld().getGameTime();
            p.independentActivityGroupId=operation;p.independentActivityGateId=UUID.randomUUID();p.independentActivityStartedTick=tick;
            p.independentActivityDueTick=tick+240;p.operationalState=HunterOperationalState.RAIDING;
            MonsterIntelligenceRuntime.observeAttack(enemy,enemy,"fixture:mission",new Vec3(0,0,-1),8,.5,10);
            var knowledge=NativeHunterKnowledgeStorage.find(p);
            helper.assertTrue(knowledge!=null&&knowledge.pendingOperation().filter(operation::equals).isPresent(),"The observed fact binds to the exact existing native operation");
            HunterLifeSimulation.recordRaidProfiles(List.of(p.hunterId),fixture.data,1,true,new Random(90),false);
            NativeHunterIntelligence.returned(fixture.server,fixture.data,p);
            helper.assertTrue(p.raids==1&&knowledge.reports(tick,fixture.config).isEmpty(),"The actual native raid outcome cannot deliver a report before its operation releases the survivor");
            p.clearIndependentWorldActivity();p.presenceGroupId=null;p.releaseToIdleIfNotInjured();body.setTarget(null);
            long xp=p.xp,power=p.power,raids=p.raids;
            NativeHunterIntelligence.returned(fixture.server,fixture.data,p);
            helper.assertTrue(knowledge.reports(tick,fixture.config).size()==1&&knowledge.reports(tick,fixture.config).getFirst().operation().equals(operation),
                    "The same returned native survivor gives one provenance-bearing debrief");
            NativeHunterIntelligence.returned(fixture.server,fixture.data,p);
            helper.assertTrue(knowledge.reports(tick,fixture.config).size()==1&&p.xp==xp&&p.power==power&&p.raids==raids,
                    "Duplicate return cannot grant another outcome, reward, stat or report");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void hunterKnowledgeAcademyTransfersOnlyAfterPaidNativeLesson(GameTestHelper helper){
        try(var fixture=new Fixture(helper)){
            var teacher=fixture.hunter("Field instructor",40,10);var pupil=fixture.hunter("Field student",1,500);
            var body=fixture.body(teacher);var enemy=fixture.enemy();long tick=fixture.server.overworld().getGameTime();
            MonsterIntelligenceRuntime.observeAttack(enemy,enemy,"fixture:lesson",new Vec3(0,0,-1),8,.5,10);
            var source=NativeHunterKnowledgeStorage.find(teacher);helper.assertTrue(source!=null,"Instructor actually witnessed the native source");
            var witnessed=source.facts(tick,fixture.config).getFirst().observation();body.setTarget(null);
            helper.assertTrue(LifeService.changeCareer(fixture.server,teacher.hunterId,LifeState.Career.INSTRUCTOR)
                    &&LifeService.requestMentor(fixture.server,pupil.hunterId,teacher.hunterId),"Existing native academy authorizes this compatible local mentorship");
            NativeHunterIntelligence.completedLesson(fixture.server,fixture.data,teacher,pupil,fixture.cycle);
            helper.assertTrue(NativeHunterKnowledgeStorage.find(pupil)==null,"An uncommitted lesson callback cannot give free knowledge");
            helper.assertTrue(LifeService.trainAtAcademy(fixture.server,pupil.hunterId),"A real paid native academy lesson completes");
            var recipient=NativeHunterKnowledgeStorage.find(pupil);
            helper.assertTrue(recipient!=null&&recipient.facts(tick,fixture.config).size()==1&&pupil.marketGold==455&&teacher.marketGold==55
                    &&pupil.trainingSessions==1,"Existing tuition, progression and field teaching commit through the same actual lesson");
            var taught=recipient.facts(tick,fixture.config).getFirst();
            helper.assertTrue(taught.observation().sourceId().equals(teacher.hunterId)&&taught.observation().eventId().equals(witnessed.eventId())
                    &&taught.observation().observedTick()==witnessed.observedTick()&&taught.observation().confidence()<witnessed.confidence()
                    &&taught.origin()==HunterKnowledge.Origin.ACADEMY&&recipient.directObservations()==0,
                    "Teaching retains original witness/time/event, uncertainty and the student's lack of firsthand experience");
            var before=pupil.save();helper.assertTrue(!LifeService.trainAtAcademy(fixture.server,pupil.hunterId)&&before.equals(pupil.save()),
                    "The same native lesson cannot charge or teach repeatedly");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void hunterKnowledgeRequiresExactRegisteredPhysicalIdentity(GameTestHelper helper){
        try(var fixture=new Fixture(helper)){
            var p=fixture.hunter("Registered knowledge owner",10,100);var body=fixture.body(p);
            helper.assertTrue(NativeHunterIntelligence.observedIdentity(body).equals(p.hunterId),"The current registered body resolves to its persistent native identity");
            var duplicate=(HunterEntity)SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(duplicate!=null,"A duplicate fixture body exists");duplicate.setPos(body.position().add(1,0,0));duplicate.setNoAi(true);duplicate.setNoGravity(true);
            HunterPresenceManager.syncIdentity(p,duplicate,fixture.server.overworld().getGameTime());
            helper.getLevel().addFreshEntity(duplicate);fixture.entities.add(duplicate);
            helper.assertTrue(NativeHunterIntelligence.observedIdentity(duplicate).equals(duplicate.getUUID()),
                    "A matching profile tag cannot impersonate the registered body or inherit its private knowledge");
            p.presenceEntityId=null;
            helper.assertTrue(NativeHunterIntelligence.observedIdentity(body).equals(body.getUUID()),"An unregistered tag cannot claim an absent character's identity");
            p.presenceEntityId=body.getUUID();p.presenceAnchored=false;
            helper.assertTrue(NativeHunterIntelligence.observedIdentity(body).equals(body.getUUID()),"Released ownership does not authenticate a stale body");
            p.presenceAnchored=true;
            helper.assertTrue(NativeHunterIntelligence.observedIdentity(body).equals(p.hunterId),"Restoring exact native ownership restores the same durable identity");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=260)
    public static void hunterKnowledgeActualHarmChangesNativeWithdrawalIntent(GameTestHelper helper){
        var fixture=new Fixture(helper);cleanup(helper,fixture::close);
        var p=fixture.hunter("Cautious field veteran",10,100);var body=fixture.body(p);var enemy=fixture.enemy();
        var observer=TestHunters.unawakened(helper);cleanup(helper,observer::close);
        observer.player.setPos(body.getX()+8,body.getY(),body.getZ());helper.getLevel().addNewPlayer(observer.player);
        HunterReputationManager.ensureNpcDossier(p);
        helper.assertTrue(p.societyDossierAssigned,"The original native owner initializes the dossier before controlled withdrawal traits are assigned");
        p.combatPersonality="TACTICAL";p.combatStrategy="COUNTER_ATTACK";p.discipline=80;p.bravery=40;p.aggression=50;
        long configuredTick=fixture.server.overworld().getGameTime();
        String configuredDisposition=withdrawalDisposition(p);
        body.setTarget(enemy);body.setHealth(body.getMaxHealth()*.30F);
        HunterCombatMovementManager.begin(body);HunterCombatMovementManager.tick(body);
        helper.assertTrue(!"RETREAT".equals(body.getPersistentData().getString(HunterCombatMovementManager.TAG_INTENT)),
                "Without learned harmful evidence the solitary native fighter keeps its ordinary movement policy");
        body.setTarget(null);body.getNavigation().stop();
        int[] attempts={0},accepted={0};long[] next={fixture.server.overworld().getGameTime()+1};
        helper.startSequence().thenWaitUntil(()->{
            long tick=fixture.server.overworld().getGameTime();
            if(accepted[0]<2&&attempts[0]<8&&tick>=next[0]){
                attempts[0]++;next[0]=tick+22;float before=body.getHealth();
                if(body.hurt(helper.getLevel().damageSources().mobAttack(enemy),.25F)&&body.getHealth()<before)accepted[0]++;
                body.setTarget(null);body.getNavigation().stop();
            }
            helper.assertTrue(accepted[0]==2,"Two real nonfatal outcomes arrive within eight attempts with native defense windows left intact: accepted="+accepted[0]+", attempts="+attempts[0]);
        }).thenExecute(()->{
            var known=NativeHunterKnowledgeStorage.find(p);long tick=fixture.server.overworld().getGameTime();
            helper.assertTrue(known!=null&&known.risk(NativeHunterIntelligence.observedIdentity(enemy),tick,fixture.config).harmful()==2,
                    "Two actual accepted outcomes establish this exact opponent's private danger");
            helper.assertTrue(p.societyDossierAssigned&&"TACTICAL".equals(p.combatPersonality)&&"COUNTER_ATTACK".equals(p.combatStrategy)
                    &&p.discipline==80&&p.bravery==40&&p.aggression==50,
                    "The initialized native dossier retains the controlled traits through actual damage and ticking: "+withdrawalDisposition(p));
            body.setTarget(enemy);float health=body.getHealth(),enemyHealth=enemy.getHealth();long xp=p.xp,power=p.power;
            String beforeDecision=withdrawalObservation(fixture,p,body,enemy);
            HunterCombatMovementManager.begin(body);HunterCombatMovementManager.tick(body);
            String afterDecision=withdrawalObservation(fixture,p,body,enemy);
            com.mojang.logging.LogUtils.getLogger().info("HG_HUNTER_WITHDRAWAL configuredTick={} configured={} before={} after={}",
                    configuredTick,configuredDisposition,beforeDecision,afterDecision);
            helper.assertTrue("RETREAT".equals(body.getPersistentData().getString(HunterCombatMovementManager.TAG_INTENT))
                    &&body.getHealth()==health&&enemy.getHealth()==enemyHealth&&p.xp==xp&&p.power==power,
                    "Verified danger changes the actual native movement intent without manufacturing escape, healing, damage, rewards or power"
                            +"; configuredTick="+configuredTick+"; configured="+configuredDisposition
                            +"; before="+beforeDecision+"; after="+afterDecision);
            fixture.wall(true);helper.assertTrue(!NativeHunterIntelligence.shouldWithdraw(body,p),"The learned private input cannot identify an occluded current opponent");fixture.wall(false);
            var cognition=MonsterIntelligenceRuntime.data(fixture.server.overworld());cognition.enabled(false);
            helper.assertTrue(!NativeHunterIntelligence.shouldWithdraw(body,p),"Disabling cognition restores native movement decisions while retaining the notes");cognition.enabled(true);
            helper.succeed();
        });
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=260)
    public static void hunterKnowledgeControlledTraitsSurviveActualNativeDossierScan(GameTestHelper helper){
        var server=helper.getLevel().getServer();var data=HunterSocietySavedData.get(server.overworld());
        var initialized=new SocietyHunterProfile(UUID.randomUUID(),null,"Initialized withdrawal dossier","E","Fighter");
        var uninitialized=new SocietyHunterProfile(UUID.randomUUID(),null,"Uninitialized withdrawal dossier control","E","Fighter");
        var expected=new SocietyHunterProfile(uninitialized.hunterId,null,uninitialized.name,uninitialized.rank,uninitialized.hunterClass);
        helper.assertTrue(data.getHunterProfile(initialized.hunterId)==null&&data.getHunterProfile(uninitialized.hunterId)==null,
                "Both temporary native identities are new");
        cleanup(helper,()->{
            for(var profile:List.of(initialized,uninitialized)){
                var current=data.getHunterProfile(profile.hunterId);
                if(current!=null)data.allHunterProfiles().remove(current);
            }
            data.setDirty();
        });
        helper.assertTrue(HunterReputationManager.ensureNpcDossier(initialized)&&initialized.societyDossierAssigned,
                "The original owner initializes the controlled profile before customization");
        for(var profile:List.of(initialized,uninitialized,expected)){
            profile.combatPersonality="TACTICAL";profile.combatStrategy="COUNTER_ATTACK";
            profile.discipline=80;profile.bravery=40;profile.aggression=50;
        }
        helper.assertTrue(!uninitialized.societyDossierAssigned&&HunterReputationManager.ensureNpcDossier(expected),
                "The registered control stays uninitialized; only its detached same-identity reference receives the original owner's expected values");
        String controlledDisposition=withdrawalDisposition(initialized);
        long[] startedTick={Long.MIN_VALUE},scanBefore={Long.MIN_VALUE};
        helper.startSequence().thenWaitUntil(()->{
            long scan=nativeDossierScanTick();
            helper.assertTrue(scan!=Long.MIN_VALUE&&scan<=server.overworld().getGameTime(),
                    "The actual periodic reputation owner starts naturally before either fixture identity is registered");
        }).thenExecute(()->{
            data.putHunterProfile(initialized);data.putHunterProfile(uninitialized);
            startedTick[0]=server.overworld().getGameTime();scanBefore[0]=nativeDossierScanTick();
            helper.assertTrue(!uninitialized.societyDossierAssigned,"The control remains uninitialized at actual registration");
        }).thenWaitUntil(()->{
            long tick=server.overworld().getGameTime();
            helper.assertTrue(tick-startedTick[0]>=200,"Two hundred actual native game ticks elapse without changing either clock");
            long scan=nativeDossierScanTick();
            helper.assertTrue(scan>startedTick[0]&&scan-scanBefore[0]>=200&&scan<=tick,
                    "The original periodic owner completes a real later scan: before="+scanBefore[0]+", after="+scan+", tick="+tick);
        }).thenExecute(()->{
            helper.assertTrue(data.getHunterProfile(initialized.hunterId)==initialized&&data.getHunterProfile(uninitialized.hunterId)==uninitialized,
                    "The real scan retains both registered profile identities");
            helper.assertTrue(controlledDisposition.equals(withdrawalDisposition(initialized)),
                    "Original owner initialization protects the controlled traits across a real periodic scan: "+withdrawalDisposition(initialized));
            helper.assertTrue(uninitialized.societyDossierAssigned&&uninitialized.discipline==expected.discipline
                    &&uninitialized.bravery==expected.bravery&&uninitialized.aggression==expected.aggression,
                    "The uninitialized control receives its original UUID-derived native traits: actual="+withdrawalDisposition(uninitialized)
                            +", expected="+withdrawalDisposition(expected));
            com.mojang.logging.LogUtils.getLogger().info("HG_HUNTER_DOSSIER_SCAN startedTick={} scanBefore={} tick={} scanAfter={} initialized={} control={}",
                    startedTick[0],scanBefore[0],server.overworld().getGameTime(),nativeDossierScanTick(),withdrawalDisposition(initialized),withdrawalDisposition(uninitialized));
            helper.succeed();
        });
    }

    /** Observes the original owner's cadence; never invokes its tick method or changes either clock. */
    private static long nativeDossierScanTick(){
        try{var field=HunterReputationManager.class.getDeclaredField("lastCheckTick");field.setAccessible(true);return field.getLong(null);}
        catch(ReflectiveOperationException invalid){throw new AssertionError("Cannot observe the original native dossier scan",invalid);}
    }

    private static String withdrawalObservation(Fixture fixture,SocietyHunterProfile profile,HunterEntity body,Mob enemy){
        var tag=body.getPersistentData();long tick=fixture.server.overworld().getGameTime();
        var known=NativeHunterKnowledgeStorage.find(profile);
        return "tick="+tick+",intent="+tag.getString(HunterCombatMovementManager.TAG_INTENT)
                +",intentUntil="+tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL)
                +",nextThink="+tag.getLong(HunterCombatMovementManager.TAG_NEXT_THINK)
                +",hurtTime="+body.hurtTime+",health="+body.getHealth()+"/"+body.getMaxHealth()
                +",enemyHealth="+enemy.getHealth()+",xp="+profile.xp+",power="+profile.power
                +",target="+(body.getTarget()==enemy)+",visible="+NativeHunterIntelligence.canObserve(body,enemy)
                +",withdraw="+NativeHunterIntelligence.shouldWithdraw(body,profile)
                +",risk="+(known==null?"absent":known.risk(NativeHunterIntelligence.observedIdentity(enemy),tick,fixture.config))
                +",registered="+(fixture.data.getHunterProfile(profile.hunterId)==profile)
                +",bodyOwner="+(HunterPresenceManager.profileFor(fixture.data,body)==profile)
                +",anchored="+profile.presenceAnchored+",canonical="+profile.canonical
                +",disposition={"+withdrawalDisposition(profile)+"}"
                +",head="+body.getYHeadRot()+",yaw="+body.getYRot()+",distance="+body.distanceTo(enemy)
                +",nativeLock="+com.nexshey.huntersociety.combat.CanonicalRulerVesselAI.isMovementLocked(body);
    }

    /** Read-only bounded evidence; never initializes the native dossier or rewrites its traits. */
    private static String withdrawalDisposition(SocietyHunterProfile profile){
        return "hunter="+profile.hunterId+",dossierAssigned="+profile.societyDossierAssigned
                +",personality="+boundedDisposition(profile.combatPersonality)
                +",strategy="+boundedDisposition(profile.combatStrategy)
                +",discipline="+profile.discipline+",bravery="+profile.bravery+",aggression="+profile.aggression;
    }

    private static String boundedDisposition(String value){
        String text=String.valueOf(value);return text.substring(0,Math.min(48,text.length()));
    }

    private static void cleanup(GameTestHelper helper,Runnable task){
        helper.testInfo.addListener(new GameTestListener(){
            private boolean closed;
            private void close(){if(!closed){closed=true;task.run();}}
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close();}
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;final MinecraftServer server;final HunterSocietySavedData data;
        final SocietyServicesCarrier carrier;final SocietyServicesState previous;final Tag quarantine;
        final CountrySavedData previousCountries;final Map<MinecraftServer,CountrySavedData> countries;
        final List<SocietyHunterProfile> profiles=new ArrayList<>();final List<Entity> entities=new ArrayList<>();
        final LifeState life;final long cycle;final IntelligenceSettings config=IntelligenceSettings.defaults();
        final IntelligenceSettings previousConfig;final boolean previousEnabled;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper){
            this.helper=helper;server=helper.getLevel().getServer();data=HunterSocietySavedData.get(server.overworld());
            NpcGuildBootstrap.ensureNpcGuildsNow(server);for(int i=0;i<366&&!data.isWorldAgeInitialized();i++)HunterSocietySimulation.tick(server);
            helper.assertTrue(NpcGuildBootstrap.isComplete(server)&&data.isWorldAgeInitialized(),"Native Hunter society initialized");
            carrier=(SocietyServicesCarrier)(Object)data;previous=carrier.hg$getServices();quarantine=carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);
            life=SocietyServices.state(server).life();life.settings(false,true);cycle=Math.max(0,data.getSimulationCycle());
            previousCountries=CountryServer.data(server);
            try{var field=CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);countries=(Map<MinecraftServer,CountrySavedData>)field.get(null);}
            catch(ReflectiveOperationException invalid){throw new AssertionError(invalid);}
            countries.put(server,new CountrySavedData(new CountryState(server.overworld().getSeed(),CountryConfig.defaults())));
            var cognition=MonsterIntelligenceRuntime.data(server.overworld());previousConfig=cognition.settings();previousEnabled=cognition.enabled();
            cognition.settings(config);cognition.enabled(true);
        }
        SocietyHunterProfile hunter(String name,int level,long gold){
            var p=new SocietyHunterProfile(UUID.randomUUID(),null,name,"E","Fighter");p.level=level;p.potential=50;p.awakeningPower=100;p.powerCeiling=500;
            p.marketGold=gold;p.combatFatigue=0;p.markIndependent();HunterProgressionRules.recalculatePower(p);data.putHunterProfile(p);profiles.add(p);
            life.enroll(p.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Learn",false,24,true,cycle,p.trainingSessions,p.raids);
            life.observe(p.hunterId,cycle,p.trainingSessions,p.raids,true,false,0,LifeState.Routine.AVAILABLE);
            var state=CountryServer.data(server).state();var capital=state.country(0).cities().getFirst();
            state.enroll(p.hunterId,false,p.country,capital.x(),capital.z(),true,null,cycle);return p;
        }
        HunterEntity body(SocietyHunterProfile p){
            var hunter=(HunterEntity)SololevelingModEntities.HUNTER.get().create(helper.getLevel());helper.assertTrue(hunter!=null,"Native Hunter entity exists");
            hunter.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3,2,1))));hunter.setNoGravity(true);hunter.setNoAi(true);
            hunter.setYRot(0);hunter.setYHeadRot(0);hunter.setXRot(0);hunter.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(32);
            HunterPresenceManager.syncIdentity(p,hunter,server.overworld().getGameTime());
            helper.assertTrue(helper.getLevel().addFreshEntity(hunter),"Actual managed Hunter enters the world");
            p.presenceEntityId=hunter.getUUID();p.presenceAnchored=true;entities.add(hunter);return hunter;
        }
        Mob enemy(){
            var enemy=EntityType.HUSK.create(helper.getLevel());helper.assertTrue(enemy!=null,"Actual hostile exists");
            enemy.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3,2,6))));enemy.setNoAi(true);enemy.setNoGravity(true);
            helper.assertTrue(helper.getLevel().addFreshEntity(enemy),"Actual hostile enters the world");entities.add(enemy);return enemy;
        }
        void wall(boolean present){for(int x=1;x<=5;x++)for(int y=1;y<=5;y++)helper.setBlock(new BlockPos(x,y,3),present?Blocks.STONE:Blocks.AIR);}
        @Override public void close(){
            for(var entity:entities)entity.discard();for(var profile:profiles){var current=data.getHunterProfile(profile.hunterId);if(current!=null)data.allHunterProfiles().remove(current);}
            countries.put(server,previousCountries);carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);
            var cognition=MonsterIntelligenceRuntime.data(server.overworld());cognition.settings(previousConfig);cognition.enabled(previousEnabled);data.setDirty();
        }
    }
}
