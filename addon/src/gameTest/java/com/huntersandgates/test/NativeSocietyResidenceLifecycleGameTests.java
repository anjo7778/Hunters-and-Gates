package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ResidentialFixtures;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.mixin.CityEntitySectionsAccessor;
import com.huntersandgates.society.mixin.CityResidenceChunkAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored endpoint setup followed by original native section/ticket owners.
 * Section hiding is an explicit native component exercise. Both ticket cases
 * use only their own forced/temporary-read tickets, with no observer PLAYER
 * tickets. Each publishes its declared endpoint sleeper and changes those
 * tickets at one ordinary Pre boundary. The boundary case retains only its
 * original head FULL ticket; the terrain case observes full native retirement.
 * These cases are not natural generation or a second-process world reopen. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyResidenceLifecycleGameTests {
    private static final TicketType<ChunkPos> RETAIN_FULL=TicketType.create("huntersgates_residence_full_fixture",Comparator.comparingLong(ChunkPos::toLong));
    private NativeSocietyResidenceLifecycleGameTests(){}

    @GameTest(template="empty",batch="huntersgates_residence_hidden",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
    public static void sleepingHiddenSectionReusesItsBodyThenNativeRetirementWritesNoCivilianCopy(GameTestHelper helper)throws Exception{
        start(helper,Mode.SECTION);
    }

    @GameTest(template="empty",batch="huntersgates_residence_unload",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
    public static void actualTicketRetirementClearsAnUnavailableHeadAndBothSavedBedHalves(GameTestHelper helper)throws Exception{
        start(helper,Mode.TERRAIN);
    }

    @GameTest(template="empty",batch="huntersgates_residence_boundary",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
    public static void loadedHeadWithUnavailableNativeNeighborsWakesWithoutLoadingOrRelocation(GameTestHelper helper)throws Exception{
        start(helper,Mode.BOUNDARY);
    }

    private enum Mode { SECTION,TERRAIN,BOUNDARY }

    private static void start(GameTestHelper helper,Mode mode)throws Exception{
        var run=new Run(helper,mode);
        try{
            run.prepare();long started=System.nanoTime();
            NativeFixtureReadiness.run(helper,"residence_lifecycle_"+mode.name().toLowerCase(java.util.Locale.ROOT),
                    ()->NativeFixtureReadiness.ready(run.fixture.base.level,run.required,81)
                            &&ResidentialFixtures.units(run.fixture.apartment).stream().flatMap(unit->unit.beds().stream())
                                .allMatch(bed->run.fixture.base.level.getPoiManager().existsAtPosition(PoiTypes.HOME,bed)),
                    240,()->{
                        try{run.tick();}catch(Exception|Error error){
                            throw new AssertionError("Native residence lifecycle failed before cleanup: "+run.describe(),error);
                        }
                    },run::close,()->NativeFixtureReadiness.describe(run.fixture.base.level,run.required,81,started)+"/"+run.describe());
        }catch(Exception|Error failure){run.close();throw failure;}
    }

    private static final class Run implements AutoCloseable {
        final GameTestHelper helper;
        final Mode mode;
        final NativeSocietyResidenceGameTests.Residence fixture;
        final TestHunters observer;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> required=new ArrayList<>();
        final Consumer<ServerTickEvent.Pre> ticketRelease;
        final Consumer<EntityLeaveLevelEvent> leaving;
        final Consumer<ChunkEvent.Unload> unloading;
        CityLifeState.Civilian person;
        Villager body;
        BlockPos bed,foot;
        LevelChunk headChunk,footChunk;
        long gold,ticketReleaseTick=-1;
        Throwable preFailure;
        boolean closed,observerClosed,releaseOnPre,ticketsReleased,retainFull;
        boolean leftSleeping,leftWithoutFull,originalChunkAtLeave,leftBeforeRemoval,headUnloaded,footUnloaded;
        boolean neighborUnavailableAtLeave;
        Vec3 positionAtLeave;
        Entity.RemovalReason removalAtLeave;
        boolean releasedBeforeTerrainSave=true;
        int leaveCount;

        Run(GameTestHelper helper,Mode mode)throws Exception{
            this.helper=helper;this.mode=mode;
            // Put the full-retirement bed across a real chunk boundary. The
            // partial case keeps its bed together beside another chunk edge.
            fixture=new NativeSocietyResidenceGameTests.Residence(helper,mode==Mode.SECTION?0:9,mode==Mode.TERRAIN?9:0);
            observer=mode==Mode.SECTION?TestHunters.unawakened(helper):null;
            ticketRelease=event->{
                if(closed||!releaseOnPre||event.getServer()!=fixture.base.level.getServer())return;
                releaseOnPre=false;
                try{
                    if(mode!=Mode.SECTION){
                        helper.assertTrue(fixture.base.level.players().stream().noneMatch(player->player.distanceToSqr(Vec3.atCenterOf(bed))<128*128),
                                "The isolated ticket endpoint has no nearby player or observer ticket dependency");
                        publishSleeper();
                    }
                    if(mode==Mode.BOUNDARY){
                        fixture.base.level.getChunkSource().addRegionTicket(RETAIN_FULL,headChunk.getPos(),0,headChunk.getPos());retainFull=true;
                    }
                    closeObserver();
                    for(var chunk:forced)fixture.base.level.setChunkForced(chunk.x,chunk.z,false);
                    forced.clear();
                    if(mode!=Mode.SECTION)for(long key:required){
                        var chunk=new ChunkPos(key);
                        // The declared construction and endpoint reads can
                        // leave one-tick UNKNOWN FULL tickets. Remove only
                        // those in this isolated fixture through their native
                        // owner, without changing section visibility or time.
                        fixture.base.level.getChunkSource().removeRegionTicket(TicketType.UNKNOWN,chunk,0,chunk);
                    }
                    ticketReleaseTick=fixture.base.level.getGameTime();ticketsReleased=true;
                }catch(RuntimeException|Error failure){
                    // Report through the test sequence, not the outer native
                    // server event loop, so a failed fixture cannot crash it.
                    preFailure=failure;
                }
            };
            leaving=event->{
                if(event.getEntity()!=body||body==null||mode==Mode.SECTION)return;
                leaveCount++;leftSleeping=body.isSleeping();leftWithoutFull=!fixture.base.level.hasChunkAt(bed);
                originalChunkAtLeave=residentChunk(bed)==headChunk;
                leftBeforeRemoval=!body.isRemoved();
                neighborUnavailableAtLeave=!fixture.base.level.hasChunkAt(bed.east(3));
                positionAtLeave=body.position();removalAtLeave=body.getRemovalReason();
            };
            unloading=event->{
                if(body==null||mode!=Mode.TERRAIN)return;
                if(event.getChunk()==headChunk||event.getChunk()==footChunk){
                    releasedBeforeTerrainSave&=!body.isSleeping()&&!occupied(headChunk,bed)&&!occupied(footChunk,foot);
                    if(event.getChunk()==headChunk)headUnloaded=true;
                    if(event.getChunk()==footChunk)footUnloaded=true;
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,ServerTickEvent.Pre.class,ticketRelease);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,EntityLeaveLevelEvent.class,leaving);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,ChunkEvent.Unload.class,unloading);
        }

        void prepare(){
            var bounds=fixture.apartment.footprint();
            for(int x=Math.floorDiv(bounds.minX(),16)-1;x<=Math.floorDiv(bounds.maxX(),16)+1;x++)
                for(int z=Math.floorDiv(bounds.minZ(),16)-1;z<=Math.floorDiv(bounds.maxZ(),16)+1;z++){
                    var chunk=new ChunkPos(x,z);required.add(chunk.toLong());
                    helper.assertTrue(!fixture.base.level.getForcedChunks().contains(chunk.toLong()),"Lifecycle fixtures own only their new disposable region tickets");
                    fixture.base.level.setChunkForced(x,z,true);forced.add(chunk);
                }
            if(observer!=null){
                observer.player.setPos(Vec3.atBottomCenterOf(fixture.apartment.entrance()));fixture.base.level.addNewPlayer(observer.player);
            }
        }

        void tick()throws Exception{
            if(closed)return;
            if(preFailure!=null)throw new AssertionError("Native fixture Pre setup failed: "+describe(),preFailure);
            if(person==null){
                fixture.base.level.setDayTime(18_000);
                person=fixture.person(0,0);set(person,"routine",CityLifeState.Routine.HOME);set(person,"health",11);
                set(person,"lastRoutineSlot",fixture.base.level.getGameTime()/6_000);fixture.base.state.density(mode==Mode.SECTION?1:0);gold=fixture.base.state.totalGold();
                bed=ResidentialFixtures.units(fixture.apartment).getFirst().beds().getFirst();
                foot=bed.relative(BedBlock.getConnectedDirection(fixture.base.level.getBlockState(bed)));
                headChunk=fixture.base.level.getChunkSource().getChunkNow(bed.getX()>>4,bed.getZ()>>4);
                footChunk=fixture.base.level.getChunkSource().getChunkNow(foot.getX()>>4,foot.getZ()>>4);
                if(mode!=Mode.SECTION){releaseOnPre=true;return;}
                publishSleeper();
                sectionCase();finish();
                return;
            }
            if(!ticketsReleased)return;
            if(mode==Mode.TERRAIN)terrainCase();else boundaryCase();
        }

        void publishSleeper(){
            body=fixture.body(person,bed.east(),true);physical(body);
            helper.assertTrue(body.isSleeping()&&occupied(headChunk,bed)&&occupied(footChunk,foot)
                    &&fixture.base.level.getPoiManager().getFreeTickets(bed)==0,
                    "The original resident begins in native sleep with two occupied bed halves and one real POI reservation");
            helper.assertTrue(body.shouldBeSaved()&&!body.saveAsPassenger(new CompoundTag()),
                    "Native unload selection owns the body, while native serialization declines a duplicate city biography");
        }

        void sectionCase()throws Exception{
            var sections=sections();var chunk=body.chunkPosition();
            try{
                sections.updateChunkStatus(chunk,Visibility.HIDDEN);
                helper.assertTrue(sections.isLoaded(person.id())&&fixture.base.level.getEntity(person.id())==null&&!body.isRemoved(),
                        "The real hidden native section retains the sleeping resident's UUID after visible lookup ends");
                released();
                var counter=Entity.class.getDeclaredField("ENTITY_COUNTER");counter.setAccessible(true);
                var ids=(java.util.concurrent.atomic.AtomicInteger)counter.get(null);int before=ids.get();
                for(int i=0;i<16;i++)materialize();
                helper.assertTrue(ids.get()==before&&!CityLifeService.mayPublishView(fixture.base.level,person.id(),bed),
                        "Residence publication allocates no replacement while the hidden section still owns the original body");
                sections.updateChunkStatus(chunk,Visibility.TICKING);materialize();
                helper.assertTrue(fixture.base.level.getEntity(person.id())==body&&body.getHealth()==11,
                        "Native section reveal reuses the same resident body and health");
                // Position after native wake is its genuine dismount, not a
                // new endpoint placement. Retirement still owns this body.
                sections.updateChunkStatus(body.chunkPosition(),Visibility.HIDDEN);sections.tick();
                helper.assertTrue(body.isRemoved()&&body.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK&&!sections.isLoaded(person.id()),
                        "The actual native section unload retires the original UUID rather than leaving an unsaved hidden body");
                assertNoSerializedCivilian(chunk);unchangedIdentity();
            }finally{
                if(!body.isRemoved())body.discard();
                sections.updateChunkStatus(chunk,Visibility.TICKING);
            }
        }

        void terrainCase()throws Exception{
            if(body.isRemoved())helper.assertTrue(body.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK,
                    "Native terrain acceptance must not be satisfied by proximity discard: "+describe());
            if(leaveCount==0)return;
            helper.assertTrue(leaveCount==1&&leftSleeping&&leftWithoutFull&&originalChunkAtLeave&&leftBeforeRemoval,
                    "The real ticket-demotion leave callback observes an asleep resident, unavailable head and its original unsaved FULL chunk: "+describe());
            released();
            if(!headUnloaded||!footUnloaded||!body.isRemoved()||sections().isLoaded(person.id()))return;
            helper.assertTrue(releasedBeforeTerrainSave,"Both original bed halves are free before each native terrain unload event and save");
            helper.assertTrue(!fixture.base.level.hasChunkAt(bed)&&!fixture.base.level.hasChunkAt(foot)
                    &&fixture.base.level.getChunkSource().getChunkNow(headChunk.getPos().x,headChunk.getPos().z)==null
                    &&!fixture.base.level.areEntitiesLoaded(headChunk.getPos().toLong()),
                    "Original native ticket and section owners complete actual terrain and entity retirement");
            fixture.base.level.getChunkSource().chunkMap.flushWorker();
            for(var position:List.of(bed,foot)){
                var saved=fixture.base.level.getChunkSource().chunkMap.read(new ChunkPos(position)).join().orElseThrow();
                var state=savedBlock(saved,position);
                helper.assertTrue(state.is(Blocks.LIGHT_BLUE_BED)&&!state.getValue(BedBlock.OCCUPIED),
                        "The original native disk save contains the real released bed half, including across the chunk boundary");
            }
            assertNoSerializedCivilian(headChunk.getPos());unchangedIdentity();
            helper.assertTrue(!fixture.base.level.hasChunkAt(bed)&&!fixture.base.level.hasChunkAt(foot),
                    "Native save verification and POI release never reacquire the retired terrain");
            finish();
        }

        void boundaryCase()throws Exception{
            var unavailable=bed.east(3);var cache=fixture.base.level.getChunkSource();
            if(fixture.base.level.hasChunkAt(unavailable)||cache.getChunkNow(unavailable.getX()>>4,unavailable.getZ()>>4)!=null)return;
            helper.assertTrue(fixture.base.level.hasChunkAt(bed)&&residentChunk(bed)==headChunk
                    &&fixture.base.level.getEntity(person.id())==body&&!body.isRemoved()&&body.isSleeping(),
                    "A real FULL-only native ticket retains the original sleeping head while neighboring FULL terrain becomes unavailable");
            var position=body.position();int loaded=cache.getLoadedChunksCount();
            set(person,"destination","pending-workplace");physical(body);
            released();
            helper.assertTrue(body.getPose()==Pose.STANDING&&body.getSleepingPos().isEmpty()&&body.position().equals(position),
                    "The unsafe native dismount search is skipped, with pose/cooldown restored at the resident's actual position");
            helper.assertTrue(cache.getLoadedChunksCount()==loaded&&!fixture.base.level.hasChunkAt(unavailable)
                    &&cache.getChunkNow(unavailable.getX()>>4,unavailable.getZ()>>4)==null,
                    "Boundary wake neither requests unavailable neighbor terrain nor adds a native chunk");
            unchangedIdentity();finish();
        }

        void released(){
            helper.assertTrue(!body.isSleeping()&&body.getSleepingPos().isEmpty()&&!body.getBrain().hasMemoryValue(MemoryModuleType.HOME)
                    &&!occupied(headChunk,bed)&&!occupied(footChunk,foot)&&fixture.base.level.getPoiManager().getFreeTickets(bed)==1,
                    "Residence release frees both native bed halves and exactly one original HOME reservation");
        }

        void unchangedIdentity(){
            helper.assertTrue(fixture.base.state.civilians().size()==24&&fixture.base.state.civilian(person.id())==person
                    &&person.health()==11&&body.getHealth()==11&&fixture.base.state.totalGold()==gold
                    &&fixture.base.data.getHunterProfile(person.id())==null,
                    "Native residence retirement preserves the original biography, actual health and funded money without another population owner");
        }

        void assertNoSerializedCivilian(ChunkPos chunk)throws Exception{
            var storageField=PersistentEntitySectionManager.class.getDeclaredField("permanentStorage");storageField.setAccessible(true);
            var storage=(EntityStorage)storageField.get(sections());storage.flush(true);
            var regionsField=EntityStorage.class.getDeclaredField("simpleRegionStorage");regionsField.setAccessible(true);
            var regions=(SimpleRegionStorage)regionsField.get(storage);
            Optional<CompoundTag> saved=regions.read(chunk).join();
            helper.assertTrue(saved.isEmpty()||!containsIdentity(saved.orElseThrow(),person.id()),
                    "The actual native entity-region save contains no serialized second copy of the city resident");
        }

        void materialize()throws Exception{
            var method=CityLifeService.class.getDeclaredMethod("materialize",net.minecraft.server.MinecraftServer.class,CityLifeState.class,
                    CityLifeState.Civilian.class,InfrastructurePlan.class);method.setAccessible(true);
            method.invoke(null,fixture.base.level.getServer(),fixture.base.state,person,InfrastructureServer.planFor(fixture.base.level).orElseThrow());
        }

        PersistentEntitySectionManager<Entity> sections(){return ((CityEntitySectionsAccessor)(Object)fixture.base.level).hg$entitySections();}
        LevelChunk residentChunk(BlockPos position){
            var holder=((CityResidenceChunkAccessor)(Object)fixture.base.level.getChunkSource().chunkMap).hg$residenceChunk(ChunkPos.asLong(position));
            var chunk=holder==null?null:holder.getChunkIfPresentUnchecked(ChunkStatus.FULL);
            return chunk instanceof LevelChunk loaded?loaded:null;
        }
        String describe(){
            var level=fixture.base.level;
            String result="mode="+mode+"/game_tick="+level.getGameTime()+"/density="+fixture.base.state.density()
                +"/observer_player="+(observer!=null)+"/tickets_released="+ticketsReleased+"/ticket_release_tick="+ticketReleaseTick
                +"/leaves="+leaveCount+"/asleep_at_leave="+leftSleeping+"/head_absent_at_leave="+leftWithoutFull+"/original_chunk_at_leave="+originalChunkAtLeave
                +"/live_at_leave="+leftBeforeRemoval+"/head_unloaded="+headUnloaded+"/foot_unloaded="+footUnloaded
                +"/neighbor_absent_at_leave="+neighborUnavailableAtLeave+"/position_at_leave="+positionAtLeave+"/removal_at_leave="+removalAtLeave
                +"/body="+(body==null?"none":body.getRemovalReason()+"/sleep="+body.isSleeping()+"/position="+body.position()
                    +"/sleeping_pos="+body.getSleepingPos()+"/pose="+body.getPose()+"/body_tick="+body.tickCount
                    +"/home="+body.getBrain().getMemory(MemoryModuleType.HOME));
            if(bed==null)return result;
            var neighbor=bed.east(3);
            return result+"/bed="+bed+"/head_full="+level.hasChunkAt(bed)+"/original_head_chunk="+(residentChunk(bed)==headChunk)
                +"/head_entity_ticking="+level.isPositionEntityTicking(bed)
                +"/neighbor_full="+level.hasChunkAt(neighbor)
                +"/neighbor_chunk_now="+(level.getChunkSource().getChunkNow(neighbor.getX()>>4,neighbor.getZ()>>4)!=null)
                +"/canonical="+(body!=null&&level.getEntity(person.id())==body)+"/section_known="+sections().isLoaded(person.id())
                +"/head_state="+(headChunk==null?"none":headChunk.getBlockState(bed))
                +"/foot_state="+(footChunk==null?"none":footChunk.getBlockState(foot))
                +"/poi_free="+level.getPoiManager().getFreeTickets(bed)+"/destination="+person.destination()
                +"/nearby_players="+level.players().stream().filter(player->player.distanceToSqr(Vec3.atCenterOf(bed))<128*128).count();
        }
        void finish(){close();helper.succeed();}
        void closeObserver(){if(!observerClosed){observerClosed=true;if(observer!=null)observer.close();}}
        @Override public void close(){
            if(closed)return;closed=true;
            NeoForge.EVENT_BUS.unregister(ticketRelease);NeoForge.EVENT_BUS.unregister(leaving);NeoForge.EVENT_BUS.unregister(unloading);
            closeObserver();
            if(body!=null&&!body.isRemoved())body.discard();
            if(retainFull)fixture.base.level.getChunkSource().removeRegionTicket(RETAIN_FULL,headChunk.getPos(),0,headChunk.getPos());
            fixture.close();
            for(var chunk:forced)fixture.base.level.setChunkForced(chunk.x,chunk.z,false);
            forced.clear();
        }
    }

    private static boolean occupied(LevelChunk chunk,BlockPos position){return chunk!=null&&chunk.getBlockState(position).getValue(BedBlock.OCCUPIED);}
    private static void physical(Villager body){body.tickCount=10;CityLifeService.tickPhysical(body);}
    private static void set(Object target,String name,Object value)throws Exception{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
    private static boolean containsIdentity(Tag tag,UUID identity){
        if(tag instanceof CompoundTag compound){
            if(compound.hasUUID("UUID")&&compound.getUUID("UUID").equals(identity))return true;
            for(var key:compound.getAllKeys())if(containsIdentity(compound.get(key),identity))return true;
        }else if(tag instanceof net.minecraft.nbt.ListTag list)for(var value:list)if(containsIdentity(value,identity))return true;
        return false;
    }
    private static BlockState savedBlock(CompoundTag chunk,BlockPos position){
        var sections=chunk.getList("sections",Tag.TAG_COMPOUND);
        for(int i=0;i<sections.size();i++){
            var section=sections.getCompound(i);
            if(section.getByte("Y")!=(position.getY()>>4))continue;
            var palette=PalettedContainer.codecRW(Block.BLOCK_STATE_REGISTRY,BlockState.CODEC,PalettedContainer.Strategy.SECTION_STATES,Blocks.AIR.defaultBlockState())
                    .parse(NbtOps.INSTANCE,section.getCompound("block_states")).getOrThrow();
            return palette.get(position.getX()&15,position.getY()&15,position.getZ()&15);
        }
        throw new AssertionError("Native saved bed section is absent: "+position);
    }
}
