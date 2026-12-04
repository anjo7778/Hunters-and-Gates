package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.history.AwakeningHistorySource;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.EraInstitutionAvailability;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.generation.EraFoundingPolicy;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.huntersandgates.society.generation.SocietyGenerationSettings;
import com.huntersandgates.society.generation.SocietyGenerationStorage;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.life.PlayerAcademyService;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.ranker.RankerCareerManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Controlled policy fixtures installed as the real native SavedData owner for
 * each synchronous test and restored before returning. Actions use production
 * registration, staffing, native clear accounting, wallets and item custody.
 * This is not a fresh-world generation or combat-playthrough claim.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class EraInstitutionNativeGameTests {
    private static final String BATCH = "huntersgates_era_institutions";
    private EraInstitutionNativeGameTests() {}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void civicWaitsForBoundedLifeEnrollmentAcrossNativeSave(GameTestHelper helper) throws Exception {
        try (var f = new Fixture(helper, SocietyGenerationPlan.Era.VETERAN)) {
            var instructor = f.pendingHunter("Pending qualified instructor",1);
            var second = f.pendingHunter("Pending regional hunter",2);
            var third = f.pendingHunter("Pending last regional hunter",3);
            var ids = List.of(instructor.hunterId,second.hunterId,third.hunterId);
            helper.assertTrue(f.services.life().beginCycle(f.cycle,ids),"The actual Life owner retains its unfinished enrollment pass");
            helper.assertTrue(CivicService.advance(f.server,f.data,f.services.civic(),f.cycle,64)==0
                    && instructor.hunterId.equals(f.services.civic().nextPending())
                    && f.services.civic().completedCycle()<f.cycle,
                    "Civic cannot consume a native identity before its queued Life enrollment exists");
            helper.assertTrue(f.services.civic().registration(instructor.hunterId)!=null
                    && f.services.life().person(instructor.hunterId)==null
                    && f.services.civic().offices().stream().allMatch(o->o.staff().isEmpty()),
                    "Real registration remains visible while missing biographies cannot fabricate office staff");

            var load=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);load.setAccessible(true);
            var restored=(HunterSocietySavedData)load.invoke(null,f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            f.server.overworld().getDataStorage().set("hunter_society",restored);
            var services=SocietyServices.state(f.server);
            helper.assertTrue(SocietyServices.nativeData(f.server)==restored
                    && instructor.hunterId.equals(services.civic().nextPending())
                    && instructor.hunterId.equals(services.life().nextWork()),
                    "The original native serializer restores both paused owner cursors without advancing a day");
            helper.assertTrue(CivicService.advance(f.server,restored,services.civic(),f.cycle,64)==0,
                    "Reload cannot consume the still-unenrolled identity");
            LifeService.advance(f.server,restored,services.life(),f.cycle,1);
            helper.assertTrue(services.life().person(instructor.hunterId)!=null
                    && services.life().person(second.hunterId)==null,
                    "The bounded production Life adapter enrolls only its first real native person");
            helper.assertTrue(LifeService.changeCareer(f.server,instructor.hunterId,LifeState.Career.INSTRUCTOR),
                    "The controlled qualified worker chooses an actual instructor career through its owner");
            helper.assertTrue(CivicService.advance(f.server,restored,services.civic(),f.cycle,64)==1
                    && second.hunterId.equals(services.civic().nextPending())
                    && services.civic().offices().stream().anyMatch(o->o.country()==0
                            &&o.department()==CivicState.Department.TRAINING&&o.staff().contains(instructor.hunterId)),
                    "Civic staffs the genuinely enrolled qualified instructor and pauses at the next missing biography");
            for(int pass=0;pass<3&&services.life().nextWork()!=null;pass++) {
                LifeService.advance(f.server,restored,services.life(),f.cycle,1);
                CivicService.advance(f.server,restored,services.civic(),f.cycle,64);
            }
            helper.assertTrue(services.life().nextWork()==null&&services.civic().nextPending()==null
                    &&services.civic().completedCycle()==f.cycle&&restored.getSimulationCycle()==f.cycle,
                    "Both actual owner passes finish on the same native day with bounded retries");
            helper.assertTrue(restored.allHunterProfiles().stream().allMatch(p->p.trainingSessions==0&&p.raids==0&&p.wins==0&&p.xp==0),
                    "Enrollment and real staffing do not grant native training, raid credit or experience");
            var history=((ChronicleCarrier)(Object)restored).hg$getChronicleSnapshot().chronicle();history.drain(32);
            helper.assertTrue(history.hasMilestone(f.region(0),WorldChronicle.Kind.ASSOCIATION_STAFFED_OBSERVED)
                    &&!history.hasMilestone(f.region(0),WorldChronicle.Kind.HUNTER_RAID_CLEAR),
                    "Only the observed actual staff receipt is committed; no field success is invented");
            int recorded=history.archivedCount();
            CivicService.advance(f.server,restored,services.civic(),f.cycle,64);history.drain(32);
            helper.assertTrue(history.archivedCount()==recorded,"An already completed pass cannot replay its staffing evidence");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void exhaustedLifePassDoesNotBlockUntrackedNativeRegistration(GameTestHelper helper) {
        try (var f = new Fixture(helper, SocietyGenerationPlan.Era.VETERAN)) {
            helper.assertTrue(f.services.life().beginCycle(f.cycle,List.of()),"A completed Life snapshot has no pending identities");
            var late=f.pendingHunter("Native identity outside completed Life snapshot",4);
            helper.assertTrue(CivicService.advance(f.server,f.data,f.services.civic(),f.cycle,64)==1
                    &&f.services.civic().nextPending()==null&&f.services.civic().completedCycle()==f.cycle
                    &&f.services.civic().registration(late.hunterId)!=null&&f.services.life().person(late.hunterId)==null,
                    "An exhausted Life queue cannot permanently block native registration outside its tracked snapshot");
            helper.assertTrue(f.services.civic().offices().stream().allMatch(o->o.staff().isEmpty()),
                    "Untracked native registration cannot create a biography, profession or office assignment");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void detachedCivicStateCannotWaitOnAnotherServicesOwnersLifeQueue(GameTestHelper helper) {
        try (var f = new Fixture(helper, SocietyGenerationPlan.Era.VETERAN)) {
            var nativePerson=f.pendingHunter("Pending native person for owner isolation",5);
            f.services.life().beginCycle(f.cycle,List.of(nativePerson.hunterId));
            var detached=new CivicState();
            helper.assertTrue(CivicService.advance(f.server,f.data,detached,f.cycle,64)==1
                    &&detached.completedCycle()==f.cycle&&detached.registration(nativePerson.hunterId)!=null,
                    "A detached civic observer must not borrow another service state's pending Life queue");
            helper.assertTrue(nativePerson.hunterId.equals(f.services.life().nextWork())
                    &&f.services.civic().completedCycle()<f.cycle&&f.services.civic().registration(nativePerson.hunterId)==null,
                    "The actual owning service cursors and registrations remain unchanged");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void firstEraProvisionalRegistrationRecoversMissedWitnessWithoutFabricatingHistory(GameTestHelper helper) {
        try (var f = new Fixture(helper, SocietyGenerationPlan.Era.FIRST_AWAKENING);
             var hunter = TestHunters.awakened(helper)) {
            f.place(hunter);
            var gate = net.solocraft.init.SololevelingModEntities.PORTAL.get().create(helper.getLevel());
            gate.setPos(hunter.player.position());
            try {
                helper.assertTrue(!CivicService.authorizePlayerGate(hunter.player,gate).allowed(), "Existing country law requires registration");
                var receipt = CivicService.registerPlayer(hunter.player);
                helper.assertTrue(receipt.startsWith("Provisional")
                        && f.services.civic().registration(hunter.player.getUUID()).status() == CivicState.LicenseStatus.ACTIVE,
                        "Actual native awakening and assessed rank support a provisional identity without institutional maturity");
                helper.assertTrue(CivicService.authorizePlayerGate(hunter.player,gate).allowed(),
                        "Provisional registration adds no era cap to otherwise native-eligible Gate routes");
                helper.assertTrue(!AwakeningHistorySource.hasWitness(f.history,hunter.player.getUUID())
                        && f.history.archivedCount() == 0 && f.history.pendingCount() == 0,
                        "A missed awakening observer does not create a counterfeit historical transition");
                helper.assertTrue(!EraInstitutionAvailability.forCountry(f.server,0).academy()
                        && !PlayerAcademyService.view(hunter.player,f.services).canEnroll(),
                        "Provisional entry does not prematurely enable formal academy study");
                f.services.civic().observe(hunter.player.getUUID(),true,"HG_Test",0,"E",CivicState.LicenseStatus.SUSPENDED,f.cycle);
                CivicService.registerPlayer(hunter.player);
                helper.assertTrue(!CivicService.authorizePlayerGate(hunter.player,gate).allowed(),
                        "The recovery credential cannot bypass a real existing suspension");
            } finally { gate.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void realStaffingAndNativeClearAccountingEnableAcademyWithoutFreeTraining(GameTestHelper helper) {
        try (var f = new Fixture(helper, SocietyGenerationPlan.Era.FIRST_AWAKENING);
             var hunter = TestHunters.awakened(helper)) {
            f.place(hunter); CivicService.registerPlayer(hunter.player);
            var teacher = f.hunter("Qualified regional instructor",30,100);
            helper.assertTrue(LifeService.changeCareer(f.server,teacher.hunterId,LifeState.Career.INSTRUCTOR), "The actual career owner admits the qualified instructor");
            // An existing service row is deliberately insufficient without the regional source evidence.
            f.services.life().registerInstructor(teacher.hunterId);
            var pupil = f.hunter("Untrained local student",1,100);
            helper.assertTrue(!LifeService.requestMentor(f.server,pupil.hunterId,teacher.hunterId)
                    && !LifeService.hasAvailablePlayerInstructor(f.server,0), "All academy admission paths enforce the regional availability guard");
            f.services.civic().beginCycle(f.cycle,List.of(teacher.hunterId));
            CivicService.advance(f.server,f.data,f.services.civic(),f.cycle,4);
            f.history.drain(32);
            helper.assertTrue(f.history.hasMilestone(f.region(0),WorldChronicle.Kind.ASSOCIATION_STAFFED_OBSERVED)
                    && !EraInstitutionAvailability.forCountry(f.server,0).academy(), "Actual qualified staffing alone does not claim field experience");
            RankerCareerManager.recordGateClear(hunter.player,UUID.randomUUID(),1,false,true);
            f.history.drain(32);
            helper.assertTrue(f.history.hasMilestone(f.region(0),WorldChronicle.Kind.HUNTER_RAID_CLEAR)
                    && EraInstitutionAvailability.forCountry(f.server,0).academy()
                    && !EraInstitutionAvailability.forCountry(f.server,1).academy(), "The native counter transaction develops only its actual region");
            helper.assertTrue(LifeService.hasAvailablePlayerInstructor(f.server,0)
                    && PlayerAcademyService.view(hunter.player,f.services).canEnroll(), "The real local instructor becomes available through the ordinary academy UI/service");
            long total = teacher.marketGold + pupil.marketGold;
            helper.assertTrue(LifeService.requestMentor(f.server,pupil.hunterId,teacher.hunterId)
                    && LifeService.trainAtAcademy(f.server,pupil.hunterId), "The unlocked service performs one actual paid native lesson");
            helper.assertTrue(pupil.trainingSessions == 1 && teacher.marketGold + pupil.marketGold == total
                    && teacher.marketGold > 100, "Actual native training and tuition remain authoritative; no free training or currency is granted");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void onlyFundedHunterTradeDevelopsAdvancedServicesAndSurvivesNativeSave(GameTestHelper helper) throws Exception {
        try (var f = new Fixture(helper, SocietyGenerationPlan.Era.DEVELOPING);
             var seller = TestHunters.awakened(helper); var buyer = TestHunters.awakened(helper)) {
            f.place(seller); f.place(buyer);
            CivicService.registerPlayer(seller.player); CivicService.registerPlayer(buyer.player);
            buyer.state().golds=10000;
            ItemStack advanced=f.item("huntersgates:adamantite_longbow_tension_core");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,advanced.copy());
            helper.assertTrue(!CommerceService.openFixedPrice(seller.player,f.data,f.services.commerce(),20,2).ok()
                    && ItemStack.matches(advanced,seller.player.getMainHandItem()), "Unavailable advanced trade fails before removing the original item");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.COAL));
            var ordinary=CommerceService.openFixedPrice(seller.player,f.data,f.services.commerce(),10,2);
            helper.assertTrue(ordinary.ok()&&CommerceService.buyFixedPrice(buyer.player,f.data,f.services.commerce(),ordinary.id(),10).ok(), "Ordinary funded local trade remains usable");
            f.history.drain(32);
            helper.assertTrue(!EraInstitutionAvailability.forCountry(f.server,0).advancedServices(), "A civilian supply sale does not manufacture Hunter industry evidence");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,f.item("huntersgates:argentite_shortbow_tension_core"));
            var hunterLot=CommerceService.openFixedPrice(seller.player,f.data,f.services.commerce(),20,2);
            helper.assertTrue(hunterLot.ok()&&!EraInstitutionAvailability.forCountry(f.server,0).advancedServices(), "A listing or quote is not a completed sale");
            helper.assertTrue(CommerceService.buyFixedPrice(buyer.player,f.data,f.services.commerce(),hunterLot.id(),20).ok(), "The real reviewed basic Hunter item changes hands for native funds");
            f.history.drain(32);
            helper.assertTrue(EraInstitutionAvailability.forCountry(f.server,0).advancedServices()
                    &&!EraInstitutionAvailability.forCountry(f.server,1).advancedServices(), "Only the actual source region develops advanced Hunter services");
            int count=f.history.archivedCount();
            helper.assertTrue(!CommerceService.buyFixedPrice(buyer.player,f.data,f.services.commerce(),hunterLot.id(),20).ok(), "A sold lot cannot replay its transaction");
            f.history.drain(32);helper.assertTrue(f.history.archivedCount()==count,"Rejected replay cannot duplicate milestone evidence");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,advanced.copy());
            helper.assertTrue(CommerceService.openFixedPrice(seller.player,f.data,f.services.commerce(),20,2).ok(), "The existing advanced transaction becomes available through the same owner after actual industry evidence");
            var load=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);load.setAccessible(true);
            var restored=(HunterSocietySavedData)load.invoke(null,f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            var savedPolicy=((SocietyGenerationCarrier)(Object)restored).hg$getGenerationSnapshot().settings().eraPolicy();
            var savedHistory=((ChronicleCarrier)(Object)restored).hg$getChronicleSnapshot().chronicle();
            helper.assertTrue(EraInstitutionAvailability.project(savedPolicy,savedHistory,0).advancedServices()
                    &&savedHistory.archivedCount()==count, "The one actual native save retains both frozen policy and exact committed milestone receipts");
        }
        helper.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        private static final String NATIVE_DATA_KEY = "hunter_society";
        final GameTestHelper helper; final MinecraftServer server; final HunterSocietySavedData data,priorData;
        final SocietyServicesState services;
        final WorldChronicle history;
        final CountrySavedData priorCountries; final Map<MinecraftServer,CountrySavedData> countryCache;
        final CountryState countries; final long cycle; final boolean priorDirty;
        final List<SocietyHunterProfile> profiles=new ArrayList<>();
        final List<UUID> players=new ArrayList<>();
        private boolean installed,closed;

        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper,SocietyGenerationPlan.Era era) {
            this.helper=helper;server=helper.getLevel().getServer();priorData=SocietyServices.nativeData(server);priorDirty=priorData.isDirty();
            priorCountries=CountryServer.data(server);
            try {var field=CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);countryCache=(Map<MinecraftServer,CountrySavedData>)field.get(null);}
            catch(ReflectiveOperationException failure){throw new AssertionError("Pinned country fixture seam changed",failure);}
            // A production generation snapshot is deliberately immutable. Use a
            // fresh native owner instead of rewriting the shared test world's
            // founding state or relaxing that production guard.
            data=new HunterSocietySavedData();cycle=Math.max(0,data.getSimulationCycle());
            countries=new CountryState(88442,new CountryConfig(2,4096,1));
            var plan=new SocietyGenerationPlan(SocietyGenerationPlan.VERSION,SocietyGenerationPlan.Mode.ORIGINAL,992L,era,SocietyGenerationPlan.Population.SMALL);
            var settings=new SocietyGenerationSettings(plan,true,true,true,SocietyGenerationSettings.EventIntensity.NORMAL,false,EraFoundingPolicy.forEra(era));
            ((SocietyGenerationCarrier)(Object)data).hg$restoreGenerationSnapshot(SocietyGenerationStorage.Snapshot.configured(settings));
            history=WorldChronicle.newWorld(countries.seed(),cycle,WorldChronicle.Era.valueOf(era.name()),List.of(region(0),region(1)));
            ((ChronicleCarrier)(Object)data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
            services=new SocietyServicesState();((SocietyServicesCarrier)(Object)data).hg$setServices(services);
            services.life().settings(false,true);
            services.civic().configure(0,0,new CivicState.Law(0,true,true,CivicState.PublicUse.ALLOWED,true,true));
            try {
                installed=true;
                countryCache.put(server,new CountrySavedData(countries));
                server.overworld().getDataStorage().set(NATIVE_DATA_KEY,data);
                helper.assertTrue(SocietyServices.nativeData(server)==data,
                        "Production access must resolve the scoped real native SavedData owner");
                SocietyServices.state(server);
            } catch(Throwable failure) {close();throw failure;}
        }
        UUID region(int country){return CivicChronicleSource.countryRegion(countries.seed(),country);}
        void place(TestHunters hunter){
            hunter.state().HunterRank=hunter.state().prevRank=hunter.state().rankingnum=1;hunter.state().ranking=net.solocraft.util.HunterEvaluationRules.rankName(1);
            var city=countries.country(0).cities().getFirst();hunter.player.setPos(city.x()+.5,80,city.z()+.5);
            countries.enroll(hunter.player.getUUID(),true,"",city.x(),city.z(),true,null,cycle);players.add(hunter.player.getUUID());
        }
        SocietyHunterProfile hunter(String name,int level,long gold){
            var profile=new SocietyHunterProfile(UUID.randomUUID(),null,name,"E","Fighter");profile.markIndependent();profile.level=level;
            profile.awakeningPower=100;profile.powerCeiling=500;profile.marketGold=gold;profile.combatFatigue=0;
            profile.discipline=80;profile.reliability=80;profile.morality=80;profile.operationalState=HunterOperationalState.IDLE;
            HunterProgressionRules.recalculatePower(profile);data.putHunterProfile(profile);profiles.add(profile);
            var city=countries.country(0).cities().getFirst();countries.enroll(profile.hunterId,false,"",city.x(),city.z(),true,null,cycle);
            services.civic().observe(profile.hunterId,false,name,0,"E",CivicState.LicenseStatus.ACTIVE,cycle);
            services.life().enroll(profile.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Learn",false,25,false,cycle,0,0);
            services.life().observe(profile.hunterId,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);return profile;
        }
        SocietyHunterProfile pendingHunter(String name,long slot){
            var profile=new SocietyHunterProfile(new UUID(992,slot),null,name,"E","Fighter");
            profile.markIndependent();profile.level=30;profile.awakeningPower=100;profile.powerCeiling=500;
            profile.discipline=80;profile.reliability=80;profile.morality=80;profile.combatFatigue=0;
            profile.operationalState=HunterOperationalState.IDLE;HunterProgressionRules.recalculatePower(profile);
            data.putHunterProfile(profile);profiles.add(profile);
            var city=countries.country(0).cities().getFirst();
            countries.enroll(profile.hunterId,false,"",city.x(),city.z(),true,null,cycle);
            return profile;
        }
        ItemStack item(String id){var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));helper.assertTrue(item!=Items.AIR,"Reviewed registered item must exist: "+id);return new ItemStack(item);}
        @Override public void close(){
            if(closed)return;closed=true;
            if(!installed)return;
            try {
                for(var profile:profiles)data.allHunterProfiles().remove(profile);
                data.allPlayerProfiles().removeIf(p->players.contains(p.playerId));
            } finally {
                try {server.overworld().getDataStorage().set(NATIVE_DATA_KEY,priorData);}
                finally {countryCache.put(server,priorCountries);priorData.setDirty(priorDirty);}
            }
        }
    }
}
