package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native endpoint/callback and actual Society save-envelope components. The
 * same-process decode control does not certify a new JVM or crash atomicity;
 * normal-stop/reopen is a separate dedicated-server qualification. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyConfirmedCargoDeathGameTests {
    private NativeSocietyConfirmedCargoDeathGameTests(){}

    @GameTest(template="empty",batch="huntersgates_confirmed_cargo_checkpoint",timeoutTicks=160)
    public static void deniedConfirmedRepairCargoSurvivesNativeCheckpointWithoutBodyHydration(GameTestHelper h)throws Exception{
        var f=new Endpoint(h,false,"confirmed-checkpoint");
        f.readyInOriginalArea(()->{
            var original=f.job().repairCargo();var finances=f.finances();var pose=f.body.position();f.blockPublication=true;f.watch();
            f.record("before-kill");f.body.kill();
            h.runAfterDelay(30,()->{
                try{
                    f.record("before-native-checkpoint");var proof=f.worker().workCargoDeath();
                    h.assertTrue(f.attempts>0&&f.accepted().isEmpty()&&proof!=null&&f.body.isRemoved()
                                    &&f.worker().health()==0&&f.worker().routine()==CityLifeState.Routine.DECEASED
                                    &&original.equals(f.job().repairCargo())&&f.stock.isEmpty()&&f.finances().equals(finances),
                            "An uncancelled real native death and rejected publication retain only the original future-index material, accounts and durable confirmation after the body retires");
                    h.assertTrue(proof.owner().equals(f.job().id().toString())&&proof.cursor()==original.cursor()
                                    &&proof.supplier().equals(original.supplier())&&proof.item().equals(original.item())&&proof.count()==1
                                    &&proof.dimension().equals(f.level.dimension().location().toString())
                                    &&new Vec3(proof.x(),proof.y(),proof.z()).equals(pose),
                            "Confirmation binds the original recorded support cargo and exact native death dimension/pose");
                    f.nativeReadback();recovery("stopped",new Class<?>[]{MinecraftServer.class},f.level.getServer());
                    h.assertTrue(proof.equals(f.worker().workCargoDeath())&&original.equals(f.job().repairCargo())
                                    &&f.level.getEntity(f.body.getUUID())==null&&f.stock.isEmpty()&&f.finances().equals(finances),
                            "Real native Society save/load retains original custody without creating or hydrating a dead worker view");
                    var other=f.level.getServer().getLevel(Level.NETHER);
                    h.assertTrue(other!=null,"The normal native server has its existing second dimension");
                    recovery("flush",new Class<?>[]{ServerLevel.class,CityLifeState.class},other,f.state);
                    h.assertTrue(proof.equals(f.worker().workCargoDeath())&&original.equals(f.job().repairCargo())&&f.accepted().isEmpty(),
                            "The same loaded Society owner cannot publish an overworld death in another native dimension");
                    f.blockPublication=false;f.record("decoded-original-confirmation");
                    h.runAfterDelay(3,()->{
                        try{
                            f.record("after-ordinary-retry");
                            h.assertTrue(f.accepted().size()==1&&f.accepted().getFirst().getItem().getCount()==1
                                            &&f.reserved&&f.exactPose&&f.worker().workCargoDeath()==null&&f.job().repairCargo()==null
                                            &&f.job().repairWorker()==null&&f.job().cursor()==0&&f.job().restored()==0
                                            &&!f.job().complete()&&f.stock.isEmpty()&&f.finances().equals(finances),
                                    "The ordinary native owner retries saved confirmation once and hands off only the original unpaid item without any progress, fee or account change");
                            int calls=f.attempts;CityLifeService.leaving(f.level,f.body);f.flush();f.flush();
                            var decoded=f.savedServices().cityLife();
                            var saved=decoded.repairs().stream().filter(j->j.id().equals(f.jobId)).findFirst().orElseThrow();
                            h.assertTrue(f.attempts==calls&&f.accepted().size()==1&&saved.repairCargo()==null&&saved.repairWorker()==null
                                            &&decoded.civilian(f.body.getUUID()).workCargoDeath()==null&&f.finances().equals(finances),
                                    "Retirement replay and a second actual save cannot reconstruct either accepted cargo or its cleared confirmation");
                            h.succeed();
                        }catch(Exception failure){throw new IllegalStateException(failure);}finally{f.close();}
                    });
                }catch(Exception|Error failure){f.close();throw unchecked(failure);}
            });
        });
    }

    @GameTest(template="empty",batch="huntersgates_confirmed_cargo_write",timeoutTicks=160)
    public static void guardedNativeDoorDeathReleasesOnlyItsActuallyRefundedInput(GameTestHelper h)throws Exception{
        var f=new Endpoint(h,true,"confirmed-write-death");
        f.ready(()->{
            var p=f.project();long escrow=p.escrow();int cursor=p.cursor();var finances=f.finances();
            var point=(BlockPos)value(f.original,"point");boolean[] fired={false},reserved={false};
            // This original fixture's body is initially untagged. Admit its
            // lifecycle only after actual readiness, immediately before work.
            f.body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);f.watch();
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(fired[0]||event.getLevel()!=f.level||!event.getPos().equals(point)||!f.level.getBlockState(point).is(Blocks.IRON_DOOR))return;
                fired[0]=true;
                try{
                    reserved[0]=(boolean)value(f.state,"reconstructionCommit")&&f.cargo()==0&&value(p,"cargoItem").equals("");
                    f.body.kill();f.flush();f.record("inside-original-reservation");
                    throw new IllegalStateException("declared death during original native write");
                }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                catch(Exception failure){throw unchecked(failure);}
            };
            Throwable caught=null;NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{call(f.original,"work");}catch(InvocationTargetException failure){caught=failure.getCause();}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            f.record("after-verified-native-rollback");
            h.assertTrue(fired[0]&&reserved[0]&&caught!=null&&f.body.getHealth()<=0
                            &&f.level.getBlockState(point).isAir()&&f.level.getBlockState(point.above()).isAir()
                            &&f.cargo()==1&&p.cursor()==cursor&&p.escrow()==escrow&&f.stock.isEmpty()
                            &&f.worker().workCargoDeath()==null&&f.accepted().isEmpty()&&f.finances().equals(finances),
                    "A real callback death cannot replay the reserved last input; verified native rollback alone restores its original carried door before post-dispatch confirmation");
            h.runAfterDelay(30,()->{
                try{
                    f.record("after-original-refund-publication");
                    h.assertTrue(f.attempts==1&&f.accepted().size()==1&&f.accepted().getFirst().getItem().is(Items.IRON_DOOR)
                                    &&f.accepted().getFirst().getItem().getCount()==1&&f.reserved&&f.exactPose
                                    &&f.cargo()==0&&p.worker()==null&&p.cursor()==cursor&&p.escrow()==escrow&&!p.commissioned()
                                    &&f.worker().workCargoDeath()==null&&f.stock.isEmpty()&&f.finances().equals(finances)
                                    &&f.level.getBlockState(point).isAir()&&f.level.getBlockState(point.above()).isAir(),
                            "After the outer native transaction ends, actual remaining original cargo is published once without reviving the in-flight reservation, original door or any fee");
                    var saved=f.savedServices().cityLife();
                    h.assertTrue(saved.development().cursor()==cursor&&saved.development().escrow()==escrow
                                    &&((Number)value(saved.development(),"cargoCount")).intValue()==0
                                    &&saved.civilian(f.body.getUUID()).workCargoDeath()==null,
                            "The actual native save retains no second material or death authority after the refunded input transfers");
                    h.succeed();
                }catch(Exception failure){throw new IllegalStateException(failure);}finally{f.close();}
            });
        });
    }

    @GameTest(template="empty",batch="huntersgates_confirmed_cargo_cancel",timeoutTicks=160)
    public static void laterNativeCancellationDefeatsNestedSameTickRecovery(GameTestHelper h)throws Exception{
        var f=new Endpoint(h,false,"confirmed-late-cancel");
        f.readyInOriginalArea(()->{
            try{
                var original=f.job().repairCargo();var finances=f.finances();boolean[] visited={false},admitted={false};f.watch();
                h.assertTrue(f.level.getEntity(f.body.getUUID())==f.body&&!f.body.isRemoved()&&f.body.isAlive(),
                        "The negative control begins with the exact original registered native worker after real readiness");
                Consumer<LivingDeathEvent> cancel=event->{
                    if(event.getEntity()!=f.body)return;
                    try{
                        visited[0]=true;admitted[0]=f.pending(event);
                        h.assertTrue(admitted[0],"The original HIGHEST recovery observer actually admitted this exact state, body and uncancelled native event before cancellation");
                        f.flush();event.setCanceled(true);f.body.setHealth(20);
                    }catch(Exception failure){throw new IllegalStateException(failure);}
                };
                // The original HIGHEST observer sees the real event before this
                // ordinary subscriber's nested flush and final native cancellation.
                NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class,cancel);
                try{f.body.kill();}finally{NeoForge.EVENT_BUS.unregister(cancel);}
                f.flush();f.record("after-final-cancellation");
                h.assertTrue(visited[0]&&admitted[0]&&f.body.getHealth()==20&&f.worker().health()==20&&f.worker().workCargoDeath()==null
                                &&original.equals(f.job().repairCargo())&&f.attempts==0&&f.finances().equals(finances),
                        "A synchronous nested flush cannot declare death before a later original native event subscriber cancels and rescues the same actual worker");
                h.assertTrue(f.savedServices().cityLife().civilian(f.body.getUUID()).workCargoDeath()==null,
                        "The native saved owner cannot convert canceled lethal notification into durable death authority");
                h.succeed();
            }finally{f.close();}
        });
    }

    @GameTest(template="empty",batch="huntersgates_confirmed_cargo_owner",timeoutTicks=160)
    public static void sameUuidReplacementStateCannotInheritEarlierNativeDeath(GameTestHelper h)throws Exception{
        var f=new Endpoint(h,false,"confirmed-state-replacement");
        f.ready(()->{
            try{
                var previous=f.carrier.hg$getServices();var replacement=f.savedServices();var replacementState=replacement.cityLife();
                var original=f.job().repairCargo();var before=CityLifeCodec.encode(replacementState);f.blockPublication=true;f.watch();
                h.assertTrue(f.level.getEntity(f.body.getUUID())==f.body&&!f.body.isRemoved()&&f.body.isAlive(),
                        "The original registered native body, finite cargo and installed owner exist before the state replacement control");
                f.body.kill();
                h.assertTrue(f.pending(null)&&f.worker().workCargoDeath()==null,
                        "A real uncancelled death entered the exact old state/body pending owner before its strictly post-dispatch confirmation");
                f.carrier.hg$setServices(replacement);f.state=replacementState;
                try{
                    f.flush();f.record("after-same-uuid-state-replacement");
                    h.assertTrue(replacementState!=previous.cityLife()&&replacementState.civilian(f.body.getUUID())!=previous.cityLife().civilian(f.body.getUUID())
                                    &&before.equals(CityLifeCodec.encode(replacementState))&&original.equals(f.job().repairCargo())
                                    &&f.worker().workCargoDeath()==null&&f.attempts==0,
                            "An earlier actual event/body cannot authorize a new same-UUID state or mutate its original current cargo, health or money");
                }finally{f.carrier.hg$setServices(previous);f.state=previous.cityLife();}
                h.succeed();
            }finally{f.close();}
        });
    }

    @FunctionalInterface private interface Action {void run()throws Exception;}
    private static final class Endpoint implements AutoCloseable{
        final GameTestHelper h;final AutoCloseable original;final ServerLevel level;final Villager body;
        final BarrelBlockEntity stock;final Item item;final UUID jobId;final String projectId,caseName;
        final SocietyServicesCarrier carrier;final AABB spawnArea;final Vec3 originalPose;
        final Set<UUID> candidates=new LinkedHashSet<>();final Consumer<EntityJoinLevelEvent> publication;
        CityLifeState state;AutoCloseable retained;boolean watched,closed,blockPublication,reserved=true,exactPose=true;int attempts;
        Endpoint(GameTestHelper h,boolean development,String caseName)throws Exception{
            this.h=h;this.caseName=caseName;
            var type=Class.forName("com.huntersandgates.test."+(development?"NativeSocietyDevelopmentWriteGameTests$Fixture":"NativeSocietyWorkCargoRecoveryGameTests$RepairFixture"));
            var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);original=(AutoCloseable)constructor.newInstance(h);
            level=(ServerLevel)value(original,"level");state=(CityLifeState)value(original,"state");body=(Villager)value(original,"body");
            stock=(BarrelBlockEntity)value(original,development?"stock":"origin");item=development?Items.IRON_DOOR:(Item)value(original,"material");
            jobId=development?null:((CityLifeState.RepairJob)value(original,"job")).id();projectId=development?state.development().facility():null;
            carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(level.getServer());spawnArea=body.getBoundingBox().inflate(4);originalPose=body.position();
            publication=event->{
                if(event.getLevel()!=level||!(event.getEntity() instanceof ItemEntity drop)||!plain(drop)||!spawnArea.contains(drop.position()))return;
                attempts++;candidates.add(drop.getUUID());
                try{reserved&=(boolean)value(state,"reconstructionCommit")&&worker().workCargoDeath()==null&&(jobId==null?cargo()==0:job().repairCargo()==null);}
                catch(Exception failure){throw new IllegalStateException(failure);}
                exactPose&=drop.position().equals(originalPose);if(blockPublication)event.setCanceled(true);
            };
        }
        CityLifeState.Civilian worker(){return state.civilian(body.getUUID());}
        CityLifeState.RepairJob job(){return state.repairs().stream().filter(j->j.id().equals(jobId)).findFirst().orElseThrow();}
        CityLifeState.DevelopmentProject project(){return state.development(projectId);}
        int cargo()throws ReflectiveOperationException{return ((Number)value(project(),"cargoCount")).intValue();}
        boolean plain(ItemEntity drop){return ItemStack.isSameItemSameComponents(drop.getItem(),new ItemStack(item));}
        List<ItemEntity> accepted(){return candidates.stream().map(level::getEntity).filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast).filter(this::plain).filter(e->!e.isRemoved()).toList();}
        void watch(){NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,publication);watched=true;}
        void flush()throws Exception{recovery("flush",new Class<?>[]{ServerLevel.class,CityLifeState.class},level,state);}
        boolean pending(LivingDeathEvent expected)throws Exception{
            var type=Class.forName("com.huntersandgates.citylife.CityWorkCargoRecovery");var field=type.getDeclaredField("PENDING");field.setAccessible(true);
            var levels=(Map<?,?>)field.get(null);var entries=levels.get(level) instanceof Map<?,?> rows?rows:null;
            var observed=entries==null?null:entries.get(body.getUUID());if(observed==null)return false;
            var event=(LivingDeathEvent)value(observed,"event");
            return value(observed,"owner")==state&&value(observed,"person")==worker()&&value(observed,"body")==body
                    &&event!=null&&event.getEntity()==body&&!event.isCanceled()&&(expected==null||event==expected);
        }
        SocietyServicesState savedServices()throws Exception{
            var nativeSave=SocietyServices.nativeData(level.getServer()).save(new CompoundTag(),level.registryAccess());
            var decoded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(nativeSave,level.registryAccess());
            h.assertTrue(decoded.hg$getQuarantinedServices()==null&&decoded.hg$getServices()!=null,"The actual original native save envelope decodes without quarantine");
            return decoded.hg$getServices();
        }
        void nativeReadback()throws Exception{var loaded=savedServices();carrier.hg$setServices(loaded);state=loaded.cityLife();}
        JsonObject finances(){
            var root=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();var result=new JsonObject();
            for(String key:List.of("initialCapital","externalInflow","externalOutflow","publicFunds"))result.add(key,root.get(key).deepCopy());
            var people=new JsonObject();for(var raw:root.getAsJsonArray("civilians")){var row=raw.getAsJsonObject();people.add(row.get("id").getAsString(),row.get("gold").deepCopy());}result.add("people",people);
            var companies=new JsonObject();for(var raw:root.getAsJsonArray("businesses")){var row=raw.getAsJsonObject();var values=new JsonObject();for(String k:List.of("cash","totalSales","totalWages"))values.add(k,row.get(k).deepCopy());companies.add(row.get("facility").getAsString(),values);}result.add("companies",companies);
            for(String name:List.of("development","housingDevelopment","housing"))if(root.has(name)){var owner=root.getAsJsonObject(name);result.add(name,name.equals("housing")?owner.get("contributions").deepCopy():owner.get("escrow").deepCopy());}
            return result;
        }
        void ready(Action action)throws Exception{ready(action,false);}
        void readyInOriginalArea(Action action)throws Exception{ready(action,true);}
        private void ready(Action action,boolean originalArea)throws Exception{
            var type=Class.forName("com.huntersandgates.test.NativeSocietyWorkCargoRecoveryGameTests$RetainedDeathArea");
            var actionType=Class.forName("com.huntersandgates.test.NativeSocietyWorkCargoRecoveryGameTests$CheckedAction");
            var retain=type.getDeclaredMethod("retain",String.class,ServerLevel.class,CityLifeState.class,Villager.class,AABB.class,Item.class,Runnable.class);retain.setAccessible(true);
            retained=(AutoCloseable)retain.invoke(null,caseName,level,state,body,spawnArea,item,(Runnable)this::cleanup);
            if(originalArea){
                var require=type.getDeclaredMethod("requireOriginalArea",BarrelBlockEntity.class);require.setAccessible(true);require.invoke(retained,stock);
            }
            var whenReady=type.getDeclaredMethod("whenReady",GameTestHelper.class,actionType);whenReady.setAccessible(true);
            var callback=Proxy.newProxyInstance(actionType.getClassLoader(),new Class<?>[]{actionType},(proxy,method,args)->{
                if(method.getName().equals("run")){action.run();return null;}
                if(method.getName().equals("toString"))return "Original confirmed-cargo readiness action";
                if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);
                return proxy==args[0];
            });
            whenReady.invoke(retained,h,callback);
        }
        void record(String phase){
            try{
                var row=new LinkedHashMap<String,Object>();row.put("case",caseName);row.put("phase",phase);row.put("tick",level.getGameTime());row.put("attempts",attempts);
                row.put("accepted",accepted().stream().map(e->Map.of("uuid",e.getUUID().toString(),"count",e.getItem().getCount(),"position",List.of(e.getX(),e.getY(),e.getZ()))).toList());
                row.put("reserved",reserved);row.put("exact_pose",exactPose);row.put("body",Map.of("uuid",body.getUUID().toString(),"health",body.getHealth(),"ticks",body.tickCount,"removed",body.isRemoved(),"reason",String.valueOf(body.getRemovalReason()),"same_registered",level.getEntity(body.getUUID())==body));
                row.put("state",JsonParser.parseString(CityLifeCodec.encode(state)));row.put("source_empty",stock.isEmpty());
                var json=new GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(row);var folder=Path.of("work-cargo-retry-evidence",caseName);Files.createDirectories(folder);Files.writeString(folder.resolve(phase+".json"),json+"\n");
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Confirmed-cargo observation_error {} {}",caseName,phase,failure);}
        }
        private void cleanup(){
            if(closed)return;closed=true;
            try{if(watched){NeoForge.EVENT_BUS.unregister(publication);watched=false;}for(UUID id:candidates)if(level.getEntity(id) instanceof ItemEntity item&&plain(item))item.discard();}
            finally{try{original.close();}catch(Exception failure){throw new IllegalStateException(failure);}}
        }
        @Override public void close(){try{if(retained!=null)retained.close();else cleanup();}catch(Exception failure){throw new IllegalStateException(failure);}}
    }
    private static Object value(Object owner,String name)throws ReflectiveOperationException{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
    private static Object call(Object owner,String name)throws ReflectiveOperationException{var m=owner.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(owner);}
    private static Object recovery(String name,Class<?>[] parameters,Object...args)throws Exception{var c=Class.forName("com.huntersandgates.citylife.CityWorkCargoRecovery");var m=c.getDeclaredMethod(name,parameters);m.setAccessible(true);return m.invoke(null,args);}
    private static RuntimeException unchecked(Throwable failure){if(failure instanceof Error error)throw error;return failure instanceof RuntimeException runtime?runtime:new IllegalStateException(failure);}
}
