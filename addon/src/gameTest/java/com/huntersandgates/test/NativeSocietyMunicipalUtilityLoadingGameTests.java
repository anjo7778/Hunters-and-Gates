package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalPlantFixtures;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.MunicipalUtilityLoading;
import com.huntersandgates.society.SocietyServicesState;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored loading components. Only real native region tickets may change
 * simulation readiness; a finite vanilla furnace witnesses their effect.
 * These are not generated-world or municipal worker journey receipts. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalUtilityLoadingGameTests {
    private NativeSocietyMunicipalUtilityLoadingGameTests() {}

    @GameTest(template="empty",batch="huntersgates_utility_loading_lifecycle",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+801)
    public static void customerDemandTicksDistantNativePlantAndReleasesOriginalLeases(GameTestHelper helper)throws Exception {
        new Lifecycle(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_utility_loading_guards",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+261)
    public static void municipalUtilityLoadingRejectsSpectatorPrivateAndUnreadyDemandWithoutMutation(GameTestHelper helper)throws Exception {
        new Guards(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_utility_loading_authority",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+61)
    public static void replacedMunicipalAuthoritiesReleaseBoundedTicketsWithoutTouchingNativeStock(GameTestHelper helper)throws Exception {
        var fixture=new Fixture(helper);
        boolean[] observing={false};
        NativeFixtureReadiness.run(helper,"municipal_utility_loading_authority",()->fixture.full()&&fixture.cold(),60,()->{
            if(!observing[0]) {
                fixture.observe(GameType.SURVIVAL);observing[0]=true;
            }
            if(fixture.level.getGameTime()%MunicipalUtilityLoading.REFRESH_TICKS!=0)return;
            fixture.loadingOnly();fixture.assertExactLease();
            long tick=fixture.level.getGameTime(),day=fixture.level.getDayTime(),cycle=CityLifeService.cycle(fixture.level.getServer());
            String state=CityLifeCodec.encode(fixture.state);CompoundTag stock=fixture.nativeFurnace();
            var originalServices=fixture.original.carrier.hg$getServices();
            try {
                fixture.original.carrier.hg$setServices(new SocietyServicesState());
                fixture.loadingOnly();
                helper.assertTrue(MunicipalUtilityLoading.leases(fixture.level).isEmpty(),
                        "Replacing the actual native services state immediately revokes the old loading authority");
            } finally { fixture.original.carrier.hg$setServices(originalServices); }
            fixture.loadingOnly();fixture.assertExactLease();
            var copied=InfrastructureSavedData.load(fixture.completion.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            helper.assertTrue(copied.healthy()&&copied.plan()!=fixture.plan&&copied.plan().fingerprint().equals(fixture.plan.fingerprint()),
                    "Declared replacement infrastructure is an independently decoded copy of the same original plan");
            try {
                fixture.original.active.put(fixture.level,copied);fixture.loadingOnly();
                helper.assertTrue(MunicipalUtilityLoading.leases(fixture.level).isEmpty(),
                        "A retained old plan cannot keep native tickets after the authoritative checkpoint is replaced");
            } finally { fixture.original.active.put(fixture.level,fixture.completion); }
            fixture.loadingOnly();fixture.assertExactLease();CityLifeService.stopped(fixture.level.getServer());
            helper.assertTrue(MunicipalUtilityLoading.leases(fixture.level).isEmpty()
                            &&state.equals(CityLifeCodec.encode(fixture.state))&&stock.equals(fixture.nativeFurnace())
                            &&tick==fixture.level.getGameTime()&&day==fixture.level.getDayTime()
                            &&cycle==CityLifeService.cycle(fixture.level.getServer()),
                    "Lease replacement and stop leave exact native stock, money, saved city state and original clocks untouched");
            fixture.close();helper.succeed();
        },fixture::close,fixture::diagnostic);
    }

    @GameTest(template="empty",batch="huntersgates_utility_loading_city_cap",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+61)
    public static void fiveObservedOriginalDistrictsCannotExceedFourNativeUtilityLeases(GameTestHelper helper)throws Exception {
        var fixture=new Fixture(helper,5);
        boolean[] observing={false};
        NativeFixtureReadiness.run(helper,"municipal_utility_loading_city_cap",()->fixture.full()&&fixture.cold(),60,()->{
            if(!observing[0]) { fixture.observe(GameType.SURVIVAL);observing[0]=true; }
            if(fixture.level.getGameTime()%MunicipalUtilityLoading.REFRESH_TICKS!=0)return;
            var candidates=fixture.plan.allPowerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).toList();
            helper.assertTrue(candidates.size()==5&&candidates.stream().allMatch(source->
                            fixture.plan.powerGridAt(source.site()).stream().anyMatch(consumer->consumer.kind()==FacilityKind.SHOP
                                    &&consumer.usableBounds().distanceToSqr(fixture.observer.player.position())<96*96)),
                    "One real customer observes five distinct ready original operating districts within the unchanged demand radius");
            String state=CityLifeCodec.encode(fixture.state);CompoundTag nativeStock=fixture.nativeFurnace();
            long tick=fixture.level.getGameTime(),day=fixture.level.getDayTime(),cycle=CityLifeService.cycle(fixture.level.getServer());
            fixture.loadingOnly();var leases=MunicipalUtilityLoading.leases(fixture.level);
            helper.assertTrue(leases.size()==4&&leases.stream().map(MunicipalUtilityLoading.Lease::source).distinct().count()==4
                            &&leases.stream().mapToInt(lease->lease.chunks().size()).sum()==128,
                    "Five simultaneous legitimate demands admit only four districts and 128 original native ticket centers");
            var actualCenters=new LinkedHashSet<Long>();
            for(var lease:leases) {
                var source=fixture.plan.facility(lease.source()).orElseThrow();
                var supplier=fixture.plan.repairSupplierAt(source.site()).orElseThrow();
                var originalCenters=new LinkedHashSet<Long>(paddedChunks(source));originalCenters.addAll(paddedChunks(supplier));
                helper.assertTrue(lease.supplier().equals(supplier.id())&&lease.chunks().equals(originalCenters)&&lease.chunks().size()==32,
                        "Every admitted district contains both complete original owners and no arbitrary distant ticket centers");
                actualCenters.addAll(lease.chunks());
            }
            helper.assertTrue(actualCenters.size()==128&&fixture.retained.stream().noneMatch(k->fixture.level.getForcedChunks().contains(k)),
                    "The global cap counts distinct ticket centers without persistent forced chunks");
            CityLifeService.stopped(fixture.level.getServer());
            helper.assertTrue(MunicipalUtilityLoading.leases(fixture.level).isEmpty()
                            &&state.equals(CityLifeCodec.encode(fixture.state))&&nativeStock.equals(fixture.nativeFurnace())
                            &&tick==fixture.level.getGameTime()&&day==fixture.level.getDayTime()
                            &&cycle==CityLifeService.cycle(fixture.level.getServer()),
                    "Capped admission and exact release do not supply stock, spend money or advance a native clock");
            fixture.close();helper.succeed();
        },fixture::close,fixture::diagnostic);
    }

    private static final class Lifecycle {
        final GameTestHelper h;
        final Fixture f;
        boolean prepared, closed;
        int phase;
        long phaseTick=-1;
        CompoundTag coldNative;

        Lifecycle(GameTestHelper helper)throws Exception { h=helper; f=new Fixture(helper); }

        void start() {
            NativeFixtureReadiness.run(h,"municipal_utility_loading_lifecycle",this::ready,800,this::step,this::close,this::diagnostic);
        }

        boolean ready() {
            if(!prepared) {
                if(!f.full())return false;
                h.assertTrue(f.cold()&&MunicipalUtilityLoading.leases(f.level).isEmpty(),
                        "Distant original plant and workshop begin FULL-only, without native simulation or municipal leases");
                h.assertTrue(f.furnace().getItem(0).getCount()==3&&f.furnace().getItem(1).getCount()==1
                                &&f.furnace().getItem(2).isEmpty()&&f.nativeFurnace().getShort("BurnTime")==0,
                        "Only the declared finite native input and fuel exist before customer demand");
                f.observe(GameType.SURVIVAL);prepared=true;
            }
            f.service();
            return !MunicipalUtilityLoading.leases(f.level).isEmpty()&&f.ticking();
        }

        void step() {
            f.service();
            if(phase==0) {
                f.assertExactLease();
                h.assertTrue(f.level.players().stream().noneMatch(p->p.distanceToSqr(
                                net.minecraft.world.phys.Vec3.atCenterOf(MunicipalPlantFixtures.furnace(f.source,0)))<256*256),
                        "The real customer remains outside ordinary local simulation of the distant plant");
                if(f.furnace().getItem(2).isEmpty())return;
                h.assertTrue(f.furnace().getItem(2).is(Items.STONE)&&f.furnace().getItem(2).getCount()>=1
                                &&f.furnace().getItem(0).getCount()<3&&f.furnace().getItem(1).isEmpty()
                                &&f.nativeFurnace().getShort("BurnTime")>0,
                        "Vanilla furnace ticks consume the finite coal and original cobblestone and produce real stone");
                f.removeObserver();phase=1;phaseTick=f.level.getGameTime();
            } else if(phase==1) {
                if(!MunicipalUtilityLoading.leases(f.level).isEmpty()||!f.cold())return;
                h.assertTrue(f.full(),"Lease release leaves only the fixture's FULL-only retention");
                coldNative=f.nativeFurnace();phase=2;phaseTick=f.level.getGameTime();
            } else if(phase==2) {
                h.assertTrue(MunicipalUtilityLoading.leases(f.level).isEmpty()&&f.cold()&&f.full()
                                &&coldNative.equals(f.nativeFurnace()),
                        "Without an actual customer, the distant retained furnace cannot consume frozen fuel or advance a recipe");
                if(f.level.getGameTime()-phaseTick<20)return;
                f.observe(GameType.SURVIVAL);phase=3;phaseTick=f.level.getGameTime();
            } else if(phase==3) {
                if(MunicipalUtilityLoading.leases(f.level).isEmpty()||!f.ticking())return;
                f.assertExactLease();
                if(f.nativeFurnace().getShort("BurnTime")>=coldNative.getShort("BurnTime"))return;
                f.removeObserver();CityLifeService.stopped(f.level.getServer());
                h.assertTrue(MunicipalUtilityLoading.leases(f.level).isEmpty(),
                        "The original CityLifeService stop lifecycle immediately releases every owned municipal lease");
                phase=4;phaseTick=f.level.getGameTime();
            } else if(phase==4) {
                if(!f.cold())return;
                h.assertTrue(f.full()&&MunicipalUtilityLoading.leases(f.level).isEmpty(),
                        "Native entity simulation also stops after the original lifecycle releases its tickets");
                close();h.succeed();
            }
        }

        String diagnostic() {
            return "phase="+phase+"/phase_elapsed="+(phaseTick<0?-1:f.level.getGameTime()-phaseTick)
                    +"/"+f.diagnostic();
        }
        void close() { if(closed)return;closed=true;f.close(); }
    }

    private static final class Guards {
        final GameTestHelper h;
        final Fixture f;
        int phase=-1;
        long phaseTick;
        boolean closed;

        Guards(GameTestHelper helper)throws Exception { h=helper;f=new Fixture(helper); }
        void start() {
            NativeFixtureReadiness.run(h,"municipal_utility_loading_guards",()->f.full()&&f.cold(),260,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                    this::close,()->"phase="+phase+"/"+f.diagnostic());
        }
        void step()throws ReflectiveOperationException {
            if(phase<0) {
                f.observe(GameType.SPECTATOR);phase=0;phaseTick=f.level.getGameTime();
            }
            String before=CityLifeCodec.encode(f.state);
            CompoundTag nativeBefore=f.nativeFurnace();
            long tick=f.level.getGameTime(),day=f.level.getDayTime(),cycle=CityLifeService.cycle(f.level.getServer());
            f.loadingOnly();
            h.assertTrue(CityLifeCodec.encode(f.state).equals(before)&&f.nativeFurnace().equals(nativeBefore)
                            &&tick==f.level.getGameTime()&&day==f.level.getDayTime()&&cycle==CityLifeService.cycle(f.level.getServer()),
                    "Loading admission cannot change inventories, money, city state, native cycle or either world clock");
            h.assertTrue(MunicipalUtilityLoading.leases(f.level).isEmpty()&&f.cold(),
                    "Spectator, private, locked, rented or unready original owners cannot obtain a municipal simulation lease: phase="+phase);
            if(f.level.getGameTime()-phaseTick<40)return;
            phaseTick=f.level.getGameTime();
            if(phase==0) {
                set(f.state.property(f.source.id()),"owner",CityLifeState.Owner.player(f.observer.player.getUUID()));
                f.observer.player.setGameMode(GameType.SURVIVAL);phase=1;
            } else if(phase==1) {
                set(f.state.property(f.source.id()),"owner",CityLifeState.Owner.publicOwner(f.source.countryId()));
                f.original.active.put(f.level,f.completionWithout(f.source));phase=2;
            } else if(phase==2) {
                f.original.active.put(f.level,f.completion);
                set(f.state.property(f.supplier.id()),"owner",CityLifeState.Owner.player(f.observer.player.getUUID()));phase=3;
            } else if(phase==3) {
                set(f.state.property(f.supplier.id()),"owner",CityLifeState.Owner.publicOwner(f.supplier.countryId()));
                set(f.state.property(f.supplier.id()),"locked",true);phase=4;
            } else if(phase==4) {
                set(f.state.property(f.supplier.id()),"locked",false);
                set(f.state.property(f.supplier.id()),"renter",f.observer.player.getUUID());
                set(f.state.property(f.supplier.id()),"rentalUntil",CityLifeService.cycle(f.level.getServer())+1);phase=5;
            } else {
                h.assertTrue(f.nativeFurnace().getShort("BurnTime")==0&&f.furnace().getItem(0).getCount()==3
                                &&f.furnace().getItem(1).getCount()==1&&f.furnace().getItem(2).isEmpty(),
                        "Every denied demand leaves the exact original finite furnace contents unconsumed");
                close();h.succeed();
            }
        }
        void close() { if(closed)return;closed=true;f.close(); }
    }

    private static final class Fixture implements AutoCloseable {
        private static final TicketType<ChunkPos> FULL_ONLY=TicketType.create("huntersgates_utility_loading_test_full",Comparator.comparingLong(ChunkPos::toLong));
        final GameTestHelper h;
        final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;
        final CityLifeState state;
        final InfrastructurePlan plan;
        final InfrastructurePlan.Facility source,supplier,customer;
        final InfrastructureSavedData completion;
        final Set<Long> expected=new LinkedHashSet<>(),retained=new LinkedHashSet<>();
        final Map<BlockPos,BlockState> originalBlocks=new LinkedHashMap<>();
        TestHunters observer;
        boolean closed;

        Fixture(GameTestHelper helper)throws Exception { this(helper,1); }
        Fixture(GameTestHelper helper,int districts)throws Exception {
            h=helper;original=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=original.level;state=original.state;
            try {
                if(districts!=1&&districts!=5)throw new IllegalArgumentException("Unreviewed utility loading fixture scale");
                CityLifeService.stopped(level.getServer());state.density(0);
                int x=1_800_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),32)*4096;
                int z=1_800_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),32)*4096;
                var facilities=new ArrayList<InfrastructurePlan.Facility>();
                for(int site=1;site<=districts;site++) {
                    int offset=(site-1)*64;
                    facilities.add(facility(FacilityKind.GOVERNMENT,site,x+offset,z,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY));
                    facilities.add(facility(FacilityKind.WORKSHOP,site,districts==1?x+256:x+offset,districts==1?z:z+256,
                            InfrastructurePlan.OPERATING_SUPPLIER_TEMPLATE_POLICY));
                    facilities.add(facility(FacilityKind.SHOP,site,x+512+(site-1)%3*24,z+(site-1)/3*24,
                            InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY));
                }
                source=facilities.get(0);supplier=facilities.get(1);customer=facilities.get(2);
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
                constructor.setAccessible(true);
                plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
                state.bind(plan.fingerprint());completion=InfrastructureSavedData.create(plan);
                expected.addAll(paddedChunks(source));expected.addAll(paddedChunks(supplier));
                for(var facility:plan.facilities()) {
                    for(long key:paddedChunks(facility)) {
                        if(retained.add(key)) {
                            var pos=new ChunkPos(key);
                            h.assertTrue(!level.getForcedChunks().contains(key),"A municipal loading component never inherits a forced chunk");
                            level.getChunkSource().addRegionTicket(FULL_ONLY,pos,0,pos);
                            level.getChunk(pos.x,pos.z);
                        }
                    }
                    var box=facility.footprint();
                    for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++)
                        completion.markComplete(cx,cz);
                    state.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address());
                    BlockPos entry=facility.entrance();
                    for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
                        var at=entry.offset(dx,0,dz);
                        put(at.below(),Blocks.SMOOTH_STONE.defaultBlockState());
                        put(at,Blocks.AIR.defaultBlockState());put(at.above(),Blocks.AIR.defaultBlockState());
                    }
                }
                for(var facility:plan.facilities())if(facility.kind()==FacilityKind.GOVERNMENT)
                    for(var cell:MunicipalPowerFixtures.cells(facility)) {
                        var pos=cell.position();var block=ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ());
                        if(block==null)throw new IllegalStateException("Missing original plant cell");
                        put(pos,block);
                    }
                furnace().setItem(0,new ItemStack(Items.COBBLESTONE,3));
                furnace().setItem(1,new ItemStack(Items.COAL));furnace().setChanged();
                original.active.put(level,completion);
            } catch(Exception|Error failure) { close();throw failure; }
        }
        private InfrastructurePlan.Facility facility(FacilityKind kind,int site,int x,int z,String policy) {
            return NativeSocietyMunicipalGenerationGameTests.OperatingFixture.facility(kind,site,x,z,policy);
        }
        private void put(BlockPos position,BlockState state) {
            if(!originalBlocks.containsKey(position)) {
                h.assertTrue(level.getBlockEntity(position)==null,"Disposable utility cells do not replace an existing native inventory");
                originalBlocks.put(position,level.getBlockState(position));
            }
            level.setBlock(position,state,3);
        }
        void observe(GameType mode) {
            if(observer!=null)throw new IllegalStateException("Already observing utility demand");
            observer=TestHunters.unawakened(h);observer.observeNativePresences();observer.player.setGameMode(mode);
            var at=customer.entrance();observer.player.teleportTo(level,at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        }
        void removeObserver() { if(observer!=null) { observer.close();observer=null; } }
        FurnaceBlockEntity furnace() { return (FurnaceBlockEntity)level.getBlockEntity(MunicipalPlantFixtures.furnace(source,0)); }
        CompoundTag nativeFurnace() { return furnace().saveWithoutMetadata(level.registryAccess()); }
        boolean full() { return retained.stream().allMatch(k->level.getChunkSource().getChunkNow(ChunkPos.getX(k),ChunkPos.getZ(k))!=null); }
        boolean cold() { return expected.stream().noneMatch(k->level.isPositionEntityTicking(new ChunkPos(k).getMiddleBlockPosition(81))); }
        boolean ticking() { return NativeFixtureReadiness.ready(level,expected,81); }
        void service() { CityLifeService.advance(level.getServer(),original.data,state,CityLifeService.cycle(level.getServer()),16); }
        void loadingOnly() {
            try {
                var method=MunicipalUtilityLoading.class.getDeclaredMethod("advance",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class);
                method.setAccessible(true);method.invoke(null,level,state,plan);
            } catch(InvocationTargetException failure) {
                if(failure.getCause() instanceof RuntimeException error)throw error;
                if(failure.getCause() instanceof Error error)throw error;
                throw new IllegalStateException(failure.getCause());
            } catch(ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
        }
        void assertExactLease() {
            var leases=MunicipalUtilityLoading.leases(level);
            h.assertTrue(leases.size()==1&&leases.getFirst().source().equals(source.id())
                            &&leases.getFirst().supplier().equals(supplier.id())&&leases.getFirst().chunks().equals(expected)
                            &&expected.size()==32&&expected.size()<=MunicipalUtilityLoading.MAX_CHUNKS_PER_CITY
                            &&leases.size()<=MunicipalUtilityLoading.MAX_CITIES
                            &&expected.size()<=MunicipalUtilityLoading.MAX_CHUNKS,
                    "Only the exact original plant and supplier footprint collision margins receive bounded municipal ticket centers");
            h.assertTrue(retained.stream().noneMatch(k->level.getForcedChunks().contains(k)),
                    "Municipal utility loading never changes persistent vanilla forced chunks");
            try { leases.getFirst().chunks().clear();throw new AssertionError("Lease chunks are mutable"); }
            catch(UnsupportedOperationException expectedImmutable) { }
            try { leases.clear();throw new AssertionError("Lease list is mutable"); }
            catch(UnsupportedOperationException expectedImmutable) { }
        }
        InfrastructureSavedData completionWithout(InfrastructurePlan.Facility missing) {
            var saved=InfrastructureSavedData.create(plan);
            for(var facility:plan.facilities())if(!facility.equals(missing)) {
                var box=facility.footprint();
                for(int x=box.minX()>>4;x<=box.maxX()>>4;x++)for(int z=box.minZ()>>4;z<=box.maxZ()>>4;z++)saved.markComplete(x,z);
            }
            return saved;
        }
        String diagnostic() {
            return "tick="+level.getGameTime()+"/full="+full()+"/cold="+cold()+"/ticking="+ticking()
                    +"/leases="+MunicipalUtilityLoading.leases(level)+"/furnace="+nativeFurnace();
        }
        @Override public void close() {
            if(closed)return;closed=true;
            try {
                removeObserver();CityLifeService.stopped(level.getServer());
                for(var cell:originalBlocks.entrySet()) {
                    // These cells had no prior block entity. Retire the
                    // explicitly authored fixture container before restoring
                    // its block, so native onRemove creates no item/XP drops.
                    level.removeBlockEntity(cell.getKey());
                    level.setBlock(cell.getKey(),cell.getValue(),3);
                }
            } finally {
                for(long key:retained) { var pos=new ChunkPos(key);level.getChunkSource().removeRegionTicket(FULL_ONLY,pos,0,pos); }
                original.close();
            }
        }
    }

    private static Set<Long> paddedChunks(InfrastructurePlan.Facility facility) {
        var result=new LinkedHashSet<Long>();var box=facility.footprint();
        for(int x=(box.minX()-2)>>4;x<=(box.maxX()+2)>>4;x++)
            for(int z=(box.minZ()-2)>>4;z<=(box.maxZ()+2)>>4;z++)result.add(ChunkPos.asLong(x,z));
        return Set.copyOf(result);
    }
    private static void set(Object value,String name,Object replacement)throws ReflectiveOperationException {
        NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(value,name,replacement);
    }
}
