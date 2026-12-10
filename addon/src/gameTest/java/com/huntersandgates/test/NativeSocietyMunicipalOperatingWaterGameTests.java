package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored native equipment and explicit test inputs. Real server ticks run
 * furnace fuel and the ten-second waterworks cadence; no clock is advanced.
 * Native codecs are exercised here, not a claimed process restart or NPC trip. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalOperatingWaterGameTests {
    @GameTest(template="empty",batch="huntersgates_operating_water",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1001)
    public static void finiteWaterSettlementFilteringAndSewageRespectNativeCustody(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }

    private static final class Work {
        final GameTestHelper h;
        final NativeSocietyMunicipalGenerationGameTests.OperatingFixture fixture;
        final ServerLevel level;
        final Method settle,advance,read,loaded;
        int phase;long nextWork;
        Work(GameTestHelper h)throws Exception{
            this.h=h;fixture=new NativeSocietyMunicipalGenerationGameTests.OperatingFixture(h);level=fixture.level;
            try{
                for(var f:fixture.plan.allWaterFacilities()){
                    for(var cell:MunicipalWaterFixtures.cells(f))fixture.author(f,cell.position());
                    for(var pos:MunicipalWaterFixtures.operatingPositions(f))fixture.author(f,pos);
                }
                settle=method(MunicipalWaterService.class,"settle",MinecraftServer.class,String.class,BooleanSupplier.class);
                advance=method(MunicipalWaterWorks.class,"advance",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class);
                read=method(MunicipalWaterService.class,"reading",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,String.class);
                loaded=method(MunicipalWaterWorks.class,"loaded",ServerLevel.class,InfrastructurePlan.Facility.class);
            }catch(Exception|Error failure){fixture.close();throw failure;}
        }
        void start(){NativeFixtureReadiness.run(h,"operating_municipal_water",
                ()->NativeFixtureReadiness.ready(level,fixture.chunks,81),1000,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},fixture::close,
                ()->"phase="+phase+"/clean="+clean()+"/waste="+waste()+"/next="+nextWork+"/now="+level.getGameTime());}
        void step()throws ReflectiveOperationException{
            if(phase==0){
                h.assertTrue(clean()==0&&waste()==0&&rain()==0&&media().isEmpty(),
                        "Authored operating equipment starts with no free water, wastewater, rain or filter stock");
                for(int bank=0;bank<3;bank++){
                    fixture.furnace(bank).setItem(0,new ItemStack(Items.COBBLESTONE,64));
                    fixture.furnace(bank).setItem(1,new ItemStack(Items.COAL));fixture.furnace(bank).setChanged();
                }
                phase=1;return;
            }
            if(phase==1){
                if(MunicipalGeneration.reading(level,fixture.source).activeMask()!=7)return;
                checks();
                fillClean(0);fillWaste(0);fillRain(0);
                contents(MunicipalWaterFixtures.collector(fixture.source,0),1);filter(1);
                next();phase=2;return;
            }
            if(level.getGameTime()<nextWork)return;
            h.assertTrue(MunicipalGeneration.reading(level,fixture.source).activeMask()==7,
                    "Ordinary native fuel remains the real pump input throughout treatment");
            advance.invoke(null,level,fixture.state,fixture.plan);
            if(phase==2){
                h.assertTrue(clean()==1&&rain()==0&&waste()==0&&media().isEmpty(),
                        "One actual collected rain level becomes one clean level and consumes exactly one charcoal");
                advance.invoke(null,level,fixture.state,fixture.plan);
                h.assertTrue(clean()==1&&rain()==0&&waste()==0&&media().isEmpty(),
                        "Repeated work observation in the same native tick cannot repeat a treatment settlement");
                fillClean(0);fillWaste(0);contents(MunicipalWaterFixtures.wastewater(fixture.source,0),1);filter(1);
                next();phase=3;return;
            }
            if(phase==3){
                h.assertTrue(clean()==1&&waste()==0&&rain()==0&&media().isEmpty(),
                        "Recycling transfers exactly one sewage level into free clean storage with one real charcoal filter");
                fillClean(0);contents(MunicipalWaterFixtures.collector(fixture.source,0),1);
                contents(MunicipalWaterFixtures.wastewater(fixture.source,0),1);
                next();phase=4;return;
            }
            if(phase==4){
                h.assertTrue(clean()==0&&rain()==1&&waste()==1&&media().isEmpty(),
                        "Exhausted filter media leaves every remaining rain and sewage level in native custody");
                fillClean(3);fillRain(0);filter(1);
                next();phase=5;return;
            }
            h.assertTrue(clean()==MunicipalWaterFixtures.OPERATING_CAPACITY&&waste()==0&&media().isEmpty(),
                    "Treatment with full clean storage consumes its filter and removes only the actual sewage level");
            fixture.close();h.succeed();
        }

        void checks()throws ReflectiveOperationException{
            var hospital=fixture.f(FacilityKind.HOSPITAL);var clinic=fixture.f(FacilityKind.CLINIC);
            h.assertTrue(!MunicipalWaterService.reading(level.getServer(),hospital.id()).available(),
                    "A real burning generator cannot manufacture initial water");
            fillClean(3);fillWaste(0);
            var calls=new AtomicInteger();
            h.assertTrue(settle(hospital.id(),()->{calls.incrementAndGet();return true;})&&calls.get()==1&&clean()==MunicipalWaterFixtures.OPERATING_CAPACITY-1&&waste()==1,
                    "One successful existing settlement consumes one clean level and retains exactly one sewage level");
            h.assertTrue(!settle(hospital.id(),()->false)&&clean()==MunicipalWaterFixtures.OPERATING_CAPACITY-1&&waste()==1,
                    "A declined payment or stock settlement returns both native vessels to their previous contents");
            h.assertTrue(settle("f/0/0/shop/0",()->true)&&clean()==MunicipalWaterFixtures.OPERATING_CAPACITY-1&&waste()==1,
                    "The independent unenrolled legacy city does not consume the operating city's water");
            fillWaste(3);int before=calls.get();
            h.assertTrue(MunicipalWaterService.reading(level.getServer(),hospital.id()).status()==MunicipalWaterService.Status.SEWER_FULL
                            &&!settle(hospital.id(),()->{calls.incrementAndGet();return true;})&&calls.get()==before&&clean()==MunicipalWaterFixtures.OPERATING_CAPACITY-1&&waste()==MunicipalWaterFixtures.OPERATING_CAPACITY,
                    "Full sewage tanks deny the existing settlement before it can charge or deliver service");
            contents(MunicipalWaterFixtures.wastewater(fixture.source,0),2);
            h.assertTrue(MunicipalWaterService.reading(level.getServer(),hospital.id()).available()
                            &&!MunicipalWaterService.reading(level.getServer(),clinic.id()).available(),
                    "A single remaining sewer level is allocated to the highest-priority admitted connection");
            h.assertTrue(settle(hospital.id(),()->{calls.incrementAndGet();return true;})
                            &&waste()==MunicipalWaterFixtures.OPERATING_CAPACITY,
                    "The last real sewer level can be reserved and committed without failing its own post-write check");
            fillClean(0);fillWaste(0);contents(MunicipalWaterFixtures.cistern(fixture.source,0),1);
            h.assertTrue(settle(hospital.id(),()->{calls.incrementAndGet();return true;})&&clean()==0&&waste()==1,
                    "The final actual clean level can settle once, leaving the plant dry");
            before=calls.get();
            h.assertTrue(!settle(hospital.id(),()->{calls.incrementAndGet();return true;})&&calls.get()==before,
                    "A second service cannot reuse the already consumed final clean level");
            fillClean(3);contents(MunicipalWaterFixtures.cistern(fixture.source,0),2);
            fillWaste(0);
            var pump=MunicipalWaterFixtures.pumpCells(fixture.source).getFirst().position();
            level.setBlock(pump,Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(!settle(hospital.id(),()->{calls.incrementAndGet();return true;})&&calls.get()==before,
                    "A broken physical pump denies service without executing its financial callback");
            fixture.author(fixture.source,pump);
            var owner=fixture.state.property(fixture.source.id()).owner();
            NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(fixture.state.property(fixture.source.id()),"owner",CityLifeState.Owner.player(UUID.randomUUID()));
            h.assertTrue(!settle(hospital.id(),()->{calls.incrementAndGet();return true;})&&calls.get()==before,
                    "A privately owned civic plant cannot continue providing a public water service");
            NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(fixture.state.property(fixture.source.id()),"owner",owner);
            var valve=MunicipalWaterFixtures.cells(hospital).getFirst().position();level.setBlock(valve,Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(MunicipalWaterService.reading(level.getServer(),hospital.id()).status()==MunicipalWaterService.Status.DISCONNECTED
                            &&!settle(hospital.id(),()->{calls.incrementAndGet();return true;})&&calls.get()==before,
                    "An intact source does not bypass a damaged consumer's actual water connection");
            fixture.author(hospital,valve);
            var reading=MunicipalWaterService.reading(level.getServer(),fixture.source.id());
            h.assertTrue(reading.available()&&reading.capacity()==MunicipalWaterFixtures.OPERATING_CAPACITY-1,"Source observation follows actual connected vessel contents");
            String encoded=CityLifeCodec.encode(fixture.state);
            h.assertTrue(CityLifeCodec.encode(CityLifeCodec.decode(encoded)).equals(encoded),"The existing Society state round trip keeps both independent utility observation maps");
            var nativeSave=fixture.original.data.save(new CompoundTag(),level.registryAccess());
            SocietyServicesCarrier nativeReload;
            try{nativeReload=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(nativeSave,level.registryAccess());}
            catch(Exception failure){throw new IllegalStateException("Native Society reload failed",failure);}
            h.assertTrue(nativeReload.hg$getServices().cityLife().municipalWaterObservation(fixture.source.id())==MunicipalWaterFixtures.OPERATING_CAPACITY-1,
                    "The actual native Society saved-data codec retains the observed finite source level");
            for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)for(var pos:List.of(
                    MunicipalWaterFixtures.cistern(fixture.source,i),MunicipalWaterFixtures.wastewater(fixture.source,i))){
                var original=level.getBlockState(pos);var tag=BlockState.CODEC.encodeStart(NbtOps.INSTANCE,original).getOrThrow();
                h.assertTrue(BlockState.CODEC.parse(NbtOps.INSTANCE,tag).getOrThrow().equals(original),
                        "Native block-state NBT retains each actual clean and sewage vessel level");
            }
            unloaded();
        }

        void unloaded()throws ReflectiveOperationException{
            var source=NativeSocietyMunicipalGenerationGameTests.OperatingFixture.facility(FacilityKind.GOVERNMENT,2,1_900_000,1_900_000,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
            var hospital=NativeSocietyMunicipalGenerationGameTests.OperatingFixture.facility(FacilityKind.HOSPITAL,2,1_900_064,1_900_000,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
            var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(source,hospital),List.of(),List.of());
            var state=new CityLifeState();state.bind(plan.fingerprint());
            for(var f:List.of(source,hospital))state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
            var pos=MunicipalWaterFixtures.cistern(source,0);
            h.assertTrue(!level.hasChunkAt(pos)&&!(Boolean)loaded.invoke(null,level,source)&&!level.hasChunkAt(pos),
                    "An unloaded operating plant cannot be inspected by loading its native blocks");
            // The separate plan is deliberately uncommissioned as well; the
            // ordinary service rejects it before any water or financial write.
            var result=(MunicipalWaterService.Reading)read.invoke(null,level,state,plan,hospital.id());
            h.assertTrue(!result.available()&&!level.hasChunkAt(pos),"An unready remote source cannot inherit another city's readiness or load its chunks");
        }
        boolean settle(String id,BooleanSupplier callback)throws ReflectiveOperationException{return (Boolean)settle.invoke(null,level.getServer(),id,callback);}
        void next(){nextWork=(Math.floorDiv(level.getGameTime(),200)+1)*200;}
        BarrelBlockEntity media(){return (BarrelBlockEntity)level.getBlockEntity(MunicipalWaterFixtures.filterStorage(fixture.source));}
        void filter(int amount){media().setItem(0,amount==0?ItemStack.EMPTY:new ItemStack(Items.CHARCOAL,amount));media().setChanged();}
        void contents(BlockPos pos,int amount){level.setBlock(pos,MunicipalWaterFixtures.contents(amount),3);}
        void fillClean(int amount){for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)contents(MunicipalWaterFixtures.cistern(fixture.source,i),amount);}
        void fillWaste(int amount){for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)contents(MunicipalWaterFixtures.wastewater(fixture.source,i),amount);}
        void fillRain(int amount){for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)contents(MunicipalWaterFixtures.collector(fixture.source,i),amount);}
        int clean(){int total=0;for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)total+=MunicipalWaterFixtures.waterLevel(level.getBlockState(MunicipalWaterFixtures.cistern(fixture.source,i)));return total;}
        int waste(){int total=0;for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)total+=MunicipalWaterFixtures.waterLevel(level.getBlockState(MunicipalWaterFixtures.wastewater(fixture.source,i)));return total;}
        int rain(){int total=0;for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)total+=MunicipalWaterFixtures.waterLevel(level.getBlockState(MunicipalWaterFixtures.collector(fixture.source,i)));return total;}
    }
    private static Method method(Class<?> owner,String name,Class<?>...types)throws ReflectiveOperationException{
        var method=owner.getDeclaredMethod(name,types);method.setAccessible(true);return method;
    }
}
