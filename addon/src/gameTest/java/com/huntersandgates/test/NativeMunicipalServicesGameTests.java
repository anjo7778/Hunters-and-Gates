package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Declared original native endpoint components, not full generated network,
 * inter-building cable/pipe, fuel production or process-restart acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMunicipalServicesGameTests {
    @GameTest(template="empty",batch="huntersgates_municipal_services_policy",timeoutTicks=240)
    public static void freshMunicipalServicesConnectOtherPrimaryFacilitiesAndKeepExactLegacyPlans(GameTestHelper h)throws Exception{
        try(var owner=new NativeSocietyCityLifeGameTests.Fixture(h,false)){
            long seed=223;var countries=new CountryState(seed,new CountryConfig(2,1024,0,1_300_000,1_300_000));
            var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
            var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
            var old=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true,true,true).withMunicipalDistricts();
            var current=old.withMunicipalServices();
            h.assertTrue(current.repairSuppliers().size()>=2&&current.powerFacilities().size()>old.powerFacilities().size(),"The explicit fresh policy enrolls actual additional facilities in each complete city");
            h.assertTrue(current.withMunicipalServices().fingerprint().equals(current.fingerprint()),"Capability selection is idempotent");
            for(var f:old.facilities()){
                var next=current.facility(f.id()).orElseThrow();
                h.assertTrue(f.footprint().equals(next.footprint())&&f.rooms().equals(next.rooms())&&f.site().equals(next.site())
                        &&f.groundY()==next.groundY()&&f.facing()==next.facing(),"Every original reservation, room and access identity is retained");
                if(next.municipalServices()){
                    h.assertTrue(!MunicipalPowerFixtures.cells(next).isEmpty()&&!MunicipalWaterFixtures.cells(next).isEmpty(),"Every enrolled endpoint has real authored power and water cells");
                    var occupied=new HashSet<BlockPos>();
                    for(var cell:MunicipalPowerFixtures.cells(next)){
                        h.assertTrue(occupied.add(cell.position()),"Power hardware cells are distinct");
                        h.assertTrue(MunicipalPowerFixtures.intact(ModernFacilityTemplates.block(next,cell.position().getX(),cell.position().getY(),cell.position().getZ()),cell.block()),"The original native writer actually authors its electrical cell");
                    }
                    for(var cell:MunicipalWaterFixtures.cells(next)){
                        h.assertTrue(occupied.add(cell.position()),"Water equipment never overlaps a power module");
                        h.assertTrue(ModernFacilityTemplates.block(next,cell.position().getX(),cell.position().getY(),cell.position().getZ()).is(cell.block()),"The native writer actually authors its water cell");
                    }
                }
            }
            h.assertTrue(current.withSavedTemplatePolicies(old).fingerprint().equals(old.fingerprint()),"Existing v10 policies restore exactly without a services retrofit");
            var saved=InfrastructureSavedData.create(current);var bytes=saved.save(new CompoundTag(),owner.level.registryAccess());
            var loaded=InfrastructureSavedData.load(bytes,owner.level.registryAccess());
            h.assertTrue(loaded.healthy()&&bytes.equals(loaded.save(new CompoundTag(),owner.level.registryAccess())),"The actual original infrastructure owner round-trips the explicit policies exactly");
        }
        h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_services_clinic",timeoutTicks=800)
    public static void nativeMunicipalClinicHoldsTreatmentBeforePaymentDuringItsActualLocalPowerOrWaterLoss(GameTestHelper h)throws Exception{
        try(var owner=new NativeSocietyCityLifeGameTests.Fixture(h,false);var patient=TestHunters.unawakened(h)){
            var level=owner.level;var state=owner.state;var facilities=new ArrayList<InfrastructurePlan.Facility>();
            var kinds=List.of(FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,FacilityKind.SHOP,
                    FacilityKind.WORKSHOP,FacilityKind.APARTMENT,FacilityKind.HOUSE,FacilityKind.HOSPITAL,FacilityKind.SCHOOL,FacilityKind.TRAINING_CENTER);
            for(int country=0;country<2;country++)for(int i=0;i<kinds.size();i++){
                var kind=kinds.get(i);int x=1_700_000+i*128,z=1_700_000+country*256;
                var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
                facilities.add(new InfrastructurePlan.Facility("f/"+country+"/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(country,0),kind,box,80,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,box,80)));
            }
            var make=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);make.setAccessible(true);
            var plan=((InfrastructurePlan)make.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of())).withMunicipalServices();
            var checkpoint=InfrastructureSavedData.create(plan);owner.active.put(level,checkpoint);state.bind(plan.fingerprint());
            var init=CityLifeState.class.getDeclaredMethod("initializeDistricts",InfrastructurePlan.class);init.setAccessible(true);
            h.assertTrue(Boolean.TRUE.equals(init.invoke(state,plan)),"Only the exact active saved service policy initializes its original districts");
            for(var f:plan.facilities()){
                for(int x=f.footprint().minX()>>4;x<=f.footprint().maxX()>>4;x++)for(int z=f.footprint().minZ()>>4;z<=f.footprint().maxZ()>>4;z++){level.getChunk(x,z);checkpoint.markComplete(x,z);}
                if(f.municipalDevelopmentLot())continue;
                state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
                for(var cell:MunicipalPowerFixtures.cells(f))author(level,f,cell.position());
                for(var cell:MunicipalWaterFixtures.cells(f))author(level,f,cell.position());
                if(f.municipalRepairSupplier()||f.municipalMaterialRepairPilot())author(level,f,MunicipalRepairSupply.locker(f));
                author(level,f,f.terminal());
            }
            var clinic=plan.facility("f/0/0/hospital/0").orElseThrow();var government=plan.facility("f/0/0/government/0").orElseThrow();
            patient.state().golds=1000;patient.player.setPos(Vec3.atCenterOf(clinic.terminal()));patient.player.setHealth(10);
            h.assertTrue(MunicipalPowerService.reading(level.getServer(),clinic.id()).available()&&MunicipalWaterService.reading(level.getServer(),clinic.id()).available(),"The actual additional clinic receives observed finite capacity");
            long wallet=PlayerGuildFunds.balance(patient.player),total=state.totalGold();float health=patient.player.getHealth();
            var water=MunicipalWaterFixtures.cells(clinic).getFirst();level.setBlock(water.position(),Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(!CityLifeService.medicalCare(patient.player,clinic.id()).ok()&&patient.player.getHealth()==health
                    &&PlayerGuildFunds.balance(patient.player)==wallet&&state.totalGold()==total,"A real broken clinic valve denies treatment before health, daily recovery or money can settle");
            author(level,clinic,water.position());
            for(var cell:MunicipalPowerFixtures.cells(government))if(cell.block()==Blocks.REDSTONE_BLOCK)level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(!CityLifeService.medicalCare(patient.player,clinic.id()).ok()&&patient.player.getHealth()==health&&PlayerGuildFunds.balance(patient.player)==wallet&&state.totalGold()==total,"Actual local source loss still denies treatment after its water connection is restored");
            h.assertTrue(MunicipalPowerService.reading(level.getServer(),"f/1/0/hospital/0").available(),"A foreign intact city's clinic keeps its separate capacity");
            for(var cell:MunicipalPowerFixtures.cells(government))if(cell.block()==Blocks.REDSTONE_BLOCK)author(level,government,cell.position());
            h.assertTrue(CityLifeService.medicalCare(patient.player,clinic.id()).ok()&&patient.player.getHealth()>health
                    &&PlayerGuildFunds.balance(patient.player)==wallet-CityMedicalResponse.FARE&&state.totalGold()==total+CityMedicalResponse.FARE,"Restored original native hardware admits exactly one real funded medical treatment");
            h.assertTrue(!CityLifeService.medicalCare(patient.player,clinic.id()).ok(),"The original daily treatment guard remains authoritative");
            // Ordinary civilian materialization requires a genuinely logged-in
            // nearby observer; an unjoined test player cannot retain its body.
            patient.observeNativePresences();
            patient.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            civilianCare(h,owner,patient.player,plan,clinic,government);
            var bytes=owner.data.save(new CompoundTag(),level.registryAccess());var decoded=NativeSocietyCityLifeGameTests.load(bytes,level.registryAccess());
            h.assertTrue(((SocietyServicesCarrier)(Object)decoded).hg$getQuarantinedServices()==null
                    &&bytes.get("huntersgates_society_services").equals(decoded.save(new CompoundTag(),level.registryAccess()).get("huntersgates_society_services")),"The complete original native owner keeps expanded observations and actual settlement exactly");
        }
        h.succeed();
    }
    private static void civilianCare(GameTestHelper h,NativeSocietyCityLifeGameTests.Fixture owner,
            net.minecraft.server.level.ServerPlayer sponsor,InfrastructurePlan plan,
            InfrastructurePlan.Facility clinic,InfrastructurePlan.Facility government)throws Exception{
        var level=owner.level;var state=owner.state;long cycle=CityLifeService.cycle(level.getServer());
        var person=state.civilians().stream().filter(c->c.country()==clinic.countryId()).findFirst().orElseThrow();
        state.density(4);
        field(person,"location",clinic.id());field(person,"destination","");field(person,"trip",null);
        field(person,"routine",CityLifeState.Routine.RECOVERING);field(person,"health",8);field(person,"recoveryUntil",cycle);
        field(person,"lastRoutineSlot",com.huntersandgates.integration.WorldClockDomains.routines(level.getGameTime(),level.getDayTime()).pollSlot());
        var pos=new BlockPos(clinic.footprint().minX()+6,clinic.groundY()+1,clinic.footprint().minZ()+6);
        for(int x=0;x<=4;x++)for(int y=0;y<=2;y++)level.setBlock(pos.offset(x,y,0),Blocks.AIR.defaultBlockState(),3);
        // Declared stationary account/health component; no native journey is claimed here.
        var body=net.minecraft.world.entity.EntityType.VILLAGER.create(level);
        body.setUUID(person.id());body.setNoAi(true);body.setNoGravity(true);
        body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
        body.setPos(Vec3.atBottomCenterOf(pos));body.setHealth(8);
        h.assertTrue(level.addFreshEntity(body),"The exact original civilian has one actual loaded patient body");
        sponsor.setPos(Vec3.atBottomCenterOf(pos.offset(3,0,0)));
        var process=CityLifeService.class.getDeclaredMethod("processPerson",net.minecraft.server.MinecraftServer.class,
                CityLifeState.class,CityLifeState.Civilian.class,long.class,long.class,InfrastructurePlan.class);process.setAccessible(true);
        var valve=MunicipalWaterFixtures.cells(clinic).getFirst();
        long gold=person.gold(),treasury=state.publicBalance(person.country()),cash=state.business(clinic.id()).cash(),total=state.totalGold();
        try{
            level.setBlock(valve.position(),Blocks.AIR.defaultBlockState(),3);
            process.invoke(null,level.getServer(),state,person,cycle,level.getGameTime(),plan);
            h.assertTrue(!body.isRemoved()&&level.getEntity(person.id())==body&&person.health()==8&&body.getHealth()==8&&person.gold()==gold&&state.publicBalance(person.country())==treasury
                    &&state.business(clinic.id()).cash()==cash&&state.totalGold()==total,"Ordinary civilian care cannot charge the patient or treasury or heal during a real clinic water loss");
            author(level,clinic,valve.position());
            process.invoke(null,level.getServer(),state,person,cycle,level.getGameTime(),plan);
            h.assertTrue(person.health()==12&&body.getHealth()==12&&person.gold()==gold-8&&state.publicBalance(person.country())==treasury
                    &&state.business(clinic.id()).cash()==cash+8&&state.totalGold()==total,"Restoration admits the original eight-gold patient transfer without creating city money: health="+person.health()+"/"+body.getHealth()
                    +", gold="+person.gold()+"/"+(gold-8)+", treasury="+state.publicBalance(person.country())+"/"+treasury+", clinic="+state.business(clinic.id()).cash()+"/"+(cash+8)
                    +", total="+state.totalGold()+"/"+total+", routine="+person.routine()+", power="+MunicipalPowerService.reading(level.getServer(),clinic.id())+", water="+MunicipalWaterService.reading(level.getServer(),clinic.id()));
            process.invoke(null,level.getServer(),state,person,cycle,level.getGameTime(),plan);
            h.assertTrue(person.health()==12&&person.gold()==gold-8,"The existing recovery deadline still prevents duplicate ordinary treatment");
            field(person,"routine",CityLifeState.Routine.SHELTERED);field(person,"recoveryUntil",cycle);
            var incident=state.reportIncident(UUID.randomUUID(),CityLifeState.IncidentKind.FIRE,person.country(),person.city(),"municipal-care-component",
                    new CityLifeState.Position(pos.getX(),pos.getY(),pos.getZ()),cycle);
            field(incident,"hospital",clinic.id());field(incident,"status",CityLifeState.IncidentStatus.RESPONDING);
            var affected=incident.getClass().getDeclaredField("affected");affected.setAccessible(true);
            @SuppressWarnings("unchecked") var ids=(Set<UUID>)affected.get(incident);ids.add(person.id());
            var prepare=CityLifeService.class.getDeclaredMethod("aidTarget",net.minecraft.server.level.ServerPlayer.class,
                    CityLifeState.class,CityLifeState.Incident.class,long.class);prepare.setAccessible(true);
            var target=prepare.invoke(null,sponsor,state,incident,cycle);
            h.assertTrue(target!=null,"The actual arrived civilian is eligible while both services are intact");
            var pay=CityLifeService.class.getDeclaredMethod("sponsorCivilianCare",net.minecraft.server.level.ServerPlayer.class,
                    CityLifeState.class,target.getClass(),long.class);pay.setAccessible(true);
            long wallet=PlayerGuildFunds.balance(sponsor);cash=state.business(clinic.id()).cash();total=state.totalGold();
            for(var cell:MunicipalPowerFixtures.cells(government))if(cell.block()==Blocks.REDSTONE_BLOCK)level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(prepare.invoke(null,sponsor,state,incident,cycle)==null&&!(boolean)pay.invoke(null,sponsor,state,target,cycle)
                    &&body.getHealth()==12&&person.health()==12&&PlayerGuildFunds.balance(sponsor)==wallet&&person.gold()==gold-8
                    &&state.publicBalance(person.country())==treasury&&state.business(clinic.id()).cash()==cash&&state.totalGold()==total,
                    "A stale sponsored target rechecks actual source loss before taking any wallet or changing patient health");
            for(var cell:MunicipalPowerFixtures.cells(government))if(cell.block()==Blocks.REDSTONE_BLOCK)author(level,government,cell.position());
            h.assertTrue((boolean)pay.invoke(null,sponsor,state,target,cycle)&&body.getHealth()==16&&person.health()==16
                    &&person.routine()==CityLifeState.Routine.SHELTERED&&PlayerGuildFunds.balance(sponsor)==wallet-8&&person.gold()==gold-8
                    &&state.publicBalance(person.country())==treasury&&state.business(clinic.id()).cash()==cash+8&&state.totalGold()==total+8,
                    "Restored sponsored care transfers exactly its native eight-gold fee and retains evacuation shelter ownership");
            h.assertTrue(!(boolean)pay.invoke(null,sponsor,state,target,cycle)&&PlayerGuildFunds.balance(sponsor)==wallet-8,"The original recovery guard also prevents a duplicate sponsor debit");
        }finally{body.discard();}
    }
    private static void field(Object target,String name,Object value)throws Exception{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
    private static void author(net.minecraft.server.level.ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos){
        var block=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
        if(block==null)throw new IllegalStateException("Missing declared native equipment "+f.id()+" "+pos);
        level.setBlock(pos,block,3);
    }
}
