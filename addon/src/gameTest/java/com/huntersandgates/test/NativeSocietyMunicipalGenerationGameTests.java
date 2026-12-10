package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored native component fixture. Actual furnaces alone consume the two
 * declared sticks and advance their recipes under ordinary server ticks. This
 * does not claim inter-building cable generation or a worker fuel delivery. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalGenerationGameTests {
    @GameTest(template="empty",batch="huntersgates_operating_generation",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+321)
    public static void nativeCogenerationBurnsFiniteFuelAndGatesSubstationsAndResidentialLights(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_operating_settlements",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+121)
    public static void ordinaryMedicalAndRetailSettlementsConsumeFiniteWaterOnlyAfterSuccessfulPayment(GameTestHelper helper)throws Exception{
        new SettlementWork(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_operating_scene_reuse",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+81)
    public static void independentAuthoredPlantSceneCannotInheritPriorNativeFurnaceCustody(GameTestHelper helper)throws Exception{
        new SceneReuseWork(helper).start();
    }

    /** Two separately authored scenes deliberately occupy the same coordinates.
     * Ordinary ticks ignite both scenes; no burn time or native clock is written. */
    private static final class SceneReuseWork {
        final GameTestHelper h;
        OperatingFixture fixture;
        boolean seeded,replaced,closed;
        long seededAt;
        SceneReuseWork(GameTestHelper h)throws Exception{this.h=h;fixture=new OperatingFixture(h);}
        void start(){NativeFixtureReadiness.run(h,"operating_municipal_scene_reuse",
                ()->NativeFixtureReadiness.ready(fixture.level,fixture.chunks,81),80,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,
                ()->"replaced="+replaced+"/seeded="+seeded+"/seed_tick="+seededAt
                        +"/game_tick="+fixture.level.getGameTime()+"/plant="+MunicipalGeneration.reading(fixture.level,fixture.source));}
        void step()throws Exception{
            if(!seeded){
                for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
                    h.assertTrue(fixture.furnace(bank).isEmpty(),"Each independently authored scene starts without retained furnace items");
                    fixture.furnace(bank).setItem(0,new ItemStack(Items.COBBLESTONE));
                    fixture.furnace(bank).setItem(1,new ItemStack(Items.COAL));fixture.furnace(bank).setChanged();
                }
                seededAt=fixture.level.getGameTime();seeded=true;return;
            }
            if(MunicipalGeneration.reading(fixture.level,fixture.source).activeMask()!=7)return;
            h.assertTrue(fixture.level.getGameTime()>seededAt,"Real native ticks ignite the declared coal in each independent scene");
            for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++)
                h.assertTrue(fixture.furnace(bank).getItem(1).isEmpty(),"Minecraft consumed each scene's actual declared coal");
            if(replaced){close();h.succeed();return;}
            var previous=fixture;
            var oldBanks=new ArrayList<FurnaceBlockEntity>();
            for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++)oldBanks.add(previous.furnace(bank));
            previous.close();fixture=new OperatingFixture(h);
            h.assertTrue(fixture.source.footprint().equals(previous.source.footprint()),"The second authored scene actually reuses the original test coordinates");
            for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
                var next=fixture.furnace(bank);
                h.assertTrue(next!=oldBanks.get(bank)&&oldBanks.get(bank).isRemoved()
                                &&next.isEmpty()&&next.saveWithoutMetadata(fixture.level.registryAccess()).getInt("BurnTime")==0
                                &&!next.getBlockState().getValue(AbstractFurnaceBlock.LIT),
                        "Fresh scene authorship replaces the prior furnace owner and retains no items, burn credit or lit state");
            }
            replaced=true;seeded=false;
        }
        void close(){if(closed)return;closed=true;fixture.close();}
    }

    private static final class SettlementWork {
        final GameTestHelper h;final OperatingFixture fixture;final ServerLevel level;
        TestHunters actor;boolean started,closed;
        long seededAt=-1;
        List<String> initialBanks=List.of(),seededBanks=List.of();
        SettlementWork(GameTestHelper h)throws Exception{this.h=h;fixture=new OperatingFixture(h);level=fixture.level;}
        void start(){NativeFixtureReadiness.run(h,"operating_municipal_settlements",
                ()->NativeFixtureReadiness.ready(level,fixture.chunks,81),120,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                this::diagnostic);}
        void step()throws ReflectiveOperationException{
            if(!started){
                started=true;
                for(var f:fixture.plan.allWaterFacilities())for(var cell:MunicipalWaterFixtures.cells(f))fixture.author(f,cell.position());
                for(var pos:MunicipalWaterFixtures.operatingPositions(fixture.source))fixture.author(fixture.source,pos);
                for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)
                    level.setBlock(MunicipalWaterFixtures.cistern(fixture.source,i),MunicipalWaterFixtures.contents(3),3);
                initialBanks=nativeBanks();
                for(int bank=0;bank<3;bank++){
                    fixture.furnace(bank).setItem(0,new ItemStack(Items.COBBLESTONE));
                    fixture.furnace(bank).setItem(1,new ItemStack(Items.COAL));fixture.furnace(bank).setChanged();
                }
                seededAt=level.getGameTime();seededBanks=nativeBanks();
                return;
            }
            if(MunicipalGeneration.reading(level,fixture.source).activeMask()!=7)return;
            actor=TestHunters.unawakened(h);actor.player.setHealth(5);actor.state().golds=0;
            var state=fixture.state;var server=level.getServer();var shop=fixture.f(FacilityKind.SHOP);
            var clinic=fixture.f(FacilityKind.CLINIC);var hospital=fixture.f(FacilityKind.HOSPITAL);
            var route=CityLifeService.class.getDeclaredMethod("routineCareDestination",net.minecraft.server.MinecraftServer.class,
                    CityLifeState.class,int.class,int.class,String.class);route.setAccessible(true);
            String fallback=fixture.f(FacilityKind.HOUSE).id();
            h.assertTrue(route.invoke(null,server,state,0,1,fallback).equals(clinic.id()),"Ordinary recovery selects the available local clinic");
            var meter=MunicipalPowerFixtures.cells(clinic).getFirst();level.setBlock(meter.position(),Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(route.invoke(null,server,state,0,1,fallback).equals(hospital.id()),
                    "A real local clinic outage selects the available hospital through the existing destination owner");
            fixture.author(clinic,meter.position());
            state.restock(shop.id(),CityLifeService.cycle(server));
            var business=state.business(shop.id());int stock=business.stock().getOrDefault(CityLifeState.Good.BREAD,0);
            h.assertTrue(stock>=2,"The existing funded restock owner supplies actual advertised bread stock");
            int clean=water(false),waste=water(true);long cash=business.cash(),sales=business.totalSales(),treasury=state.publicBalance(0);
            actor.player.setPos(Vec3.atCenterOf(shop.terminal()));
            h.assertTrue(!CityLifeService.buyGoods(actor.player,shop.id(),"bread",2).ok()
                            &&water(false)==clean&&water(true)==waste&&business.stock().get(CityLifeState.Good.BREAD)==stock
                            &&business.cash()==cash&&PlayerGuildFunds.balance(actor.player)==0,
                    "An unfunded purchase consumes no water, sewer space, inventory or shop stock");
            actor.player.setPos(Vec3.atCenterOf(clinic.terminal()));
            h.assertTrue(!CityLifeService.medicalCare(actor.player,clinic.id()).ok()&&actor.player.getHealth()==5
                            &&water(false)==clean&&water(true)==waste&&state.publicBalance(0)==treasury,
                    "An unfunded medical visit neither heals, charges nor reserves finite water");
            actor.state().golds=100;actor.player.setPos(Vec3.atCenterOf(shop.terminal()));
            h.assertTrue(CityLifeService.buyGoods(actor.player,shop.id(),"bread",2).ok()
                            &&PlayerGuildFunds.balance(actor.player)==92&&business.cash()==cash+8&&business.totalSales()==sales+8
                            &&business.stock().get(CityLifeState.Good.BREAD)==stock-2&&bread()==2
                            &&water(false)==clean-1&&water(true)==waste+1,
                    "One actual two-item sale debits eight native gold and exchanges precisely one clean level for retained wastewater");
            actor.player.setPos(Vec3.atCenterOf(clinic.terminal()));long beforeCare=state.publicBalance(0);
            h.assertTrue(CityLifeService.medicalCare(actor.player,clinic.id()).ok()&&actor.player.getHealth()==13
                            &&PlayerGuildFunds.balance(actor.player)==52&&state.publicBalance(0)==beforeCare+40
                            &&water(false)==clean-2&&water(true)==waste+2,
                    "Routine treatment retains the original forty-gold/eight-health contract and consumes exactly one further water level");
            h.assertTrue(!CityLifeService.medicalCare(actor.player,clinic.id()).ok()&&actor.player.getHealth()==13
                            &&PlayerGuildFunds.balance(actor.player)==52&&state.publicBalance(0)==beforeCare+40
                            &&water(false)==clean-2&&water(true)==waste+2,
                    "The existing same-day medical limit prevents duplicate payment, healing and water consumption");
            for(var cell:MunicipalWaterFixtures.pumpCells(fixture.source))level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
            actor.player.setPos(Vec3.atCenterOf(shop.terminal()));
            h.assertTrue(!CityLifeService.buyGoods(actor.player,shop.id(),"bread",1).ok()
                            &&PlayerGuildFunds.balance(actor.player)==52&&bread()==2&&water(false)==clean-2&&water(true)==waste+2
                            &&route.invoke(null,server,state,0,1,fallback).equals(fallback),
                    "A physical pump outage preserves money and stock and leaves recovery at its fallback when no viable clinic remains");
            close();h.succeed();
        }
        List<String> nativeBanks(){
            var rows=new ArrayList<String>();
            for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
                var pos=MunicipalPlantFixtures.furnace(fixture.source,bank);
                if(!level.hasChunkAt(pos)){rows.add(bank+":unloaded");continue;}
                if(!(level.getBlockEntity(pos) instanceof FurnaceBlockEntity furnace)){
                    rows.add(bank+":missing_furnace/"+level.getBlockState(pos));continue;
                }
                var nativeState=furnace.saveWithoutMetadata(level.registryAccess());
                var slots=new ArrayList<String>();
                for(int slot=0;slot<3;slot++){
                    var item=furnace.getItem(slot);
                    slots.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem())+"x"+item.getCount());
                }
                var block=level.getBlockState(pos);
                rows.add(bank+":"+slots+"/lit="+(block.hasProperty(AbstractFurnaceBlock.LIT)&&block.getValue(AbstractFurnaceBlock.LIT))
                        +"/burn="+nativeState.getInt("BurnTime")+"/cook="+nativeState.getInt("CookTime")+":"+nativeState.getInt("CookTimeTotal")
                        +"/removed="+furnace.isRemoved()+"/io="+level.areEntitiesLoaded(new ChunkPos(pos).toLong())
                        +"/ticking="+level.isPositionEntityTicking(pos));
            }
            return List.copyOf(rows);
        }
        String diagnostic(){
            var current=nativeBanks();
            com.mojang.logging.LogUtils.getLogger().info("HG_OPERATING_MUNICIPAL_SETTLEMENT_DIAGNOSTIC source={} seed_tick={} game_tick={} initial={} seeded={} current={}",
                    fixture.source.footprint(),seededAt,level.getGameTime(),initialBanks,seededBanks,current);
            return "plant="+MunicipalGeneration.reading(level,fixture.source)+"/seed_tick="+seededAt+"/game_tick="+level.getGameTime()
                    +"/initial_banks="+initialBanks+"/seeded_banks="+seededBanks+"/banks="+current;
        }
        int water(boolean wastewater){
            int amount=0;for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)
                amount+=MunicipalWaterFixtures.waterLevel(level.getBlockState(wastewater?
                        MunicipalWaterFixtures.wastewater(fixture.source,i):MunicipalWaterFixtures.cistern(fixture.source,i)));
            return amount;
        }
        int bread(){int n=0;for(int i=0;i<actor.player.getInventory().getContainerSize();i++){
            var stack=actor.player.getInventory().getItem(i);if(stack.is(Items.BREAD))n+=stack.getCount();}return n;}
        void close(){if(closed)return;closed=true;if(actor!=null)actor.close();fixture.close();}
    }

    private static final class Work {
        final GameTestHelper h;final OperatingFixture fixture;final ServerLevel level;
        long started=-1;boolean online;CityLifeState retained;BlockPos replacedLamp;
        Work(GameTestHelper h)throws Exception{this.h=h;fixture=new OperatingFixture(h);level=fixture.level;}
        void start(){NativeFixtureReadiness.run(h,"operating_municipal_generation",
                ()->NativeFixtureReadiness.ready(level,fixture.chunks,81),320,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},fixture::close,
                ()->"elapsed="+(started<0?-1:level.getGameTime()-started)+"/plant="+MunicipalGeneration.reading(level,fixture.source));}
        void step()throws ReflectiveOperationException{
            if(started<0){
                var pos=MunicipalPlantFixtures.furnace(fixture.source,0);
                h.assertTrue(fixture.furnace(0).isEmpty(),"Original authored generator starts without free inputs or fuel");
                level.setBlock(pos,level.getBlockState(pos).setValue(AbstractFurnaceBlock.LIT,true),3);
                h.assertTrue(!MunicipalGeneration.burning(level,pos)&&MunicipalGeneration.reading(level,fixture.source).activeMask()==0
                                &&!MunicipalPowerService.reading(level.getServer(),fixture.f(FacilityKind.CLINIC).id()).available(),
                        "A lit block state with no native retained burn time cannot create municipal electricity");
                level.setBlock(pos,level.getBlockState(pos).setValue(AbstractFurnaceBlock.LIT,false),3);
                var observation=CityLifeState.class.getDeclaredMethod("recordPowerObservation",String.class,int.class);
                observation.setAccessible(true);observation.invoke(fixture.state,fixture.source.id(),7);
                h.assertTrue(MunicipalPowerService.reading(level.getServer(),fixture.source.id()).capacity()==0,
                        "A retained or injected physical observation cannot substitute for current native fuel");
                var unloaded=OperatingFixture.facility(FacilityKind.GOVERNMENT,2,1_900_000,1_900_000,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
                var absent=MunicipalPlantFixtures.furnace(unloaded,0);
                h.assertTrue(!level.hasChunkAt(absent)&&!MunicipalGeneration.reading(level,unloaded).loaded()&&!level.hasChunkAt(absent),
                        "Inspecting an unloaded plant neither observes fuel nor requests its chunks");
                for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
                    var furnace=fixture.furnace(bank);furnace.setItem(0,new ItemStack(Items.COBBLESTONE));
                    furnace.setItem(1,new ItemStack(Items.STICK,2));furnace.setChanged();
                }
                started=level.getGameTime();return;
            }
            var plant=MunicipalGeneration.reading(level,fixture.source);
            if(!online){
                if(plant.activeMask()!=7)return;
                online=true;
                h.assertTrue(level.getGameTime()>started,"The native server, not this fixture, starts each real fuel burn");
                var full=MunicipalPowerService.reading(level.getServer(),fixture.source.id());
                int demand=fixture.plan.powerGridAt(fixture.source.site()).stream().mapToInt(MunicipalPowerFixtures::powerDemand).sum();
                h.assertTrue(full.available()&&full.capacity()==24&&full.allocated()==demand+MunicipalGeneration.PUMP_UNITS,
                        "Three native fueled banks supply all admitted demands with two units reserved for pumping and treatment");
                for(var f:fixture.plan.powerGridAt(fixture.source.site()))h.assertTrue(MunicipalPowerService.reading(level.getServer(),f.id()).available(),
                        "Every operating endpoint receives its own commissioned city's allocation");
                fixture.refresh();
                var apartment=fixture.f(FacilityKind.APARTMENT);var lights=MunicipalPlantFixtures.residentialLamps(apartment);
                h.assertTrue(lights.stream().allMatch(p->level.getBlockState(p).is(Blocks.REDSTONE_LAMP)
                                &&level.getBlockState(p).getValue(BlockStateProperties.LIT)),
                        "The generated apartment's actual native lamps switch on with its allocation");
                replacedLamp=lights.getFirst();level.setBlock(replacedLamp,Blocks.STONE.defaultBlockState(),3);fixture.refresh();
                h.assertTrue(level.getBlockState(replacedLamp).is(Blocks.STONE),"Utility observation never overwrites a player's replacement lamp cell");
                for(int bank=1;bank<3;bank++){
                    int selected=bank;var transformer=MunicipalPlantFixtures.cells(fixture.source).stream()
                            .filter(c->c.bit()==selected&&c.block()==Blocks.IRON_BLOCK).findFirst().orElseThrow();
                    level.setBlock(transformer.position(),Blocks.AIR.defaultBlockState(),3);
                }
                var reduced=MunicipalPowerService.reading(level.getServer(),fixture.source.id());
                h.assertTrue(reduced.capacity()==8&&reduced.allocated()<=8,"Two broken substations remove exactly their own generating banks");
                for(var kind:List.of(FacilityKind.HOSPITAL,FacilityKind.CLINIC,FacilityKind.FIRE_STATION,FacilityKind.POLICE))
                    h.assertTrue(MunicipalPowerService.reading(level.getServer(),fixture.f(kind).id()).available(),
                            "Available emergency institutions retain priority after the pump reserve");
                h.assertTrue(!MunicipalPowerService.reading(level.getServer(),apartment.id()).available()
                                &&MunicipalPowerService.reading(level.getServer(),"f/0/0/shop/0").available(),
                        "Residential shedding is local; the original independent legacy city remains supplied");
                for(var cell:MunicipalPlantFixtures.cells(fixture.source))if(cell.block()==Blocks.IRON_BLOCK)fixture.author(fixture.source,cell.position());
                var property=fixture.state.property(fixture.source.id());var publicOwner=property.owner();
                OperatingFixture.field(property,"owner",CityLifeState.Owner.player(UUID.randomUUID()));
                h.assertTrue(MunicipalPowerService.reading(level.getServer(),fixture.source.id()).status()==MunicipalPowerService.Status.SOURCE_PENDING,
                        "Private ownership cannot commission a public cogeneration source");
                OperatingFixture.field(property,"owner",publicOwner);
                h.assertTrue(MunicipalPowerService.reading(level.getServer(),fixture.source.id()).capacity()==24,
                        "Restoring the same public source recovers only its still-burning native banks");
                retained=CityLifeCodec.decode(CityLifeCodec.encode(fixture.state));
                h.assertTrue(retained.municipalPowerObservation(fixture.source.id())==7,"Existing Society codec retains the observed active bank mask");
                for(int bank=0;bank<3;bank++){
                    var furnace=fixture.furnace(bank);var tag=furnace.saveWithFullMetadata(level.registryAccess());
                    var restored=new FurnaceBlockEntity(furnace.getBlockPos(),furnace.getBlockState());
                    restored.loadWithComponents(tag,level.registryAccess());
                    h.assertTrue(tag.getInt("BurnTime")>0&&restored.saveWithFullMetadata(level.registryAccess()).equals(tag),
                            "Native furnace serialization owns the exact fuel, remaining burn, recipe progress and inventory");
                }
            }
            if(level.getGameTime()-started<220)return;
            h.assertTrue(plant.activeMask()==0,"The declared finite stick supply stops generation through ordinary native burn expiration");
            for(int bank=0;bank<3;bank++){
                var furnace=fixture.furnace(bank);
                h.assertTrue(furnace.getItem(0).isEmpty()&&furnace.getItem(1).isEmpty()
                                &&furnace.getItem(2).is(Items.STONE)&&furnace.getItem(2).getCount()==1
                                &&furnace.saveWithFullMetadata(level.registryAccess()).getInt("BurnTime")==0,
                        "Each native furnace consumed exactly its declared fuel and produced one genuine smelted item");
            }
            fixture.refresh();
            h.assertTrue(!MunicipalPowerService.reading(level.getServer(),fixture.f(FacilityKind.CLINIC).id()).available()
                            &&MunicipalPowerService.reading(level.getServer(),"f/0/0/shop/0").available(),
                    "Actual fuel exhaustion denies current services while preserving the unrelated legacy source");
            var read=MunicipalPowerService.class.getDeclaredMethod("reading",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,String.class);
            read.setAccessible(true);
            var replay=(MunicipalPowerService.Reading)read.invoke(null,level,retained,fixture.plan,fixture.source.id());
            h.assertTrue(replay.capacity()==0&&!replay.available(),"Reopening a previously active Society observation cannot refill exhausted native fuel");
            for(var lamp:MunicipalPlantFixtures.residentialLamps(fixture.f(FacilityKind.APARTMENT)))
                h.assertTrue(lamp.equals(replacedLamp)?level.getBlockState(lamp).is(Blocks.STONE):!level.getBlockState(lamp).getValue(BlockStateProperties.LIT),
                        "The actual managed lamps switch off after exhaustion and foreign replacements remain untouched");
            fixture.close();h.succeed();
        }
    }

    /** Shared native operating-utility endpoint fixture. Explicit source inputs
     * belong to individual tests; all authored plant inventories start empty. */
    static final class OperatingFixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;final InfrastructurePlan plan;final InfrastructurePlan.Facility source;
        final Set<Long> chunks=new LinkedHashSet<>(),forced=new LinkedHashSet<>();
        private boolean closed;
        // Plant scenes contain finite barrels as well as furnaces. Their
        // original helper-position modulo is not a unique scene identity.
        // Keep the explicit same-coordinate furnace-replacement control in
        // the default profile; fresh plant scenes use a separate bounded
        // authored namespace and never reuse or clear a previous owner.
        private static int freshPlantSlots;
        private static synchronized int nextFreshPlantSlot(){
            if(freshPlantSlots>=4096)throw new IllegalStateException("Fresh native plant fixture namespace exhausted");
            return freshPlantSlots++;
        }
        OperatingFixture(GameTestHelper helper)throws Exception{this(helper,false);}
        OperatingFixture(GameTestHelper helper,boolean freshPlant)throws Exception{
            original=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=original.level;state=original.state;
            try{
                int slot=freshPlant?nextFreshPlantSlot():-1;
                state.density(0);int x=freshPlant?1_700_000+(slot%64)*4096:
                        1_400_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),64)*4096;
                int z=freshPlant?1_700_000+(slot/64)*4096:
                        1_400_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),64)*4096;
                var all=new ArrayList<InfrastructurePlan.Facility>();
                all.add(facility(FacilityKind.GOVERNMENT,0,x,z,InfrastructurePlan.POWER_TEMPLATE_POLICY));
                all.add(facility(FacilityKind.SHOP,0,x+64,z,InfrastructurePlan.POWER_TEMPLATE_POLICY));
                var kinds=List.of(FacilityKind.GOVERNMENT,FacilityKind.HOSPITAL,FacilityKind.CLINIC,FacilityKind.FIRE_STATION,
                        FacilityKind.POLICE,FacilityKind.SUPERMARKET,FacilityKind.APARTMENT,FacilityKind.RESTAURANT,FacilityKind.SHOP,
                        FacilityKind.HOUSE,FacilityKind.HOTEL,FacilityKind.PENTHOUSE,FacilityKind.MANSION);
                for(int i=0;i<kinds.size();i++)all.add(facility(kinds.get(i),1,x+i*64,z+96,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY));
                var secondHouse=facility(FacilityKind.HOUSE,1,x+kinds.size()*64,z+96,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
                all.add(new InfrastructurePlan.Facility("f/0/1/house/1",secondHouse.site(),secondHouse.kind(),secondHouse.footprint(),
                        secondHouse.groundY(),secondHouse.facing(),secondHouse.templateId(),secondHouse.rooms()));
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
                constructor.setAccessible(true);plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),all,List.of(),List.of());
                source=f(FacilityKind.GOVERNMENT);state.bind(plan.fingerprint());var saved=InfrastructureSavedData.create(plan);
                for(var f:all){
                    var box=f.footprint();
                    for(int cx=Math.floorDiv(box.minX(),16);cx<=Math.floorDiv(box.maxX(),16);cx++)
                        for(int cz=Math.floorDiv(box.minZ(),16);cz<=Math.floorDiv(box.maxZ(),16);cz++){
                            long key=ChunkPos.asLong(cx,cz);chunks.add(key);
                            if(!level.getForcedChunks().contains(key)){level.setChunkForced(cx,cz,true);forced.add(key);}
                            level.getChunk(cx,cz);saved.markComplete(cx,cz);
                        }
                    state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
                    var entrance=f.entrance();level.setBlock(entrance.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                    level.setBlock(entrance,Blocks.AIR.defaultBlockState(),3);level.setBlock(entrance.above(),Blocks.AIR.defaultBlockState(),3);
                    for(var cell:MunicipalPowerFixtures.cells(f)){
                        // Native batches may reuse the same authored coordinates.
                        // Setting the same furnace block merely changes its block
                        // state and preserves the previous scene's inventory and
                        // live burn owner. Only fresh scene construction replaces
                        // that owner; later in-scene author/repair calls retain it.
                        if(freshPlant&&level.getBlockEntity(cell.position())!=null)
                            throw new IllegalStateException("Fresh plant scene cannot replace an existing native owner at "+cell.position());
                        if(cell.block()==Blocks.FURNACE&&level.getBlockEntity(cell.position())!=null){
                            level.removeBlockEntity(cell.position());
                            level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
                        }
                        author(f,cell.position());
                    }
                    for(var lamp:MunicipalPlantFixtures.residentialLamps(f))author(f,lamp);
                }
                original.active.put(level,saved);
            }catch(Exception|Error failure){close();throw failure;}
        }
        InfrastructurePlan.Facility f(FacilityKind kind){return plan.facility("f/0/1/"+kind.name().toLowerCase(Locale.ROOT)+"/0").orElseThrow();}
        FurnaceBlockEntity furnace(int bank){return (FurnaceBlockEntity)level.getBlockEntity(MunicipalPlantFixtures.furnace(source,bank));}
        void author(InfrastructurePlan.Facility f,BlockPos pos){
            var authored=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
            if(authored==null)throw new IllegalArgumentException("Endpoint escapes authored template");
            level.setBlock(pos,authored,3);
        }
        void refresh()throws ReflectiveOperationException{
            var method=MunicipalPowerService.class.getDeclaredMethod("refresh",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class);
            method.setAccessible(true);method.invoke(null,level,state,plan);
        }
        static InfrastructurePlan.Facility facility(FacilityKind kind,int city,int x,int z,String policy){
            var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
            return new InfrastructurePlan.Facility("f/0/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,city),kind,box,80,
                    Direction.NORTH,policy,InfrastructurePlan.rooms(kind,box,80));
        }
        static void field(Object object,String name,Object value)throws ReflectiveOperationException{
            var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);
        }
        @Override public void close(){
            if(closed)return;closed=true;
            for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
            original.close();
        }
    }
}
