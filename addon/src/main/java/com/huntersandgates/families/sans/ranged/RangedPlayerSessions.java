package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.mixin.RangedPlayerSaveAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.PowerProgression;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Player-first actual native actor cutover. IO workers see immutable snapshots
 * and paths only. All custody, attachment and session operations stay on the
 * native server thread. No native NBT is restored and no new trial is awarded. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedPlayerSessions {
    private static final IdentityHashMap<ServerPlayer,Context> ACTIVE=new IdentityHashMap<>();
    private static final ThreadPoolExecutor IO=new ThreadPoolExecutor(1,1,60,TimeUnit.SECONDS,new ArrayBlockingQueue<>(8),
            Thread.ofPlatform().daemon(true).name("HG-SansMigrationIO-",0).factory(),new ThreadPoolExecutor.AbortPolicy());
    private static final System.Logger LOG=System.getLogger(RangedPlayerSessions.class.getName());
    private enum Step { ARCHIVE,SAVE_PENDING,CLEANUP,SAVE_READY,READY,QUARANTINED }
    private RangedPlayerSessions(){}
    /** Opaque current-body/session readiness only. This cannot certify a job,
     * Authority, paid action, skill learning or a later body with the same UUID. */
    public static final class Ready {
        private final Context original;
        private final ServerLevel world;
        private final UUID session,familySession;
        private final String catalogue;
        private final RangedActorJournal.Saved saved;
        private Ready(Context context){
            original=context;world=context.player.serverLevel();session=PowerCombat.castSession(context.player);
            familySession=PowerCombat.familyCastSession(context.player,PowerFamily.SANS);catalogue=PowerCatalog.fingerprint();saved=context.saved;
        }
        public boolean current(ServerPlayer p){
            return original.player==p&&ACTIVE.get(p)==original&&original.step==Step.READY&&physical(p)
                    &&p.level()==world&&adopted(p)&&PowerProgression.owns(p,"sans")
                    &&PowerCombat.isCurrentSession(p,session)&&PowerCombat.isCurrentFamilySession(p,PowerFamily.SANS,familySession)
                    &&PowerCatalog.fingerprint().equals(catalogue)&&RangedActorJournal.read(p).filter(saved::equals).isPresent();
        }
    }
    private static boolean physical(ServerPlayer p){
        return p!=null&&p.server.isSameThread()&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isCreative()
                &&p.server.getPlayerList().getPlayer(p.getUUID())==p&&p.serverLevel().getEntity(p.getUUID())==p;
    }
    private static boolean adopted(ServerPlayer p){return PowerPolicyServer.healthy(p.server)&&PowerPolicyServer.sansRangedVersion(p.server)==1;}
    /** Incoming effects may inspect existing custody, never initiate migration
     * or retire another player's family session. */
    static boolean alreadyReady(ServerPlayer player){
        if(player==null||!player.server.isSameThread())return false;
        var context=ACTIVE.get(player);
        return context!=null&&context.ready!=null&&context.ready.current(player);
    }
    public static Optional<Ready> ready(ServerPlayer p){
        if(!physical(p)||!adopted(p)||!PowerProgression.owns(p,"sans"))return Optional.empty();
        var context=ACTIVE.get(p);
        if(context==null){
            if(ACTIVE.size()>=64)return Optional.empty();
            var held=PowerCombat.retireFamilySession(p,PowerFamily.SANS);if(held.isEmpty())return Optional.empty();
            context=new Context(p,held.get());ACTIVE.put(p,context);
        }
        if(context.ready!=null&&context.ready.current(p))return Optional.of(context.ready);
        context.advance();return Optional.empty();
    }
    public static String pendingReason(ServerPlayer p){
        var context=ACTIVE.get(p);return context==null?"Sans migration has not completed native custody checks.":context.reason;
    }
    private static final class Context {
        final ServerPlayer player;
        final MinecraftServer server;
        PowerCombat.FamilyRetirement held;
        ServerLevel expectedWorld;
        Step step=Step.ARCHIVE;
        RangedActorJournal.Saved saved;
        RangedLegacyArchive.Receipt archive;
        CompletableFuture<RangedLegacyArchive.Receipt> archival;
        CompletableFuture<RangedActorDiskProof.Result> disk;
        Ready ready;
        long nextTick,lastTick=Long.MIN_VALUE;
        String reason="Waiting for original Sans archive and custody.";
        Context(ServerPlayer p,PowerCombat.FamilyRetirement held){
            player=p;server=p.server;expectedWorld=p.serverLevel();this.held=held;
            saved=RangedActorJournal.read(p).orElse(null);
            if(RangedActorJournal.exists(p)&&saved==null)quarantine("Unknown or malformed original Sans migration record was preserved.");
        }
        boolean live(){return physical(player)&&player.server==server&&player.level()==expectedWorld&&adopted(player)&&PowerProgression.owns(player,"sans");}
        void quarantine(String message){step=Step.QUARANTINED;reason=message;ready=null;}
        void save(RangedActorJournal.Saved next,Step awaiting){
            if(!RangedActorJournal.write(player,saved,next)){quarantine("Original migration record changed; preserved without overwrite.");return;}
            saved=next;
            ((RangedPlayerSaveAccess)server.getPlayerList()).huntersgates$saveRangedActor(player);
            step=awaiting;disk=null;
        }
        void verifySave(){
            if(disk==null){
                if(IO.getQueue().remainingCapacity()==0)return;
                Path directory=server.getWorldPath(LevelResource.PLAYER_DATA_DIR).toAbsolutePath().normalize();var expected=saved;
                disk=CompletableFuture.supplyAsync(()->RangedActorDiskProof.verify(directory,expected),IO);return;
            }
            if(!disk.isDone())return;
            var result=disk.join();disk=null;
            if(result==RangedActorDiskProof.Result.QUARANTINED){quarantine("Native player save proof is malformed, foreign or linked; preserved.");return;}
            if(result==RangedActorDiskProof.Result.PENDING){
                reason="Waiting for the original native player save to become verifiable.";
                ((RangedPlayerSaveAccess)server.getPlayerList()).huntersgates$saveRangedActor(player);nextTick=server.getTickCount()+100L;return;
            }
            if(!RangedActorJournal.read(player).filter(saved::equals).isPresent()){quarantine("Migration attachment changed while verifying its native save.");return;}
            if(step==Step.SAVE_PENDING){step=Step.CLEANUP;return;}
            var before=RangedNativeSkillSnapshot.capture(player).snapshot().orElse(null);
            if(before==null){quarantine("Final native actor snapshot is unavailable.");return;}
            var settlement=RangedLegacyCleanup.retire(player,archive);
            if(settlement.result()==RangedLegacyCleanup.Result.QUARANTINED||player.level()!=expectedWorld
                    ||settlement.returnedWorld()!=expectedWorld){quarantine("Original custody changed while verifying the final save.");return;}
            var after=RangedNativeSkillSnapshot.capture(player).snapshot().orElse(null);
            if(settlement.result()==RangedLegacyCleanup.Result.PENDING||after==null
                    ||!before.entityArchive().equals(after.entityArchive())||!before.nativeArchive().equals(after.nativeArchive())){
                save(saved.next(RangedActorJournal.Phase.PENDING),Step.SAVE_PENDING);return;
            }
            held.close();held=null;step=Step.READY;ready=new Ready(this);reason="Sans actor custody and original saved migration record verified.";
        }
        void advance(){
            if(step==Step.QUARANTINED||step==Step.READY)return;
            if(!live()){close();ACTIVE.remove(player,this);return;}
            long now=server.getTickCount();if(now<lastTick)nextTick=now;lastTick=now;if(now<nextTick)return;nextTick=now+10;
            try{
                switch(step){
                    case ARCHIVE->{
                        if(archival==null){
                            if(IO.getQueue().remainingCapacity()==0)return;
                            if(saved!=null){
                                Path data=server.getWorldPath(LevelResource.ROOT).toRealPath().resolve("data");UUID owner=player.getUUID();String expected=saved.archive();
                                archival=CompletableFuture.supplyAsync(()->RangedLegacyArchive.reopen(data,owner,expected),IO);
                            }else{
                                var read=RangedNativeSkillSnapshot.capture(player);
                                if(read.snapshot().isEmpty()){quarantine("Original native skill/state snapshot unavailable: "+read.status());return;}
                                var intent=RangedLegacyArchive.prepare(player,read.snapshot().orElseThrow()).orElse(null);
                                if(intent==null){quarantine("Original native archive preflight changed or was unsafe.");return;}
                                archival=CompletableFuture.supplyAsync(intent::persist,IO);
                            }
                            return;
                        }
                        if(!archival.isDone())return;archive=archival.join();archival=null;
                        if(!RangedLegacyArchive.canBeginCleanup(player,archive)){quarantine("Original historical archive could not be validated; preserved.");return;}
                        var next=saved==null?new RangedActorJournal.Saved(player.getUUID(),0,RangedActorJournal.Phase.PENDING,archive.fileSha256(),PowerCatalog.fingerprint())
                                :saved.next(RangedActorJournal.Phase.PENDING);
                        save(next,Step.SAVE_PENDING);reason="Original archive retained; verifying native pending save before custody changes.";
                    }
                    case SAVE_PENDING,SAVE_READY->verifySave();
                    case CLEANUP->{
                        var result=RangedLegacyCleanup.retire(player,archive);
                        // Only the actual original return owner may change our
                        // expected world during this synchronous cleanup call.
                        if(player.level()!=result.returnedWorld()){quarantine("A callback changed the actor world after native return recovery.");return;}
                        expectedWorld=result.returnedWorld();
                        if(result.result()==RangedLegacyCleanup.Result.QUARANTINED){quarantine("Original equipment or return custody is quarantined; no reset or reconstruction.");return;}
                        if(result.result()==RangedLegacyCleanup.Result.PENDING){reason="Original custody is still pending native removal or inventory space.";return;}
                        if(!physical(player)||!adopted(player)||RangedNativeSkillSnapshot.capture(player).snapshot().isEmpty()){
                            quarantine("Native actor changed during original custody settlement.");return;
                        }
                        save(saved.next(RangedActorJournal.Phase.READY),Step.SAVE_READY);reason="Original custody settled; verifying its final native save.";
                    }
                    default->{}
                }
            }catch(java.util.concurrent.RejectedExecutionException busy){reason="Sans migration IO is busy; the original actor remains paused.";}
            catch(Exception|LinkageError failure){
                LOG.log(System.Logger.Level.ERROR,"Sans migration remains quarantined for "+player.getUUID(),failure);
                quarantine("Native migration failed; original records and archive were preserved.");
            }
        }
        void close(){if(held!=null){held.close();held=null;}ready=null;}
    }
    private static void leave(ServerPlayer p){var context=ACTIVE.remove(p);if(context!=null)context.close();}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var context:List.copyOf(ACTIVE.values()))if(context.server==event.getServer()){
            if(!context.live()||context.step==Step.READY&&context.ready!=null&&!context.ready.current(context.player))leave(context.player);
            else context.advance();
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer p)leave(p);}
    @SubscribeEvent public static void death(LivingDeathEvent event){if(event.getEntity() instanceof ServerPlayer p)leave(p);}
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event){if(event.getEntity() instanceof ServerPlayer p){var c=ACTIVE.get(p);if(c!=null&&c.step==Step.READY)leave(p);}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var context:List.copyOf(ACTIVE.values()))if(context.server==event.getServer())leave(context.player);
        // Immutable queued archive/read operations finish normally. No shared
        // native future is cancelled and no departed body can inherit readiness.
    }
}
