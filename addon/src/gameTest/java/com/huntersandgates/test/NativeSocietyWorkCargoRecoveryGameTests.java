package com.huntersandgates.test;

import com.huntersandgates.citylife.*;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite original custody and actual native death/visibility components.
 * Their declared endpoint fixtures do not certify travel or crash atomicity. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkCargoRecoveryGameTests {
    private static final String BATCH="huntersgates_city_work_cargo_recovery";
    @GameTest(template="empty",batch=BATCH+"_repair",timeoutTicks=160)
    public static void deceasedRepairEngineerDropsOnlyTheOriginalUnpaidItem(GameTestHelper h)throws Exception{
        var f=new RepairFixture(h);f.authorOriginalDropFloor();observe("repair","before_readiness",f.level,f.state,f.body,f.origin,f.area,f.material,-1);
        var retained=RetainedDeathArea.retain("repair",f.level,f.state,f.body,f.area,f.material,f::close);
        retained.whenReady(h,()->{
        f.captureMoney();
        observe("repair","before_kill",f.level,f.state,f.body,f.origin,f.area,f.material,-1);f.body.kill();
        h.runAfterDelay(30,()->{
            try{
                observe("repair","before_death_assertion",f.level,f.state,f.body,f.origin,f.area,f.material,-1);
                h.assertTrue(f.body.isRemoved()&&f.job.repairCargo()==null&&f.job.repairWorker()==null
                        &&!f.job.complete()&&f.job.cursor()==0&&f.job.restored()==0&&f.origin.isEmpty()
                        &&f.dropped()==1&&f.state.totalGold()==f.money&&f.state.publicBalance(0)==f.treasury,
                        "Confirmed native death releases exactly the original unpaid item at the actual body and preserves unfinished repair and every account");
                CityLifeService.leaving(f.level,f.body);
                observe("repair","before_replay_assertion",f.level,f.state,f.body,f.origin,f.area,f.material,-1);
                h.assertTrue(f.dropped()==1&&f.job.repairCargo()==null,"Replayed retirement cannot create a second material");
                var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
                observe("repair","before_checkpoint_assertion",f.level,f.state,f.body,f.origin,f.area,f.material,-1);
                h.assertTrue(saved.repairs().stream().filter(j->j.id().equals(f.job.id())).findFirst().orElseThrow().repairCargo()==null,
                        "Existing Society checkpoint cannot recreate material transferred to native world custody");
                h.succeed();
            }catch(Exception failure){throw new RuntimeException(failure);}finally{retained.close();}
        });
        });
    }
    @GameTest(template="empty",batch=BATCH+"_visibility",timeoutTicks=160)
    public static void visibilityRetirementRetainsTheOriginalRepairCustody(GameTestHelper h)throws Exception{
        try(var f=new RepairFixture(h)){
            var cargo=f.job.repairCargo();f.body.discard();
            h.assertTrue(f.job.repairCargo().equals(cargo)&&f.dropped()==0&&f.state.totalGold()==f.money,
                    "Visibility retirement is not a death or an excuse to duplicate saved cargo into the world");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(saved.repairs().stream().filter(j->j.id().equals(f.job.id())).findFirst().orElseThrow().repairCargo().equals(cargo),
                    "Unloaded native view retains its original saved material and carrier identity");
        }h.succeed();
    }
    @GameTest(template="empty",batch=BATCH+"_cancel",timeoutTicks=160)
    public static void canceledNativeDeathCannotReleaseCarriedMaterial(GameTestHelper h)throws Exception{
        var f=new RepairFixture(h);var cargo=f.job.repairCargo();
        var worker=f.state.civilian(f.body.getUUID());var routine=worker.routine();var trip=worker.trip();int health=worker.health();
        // Declared native rescue heals the body; no fixture edits the saved civilian.
        Consumer<LivingDeathEvent> cancel=event->{if(event.getEntity()==f.body){event.setCanceled(true);f.body.setHealth(20);}};
        NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class,cancel);
        try{f.body.kill();}finally{NeoForge.EVENT_BUS.unregister(cancel);}
        try{
            h.assertTrue(f.body.getHealth()==20&&worker.health()==health&&worker.routine()==routine
                    &&java.util.Objects.equals(worker.trip(),trip)&&worker.destination().isEmpty(),
                    "Canceled lethal native damage preserves the original logical health, routine and route without a compensating saved-state update");
        }catch(RuntimeException|Error failure){f.close();throw failure;}
        h.runAfterDelay(3,()->{
            try{
                h.assertTrue(f.job.repairCargo()!=null&&f.job.repairCargo().equals(cargo)&&f.dropped()==0
                        &&f.state.totalGold()==f.money,"Final native death cancellation preserves the actual saved item and grants no material drop");
                h.succeed();
            }finally{f.close();}
        });
    }
    @GameTest(template="empty",batch=BATCH+"_denied",timeoutTicks=160)
    public static void deniedNativeCargoDropRetainsCustodyUntilAnActualPublication(GameTestHelper h)throws Exception{
        var f=new RepairFixture(h);var cargo=f.job.repairCargo();int[] denied={0};
        Consumer<EntityJoinLevelEvent> cancel=event->{
            if(event.getLevel()==f.level&&event.getEntity() instanceof ItemEntity item&&item.getItem().is(f.material)
                    &&f.area.contains(item.position())){denied[0]++;event.setCanceled(true);}
        };
        observe("denied","before_readiness",f.level,f.state,f.body,f.origin,f.area,f.material,denied[0]);
        var retained=RetainedDeathArea.retain("denied",f.level,f.state,f.body,f.area,f.material,()->{NeoForge.EVENT_BUS.unregister(cancel);f.close();});
        retained.whenReady(h,()->{
        f.captureMoney();
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,cancel);
        observe("denied","before_kill",f.level,f.state,f.body,f.origin,f.area,f.material,denied[0]);f.body.kill();
        h.runAfterDelay(30,()->{
            try{
                observe("denied","before_rejection_assertion",f.level,f.state,f.body,f.origin,f.area,f.material,denied[0]);
                h.assertTrue(denied[0]>0&&f.job.repairCargo()!=null&&f.job.repairCargo().equals(cargo)&&f.dropped()==0
                        &&f.state.totalGold()==f.money,"A rejected native item publication returns the exact existing cargo and never claims recovery");
            }catch(RuntimeException|Error failure){retained.close();throw failure;}
            finally{NeoForge.EVENT_BUS.unregister(cancel);}
            h.runAfterDelay(3,()->{
                try{
                    observe("denied","before_retry_assertion",f.level,f.state,f.body,f.origin,f.area,f.material,denied[0]);
                    h.assertTrue(f.dropped()==1&&f.job.repairCargo()==null&&f.job.repairWorker()==null&&f.state.totalGold()==f.money,
                            "The retained actual death retries after denial and hands off one original item without a duplicate wage, sale or repair");
                    h.succeed();
                }finally{retained.close();}
            });
        });
        });
    }
    @GameTest(template="empty",batch=BATCH+"_development",timeoutTicks=160)
    public static void deceasedBuilderReleasesFiniteCargoWithoutChangingConstructionEscrow(GameTestHelper h)throws Exception{
        var fixture=create("NativeSocietyDevelopmentWriteGameTests",h);
        var level=(ServerLevel)read(fixture,"level");var state=(CityLifeState)read(fixture,"state");var project=state.development();
        var body=(Villager)read(fixture,"body");
        var stock=(BarrelBlockEntity)read(fixture,"stock");var company=(CityLifeState.Business)read(fixture,"company");
        var area=body.getBoundingBox().inflate(4);var originalPose=body.position();
        var candidates=new java.util.LinkedHashMap<java.util.UUID,ItemEntity>();int[] publications={0};boolean[] exactPose={true},reserved={true};
        Consumer<EntityJoinLevelEvent> publication=event->{
            if(event.getLevel()!=level||!(event.getEntity() instanceof ItemEntity drop)
                    ||!drop.getItem().is(Items.IRON_DOOR)||!area.contains(drop.position()))return;
            publications[0]++;candidates.put(drop.getUUID(),drop);exactPose[0]&=drop.position().equals(originalPose);
            try{reserved[0]&=(boolean)read(state,"reconstructionCommit")&&state.civilian(body.getUUID()).workCargoDeath()==null
                    &&((Number)read(project,"cargoCount")).intValue()==0&&read(project,"cargoItem").equals("");}
            catch(Exception failure){throw new IllegalStateException(failure);}
        };
        // Observe the actual publication identity: native item motion can carry
        // the original door off this boundary stance and below the old count box.
        java.util.function.Supplier<List<ItemEntity>> accepted=()->candidates.entrySet().stream()
                .filter(entry->level.getEntity(entry.getKey())==entry.getValue()&&!entry.getValue().isRemoved())
                .map(java.util.Map.Entry::getValue).toList();
        observe("development","before_readiness",level,state,body,stock,area,Items.IRON_DOOR,-1);
        var retained=RetainedDeathArea.retain("development",level,state,body,area,Items.IRON_DOOR,()->{
            NeoForge.EVENT_BUS.unregister(publication);candidates.values().forEach(ItemEntity::discard);
            try{fixture.close();}catch(Exception failure){throw new RuntimeException(failure);}
        });
        retained.whenReady(h,()->{
        long money=state.totalGold(),escrow=project.escrow(),cash=company.cash(),wages=company.totalWages();int cursor=project.cursor();
        observe("development","before_input_assertion",level,state,body,stock,area,Items.IRON_DOOR,-1);
        h.assertTrue(((Number)read(project,"cargoCount")).intValue()==1&&body.position().equals(originalPose)
                &&drops(level,area,Items.IRON_DOOR)==0,"Original controlled builder actually carries one finite door at its unchanged pose, with no existing native door drop");
        // The original endpoint fixture publishes this same body untagged.
        // Admit its city lifecycle only now, after actual native prerequisites;
        // materialize/physical hooks cannot build away its finite input earlier.
        body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,publication);
        observe("development","before_kill",level,state,body,stock,area,Items.IRON_DOOR,-1);body.kill();
        h.runAfterDelay(30,()->{
            try{
                observe("development","before_death_assertion",level,state,body,stock,area,Items.IRON_DOOR,-1);
                var published=accepted.get();
                h.assertTrue(((Number)read(project,"cargoCount")).intValue()==0&&read(project,"cargoItem").equals("")&&project.worker()==null
                        &&project.cursor()==cursor&&project.escrow()==escrow&&!project.commissioned()&&stock.isEmpty()
                        &&state.totalGold()==money&&company.cash()==cash&&company.totalWages()==wages
                        &&publications[0]==1&&candidates.size()==1&&exactPose[0]&&reserved[0]
                        &&published.size()==1&&published.getFirst().getItem().getCount()==1
                        &&ItemStack.isSameItemSameComponents(published.getFirst().getItem(),new ItemStack(Items.IRON_DOOR)),
                        "Actual builder death releases only its original carried door at the original pose, unlocks staffing and preserves all paid prefix and committed labor");
                var originalDrop=published.getFirst();
                CityLifeService.leaving(level,body);
                observe("development","before_replay_assertion",level,state,body,stock,area,Items.IRON_DOOR,-1);
                var afterReplay=accepted.get();
                h.assertTrue(publications[0]==1&&afterReplay.size()==1&&afterReplay.getFirst()==originalDrop
                        &&originalDrop.getItem().getCount()==1&&ItemStack.isSameItemSameComponents(originalDrop.getItem(),new ItemStack(Items.IRON_DOOR)),
                        "Repeated builder retirement retains the same live original door and cannot repeat its finite drop");
                CityLifeCodec.decode(CityLifeCodec.encode(state));h.succeed();
            }catch(Exception failure){throw new RuntimeException(failure);}finally{retained.close();}
        });
        });
    }
    @FunctionalInterface private interface CheckedAction { void run()throws Exception; }
    /** Endpoint-fixture prerequisite only. Retain the original body/drop area,
     * wait inside the unchanged 160-tick test, and never recreate or move it. */
    private static final class RetainedDeathArea implements AutoCloseable {
        final ServerLevel level;final CityLifeState state;final Villager body;final AABB dropArea;final Item material;final Runnable cleanup;
        final String caseName;final int originalDensity;TestHunters observer;
        final java.util.List<java.util.Map<String,Object>> readiness=new java.util.ArrayList<>();
        long readinessStartedTick;int readinessPolls;
        final java.util.Set<Long> chunks=new java.util.LinkedHashSet<>(),acquired=new java.util.LinkedHashSet<>();
        java.util.Set<Long> readinessChunks=chunks;
        final long started=System.nanoTime();boolean closed;
        private RetainedDeathArea(String caseName,ServerLevel level,CityLifeState state,Villager body,AABB dropArea,Item material,Runnable cleanup){
            this.caseName=caseName;this.level=level;this.state=state;this.body=body;this.dropArea=dropArea;this.material=material;this.cleanup=cleanup;originalDensity=state.density();
        }
        static RetainedDeathArea retain(String caseName,ServerLevel level,CityLifeState state,Villager body,AABB dropArea,Item material,Runnable cleanup){
            var result=new RetainedDeathArea(caseName,level,state,body,dropArea,material,cleanup);
            try{
                int cx=body.getBlockX()>>4,cz=body.getBlockZ()>>4;
                for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++){
                    long key=net.minecraft.world.level.ChunkPos.asLong(x,z);result.chunks.add(key);
                    if(!level.getForcedChunks().contains(key)){
                        result.acquired.add(key);level.setChunkForced(x,z,true);
                    }
                }
                state.density(1);
                // The viewer is twelve blocks east: outside the complete old
                // count box plus native pickup reach, while inside visibility.
                result.observer=TestHunters.observerInLevel(level,body.blockPosition().east(12));
                return result;
            }catch(RuntimeException|Error failure){result.closeAfter(failure);throw failure;}
        }
        /** Only these fixed GameTest endpoints opt into readiness of their
         * original observation area and source. Keep the nine retained margin
         * tickets and the default all-nine dedicated-server route unchanged. */
        void requireOriginalArea(BarrelBlockEntity source){
            try{
                if(!(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)
                        ||level.getBlockEntity(source.getBlockPos())!=source||!dropArea.contains(body.position()))
                    throw new IllegalStateException("Original-area readiness requires the same GameTest body and native source barrel");
                var required=new java.util.LinkedHashSet<Long>();
                int minX=net.minecraft.util.Mth.floor(dropArea.minX)>>4,maxX=net.minecraft.util.Mth.floor(Math.nextDown(dropArea.maxX))>>4;
                int minZ=net.minecraft.util.Mth.floor(dropArea.minZ)>>4,maxZ=net.minecraft.util.Mth.floor(Math.nextDown(dropArea.maxZ))>>4;
                for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)required.add(net.minecraft.world.level.ChunkPos.asLong(x,z));
                required.add(net.minecraft.world.level.ChunkPos.asLong(body.blockPosition()));
                required.add(net.minecraft.world.level.ChunkPos.asLong(source.getBlockPos()));
                if(!chunks.containsAll(required))throw new IllegalStateException("Original body/drop/source readiness extends outside the retained native chunks");
                readinessChunks=java.util.Set.copyOf(required);
            }catch(RuntimeException|Error failure){closeAfter(failure);throw failure;}
        }
        void whenReady(GameTestHelper h,CheckedAction action){
            readinessStartedTick=h.getTick();
            try{awaitOriginalEntityTickingFutures(h);}
            catch(RuntimeException|Error failure){captureReadiness(h,"native_preparation_failure",0);closeAfter(failure);throw failure;}
            new Runnable(){
                int waited;
                @Override public void run(){
                    readinessPolls++;
                    try{
                        if(waited<3||waited%20==0)captureReadiness(h,"poll",waited);
                        checkObserver(h);
                        if(NativeFixtureReadiness.ready(level,readinessChunks,body.getBlockY())&&level.getEntity(body.getUUID())==body&&body.isAlive()&&!body.isRemoved()&&stockSettled()){
                            com.mojang.logging.LogUtils.getLogger().info("HG_WORK_CARGO_PREREQUISITE ready uuid={} native_ticks={} setup_ticks={} acquired={} stock_cycle={} observer={} {}",
                                    body.getUUID(),body.tickCount,waited,acquired.size(),CityLifeService.cycle(level.getServer()),observer.player.position(),NativeFixtureReadiness.describe(level,readinessChunks,body.getBlockY(),started));
                            captureReadiness(h,"ready",waited);watchObserver(h);action.run();return;
                        }
                        h.assertTrue(waited++<120,"Original body/drop area must become native entity-ready inside the unchanged 160-tick test: "
                                +NativeFixtureReadiness.describe(level,readinessChunks,body.getBlockY(),started)
                                +"/same_body="+(level.getEntity(body.getUUID())==body)+"/removed="+body.isRemoved()+"/stock_settled="+stockSettled());
                        // GameTestInfo removes the executing Runnable key after
                        // run(); a same-key reschedule is therefore erased.
                        Runnable poller=this;
                        h.runAfterDelay(1,new Runnable(){@Override public void run(){poller.run();}});
                    }catch(Exception failure){captureReadiness(h,"failure",waited);closeAfter(failure);throw failure instanceof RuntimeException runtime?runtime:new RuntimeException(failure);}
                    catch(Error failure){captureReadiness(h,"failure",waited);closeAfter(failure);throw failure;}
                }
            }.run();
        }
        /** Native setup only: finish the original already-owned chunk work, just
         * as ServerChunkCache's synchronous getChunk polls its original executor.
         * No level tick, new ticket, actor movement, future or clock is synthesized. */
        private void awaitOriginalEntityTickingFutures(GameTestHelper h){
            long worldTick=level.getGameTime(),testTick=h.getTick(),began=System.nanoTime();
            int bodyTick=body.tickCount;var position=body.position();
            long bound=java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(160L*50L);
            for(long key:chunks)h.assertTrue(level.getForcedChunks().contains(key),"Only the originally retained chunk tickets may prepare this endpoint");
            while(true){
                boolean complete=true;
                for(long key:chunks){
                    var holder=level.getChunkSource().chunkMap.getVisibleChunkIfPresent(key);
                    var future=holder==null?null:holder.getEntityTickingChunkFuture();
                    var result=future==null||!future.isDone()||future.isCompletedExceptionally()?null:future.getNow(null);
                    if(result==null||!result.isSuccess()){complete=false;break;}
                }
                if(complete)break;
                h.assertTrue(System.nanoTime()-began<bound,"Original native entity-ticking futures did not prepare within160 ordinary20-TPS ticks; no readiness is invented");
                if(!level.getChunkSource().pollTask())java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
            }
            // The last native task can finish after the deadline; successful
            // futures do not waive the same original preparation bound.
            h.assertTrue(System.nanoTime()-began<bound,"Original native entity-ticking futures did not prepare within160 ordinary20-TPS ticks; no readiness is invented");
            h.assertTrue(level.getGameTime()==worldTick&&h.getTick()==testTick&&body.tickCount==bodyTick
                    &&body.position().equals(position)&&level.getEntity(body.getUUID())==body&&!body.isRemoved(),
                    "Native preparation cannot advance a clock, replace or move the original carrier");
            com.mojang.logging.LogUtils.getLogger().info("HG_WORK_CARGO_NATIVE_FUTURES case={} retained={} wall_ms={} unchanged_world_tick={} unchanged_test_tick={}",
                    caseName,chunks.size(),(System.nanoTime()-began)/1_000_000,worldTick,testTick);
        }
        /** At most sixteen read-only samples, written before any failure cleanup. */
        private void captureReadiness(GameTestHelper h,String phase,int waited){
            try{
                var row=new java.util.LinkedHashMap<String,Object>();
                row.put("case",caseName);row.put("phase",phase);row.put("poll_count",readinessPolls);row.put("waited_counter",waited);
                row.put("game_tick",level.getGameTime());row.put("test_tick",h.getTick());row.put("elapsed_setup_ticks",h.getTick()-readinessStartedTick);
                row.put("native_ready",NativeFixtureReadiness.ready(level,readinessChunks,body.getBlockY()));row.put("native_body",bodyObservation(level,body));
                row.put("required_chunk_keys",new java.util.ArrayList<>(readinessChunks));
                row.put("same_body",level.getEntity(body.getUUID())==body);row.put("body_alive",body.isAlive());row.put("stock_settled",stockSettled());
                row.put("native_cycle",CityLifeService.cycle(level.getServer()));row.put("gold",state.totalGold());row.put("treasury",state.publicBalance(0));
                var stock=new java.util.ArrayList<Object>();
                for(var business:state.businesses()){
                    var property=state.property(business.facility());var entry=new java.util.LinkedHashMap<String,Object>();
                    entry.put("facility",business.facility());entry.put("required",property!=null&&java.util.Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(property.kind()));
                    entry.put("last_restock_cycle",read(business,"lastRestockCycle"));entry.put("cash",business.cash());entry.put("stock",business.stock());stock.add(entry);
                }
                row.put("businesses",stock);var chunkRows=new java.util.ArrayList<Object>();
                for(long key:chunks)chunkRows.add(chunkObservation(level,new net.minecraft.core.BlockPos(net.minecraft.world.level.ChunkPos.getX(key)*16+8,body.getBlockY(),net.minecraft.world.level.ChunkPos.getZ(key)*16+8)));
                row.put("chunks",chunkRows);row.put("acquired_tickets",acquired.size());
                row.put("observer_present",observer!=null&&!observer.player.isRemoved());
                if(observer!=null){row.put("observer_position",List.of(observer.player.getX(),observer.player.getY(),observer.player.getZ()));row.put("observer_outside_area",!observer.player.getBoundingBox().inflate(2).intersects(dropArea));}
                if(readiness.size()==16)readiness.remove(readiness.size()-1);readiness.add(row);
                var json=new com.google.gson.GsonBuilder().serializeNulls().disableHtmlEscaping().create();
                com.mojang.logging.LogUtils.getLogger().info("HG_WORK_CARGO_READINESS {}",json.toJson(row));
                var folder=java.nio.file.Path.of("work-cargo-recovery-evidence",caseName);java.nio.file.Files.createDirectories(folder);
                java.nio.file.Files.writeString(folder.resolve("readiness-polls.json"),json.toJson(readiness)+"\n");
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve work-cargo readiness {} {}",caseName,phase,failure);}
        }
        /** Read original owner receipts; never invoke restock or edit a ledger. */
        private boolean stockSettled()throws Exception{
            long cycle=CityLifeService.cycle(level.getServer());
            for(var business:state.businesses()){
                var property=state.property(business.facility());
                if(property!=null&&java.util.Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(property.kind())
                        &&((Number)read(business,"lastRestockCycle")).longValue()<cycle)return false;
            }
            return true;
        }
        private void checkObserver(GameTestHelper h){
            h.assertTrue(observer!=null&&!observer.player.isRemoved()
                    &&!observer.player.getBoundingBox().inflate(2).intersects(dropArea),
                    "The genuine visibility observer stays outside the entire original item-count area and native pickup reach");
            int held=0;var inventory=observer.player.getInventory();
            for(int slot=0;slot<inventory.getContainerSize();slot++)if(inventory.getItem(slot).is(material))held+=inventory.getItem(slot).getCount();
            h.assertTrue(held==0,"The visibility observer must never collect the tested original cargo");
        }
        private void watchObserver(GameTestHelper h){
            if(closed)return;
            try{checkObserver(h);h.runAfterDelay(1,new Runnable(){@Override public void run(){watchObserver(h);}});}
            catch(RuntimeException|Error failure){closeAfter(failure);throw failure;}
        }
        private void closeAfter(Throwable primary){try{close();}catch(RuntimeException|Error cleanupFailure){primary.addSuppressed(cleanupFailure);}}
        @Override public void close(){
            if(closed)return;closed=true;Throwable failure=null;
            try{state.density(originalDensity);}catch(RuntimeException|Error error){failure=error;}
            try{cleanup.run();}catch(RuntimeException|Error error){if(failure==null)failure=error;else failure.addSuppressed(error);}
            if(observer!=null)try{observer.close();}catch(RuntimeException|Error error){if(failure==null)failure=error;else failure.addSuppressed(error);}
            for(long key:acquired)try{level.setChunkForced(net.minecraft.world.level.ChunkPos.getX(key),net.minecraft.world.level.ChunkPos.getZ(key),false);}
            catch(RuntimeException|Error error){if(failure==null)failure=error;else failure.addSuppressed(error);}
            if(failure instanceof Error error)throw error;
            if(failure instanceof RuntimeException error)throw error;
        }
    }
    /** Read-only failure observations. No recovery call, readiness preparation,
     * entity movement, loading request, native clock change or fixture mutation. */
    private static void observe(String test,String phase,ServerLevel level,CityLifeState state,Villager body,
                                BarrelBlockEntity stock,AABB area,Item material,int denied){
        try{observeNow(test,phase,level,state,body,stock,area,material,denied);}
        catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Work-cargo observation failed {} {}",test,phase,failure);}
    }
    private static void observeNow(String test,String phase,ServerLevel level,CityLifeState state,Villager body,
                                   BarrelBlockEntity stock,AABB area,Item material,int denied){
        var row=new java.util.LinkedHashMap<String,Object>();
        row.put("case",test);row.put("phase",phase);row.put("game_time",level.getGameTime());
        try{
            row.put("fixture_state_identity",System.identityHashCode(state));
            var nativeData=com.huntersandgates.society.SocietyServices.nativeData(level.getServer());
            var carrier=(com.huntersandgates.society.SocietyServicesCarrier)(Object)nativeData;
            var services=carrier.hg$getServices();var installed=services==null?null:services.cityLife();
            row.put("native_data_identity",System.identityHashCode(nativeData));
            row.put("services_identity",services==null?null:System.identityHashCode(services));
            row.put("installed_state_identity",installed==null?null:System.identityHashCode(installed));
            row.put("same_installed_state",installed==state);
            row.put("quarantined_services",carrier.hg$getQuarantinedServices()!=null);
            // CityLifeService.state resolves this same original carrier; do not
            // call its potentially initializing/binding getter as an observation.
            row.put("city_life_service_resolves_fixture_state",carrier.hg$getQuarantinedServices()==null&&installed==state);
            row.put("same_logical_person",installed!=null&&installed.civilian(body.getUUID())==state.civilian(body.getUUID()));
            row.put("reconstruction_commit",read(state,"reconstructionCommit"));
            row.put("native_body",bodyObservation(level,body));
            row.put("denied_publications",denied);
            row.put("expected_item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(material).toString());
            row.put("original_count_area",List.of(area.minX,area.minY,area.minZ,area.maxX,area.maxY,area.maxZ));
            row.put("matching_items_in_original_area",drops(level,area,material));
            var items=level.getEntitiesOfClass(ItemEntity.class,area.inflate(16,64,16));
            row.put("nearby_item_entities",items.size());
            row.put("nearby_items_limit",32);
            var nearby=new java.util.ArrayList<Object>();
            for(var item:items.stream().limit(32).toList()){
                var entry=new java.util.LinkedHashMap<String,Object>();
                entry.put("uuid",item.getUUID().toString());entry.put("item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString());
                entry.put("count",item.getItem().getCount());entry.put("matches_material",item.getItem().is(material));
                entry.put("position",List.of(item.getX(),item.getY(),item.getZ()));
                entry.put("velocity",List.of(item.getDeltaMovement().x,item.getDeltaMovement().y,item.getDeltaMovement().z));
                entry.put("inside_original_area",area.contains(item.position()));entry.put("tick_count",item.tickCount);
                entry.put("removed",item.isRemoved());entry.put("removal_reason",String.valueOf(item.getRemovalReason()));
                entry.put("registered_same_entity",level.getEntity(item.getUUID())==item);
                entry.put("chunk",chunkObservation(level,item.blockPosition()));nearby.add(entry);
            }
            row.put("nearby_items",nearby);
            var sourceChunk=level.getChunkSource().getChunkNow(stock.getBlockPos().getX()>>4,stock.getBlockPos().getZ()>>4);
            row.put("source_chunk_loaded",sourceChunk!=null);
            row.put("source_same_native_barrel",sourceChunk!=null&&sourceChunk.getBlockEntities().get(stock.getBlockPos())==stock);
            row.put("source_position",List.of(stock.getBlockPos().getX(),stock.getBlockPos().getY(),stock.getBlockPos().getZ()));
            var contents=new java.util.ArrayList<Object>();
            for(int slot=0;slot<stock.getContainerSize();slot++){
                var stack=stock.getItem(slot);if(stack.isEmpty())continue;
                contents.add(java.util.Map.of("slot",slot,"item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),"count",stack.getCount(),"components",stack.getComponentsPatch().toString()));
            }
            row.put("source_contents",contents);row.put("fixture_total_gold",state.totalGold());
            row.put("fixture_checkpoint",com.google.gson.JsonParser.parseString(CityLifeCodec.encode(state)));
            if(installed!=null&&installed!=state)row.put("installed_checkpoint",com.google.gson.JsonParser.parseString(CityLifeCodec.encode(installed)));
            var recovery=Class.forName("com.huntersandgates.citylife.CityWorkCargoRecovery");
            var pendingField=recovery.getDeclaredField("PENDING");pendingField.setAccessible(true);
            var pendingByLevel=(java.util.Map<?,?>)pendingField.get(null);
            var pending=(java.util.Map<?,?>)pendingByLevel.get(level);
            row.put("pending_level_count",pendingByLevel.size());row.put("pending_count",pending==null?0:pending.size());
            row.put("pending_contains_body",pending!=null&&pending.containsKey(body.getUUID()));
            var pendingRows=new java.util.ArrayList<Object>();
            if(pending!=null){
                int observed=0;
                for(var entry:pending.entrySet()){
                    if(observed>=16&&!entry.getKey().equals(body.getUUID()))continue;
                    var value=entry.getValue();var held=(Villager)read(value,"body");var event=(LivingDeathEvent)read(value,"event");
                    var detail=new java.util.LinkedHashMap<String,Object>();detail.put("uuid",entry.getKey().toString());
                    detail.put("same_body",held==body);detail.put("body",bodyObservation(level,held));
                    detail.put("has_event",event!=null);detail.put("event_canceled",event==null?null:event.isCanceled());
                    detail.put("event_same_entity",event!=null&&event.getEntity()==held);pendingRows.add(detail);observed++;
                }
            }
            row.put("pending_limit",17);row.put("pending_ordinary_limit",16);row.put("pending_includes_focus_if_beyond_limit",true);row.put("pending",pendingRows);
            var flushField=recovery.getDeclaredField("LAST_FLUSH");flushField.setAccessible(true);
            var lastFlush=(java.util.Map<?,?>)flushField.get(null);
            row.put("last_flush_level_count",lastFlush.size());row.put("last_flush_tick",lastFlush.get(level));
        }catch(Exception failure){row.put("observation_error",failure.toString());}
        var json=new com.google.gson.GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(row);
        com.mojang.logging.LogUtils.getLogger().info("HG_WORK_CARGO_OBSERVATION {}",json);
        try{
            var folder=java.nio.file.Path.of("work-cargo-recovery-evidence",test);java.nio.file.Files.createDirectories(folder);
            java.nio.file.Files.writeString(folder.resolve(phase+".json"),json+"\n");
        }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve work-cargo observation {} {}",test,phase,failure);}
    }
    private static Object bodyObservation(ServerLevel level,Villager body){
        var row=new java.util.LinkedHashMap<String,Object>();row.put("uuid",body.getUUID().toString());
        row.put("identity",System.identityHashCode(body));row.put("dimension",body.level().dimension().location().toString());
        row.put("same_level",body.level()==level);row.put("health",body.getHealth());row.put("death_time",body.deathTime);
        row.put("tick_count",body.tickCount);row.put("removed",body.isRemoved());row.put("removal_reason",String.valueOf(body.getRemovalReason()));
        row.put("registered_same_entity",level.getEntity(body.getUUID())==body);
        row.put("civilian_tag",body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG));
        row.put("position",List.of(body.getX(),body.getY(),body.getZ()));row.put("on_ground",body.onGround());
        row.put("no_ai",body.isNoAi());row.put("no_gravity",body.isNoGravity());
        row.put("chunk",chunkObservation(level,body.blockPosition()));return row;
    }
    private static Object chunkObservation(ServerLevel level,net.minecraft.core.BlockPos pos){
        long chunk=net.minecraft.world.level.ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4);
        return java.util.Map.of("key",chunk,"loaded",level.hasChunkAt(pos),"entity_io_loaded",level.areEntitiesLoaded(chunk),
                "entity_ticking",level.isPositionEntityTicking(pos),
                "entity_tick_range",level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(chunk));
    }
    private static final class RepairFixture implements AutoCloseable{
        final AutoCloseable original;final ServerLevel level;final CityLifeState state;final CityLifeState.RepairJob job;
        final Villager body;final BarrelBlockEntity origin;final Item material;final AABB area;long money,treasury;
        private record FloorCell(net.minecraft.world.level.block.state.BlockState original,net.minecraft.world.level.block.state.BlockState authored){}
        final java.util.Map<net.minecraft.core.BlockPos,FloorCell> dropFloor=new java.util.LinkedHashMap<>();
        RepairFixture(GameTestHelper h)throws Exception{
            original=create("NativeSocietyRepairSupportGameTests",h);level=(ServerLevel)read(original,"level");state=(CityLifeState)read(original,"state");
            body=(Villager)read(original,"body");origin=(BarrelBlockEntity)read(original,"origin");material=(Item)read(original,"floorItem");
            job=(CityLifeState.RepairJob)call(original,"damage");origin.setItem(0,new ItemStack(material));call(original,"advance");call(original,"duty");
            h.assertTrue(job.repairCargo()!=null&&origin.isEmpty(),"Existing repair owner removes one declared real floor item into its actual engineer cargo");
            money=state.totalGold();treasury=state.publicBalance(0);area=body.getBoundingBox().inflate(4);
        }
        /** Complete only omitted original workshop floor under the unchanged
         * observation area. The endpoint fixture had authored one stance cell;
         * a normally moving native item can leave that cell and fall. */
        void authorOriginalDropFloor()throws Exception{
            try{
                var source=(com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility)read(original,"source");
                var center=body.blockPosition().below();
                if(center.getY()!=source.groundY())throw new IllegalStateException("Original death endpoint is not on its saved workshop floor");
                // Preflight the complete bounded original floor before writing.
                for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
                    var pos=center.offset(dx,0,dz);var actual=level.getBlockState(pos);
                    var authored=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(source,pos.getX(),pos.getY(),pos.getZ());
                    if(authored==null||!authored.is(net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ)
                            ||(!actual.isAir()&&!actual.equals(authored)&&!(pos.equals(center)&&actual.is(net.minecraft.world.level.block.Blocks.SMOOTH_STONE))))
                        throw new IllegalStateException("Unexpected original workshop floor at "+pos+": "+actual+" / "+authored);
                    if(actual.isAir())dropFloor.put(pos,new FloorCell(actual,authored));
                }
                for(var entry:dropFloor.entrySet()){
                    level.setBlock(entry.getKey(),entry.getValue().authored(),18);
                    if(!level.getBlockState(entry.getKey()).equals(entry.getValue().authored()))throw new IllegalStateException("Original workshop floor was not installed at "+entry.getKey());
                }
            }catch(Exception|Error failure){try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}
        }
        private void restoreDropFloor(){
            for(var entry:dropFloor.entrySet())if(level.getBlockState(entry.getKey()).equals(entry.getValue().authored()))
                level.setBlock(entry.getKey(),entry.getValue().original(),18);
            dropFloor.clear();
        }
        void captureMoney(){money=state.totalGold();treasury=state.publicBalance(0);}
        int dropped(){return drops(level,area,material);}
        @Override public void close(){
            try{level.getEntitiesOfClass(ItemEntity.class,area).forEach(ItemEntity::discard);original.close();}
            catch(Exception failure){throw new RuntimeException(failure);}
            finally{restoreDropFloor();}
        }
    }
    private static int drops(ServerLevel level,AABB area,Item item){return level.getEntitiesOfClass(ItemEntity.class,area,e->e.getItem().is(item)).stream().mapToInt(e->e.getItem().getCount()).sum();}
    private static AutoCloseable create(String owner,GameTestHelper h)throws Exception{var c=Class.forName("com.huntersandgates.test."+owner+"$Fixture").getDeclaredConstructor(GameTestHelper.class);c.setAccessible(true);return (AutoCloseable)c.newInstance(h);}
    private static Object read(Object target,String name)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static Object call(Object target,String name)throws Exception{var m=target.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(target);}
}
