package com.huntersandgates.test;

import com.huntersandgates.food.FoodLivestockCustody;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.ChunkEntities;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;

/** Native custody/output component cuts, not real-time attendance or an abrupt process restart.
 * Two normal commissioning grants reuse one explicitly loaded and restored footprint.
 * Every animal authority comes from the published original Food owner; no ledger
 * census, arbitrary founder count, patched job or permitted-UUID injection is used. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodLivestockCustodyGameTests {
    private static final TicketType<UUID> TICKET=TicketType.create("hg_food_custody_fixture",UUID::compareTo);
    private FoodLivestockCustodyGameTests(){}

    @GameTest(template="empty",batch="food_livestock_custody",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void originalLivestockRetirementRejectsSavedSectionReplayAndInterruptedGrants(GameTestHelper helper){
        var proof=new Proof(helper);
        NativeFixtureReadiness.run(helper,"food_livestock_custody",proof::prepared,200,proof::run,proof::close,proof::diagnostic);
    }

    private static final class Proof {
        final GameTestHelper helper;
        final ServerLevel level;
        final MinecraftServer server;
        final UUID ticket=UUID.randomUUID();
        final BlockPos origin;
        final Path directory;
        final Set<Long> forcedBefore;
        final List<ChunkPos> requested=new ArrayList<>();
        final Map<BlockPos,BlockState> originalBlocks=new LinkedHashMap<>();
        final Set<String> fixtureSites=new LinkedHashSet<>();
        final List<Entity> detachedBodies=new ArrayList<>();
        final List<Consumer<EntityJoinLevelEvent>> listeners=new ArrayList<>();
        final FoodSettings previousSettings;
        final PersistentEntitySectionManager<Entity> entities;
        FoodSavedData owner;
        FoodSavedData.District district;
        FoodDistrictPlan.Site livestock,fishery;
        Mob cow;
        ChunkPos oldChunk,newChunk;
        CompoundTag oldBody;
        CompletableFuture<ChunkEntities<Entity>> oldSection;
        EntityPersistentStorage<Entity> storage;
        boolean closed,constructed,ran;
        int loadedAtReady;

        Proof(GameTestHelper helper){
            this.helper=helper;level=helper.getLevel();server=level.getServer();
            check(level==server.overworld(),"This original-primary component uses the native overworld owner");
            owner=FoodRuntime.data(server);previousSettings=owner.settings();
            check(owner.healthy()&&!previousSettings.enabled()&&owner.districts().isEmpty(),
                    "The disposable component begins with a healthy disabled original Food owner and no previously commissioned fixture districts");
            check(!level.noSave(),"The original world permits native saves");
            var anchor=helper.absolutePos(BlockPos.ZERO);
            origin=new BlockPos(Math.floorDiv(anchor.getX(),16)*16+4096,192,Math.floorDiv(anchor.getZ(),16)*16+4096);
            directory=server.getWorldPath(LevelResource.ROOT).resolve("data");
            forcedBefore=Set.copyOf(level.getForcedChunks());
            entities=((NativeEntitySectionsAccessor)level).huntersgates$nativeEntitySections();
            // The complete normal 19-site plan, including service lanes and
            // native entity lookup margins, intersects exactly 7 x 8 chunks.
            for(int x=Math.floorDiv(origin.getX()-3,16);x<=Math.floorDiv(origin.getX()+88,16);x++)
                for(int z=Math.floorDiv(origin.getZ()-5,16);z<=Math.floorDiv(origin.getZ()+108,16);z++){
                    var chunk=new ChunkPos(x,z);requested.add(chunk);
                    level.getChunkSource().addRegionTicket(TICKET,chunk,2,ticket,true);
                }
            check(requested.size()==56,"The declared native preparation is exactly 56 explicit chunk tickets");
        }

        boolean prepared(){
            if(requested.stream().anyMatch(p->level.getChunkSource().getChunkNow(p.x,p.z)==null))return false;
            var keys=requested.stream().map(ChunkPos::toLong).toList();
            if(!NativeFixtureReadiness.ready(level,keys,origin.getY()+1))return false;
            try{
                if(!constructed){
                    rememberFootprint();
                    district=commission("custody_"+ticket.toString().substring(0,8));
                    check(district.commissioned,"The unmodified construction/commissioning entry finishes the first original district");
                    selectSites(district.id);
                    check(FoodProductionSites.population(level,owner,livestock)==8
                                    &&FoodProductionSites.population(level,owner,fishery)==16,
                            "Only the original eight land animals and sixteen fish are founded");
                    var animals=FoodProductionSites.animals(level,owner,livestock);
                    check(animals.stream().filter(Cow.class::isInstance).count()==3
                                    &&animals.stream().filter(Chicken.class::isInstance).count()==3,
                            "The normal eight-animal grant has exactly three cows, three chickens and two pigs");
                    // This test measures entity custody, not native animal AI.
                    for(var site:List.of(livestock,fishery))FoodProductionSites.animals(level,owner,site).forEach(a->a.setNoAi(true));
                    cow=animals.stream().filter(Cow.class::isInstance).findFirst().orElseThrow();oldChunk=cow.chunkPosition();
                    roundTrip("healthy original founding");savePrimary();
                    var field=PersistentEntitySectionManager.class.getDeclaredField("permanentStorage");field.setAccessible(true);
                    @SuppressWarnings("unchecked") var original=(EntityPersistentStorage<Entity>)field.get(entities);storage=original;
                    entities.saveAll();storage.flush(true);
                    var region=server.getWorldPath(LevelResource.ROOT).resolve("entities")
                            .resolve("r."+oldChunk.getRegionX()+"."+oldChunk.getRegionZ()+".mca");
                    check(Files.isRegularFile(region,LinkOption.NOFOLLOW_LINKS),"The original entity owner writes a real region file before the move");
                    oldSection=storage.loadEntities(oldChunk);constructed=true;
                    owner.settings(new FoodSettings(false,previousSettings.hunger()));
                    com.mojang.logging.LogUtils.getLogger().info("HG_FOOD_CUSTODY_SECTION_READ district={} cow={} old_chunk={} requested_chunks={}",district.id,cow.getUUID(),oldChunk,requested.size());
                }
                // Native entity deserialization may schedule work on the
                // server executor. Do not block that executor with join/get.
                if(!oldSection.isDone())return false;
                var saved=oldSection.join();check(saved.getPos().equals(oldChunk),"The detached read belongs to the original old entity chunk");
                var bodies=saved.getEntities().toList();detachedBodies.addAll(bodies);
                var body=bodies.stream().filter(e->e.getUUID().equals(cow.getUUID())).findFirst().orElseThrow();
                oldBody=new CompoundTag();check(body.save(oldBody)&&body.chunkPosition().equals(oldChunk),
                        "The replay bytes come from the cow's actual saved old section");
                check(FoodLivestockCustody.isStock(body)&&NativeEntityRegistration.contains(level,cow)
                                &&level.getEntity(cow.getUUID())==cow&&body!=cow,
                        "Reading saved entity bytes neither replaces nor re-admits the original live cow");
                loadedAtReady=level.getChunkSource().getLoadedChunksCount();
                return true;
            }catch(Exception failure){throw new IllegalStateException("Native livestock fixture preparation failed",failure);}
        }

        void run(){
            if(ran)return;ran=true;
            try{
                owner.settings(new FoodSettings(true,previousSettings.hunger()));
                cowRetirementAndReplay();
                failedPrimaryRetainsRetirement();
                interruptedAndCompletedBirths();
                pendingNativeSectionsPreservePopulation();
                partialFoundingSpendsItsOriginalGrant();
                check(forcedBefore.equals(Set.copyOf(level.getForcedChunks())),"Custody checks leave the original forced-chunk set unchanged");
                check(level.getChunkSource().getLoadedChunksCount()==loadedAtReady,
                        "All custody/output transitions stay inside the already prepared native chunk scene");
                com.mojang.logging.LogUtils.getLogger().info("HG_FOOD_LIVESTOCK_CUSTODY_PASS cow={} old_chunk={} moved_chunk={} explicit_chunks={} loaded_chunks={} scope=owner_rehydration_component_not_process_restart",cow.getUUID(),oldChunk,newChunk,requested.size(),loadedAtReady);
                close();helper.succeed();
            }catch(Exception failure){throw new IllegalStateException("Native livestock custody component failed",failure);}
        }

        void cowRetirementAndReplay() throws Exception{
            var harvest=recipe("herd_harvest");var ids=members(livestock);
            // Withdraw only the actual finite commissioning inputs to select
            // the canonical meat job without creating a new recipe or stock.
            for(var entry:Map.copyOf(owner.economy().business(livestock.id()).stock()).entrySet())
                check(owner.economy().exportStock(livestock.id(),entry.getKey(),entry.getValue()),"Finite commissioning inputs leave the isolated job selector");
            var gate=new JobGate(livestock,harvest);long money=owner.economy().totalMoney();
            reserve(gate);long ready=owner.economy().productionReservationReadyAt(livestock.id(),harvest);
            advance(ready,gate);
            check(owner.economy().hasProductionReservation(livestock.id(),harvest)
                            &&owner.economy().totalMoney()==money,
                    "The canonical ready job has an original paid rancher and conserves the original money supply");
            check(owner.economy().business(livestock.id()).balance()<3000,"Original wages are debited before native meat output");
            boolean saving=level.noSave;
            try{level.noSave=true;check(!FoodProductionSites.commitProduction(level,owner,livestock,harvest),"A disabled original save owner denies native consumption");}
            finally{level.noSave=saving;}
            owner.settings(new FoodSettings(false,previousSettings.hunger()));
            check(!FoodProductionSites.commitProduction(level,owner,livestock,harvest),"Disabled Food denies production without deleting active stock");
            owner.settings(new FoodSettings(true,previousSettings.hunger()));
            for(var unavailable:List.of(new FoodSavedData(),FoodSavedData.unreadableFile())){
                check(!FoodProductionSites.commitProduction(level,unavailable,livestock,harvest)
                                &&FoodProductionSites.population(level,unavailable,livestock)==-1,
                        "An unknown or quarantined owner supplies neither production permission nor a zero-population observation");
            }
            check(ids.equals(members(livestock))&&cow.isAlive(),"Rejected ownership and save controls preserve all original native UUIDs");
            var moved=livestock.floorOrigin().offset(1,1,3);cow.setPos(Vec3.atBottomCenterOf(moved));newChunk=cow.chunkPosition();
            check(!oldChunk.equals(newChunk)&&livestock.contains(cow.blockPosition())&&level.noCollision(cow)
                            &&NativeEntityRegistration.contains(level,cow),
                    "The exact original cow moves across a loaded native chunk boundary within its unchanged original premises");
            int drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,livestock.bounds()).size();
            final FoodSavedData[] retirement={null};
            gate.afterSuccess=()->{
                check(cow.isRemoved()&&FoodProductionSites.animals(level,owner,livestock).stream().filter(Cow.class::isInstance).count()==2,
                        "One actual cow is consumed and its two native breeding cows remain");
                check(owner.economy().hasProductionReservation(livestock.id(),harvest)
                                &&!FoodProductionSites.commitProduction(level,owner,livestock,harvest),
                        "Even while the same paid job is still ready, the two-cow breeding floor denies a second harvest");
                retirement[0]=primary();
            };
            gate.commit=true;advance(owner.economy().now()+100,gate);gate.commit=false;
            check(gate.completed==1&&stock(livestock,"minecraft:beef")==3&&stock(livestock,"minecraft:leather")==1,
                    "The original paid job credits exactly three beef and one leather after native retirement");
            check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,livestock.bounds()).size()==drops,
                    "Ledger meat output does not also create native dropped meat");
            check(retirement[0]!=null&&!retirement[0].livestockRoster(livestock.id()).members().containsKey(cow.getUUID())
                            &&retirement[0].livestockRoster(livestock.id()).members().size()==7
                            &&retirement[0].economy().productionReservationReadyAt(livestock.id(),harvest)==ready
                            &&retirement[0].economy().business(livestock.id()).stock().getOrDefault("minecraft:beef",0)==0,
                    "Detached original-primary evidence retires the cow before the pending job's output credit");
            // This exact original-primary cut loses the just-completed unsaved
            // output. It may not restore animal authority to recover that loss.
            publishPrimary(retirement[0]);
            owner.settings(new FoodSettings(false,previousSettings.hunger()));
            var replay=oldCow();
            check(!level.addFreshEntity(replay)&&!NativeEntityRegistration.contains(level,replay)
                            &&level.getEntity(cow.getUUID())==null,
                    "The real native join rejects the old-section cow after primary rehydration even with Food disabled");
            owner.settings(new FoodSettings(true,previousSettings.hunger()));
            // Separate existing-loaded control: admit the body without the
            // legacy stock marker, then restore its original saved marker.
            // This represents a body already admitted before custody could
            // observe it; it does not bypass the tagged native join event.
            var alreadyLoaded=oldCow();alreadyLoaded.getPersistentData().remove(FoodLivestockCustody.STOCK_KEY);
            check(level.addFreshEntity(alreadyLoaded)&&NativeEntityRegistration.contains(level,alreadyLoaded),
                    "The existing-loaded regression begins with an actual registered native body");
            alreadyLoaded.getPersistentData().putBoolean(FoodLivestockCustody.STOCK_KEY,true);
            check(FoodProductionSites.population(level,owner,livestock)==7&&alreadyLoaded.isRemoved()
                            &&!NativeEntityRegistration.contains(level,alreadyLoaded),
                    "Observation removes an already loaded stale cow without adopting its UUID");
            var replayGate=new JobGate(livestock,harvest);replayGate.commit=true;
            advance(owner.economy().now()+100,replayGate);
            check(replayGate.completed==0&&stock(livestock,"minecraft:beef")==0
                            &&FoodProductionSites.population(level,owner,livestock)==7
                            &&members(livestock).stream().allMatch(ids::contains),
                    "The replayable old job cannot mint replacement meat or replacement native animals");
            check(!FoodLivestockCustody.found(level,owner,livestock),"A saved founded site never refills missing original animals");
            roundTrip("retired cow primary");
        }

        void failedPrimaryRetainsRetirement() throws Exception{
            var harvest=recipe("poultry_harvest");var gate=new JobGate(livestock,harvest);
            reserve(gate);advance(owner.economy().productionReservationReadyAt(livestock.id(),harvest),gate);
            check(owner.economy().hasProductionReservation(livestock.id(),harvest),"The failure control uses an actual ready paid poultry job");
            var selected=FoodProductionSites.animals(level,owner,livestock).stream().filter(Chicken.class::isInstance).findFirst().orElseThrow();
            var before=members(livestock);savePrimary();var beforePrimary=rawPrimary();
            var observer=new SaveFailure(directory);observer.start();((Logger)LogManager.getRootLogger()).addAppender(observer);
            try(var denial=denyOriginalPrimaryWrite(directory,helper)){
                gate.commit=true;advance(owner.economy().now()+100,gate);gate.commit=false;
                check(gate.completed==0&&owner.economy().hasProductionReservation(livestock.id(),harvest),
                        "An actual failed original-primary write leaves the original paid job uncompleted");
                check(observer.failures.get()>0,"The original SavedData/IOUtilities writer reports its actual native filesystem write refusal");
                check(selected.isAlive()&&NativeEntityRegistration.contains(level,selected)
                                &&!members(livestock).contains(selected.getUUID())&&members(livestock).size()==before.size()-1
                                &&stock(livestock,"minecraft:chicken")==0&&owner.isDirty(),
                        "Failed persistence retains retirement and the unconsumed body but grants no chicken output");
                check(beforePrimary.equals(rawPrimary())&&primary().livestockRoster(livestock.id()).members().keySet().equals(before),
                        "The failed atomic write leaves the earlier original primary unchanged");
            }finally{
                ((Logger)LogManager.getRootLogger()).removeAppender(observer);observer.stop();
            }
            check(!FoodLivestockCustody.productionAllowed(level,owner,livestock),
                    "A live/disk retirement mismatch holds further native production after write-denial recovery");
            savePrimary();
            check(FoodLivestockCustody.productionAllowed(level,owner,livestock),"A normal exact primary save releases the conservative hold");
            FoodProductionSites.animals(level,owner,livestock);
            check(selected.isRemoved()&&!members(livestock).contains(selected.getUUID())&&stock(livestock,"minecraft:chicken")==0,
                    "Loaded stale-body reconciliation honors the durable retirement without recovering lost output");
        }

        void interruptedAndCompletedBirths() throws Exception{
            var birth=recipe("fish_breeding");var initial=members(fishery);var gate=new JobGate(fishery,birth);
            int buckets=stock(fishery,"minecraft:bucket");
            check(buckets>0&&owner.economy().exportStock(fishery.id(),"minecraft:bucket",buckets),
                    "Only the original finite buckets are withdrawn so water filling cannot precede this birth reservation");
            int originalKelp=stock(fishery,"minecraft:kelp");reserve(gate);
            long stamp=owner.economy().productionReservationReadyAt(fishery.id(),birth);
            check(stock(fishery,"minecraft:kelp")==originalKelp-2,"The original two kelp are paid into the native birth job once");
            var attempted=new ArrayList<Entity>();
            Consumer<EntityJoinLevelEvent> interrupt=event->{
                if(isNewStock(event,fishery,initial)){attempted.add(event.getEntity());if(attempted.size()==2)event.setCanceled(true);}
            };
            listen(interrupt);
            try{gate.commit=true;advance(stamp,gate);}finally{unlisten(interrupt);gate.commit=false;}
            check(attempted.size()==2&&attempted.stream().allMatch(Entity::isRemoved)
                            &&members(fishery).equals(initial)&&FoodProductionSites.population(level,owner,fishery)==16
                            &&owner.economy().productionReservationReadyAt(fishery.id(),birth)==stamp&&gate.completed==0,
                    "A rejected second fish admission removes both tentative bodies and retains the original paid job");
            check(stock(fishery,"minecraft:kelp")==originalKelp-2,"Interrupted birth neither refunds nor charges a second finite input reservation");
            savePrimary();
            check(primary().livestockRoster(fishery.id()).members().keySet().equals(initial),"Original primary readback preserves no partially admitted newborn UUID");
            var born=new ArrayList<Entity>();var snapshots=new ArrayList<FoodSavedData>();
            Consumer<EntityJoinLevelEvent> observe=event->{
                if(!isNewStock(event,fishery,initial))return;
                born.add(event.getEntity());
                check(owner.livestockRoster(fishery.id()).members().containsKey(event.getEntity().getUUID()),
                        "Live tentative authority admits only the original paid birth batch");
                check(!FoodProductionSites.commitProduction(level,owner,fishery,birth),"A reentrant native join cannot perform the same site's birth twice");
                var tag=owner.save(new CompoundTag(),level.registryAccess());var snapshot=FoodSavedData.load(tag,level.registryAccess());snapshots.add(snapshot);
                check(tag.getInt("schema")==3&&snapshot.healthy()
                                &&snapshot.livestockRoster(fishery.id()).members().keySet().equals(initial)
                                &&snapshot.economy().productionReservationReadyAt(fishery.id(),birth)==stamp,
                        "A mid-join schema-three snapshot excludes tentative newborns while retaining the exact original pending job");
            };
            listen(observe);
            try{gate.commit=true;advance(owner.economy().now()+100,gate);}finally{unlisten(observe);gate.commit=false;}
            check(born.size()==2&&snapshots.size()==2&&gate.completed==1
                            &&born.stream().allMatch(e->e.isAlive()&&NativeEntityRegistration.contains(level,e))
                            &&FoodProductionSites.population(level,owner,fishery)==18
                            &&owner.economy().productionReservationReadyAt(fishery.id(),birth)!=stamp,
                    "Exactly two real newborns become permanent only after their original paid job completes");
            var completed=roundTrip("completed original fish birth");
            check(completed.livestockRoster(fishery.id()).members().size()==18
                            &&born.stream().allMatch(e->completed.livestockRoster(fishery.id()).members().containsKey(e.getUUID())),
                    "The completed-job schema-three snapshot retains exactly the admitted newborn UUIDs");
            savePrimary();
            check(primary().livestockRoster(fishery.id()).equals(owner.livestockRoster(fishery.id())),
                    "The original native primary persists the same completed birth roster");
        }

        void partialFoundingSpendsItsOriginalGrant() throws Exception{
            discardFixtureBodies();restoreFootprint();
            String id="partial_"+ticket.toString().substring(0,8);
            String herd=FoodEconomy.businessId(id,FoodEconomy.BusinessKind.LIVESTOCK);
            var attempts=new ArrayList<Entity>();
            Consumer<EntityJoinLevelEvent> interrupt=event->{
                var body=event.getEntity();
                if(body.level()==level&&FoodLivestockCustody.isStock(body)&&herd.equals(body.getPersistentData().getString(FoodLivestockCustody.SITE_KEY))){
                    attempts.add(body);if(attempts.size()==2)event.setCanceled(true);
                }
            };
            listen(interrupt);FoodSavedData.District partial;
            try{partial=commission(id);}finally{unlisten(interrupt);}
            var site=partial.plan().site(herd);
            check(!partial.commissioned&&attempts.size()==2&&attempts.stream().allMatch(Entity::isRemoved)
                            &&owner.hasLivestockRoster(herd)&&owner.livestockRoster(herd).members().isEmpty()
                            &&FoodProductionSites.observedAnimals(level,site).isEmpty(),
                    "Interrupted original founding spends its exact grant and retains an initialized empty roster");
            check(!FoodLivestockCustody.found(level,owner,site),"The same unfinished original district cannot reissue a spent founder grant");
            var snapshot=roundTrip("interrupted founder grant");
            check(snapshot.hasLivestockRoster(herd)&&snapshot.livestockRoster(herd).members().isEmpty(),
                    "An initialized empty roster survives healthy schema-three roundtrip");
            savePrimary();publishPrimary(primary());
            site=owner.districts().stream().filter(d->d.id.equals(id)).findFirst().orElseThrow().plan().site(herd);
            check(!FoodLivestockCustody.found(level,owner,site)&&FoodProductionSites.observedAnimals(level,site).isEmpty(),
                    "Rehydrating the exact original primary cannot refill the interrupted founding grant");
        }

        void pendingNativeSectionsPreservePopulation() throws Exception{
            // Select only an empty original observation-margin chunk. Native
            // unload then records that empty section, so reloading needs no
            // main-thread-blocking deserialization or animal replacement.
            var bounds=livestock.bounds().inflate(2);ChunkPos empty=null;
            for(int x=Math.floorDiv((int)Math.floor(bounds.minX),16);x<=Math.floorDiv((int)Math.ceil(bounds.maxX)-1,16)&&empty==null;x++)
                for(int z=Math.floorDiv((int)Math.floor(bounds.minZ),16);z<=Math.floorDiv((int)Math.ceil(bounds.maxZ)-1,16);z++){
                    var candidate=new ChunkPos(x,z);
                    var volume=new net.minecraft.world.phys.AABB(x*16,level.getMinBuildHeight(),z*16,x*16+16,level.getMaxBuildHeight(),z*16+16);
                    if(level.getEntitiesOfClass(Entity.class,volume).isEmpty()){empty=candidate;break;}
                }
            check(empty!=null&&requested.contains(empty),"A real empty section already lies inside the declared native observation margin");
            int before=owner.economy().business(livestock.id()).population();
            var observe=FoodRuntime.class.getDeclaredMethod("observeAnimals",MinecraftServer.class,FoodSavedData.class);observe.setAccessible(true);
            try{
                entities.updateChunkStatus(empty,Visibility.HIDDEN);entities.tick();
                check(level.hasChunk(empty.x,empty.z)&&!entities.areEntitiesLoaded(empty.toLong())
                                &&FoodProductionSites.population(level,owner,livestock)==-1,
                        "Actually unloaded native entity data is unknown while the original block chunk remains loaded");
                observe.invoke(null,server,owner);
                check(owner.economy().business(livestock.id()).population()==before,
                        "Original animal observation does not collapse the model population while native entity data is unavailable");
                entities.updateChunkStatus(empty,Visibility.TICKING);
                check(!entities.areEntitiesLoaded(empty.toLong())&&FoodProductionSites.population(level,owner,livestock)==-1,
                        "The native pending entity-read state remains unknown until its original load queue is processed");
                observe.invoke(null,server,owner);
                check(owner.economy().business(livestock.id()).population()==before,
                        "Pending native section IO cannot be misread as the loss of all original animals");
            }finally{
                entities.updateChunkStatus(empty,Visibility.TICKING);entities.tick();
            }
            check(entities.areEntitiesLoaded(empty.toLong())&&FoodLivestockCustody.entitiesLoaded(level,livestock),
                    "The original native empty-section load queue restores complete observation without adding an animal");
        }

        FoodSavedData.District commission(String id) throws Exception{
            owner.settings(new FoodSettings(true,previousSettings.hunger()));
            try(var player=TestHunters.unawakened(helper)){
                player.player.setPos(origin.getX()-8,origin.getY(),origin.getZ()-8);
                var players=server.getPlayerList();var profile=player.player.getGameProfile();
                var operators=players.getOps();var previousOperator=operators.get(profile);
                try{
                    // GameTestServer's default operator level is zero. Grant
                    // this fixture profile an explicit, temporary level-two
                    // entry in the original list, honoring the native event.
                    // ServerPlayer and FoodRuntime still read normal authority.
                    check(!EventHooks.onPermissionChanged(profile,2,players),
                            "The native permission-change event permits the temporary fixture operator");
                    operators.add(new ServerOpListEntry(profile,2,false));
                    var entry=operators.get(profile);
                    boolean authorized=entry!=null&&entry.getLevel()==2&&player.player.hasPermissions(2)&&FoodRuntime.operator(player.player);
                    String response=FoodRuntime.commission(player.player,id);
                    String detail="district="+id+" response=\""+response+"\" default_op_level="+server.getOperatorUserPermissionLevel()
                            +" entry_level="+(entry==null?"missing":entry.getLevel())+" effective_level="+server.getProfilePermissions(profile)
                            +" listed_op="+players.isOp(profile)+" food_operator="+FoodRuntime.operator(player.player)
                            +" published_owner="+(FoodRuntime.data(server)==owner)+" healthy_owner="+owner.healthy()+" districts="+owner.districts().size()
                            +" expected_origin="+origin.toShortString()+" actual_origin="+player.player.blockPosition().offset(8,0,8).toShortString()
                            +" loaded_chunks="+level.getChunkSource().getLoadedChunksCount()+" forced_chunks="+level.getForcedChunks().size();
                    if(!response.startsWith("Food district queued:")){
                        var rejected=new FoodSavedData.District(id,level.dimension().location().toString(),player.player.blockPosition().offset(8,0,8));
                        var approval=FoodDistrictBuilder.preflight(level,rejected.plan());
                        detail+=" preflight_allowed="+approval.allowed()+" preflight_reason=\""+approval.reason()+"\" preflight_obstruction="
                                +(approval.obstruction()==null?"none":approval.obstruction().toShortString())+" preflight_blocks="+approval.totalBlocks();
                    }
                    System.out.println("HG_FOOD_CUSTODY_COMMISSION "+detail);
                    check(authorized&&response.startsWith("Food district queued:"),
                            "The ordinary operator commission approves the complete empty district: "+detail);
                }finally{
                    if(previousOperator==null)operators.remove(profile);else operators.add(previousOperator);
                }
            }
            var draft=owner.districts().stream().filter(d->d.id.equals(id)).findFirst().orElseThrow();
            check(draft.plan().sites().size()==19&&draft.origin.equals(origin),"The actual saved draft retains the normal nineteen-site plan");
            draft.plan().sites().forEach(s->fixtureSites.add(s.id()));
            var build=FoodRuntime.class.getDeclaredMethod("buildPending",MinecraftServer.class,FoodSavedData.class);build.setAccessible(true);
            int bound=(draft.plan().placements().size()+255)/256+1;
            for(int i=0;i<bound&&draft.nextBlock<draft.plan().placements().size();i++){
                int before=draft.nextBlock;build.invoke(null,server,owner);
                check(draft.nextBlock>before&&draft.nextBlock-before<=256,"The original bounded construction cursor advances without bypassing placement");
            }
            check(draft.nextBlock==draft.plan().placements().size(),"The actual original placement cursor reaches its declared endpoint");
            return draft;
        }

        void selectSites(String id){
            district=owner.districts().stream().filter(d->d.id.equals(id)).findFirst().orElseThrow();
            livestock=district.plan().site(FoodEconomy.businessId(id,FoodEconomy.BusinessKind.LIVESTOCK));
            fishery=district.plan().site(FoodEconomy.businessId(id,FoodEconomy.BusinessKind.FISHERY));
        }
        void reserve(JobGate gate){
            advance(owner.economy().now()+100,gate);
            check(owner.economy().productionReservationReadyAt(gate.site.id(),gate.recipe)>=0,"The unchanged scheduler reserves the intended canonical paid job: "+gate.recipe.id());
        }
        void advance(long now,JobGate gate){
            check(now>=owner.economy().now(),"The component advances only the original domain clock");
            // Bounded original scheduler visits; no business/job timestamps or
            // wage records are rewritten, and native world time is unchanged.
            for(int i=0;i<4;i++)owner.economy().tick(now,128,gate);
        }
        final class JobGate implements FoodEconomy.WorkGate {
            final FoodDistrictPlan.Site site;final FoodCatalog.Recipe recipe;
            boolean commit;int completed;Runnable afterSuccess=()->{};
            JobGate(FoodDistrictPlan.Site site,FoodCatalog.Recipe recipe){this.site=site;this.recipe=recipe;}
            public boolean workAllowed(FoodEconomy.BusinessView business){return business.id().equals(site.id());}
            public boolean canWork(FoodEconomy.WorkerView worker){return worker.businessId().equals(site.id())&&worker.role()==recipe.role();}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){return true;}
            public boolean pickupAllowed(FoodEconomy.ShipmentView shipment){return false;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){return false;}
            public boolean customerPresent(UUID customer,String business){return false;}
            public boolean citizenCanEat(UUID citizen){return false;}
            public boolean commitProduction(FoodEconomy.BusinessView business,FoodCatalog.Recipe candidate){
                if(!commit||!candidate.equals(recipe)||!business.id().equals(site.id()))return false;
                boolean result=FoodProductionSites.commitProduction(level,owner,site,candidate);
                if(result){completed++;afterSuccess.run();}return result;
            }
        }

        FoodSavedData roundTrip(String reason){
            var tag=owner.save(new CompoundTag(),level.registryAccess());var loaded=FoodSavedData.load(tag,level.registryAccess());
            check(tag.getInt("schema")==3&&loaded.healthy()&&sameSnapshot(tag,loaded.save(new CompoundTag(),level.registryAccess()))
                            &&owner.economy().toJson().equals(loaded.economy().toJson())&&owner.livestockRosters().equals(loaded.livestockRosters()),
                    "Healthy schema-three roundtrip preserves original plans, founded flags, inner economy and exact rosters: "+reason);
            return loaded;
        }
        void savePrimary(){
            var expected=owner.save(new CompoundTag(),level.registryAccess());owner.setDirty();server.overworld().getDataStorage().save();IOUtilities.waitUntilIOWorkerComplete();
            check(!owner.isDirty()&&expected.equals(rawPrimary())&&primary().healthy(),"The original SavedData owner writes and independently rereads its exact native primary");
        }
        CompoundTag rawPrimary(){return PrimarySavedDataCheckpoint.read(directory.resolve(FoodSavedData.NAME+".dat"),32L*1024*1024)
                .orElseThrow(()->new AssertionError("Original Food primary bytes are unavailable"));}
        FoodSavedData primary(){return FoodSavedData.readPrimary(directory,level.registryAccess()).orElseThrow(()->new AssertionError("Original healthy Food primary is unavailable"));}
        boolean sameSnapshot(CompoundTag left,CompoundTag right){
            var leftOuter=left.copy();var rightOuter=right.copy();leftOuter.remove("economy");rightOuter.remove("economy");
            var a=FoodSavedData.load(left,level.registryAccess());var b=FoodSavedData.load(right,level.registryAccess());
            // Existing economy decoding may reorder JSON object keys. Every
            // typed outer field remains exact; compare the entire decoded
            // inner economy rather than treating key order as state.
            return leftOuter.equals(rightOuter)&&a.healthy()&&b.healthy()&&a.economy().toJson().equals(b.economy().toJson());
        }
        @SuppressWarnings("unchecked") void publishPrimary(FoodSavedData reloaded) throws Exception{
            check(reloaded.healthy()&&sameSnapshot(reloaded.save(new CompoundTag(),level.registryAccess()),rawPrimary()),
                    "Only the exact detached original primary may be rebound for this owner-rehydration component");
            var field=FoodRuntime.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            ((Map<MinecraftServer,FoodSavedData>)field.get(null)).put(server,reloaded);
            server.overworld().getDataStorage().set(FoodSavedData.NAME,reloaded);owner=reloaded;
            check(FoodRuntime.data(server)==owner&&FoodSavedData.readExisting(server.overworld().getDataStorage(),directory)==owner,
                    "Both original authority lookups publish the exact native primary instance");
            selectSites(district.id);
        }
        Entity oldCow(){
            var body=EntityType.loadEntityRecursive(oldBody.copy(),level,e->e);
            check(body!=null&&body.getUUID().equals(cow.getUUID())&&body.chunkPosition().equals(oldChunk),"The native decoder restores the identical old-section cow UUID and location");
            detachedBodies.add(body);return body;
        }
        Set<UUID> members(FoodDistrictPlan.Site site){return Set.copyOf(owner.livestockRoster(site.id()).members().keySet());}
        int stock(FoodDistrictPlan.Site site,String item){return owner.economy().business(site.id()).stock().getOrDefault(item,0);}
        boolean isNewStock(EntityJoinLevelEvent event,FoodDistrictPlan.Site site,Set<UUID> original){
            var body=event.getEntity();return body.level()==level&&FoodLivestockCustody.isStock(body)
                    &&site.id().equals(body.getPersistentData().getString(FoodLivestockCustody.SITE_KEY))&&!original.contains(body.getUUID());
        }
        void listen(Consumer<EntityJoinLevelEvent> listener){NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,EntityJoinLevelEvent.class,listener);listeners.add(listener);}
        void unlisten(Consumer<EntityJoinLevelEvent> listener){NeoForge.EVENT_BUS.unregister(listener);listeners.remove(listener);}
        void rememberFootprint(){
            for(int x=-3;x<=88;x++)for(int z=-5;z<=108;z++)for(int y=-2;y<=6;y++){
                var point=origin.offset(x,y,z);originalBlocks.put(point,level.getBlockState(point));
            }
        }
        void restoreFootprint(){
            originalBlocks.forEach((point,state)->{if(!level.getBlockState(point).equals(state))level.setBlock(point,state,2);});
        }
        void discardFixtureBodies(){
            var bounds=new net.minecraft.world.phys.AABB(Vec3.atLowerCornerOf(origin.offset(-3,-2,-5)),Vec3.atLowerCornerOf(origin.offset(89,7,109)));
            for(var body:level.getEntitiesOfClass(Mob.class,bounds,FoodLivestockCustody::isStock))
                if(fixtureSites.contains(body.getPersistentData().getString(FoodLivestockCustody.SITE_KEY)))body.discard();
        }
        void check(boolean value,String message){helper.assertTrue(value,message);}
        String diagnostic(){return "chunks="+requested.size()+"/constructed="+constructed+"/section_done="+(oldSection!=null&&oldSection.isDone())+"/origin="+origin;}
        void close(){
            if(closed)return;closed=true;
            try{
                for(var listener:List.copyOf(listeners))unlisten(listener);
                owner.settings(previousSettings);discardFixtureBodies();detachedBodies.forEach(Entity::discard);restoreFootprint();
                // Keep the component's original finite history; cleanup never
                // rewinds a durable retirement or restores an obsolete owner.
                owner.setDirty();server.overworld().getDataStorage().save();IOUtilities.waitUntilIOWorkerComplete();
            }finally{requested.forEach(chunk->level.getChunkSource().removeRegionTicket(TICKET,chunk,2,ticket,true));}
        }
    }

    private static FoodCatalog.Recipe recipe(String name){return FoodCatalog.recipes().stream().filter(r->r.id().equals("huntersgates:"+name)).findFirst().orElseThrow();}
    /** Genuine original-primary write refusal in this fixture's private
     * directory. POSIX retains its exact permission control. Windows holds
     * the original primary against replacement using native sharing flags;
     * no ACL, security setting, writer mock or economy behavior is changed. */
    private static AutoCloseable denyOriginalPrimaryWrite(Path directory,GameTestHelper helper)throws Exception{
        if(Files.getFileStore(directory).supportsFileAttributeView("posix")){
            var permissions=Set.copyOf(Files.getPosixFilePermissions(directory,LinkOption.NOFOLLOW_LINKS));
            var denied=EnumSet.copyOf(permissions);denied.removeAll(Set.of(PosixFilePermission.OWNER_WRITE,PosixFilePermission.GROUP_WRITE,PosixFilePermission.OTHERS_WRITE));
            boolean retained=false;
            try{
                Files.setPosixFilePermissions(directory,denied);boolean blocked=false;
                try{var probe=Files.createTempFile(directory,"custody-permission-probe-",".tmp");Files.delete(probe);}
                catch(AccessDeniedException expected){blocked=true;}
                helper.assertTrue(blocked,"The real filesystem denies native temporary-file creation; a privileged process cannot qualify this failure");
                retained=true;return ()->Files.setPosixFilePermissions(directory,permissions);
            }finally{if(!retained)Files.setPosixFilePermissions(directory,permissions);}
        }
        helper.assertTrue(Files.getFileStore(directory).supportsFileAttributeView("dos"),"This filesystem has no supported genuine original-primary write-denial control");
        var primary=directory.resolve(FoodSavedData.NAME+".dat");
        helper.assertTrue(Files.isRegularFile(primary,LinkOption.NOFOLLOW_LINKS),"The native sharing control requires its exact original regular primary");
        var probe=directory.resolve("custody-primary-replacement-probe.dat");
        helper.assertTrue(!Files.exists(probe,LinkOption.NOFOLLOW_LINKS),"Preserve any earlier primary-denial probe");
        var channel=java.nio.channels.FileChannel.open(primary,java.nio.file.StandardOpenOption.READ,
                com.sun.nio.file.ExtendedOpenOption.NOSHARE_WRITE,com.sun.nio.file.ExtendedOpenOption.NOSHARE_DELETE);
        boolean retained=false;
        try{
            boolean blocked=false,moved=false;
            try{Files.move(primary,probe,java.nio.file.StandardCopyOption.ATOMIC_MOVE);moved=true;}
            catch(java.nio.file.FileSystemException expected){
                helper.assertTrue(expected.getFile()!=null&&expected.getOtherFile()!=null
                        &&Path.of(expected.getFile()).toAbsolutePath().normalize().equals(primary.toAbsolutePath().normalize())
                        &&Path.of(expected.getOtherFile()).toAbsolutePath().normalize().equals(probe.toAbsolutePath().normalize()),
                        "The native Windows refusal must identify exactly the held primary and its private replacement probe");
                blocked=true;
            }
            finally{
                if(moved){channel.close();Files.move(probe,primary,java.nio.file.StandardCopyOption.ATOMIC_MOVE);}
            }
            helper.assertTrue(blocked,"The real Windows filesystem must deny original-primary replacement while its native handle is held");
            retained=true;return channel;
        }finally{if(!retained)channel.close();}
    }

    private static final class SaveFailure extends AbstractAppender {
        final Path directory;final AtomicInteger failures=new AtomicInteger();
        SaveFailure(Path directory){super("food-livestock-save-failure-"+UUID.randomUUID(),null,null,true);this.directory=directory.toAbsolutePath().normalize();}
        @Override public void append(LogEvent event){
            if(!(event.getThrown() instanceof java.nio.file.FileSystemException exception)||exception.getFile()==null)return;
            boolean denied=exception instanceof AccessDeniedException;
            boolean sharing=System.getProperty("os.name","").startsWith("Windows")&&exception.getOtherFile()!=null
                    &&Path.of(exception.getOtherFile()).toAbsolutePath().normalize().equals(directory.resolve(FoodSavedData.NAME+".dat"));
            if(!denied&&!sharing)return;
            var path=Path.of(exception.getFile()).toAbsolutePath().normalize();
            if(!directory.equals(path.getParent())||!path.getFileName().toString().startsWith(FoodSavedData.NAME+".dat")
                    ||!path.getFileName().toString().endsWith(".neoforge-tmp"))return;
            var stack=Arrays.stream(exception.getStackTrace()).map(StackTraceElement::toString).toList();
            if(stack.stream().anyMatch(row->row.contains("net.neoforged.neoforge.common.IOUtilities.atomicWrite"))
                    &&stack.stream().anyMatch(row->row.contains("net.minecraft.world.level.saveddata.SavedData.lambda$save$")))failures.incrementAndGet();
        }
    }
}
