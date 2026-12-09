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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Finite planner/native utility endpoint components. These do not qualify
 * ordinary district construction, commuter movement or process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMunicipalDistrictGameTests {
    @GameTest(template="empty",batch="huntersgates_municipal_district_policy",timeoutTicks=240)
    public static void freshMunicipalDistrictsEnrollCompleteCitiesAndRetainExactOldSavedPolicies(GameTestHelper h)throws Exception{
        try(var owner=new NativeSocietyCityLifeGameTests.Fixture(h,false)){
            long seed=223;var countries=new CountryState(seed,new CountryConfig(2,1024,0,1_300_000,1_300_000));
            var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
            var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
            var old=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true,true,true).withRegionalFreight();
            var current=old.withMunicipalDistricts();
            h.assertTrue(current.repairSuppliers().size()>=2&&current.powerFacilities().size()==5*current.repairSuppliers().size(),
                    "All complete separately reserved city groups are enrolled, rather than choosing one global pilot");
            for(var f:old.facilities()){
                var next=current.facility(f.id()).orElseThrow();
                h.assertTrue(f.footprint().equals(next.footprint())&&f.site().equals(next.site())&&f.rooms().equals(next.rooms())
                        &&f.groundY()==next.groundY()&&f.facing()==next.facing()&&f.kind()==next.kind(),
                        "District enrollment preserves every original reservation, grade, identity and room");
            }
            h.assertTrue(old.fingerprint().equals(current.withSavedTemplatePolicies(old).fingerprint()),
                    "Reopening restores exact prior policies instead of enrolling an existing world");
            var saved=InfrastructureSavedData.create(current);var bytes=saved.save(new CompoundTag(),owner.level.registryAccess());
            var loaded=InfrastructureSavedData.load(bytes,owner.level.registryAccess());
            h.assertTrue(loaded.healthy()&&bytes.equals(loaded.save(new CompoundTag(),owner.level.registryAccess())),
                    "The complete multiple-district plan round-trips its original native owner exactly");
            owner.active.put(owner.level,saved);owner.state.bind(current.fingerprint());initialize(owner.state,current);
            exactServices(h,owner);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_municipal_district_endpoints",timeoutTicks=600)
    public static void nativeMunicipalDistrictsKeepWaterFailureProcurementAndPublicAccountsLocal(GameTestHelper h)throws Exception{
        try(var owner=new NativeSocietyCityLifeGameTests.Fixture(h,false);var seller=TestHunters.unawakened(h)){
            var level=owner.level;var state=owner.state;var facilities=new ArrayList<InfrastructurePlan.Facility>();
            var kinds=List.of(FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,FacilityKind.SHOP,
                    FacilityKind.WORKSHOP,FacilityKind.APARTMENT,FacilityKind.HOUSE);
            for(int country=0;country<2;country++)for(int i=0;i<kinds.size();i++){
                var kind=kinds.get(i);int x=1_500_000+i*128,z=1_500_000+country*256;
                var footprint=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
                facilities.add(new InfrastructurePlan.Facility("f/"+country+"/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",
                        new SiteKey(country,0),kind,footprint,80,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,80)));
            }
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
            var plan=((InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of())).withMunicipalDistricts();
            var checkpoint=InfrastructureSavedData.create(plan);owner.active.put(level,checkpoint);state.bind(plan.fingerprint());initialize(state,plan);
            for(var f:plan.facilities()){
                for(int x=f.footprint().minX()>>4;x<=f.footprint().maxX()>>4;x++)for(int z=f.footprint().minZ()>>4;z<=f.footprint().maxZ()>>4;z++){
                    level.getChunk(x,z);checkpoint.markComplete(x,z);
                }
                if(f.municipalDevelopmentLot())continue;
                state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
                for(var cell:MunicipalPowerFixtures.cells(f))author(level,f,cell.position());
                for(var cell:MunicipalWaterFixtures.cells(f))author(level,f,cell.position());
                if(f.municipalMaterialRepairPilot()||f.municipalRepairSupplier())author(level,f,MunicipalRepairSupply.locker(f));
                if(f.municipalRepairSupplier()){
                    author(level,f,f.terminal());
                    h.assertTrue(level.getBlockEntity(MunicipalRepairSupply.locker(f)) instanceof BarrelBlockEntity,
                            "Each declared endpoint has its own actual original native stock container");
                }
            }
            var first=plan.facility("f/0/0/government/0").orElseThrow();
            h.assertTrue(MunicipalWaterService.reading(level.getServer(),"f/0/0/restaurant/0").available()
                    &&MunicipalWaterService.reading(level.getServer(),"f/1/0/restaurant/0").available(),"Both independent observed sources initially supply their original local consumers");
            for(var cell:MunicipalWaterFixtures.cells(first))if(cell.block()==Blocks.WATER_CAULDRON)
                level.setBlock(cell.position(),Blocks.CAULDRON.defaultBlockState(),3);
            var observe=MunicipalWaterMaintenance.class.getDeclaredMethod("observe",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,long.class);observe.setAccessible(true);
            observe.invoke(null,level,state,plan,CityLifeService.cycle(level.getServer()));
            h.assertTrue(!MunicipalWaterService.reading(level.getServer(),"f/0/0/restaurant/0").available()
                    &&MunicipalWaterService.reading(level.getServer(),"f/1/0/restaurant/0").available(),
                    "One city's actual drained cisterns cannot borrow capacity from another city's intact source or disconnect that city's customers");
            var pending=state.repairs().stream().filter(j->j.work()==CityLifeState.RepairWork.WATER_REFILL).toList();
            h.assertTrue(pending.size()==2&&pending.stream().allMatch(j->j.facility().equals(first.id())),"Only the actual failed local source acquires its two finite refill obligations");
            long zero=state.publicBalance(0),one=state.publicBalance(1),total=state.totalGold();
            seller.state().golds=1000;seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.WATER_BUCKET));
            var foreign=plan.repairSupplier(new SiteKey(1,0)).orElseThrow();seller.player.setPos(Vec3.atCenterOf(foreign.terminal()));
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,foreign.id()).available(),"Foreign district work cannot authorize a sale at an otherwise valid native supplier");
            var source=plan.repairSupplier(first.site()).orElseThrow();seller.player.setPos(Vec3.atCenterOf(source.terminal()));
            var quote=MunicipalSupplyIntake.quote(seller.player,source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:water_bucket")&&quote.count()==1&&quote.total()==13,
                    "The failed source's exact local workshop exposes its original funded finite intake quote");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().isEmpty()&&PlayerGuildFunds.balance(seller.player)==1013
                    &&state.publicBalance(0)==zero-13&&state.publicBalance(1)==one&&state.totalGold()==total-13,
                    "The actual original bucket and native wallet settle only against the failed city's existing public account");
            var stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
            h.assertTrue(stock.getItem(0).is(Items.WATER_BUCKET)&&!MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()).ok(),
                    "Exactly one original native bucket remains; a stale quote cannot duplicate stock or payment");
            exactServices(h,owner);
        }
        h.succeed();
    }
    private static void initialize(CityLifeState state,InfrastructurePlan plan)throws Exception{
        var init=CityLifeState.class.getDeclaredMethod("initializeDistricts",InfrastructurePlan.class);init.setAccessible(true);
        if(!Boolean.TRUE.equals(init.invoke(state,plan)))throw new IllegalStateException("Declared native district owner could not initialize");
    }
    private static void exactServices(GameTestHelper h,NativeSocietyCityLifeGameTests.Fixture owner)throws Exception{
        var saved=owner.data.save(new CompoundTag(),owner.level.registryAccess());
        var decoded=NativeSocietyCityLifeGameTests.load(saved,owner.level.registryAccess());
        h.assertTrue(((SocietyServicesCarrier)(Object)decoded).hg$getQuarantinedServices()==null
                &&saved.get("huntersgates_society_services").equals(decoded.save(new CompoundTag(),owner.level.registryAccess()).get("huntersgates_society_services")),
                "The original complete native service envelope retains all district work, observations, cargo references and accounts exactly");
    }
    private static void author(net.minecraft.server.level.ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos){
        var expected=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
        if(expected==null)throw new IllegalStateException("Missing original fixture cell "+f.id()+"/"+pos);
        level.setBlock(pos,expected,3);
    }
}
