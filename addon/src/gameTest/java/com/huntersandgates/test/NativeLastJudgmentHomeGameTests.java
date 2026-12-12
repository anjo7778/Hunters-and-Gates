package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.policy.LastJudgmentInheritance;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.*;

/** Original-home custody from a declared historical Job holder. These prepare
 * one disposable distant home before admission, then use actual native travel,
 * tickets, unload, logout/login and persisted return. No encounter history or
 * capability is seeded, and no paid boss victory/campaign is claimed. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeLastJudgmentHomeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=16_000,batch="alpha2_last_judgment_home_retention")
    public static void originalHomeSurvivesAbsentPlayerAndUnloadsAfterItsRealReturn(GameTestHelper h) {
        new Home(h,false).start();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=16_000,batch="alpha2_last_judgment_home_recovery")
    public static void originalPendingReturnReopensSavedUnloadedHomeAfterNativeRelogin(GameTestHelper h) {
        new Home(h,true).start();
    }

    private static final TicketType<UUID> SETUP=TicketType.create("hg_last_judgment_home_fixture",UUID::compareTo);
    private static final class Home implements AutoCloseable {
        final GameTestHelper h;final NativeLastJudgmentFixtures f;final boolean recovery;
        final ServerLevel world;final UUID setup=UUID.randomUUID();final ChunkPos center;
        final Vec3 home;final BlockPos floor;final Consumer<ChunkEvent.Load> loads=this::loaded;
        List<ChunkPos> homeChunks=List.of();TestHunters reopened;UUID attempt;
        int phase,ticks,setupColumns,blockedAt,originalLoads,newLoads;boolean setupHeld,closed,originalRemoved,tracking,departurePositionSent;
        Boolean lastSetupActorReady;
        Home(GameTestHelper h,boolean recovery) {
            this.h=h;this.recovery=recovery;f=NativeLastJudgmentFixtures.open(h);world=f.player.server.overworld();
            var initial=new ChunkPos(BlockPos.containing(f.home));center=new ChunkPos(initial.x+80,initial.z);
            home=new Vec3(center.getMinBlockX()+8.5,f.home.y,center.getMinBlockZ()+8.5);floor=BlockPos.containing(home).below();
            world.getChunkSource().addRegionTicket(SETUP,center,2,setup,true);setupHeld=true;
            NeoForge.EVENT_BUS.addListener(ChunkEvent.Load.class,loads);
            h.testInfo.addListener(new GameTestListener() {
                public void testStructureLoaded(GameTestInfo info) {}
                public void testPassed(GameTestInfo info,GameTestRunner runner) {close();}
                public void testFailed(GameTestInfo info,GameTestRunner runner) {close();}
                public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner) {close();}
            });
        }
        void start() {h.onEachTick(()->{if(!closed)try{tick();}catch(RuntimeException|Error failure){close();throw failure;}});}
        ServerPlayer actor() {return reopened==null?f.player:reopened.player;}
        boolean originalConnectionAbsent() {
            var connections=world.getServer().getConnection().getConnections();
            synchronized(connections){return connections.stream().noneMatch(connection->connection.getPacketListener()==f.player.connection);}
        }
        void controls() {
            if(!originalRemoved)f.tick();
            else h.assertTrue(originalConnectionAbsent(),"The deliberately logged-out original body has no remaining registered listener");
            if(reopened!=null) {
                h.assertTrue(reopened.ownsNativeConnectionTicking(),"The reopened native body owns its distinct current registered listener");
                reopened.acknowledgeNativeKeepAlives();reopened.acknowledgeNativeTeleports();
                HunterClassAccess.ensurePlayer(reopened.player);RangedPlayerSessions.ready(reopened.player);
            }
        }
        boolean loadedSetup() {
            for(int x=center.x-2;x<=center.x+2;x++)for(int z=center.z-2;z<=center.z+2;z++)
                if(world.getChunkSource().getChunkNow(x,z)==null)return false;
            return true;
        }
        boolean prepareSetupColumn() {
            h.assertTrue(phase==0&&setupHeld&&attempt==null&&!RangedLastJudgmentTrial.active(f.player),
                    "Explicit native terrain preparation belongs only to the declared pre-admission fixture");
            if(setupColumns<25) {
                int x=center.x-2+setupColumns/5,z=center.z-2+setupColumns%5;
                // A region ticket retains the requested area, but polling
                // getChunkNow does not finish its native FULL generation.
                // Complete at most one already-declared setup column per
                // fixture tick through the ordinary native chunk request.
                h.assertTrue(world.getChunkSource().getChunk(x,z,ChunkStatus.FULL,true)!=null,
                        "The original native FULL request must complete this one setup column");
                setupColumns++;
            }
            return setupColumns==25&&loadedSetup();
        }
        boolean homesLoaded() {return !homeChunks.isEmpty()&&homeChunks.stream().allMatch(c->world.getChunkSource().getChunkNow(c.x,c.z)!=null);}
        boolean homesUnloaded() {return !homeChunks.isEmpty()&&homeChunks.stream().allMatch(c->world.getChunkSource().getChunkNow(c.x,c.z)==null);}
        void loaded(ChunkEvent.Load event) {
            if(!tracking||event.getLevel()!=world)return;var at=event.getChunk().getPos();
            if(Math.abs(at.x-center.x)>2||Math.abs(at.z-center.z)>2)return;
            originalLoads++;if(event.isNewChunk())newLoads++;
        }
        void prepareHome() {
            h.assertTrue(loadedSetup(),"Only declared already-loaded disposable home terrain is prepared");
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++) {
                world.setBlockAndUpdate(floor.offset(x,0,z),Blocks.STONE.defaultBlockState());
                for(int y=1;y<=6;y++)world.setBlockAndUpdate(floor.offset(x,y,z),Blocks.AIR.defaultBlockState());
            }
        }
        void obstruct(boolean blocked) {
            h.assertTrue(homesLoaded(),"Test obstruction/restoration cannot secretly load the original home");
            // Deliberately make every original safe fallback unavailable while
            // the owner is away. The production return must wait honestly.
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=1;y<=6;y++)
                world.setBlockAndUpdate(floor.offset(x,y,z),(blocked?Blocks.STONE:Blocks.AIR).defaultBlockState());
        }
        void tick() {
            ticks++;controls();
            if(!originalRemoved||reopened!=null)h.assertTrue(actor().isAlive(),"Native return custody cannot waive actual actor death");
            switch(phase) {
                case 0 -> {
                    if(!prepareSetupColumn())return;
                    lastSetupActorReady=f.ready();if(!lastSetupActorReady)return;
                    prepareHome();f.player.teleportTo(world,home.x,home.y,home.z,0,0);phase=1;
                }
                case 1 -> {
                    if(!f.ready()||f.player.isChangingDimension())return;
                    h.assertTrue(f.player.position().equals(home),"The real existing holder stands at the declared distant home before admission");
                    f.enter();var observed=RangedLastJudgmentTrial.observeHome(f.player).orElseThrow();attempt=observed.attempt();
                    homeChunks=observed.originalChunks().stream().map(ChunkPos::new).toList();
                    h.assertTrue(homeChunks.equals(List.of(center))&&observed.heldChunks()==1&&homeTickets()==1,
                            "Exactly the original fallback chunk has one real minimal native home ticket");
                    releaseSetup();phase=2;
                }
                case 2 -> {
                    if(f.player.serverLevel()==world)return;
                    h.assertTrue(f.player.level().dimension().equals(RangedJobTrial.DIMENSION),"Actual original arena travel precedes the return obstruction");
                    obstruct(true);f.requestReturn();blockedAt=ticks;phase=3;
                }
                case 3 -> {
                    var original=PowerPolicyServer.authorityLedger(world.getServer()).lastJudgments().get(attempt);
                    if(original.state()!=LastJudgmentInheritance.State.FAILED_RETURN_PENDING||ticks-blockedAt<600)return;
                    h.assertTrue(homesLoaded()&&homeTickets()==homeChunks.size()&&world.players().stream().noneMatch(p->p.position().distanceToSqr(home)<128*128)
                                    &&f.player.level().dimension().equals(RangedJobTrial.DIMENSION)
                                    &&RangedLastJudgmentQualification.earnedStage(f.player).isEmpty(),
                            "Past ordinary temporary ticket lifetimes, absent-player home remains loaded only for its real pending return; obstruction cannot grant Authority");
                    if(recovery) {
                        // Original PlayerList owns save, logout events, level
                        // removal and body retirement. No synthetic event or
                        // private Session/return record is manufactured.
                        f.disconnectNativeBody();originalRemoved=true;
                        h.assertTrue(world.getServer().getPlayerList().getPlayer(f.player.getUUID())==null
                                        &&originalConnectionAbsent()&&!RangedLastJudgmentTrial.active(f.player)&&homeTickets()==0
                                        &&PowerPolicyServer.lastJudgmentReturnPending(world.getServer(),f.player.getUUID()),
                                "Actual logout releases the native arena/home leases while preserving the original pending journal");
                        phase=4;
                    } else {obstruct(false);phase=5;}
                }
                case 4 -> {
                    if(!homesUnloaded())return;
                    tracking=true;reopened=TestHunters.reopenIdentity(h,f.player.getGameProfile());reopened.observeNativePresences();
                    h.assertTrue(reopened.player!=f.player&&reopened.player.getUUID().equals(f.player.getUUID())
                                    &&reopened.player.level().dimension().equals(RangedJobTrial.DIMENSION)
                                    &&!reopened.player.isCreative()&&!reopened.player.isSpectator(),
                            "Actual native login reads the same saved Survival owner into a distinct body at its original interrupted arena");
                    reopened.enableNativeConnectionTicking();
                    phase=6;
                }
                case 6 -> {
                    var custody=RangedLastJudgmentTrial.observeHome(actor()).orElse(null);
                    if(custody==null||custody.heldChunks()==0||!homesLoaded())return;
                    h.assertTrue(custody.attempt().equals(attempt)&&homeTickets()==homeChunks.size()
                                    &&originalLoads>0&&newLoads==0
                                    &&PowerPolicyServer.lastJudgmentReturnPending(world.getServer(),actor().getUUID()),
                            "Recovery reloads existing saved native home chunks only; the same original attempt still waits for safe ground");
                    obstruct(false);phase=5;
                }
                case 5 -> {
                    var p=actor();if(RangedLastJudgmentTrial.active(p)||PowerPolicyServer.lastJudgmentReturnPending(world.getServer(),p.getUUID()))return;
                    var original=PowerPolicyServer.authorityLedger(world.getServer()).lastJudgments().get(attempt);
                    h.assertTrue(p.serverLevel()==world&&p.position().equals(home)&&original.state()==LastJudgmentInheritance.State.FAILED_RETURNED
                                    &&original.death().isEmpty()&&original.returned().isPresent()&&homeTickets()==0
                                    &&RangedLastJudgmentQualification.earnedStage(p).isEmpty(),
                            "Original safe native return is durable, retires its exact home ticket and grants no fabricated victory");
                    if(recovery) {
                        h.assertTrue(originalLoads>0&&newLoads==0,"Existing native saved terrain stayed unchanged throughout recovery loading");
                        finish();return;
                    }
                    p.teleportTo(world,f.home.x,f.home.y,f.home.z,0,0);phase=7;
                }
                case 7 -> {
                    if(!departurePositionSent){
                        var p=actor();
                        // The original same-world teleport and its native
                        // acknowledgement do not update vanilla chunk-player
                        // tracking. A real idle client next sends its current
                        // position; only that original handler moves tracking.
                        var before=p.getLastSectionPos();var position=p.position();
                        p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(position.x,position.y,position.z,
                                p.getYRot(),p.getXRot(),p.onGround()));
                        h.assertTrue(p.position().equals(position)&&p.getLastSectionPos().chunk().equals(p.chunkPosition()),
                                "An ordinary current-position packet updates original native tracking after the acknowledged test departure");
                        departurePositionSent=true;
                        System.out.println("HG_LAST_JUDGMENT_HOME_DEPARTURE "+new com.google.gson.Gson().toJson(Map.of(
                                "owner",p.getStringUUID(),"before_section",before.toString(),"after_section",p.getLastSectionPos().toString(),
                                "actual_position",position.toString(),"home_tickets",homeTickets())));
                    }
                    if(!homesUnloaded())return;
                    h.assertTrue(homeTickets()==0,"A completed original return cannot retain a hidden native home lease");finish();
                }
                default -> throw new AssertionError("Unknown original home test phase");
            }
        }
        int homeTickets() {
            if(attempt==null)return 0;
            try {
                var field=DistanceManager.class.getDeclaredField("tickets");field.setAccessible(true);
                var key=Ticket.class.getDeclaredField("key");key.setAccessible(true);
                var values=(Map<?,?>)field.get(world.getChunkSource().chunkMap.getDistanceManager());int count=0;
                for(var at:homeChunks) {
                    var found=values.get(at.toLong());if(!(found instanceof Iterable<?> tickets))continue;
                    for(var item:tickets)if(item instanceof Ticket<?> ticket&&ticket.getType().toString().equals("huntersgates_judgment_home")
                            &&attempt.equals(key.get(ticket))) {
                        h.assertTrue(ticket.getTicketLevel()==33&&!ticket.isForceTicks(),
                                "Home custody uses only minimal FULL tickets and never forces block/entity ticking");count++;
                    }
                }
                return count;
            }catch(ReflectiveOperationException unavailable){throw new IllegalStateException("Read-only native ticket observation required",unavailable);}
        }
        void releaseSetup() {if(setupHeld){world.getChunkSource().removeRegionTicket(SETUP,center,2,setup,true);setupHeld=false;}}
        void setupTrace() {
            var missing=new ArrayList<String>();
            for(int x=center.x-2;x<=center.x+2;x++)for(int z=center.z-2;z<=center.z+2;z++)
                if(world.getChunkSource().getChunkNow(x,z)==null)missing.add(x+","+z);
            int nativeSetupTickets=0;
            try {
                var field=DistanceManager.class.getDeclaredField("tickets");field.setAccessible(true);
                var key=Ticket.class.getDeclaredField("key");key.setAccessible(true);
                var values=(Map<?,?>)field.get(world.getChunkSource().chunkMap.getDistanceManager());
                if(values.get(center.toLong()) instanceof Iterable<?> tickets)for(var item:tickets)
                    if(item instanceof Ticket<?> ticket&&ticket.getType()==SETUP&&setup.equals(key.get(ticket)))nativeSetupTickets++;
            }catch(ReflectiveOperationException unavailable){nativeSetupTickets=-1;}
            var out=new LinkedHashMap<String,Object>();out.put("scope","Read-only disposable home setup diagnostics; no admission or return proof.");
            out.put("phase",phase);out.put("ticks",ticks);out.put("recovery",recovery);out.put("setup_held",setupHeld);
            out.put("explicit_full_setup_columns",setupColumns);
            out.put("native_setup_tickets",nativeSetupTickets);out.put("setup_center",center.toLong());out.put("missing_full_chunks",missing);
            out.put("last_setup_actor_ready",lastSetupActorReady);out.put("actor_custody",RangedPlayerSessions.pendingReason(actor()));
            out.put("departure_position_sent",departurePositionSent);out.put("native_player_section",actor().getLastSectionPos().toString());
            out.put("actor_dimension",actor().level().dimension().location().toString());out.put("actor_position",actor().position().toString());
            out.put("attempt",attempt==null?null:attempt.toString());
            System.out.println("HG_LAST_JUDGMENT_HOME_SETUP "+new com.google.gson.Gson().toJson(out));
        }
        void finish() {
            System.out.println("HG_LAST_JUDGMENT_HOME_RESULT "+new com.google.gson.Gson().toJson(Map.of(
                    "scope","Prepared historical Job holder; original native home retention/unload/return only, no earned campaign or victory.",
                    "relogin_recovery",recovery,"owner",actor().getStringUUID(),"attempt",attempt.toString(),
                    "home_chunks",homeChunks.stream().map(ChunkPos::toLong).toList(),"original_saved_chunk_loads",originalLoads,
                    "new_chunk_loads",newLoads,"held_native_tickets_after_return",homeTickets(),"declared_start",f.startingRecord())));
            close();h.succeed();
        }
        @Override public void close() {
            if(closed)return;closed=true;
            try {setupTrace();}catch(RuntimeException diagnostic){System.out.println("HG_LAST_JUDGMENT_HOME_SETUP_DIAGNOSTIC_ERROR "+diagnostic);}
            try {NeoForge.EVENT_BUS.unregister(loads);releaseSetup();}
            finally {try{if(reopened!=null)reopened.close();}finally{f.close();}}
        }
    }
}
