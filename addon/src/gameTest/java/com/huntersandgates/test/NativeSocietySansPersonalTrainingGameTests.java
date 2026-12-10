package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real paid city training remains useful practice, but cannot earn the new personal-combat certificate. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietySansPersonalTrainingGameTests {
    // This session spans real server ticks. Other CityLife fixtures replace the
    // server-wide Society owner and stop every live session during cleanup.
    @GameTest(template="empty",batch="huntersgates_sans_personal_training",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+161)
    public static void paidNativeTrainingDamageCannotEarnPersonalCombatCertification(GameTestHelper h)throws Exception{
        var city=new NativeSocietyCityLifeGameTests.Fixture(h,true);
        TestHunters actor;
        try{actor=TestHunters.awakened(h);}
        catch(RuntimeException|Error error){city.close();throw error;}
        var issuedTeleports=new ArrayList<Integer>();
        String teleportObserver="hg_personal_training_teleport";
        final TrainingLifecycleTrace[] lifecycle={null};
        var originalForced=new java.util.LinkedHashMap<Long,Boolean>();
        var connection=actor.player.connection.getConnection();
        final boolean[] registeredConnection={false};
        final boolean[] closed={false};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            try{TrainingService.stop(actor.player,false,"Personal certificate training control complete");PowerCombat.clear(actor.player);}
            finally{
                try{
                    if(lifecycle[0]!=null)lifecycle[0].close();
                    var pipeline=actor.player.connection.getConnection().channel().pipeline();
                    if(pipeline.get(teleportObserver)!=null)pipeline.remove(teleportObserver);
                    if(registeredConnection[0])actor.player.server.getConnection().getConnections().remove(connection);
                    actor.close();
                }finally{
                    try{
                        for(var entry:originalForced.entrySet())if(city.level.getForcedChunks().contains(entry.getKey())!=entry.getValue())
                            city.level.setChunkForced(net.minecraft.world.level.ChunkPos.getX(entry.getKey()),net.minecraft.world.level.ChunkPos.getZ(entry.getKey()),entry.getValue());
                    }finally{city.close();}
                }
            }
        };
        try{
            city.buildArena();
            var room=city.training.rooms().stream().filter(r->r.kind().equals("combat_arena")).findFirst().orElseThrow();
            // Retain only the authored room's original chunk footprint. The
            // native session guard must still reject any genuinely unloaded room.
            for(int x=Math.floorDiv(room.minX(),16);x<=Math.floorDiv(room.maxX(),16);x++)
                for(int z=Math.floorDiv(room.minZ(),16);z<=Math.floorDiv(room.maxZ(),16);z++){
                    long key=net.minecraft.world.level.ChunkPos.asLong(x,z);boolean wasForced=city.level.getForcedChunks().contains(key);
                    originalForced.put(key,wasForced);if(!wasForced)city.level.setChunkForced(x,z,true);city.level.getChunk(x,z);
                }
            // Observe actual packets without consuming or changing vanilla's
            // protocol-configuration messages, matching the existing native login controls.
            actor.player.connection.getConnection().channel().pipeline().addLast(teleportObserver,
                    new io.netty.channel.ChannelOutboundHandlerAdapter(){
                        @Override public void write(io.netty.channel.ChannelHandlerContext context,Object message,
                                io.netty.channel.ChannelPromise promise)throws Exception{
                            if(message instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket move){
                                if(issuedTeleports.size()>=8)throw new IllegalStateException("Native training teleport queue exceeds its finite bound");
                                issuedTeleports.add(move.getId());
                            }
                            context.write(message,promise);
                        }
                    });
            // Join once through the genuine player-list lifecycle. The formation
            // helper already adds its player to the level and must not be logged in again.
            actor.observeNativePresences();
            int nativeLoginServerTick=actor.player.server.getTickCount();
            actor.player.setGameMode(GameType.SURVIVAL);
            // Match the existing native-player controls: the original game
            // connection, not manual actor.tick() calls, advances this owner.
            connection.setupInboundProtocol(net.minecraft.network.protocol.game.GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    net.minecraft.network.RegistryFriendlyByteBuf.decorator(actor.player.server.registryAccess(),actor.player.connection.getConnectionType())),actor.player.connection);
            h.assertTrue(connection.isConnected()&&connection.getPacketListener()==actor.player.connection
                    &&!actor.player.server.getConnection().getConnections().contains(connection),"The exact native game connection is admitted once");
            actor.player.server.getConnection().getConnections().add(connection);registeredConnection[0]=true;
            actor.player.setPos(Vec3.atCenterOf(city.training.entrance()));
            long setupStarted=System.nanoTime();boolean[] started={false};
            NativeFixtureReadiness.run(h,"sans_personal_paid_training",
                    ()->NativeFixtureReadiness.ready(city.level,originalForced.keySet(),room.minY())&&actor.player.tickCount>0
                            // The pinned native login lifecycle refills MP after
                            // twenty server ticks, independently of mana_refresh.
                            // Let that genuine queued work finish before declaring
                            // this scene's mana and measuring its paid cast.
                            &&actor.player.server.getTickCount()-nativeLoginServerTick>20
                            &&city.level.isPositionEntityTicking(actor.player.blockPosition()),160,()->{
                if(started[0])return;started[0]=true;
                try{
            actor.state().Intelligence=100;PowerProfiles.assignForTest(actor.player,PowerFamily.SANS);
            var profile=PowerProgression.get(actor.player).orElseThrow();var sans=profile.families().get("sans");
            h.assertTrue(PowerProgression.updatePlayer(actor.player,profile.revision(),
                    profile.progress("sans",sans.preserveLegacy(PowerMastery.MASTER,sans.legacyAbilities()))),
                    "Declared component setup qualifies the genuine Sans owner before paid training");
            actor.state().Level=actor.state().prevLevel=100;PowerProfiles.ensureAwakening(actor.player);
            actor.state().golds=1_000;
            actor.state().Mana=HunterMana.maximum(actor.player);actor.state().MP=actor.state().Mana;
            net.solocraft.util.CooldownManager.set(actor.player,"mana_refresh",12000);
            h.assertTrue(TrainingService.start(actor.player,city.training.id(),CityLifeState.Equipment.DUMMY,CityLifeState.Grade.E).ok()
                    &&TrainingService.active(actor.player),"Actual native fee opens the original physical training session");
            lifecycle[0]=new TrainingLifecycleTrace(actor);
            h.assertTrue(acknowledgeIssuedTeleports(actor,issuedTeleports)>0,"The client acknowledges an actual native arena teleport packet");
            lifecycle[0].capture("after_native_teleport_ack");
            int ownerTicksAtAdmission=actor.player.tickCount;
            var reservation=city.state.trainingSessions().stream().filter(r->r.actor().equals(actor.player.getUUID())).findFirst().orElseThrow();
            h.assertTrue(actor.player.server.getPlayerList().getPlayer(actor.player.getUUID())==actor.player
                    &&actor.player.server.getPlayerList().getPlayers().contains(actor.player)&&room.bounds().contains(actor.player.position())
                    &&actor.state().golds==980,"The genuine logged-in owner acknowledges the actual arena teleport and pays its original 20-gold fee");
            var targets=city.level.getEntitiesOfClass(Husk.class,room.bounds(),e->e.getPersistentData().getBoolean(TrainingService.SIMULATION));
            h.assertTrue(targets.size()==1,"The existing training owner created exactly one original native simulation target");
            var target=targets.getFirst();float health=target.getHealth();
            h.assertTrue(!target.getPersistentData().getBoolean("huntersgates_mastery_farm")
                    &&TrainingService.allowedTarget(actor.player,target),"The control exercises real training provenance, separately from the farm-tag exclusion");
            actor.player.lookAt(EntityAnchorArgument.Anchor.EYES,target.getEyePosition());actor.player.setYHeadRot(actor.player.getYRot());
            var ability=PowerCatalog.get().abilities().get("sans_bone_lance");double mana=HunterMana.current(actor.player);
            var commits=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(actor.player,20,commits::add).orElseThrow()){
                HunterAbilityRegistry.cast(actor.player,ability.name());
            }
            h.assertTrue(commits.size()==1&&commits.getFirst().paidAmount()>0
                    &&HunterMana.current(actor.player)==mana-commits.getFirst().paidAmount(),"One actual transformed native bone cast pays its original positive mana charge");
            lifecycle[0].capture("after_native_paid_cast");
            h.runAfterDelay(60,()->{
                try{
                    var earlyReport=city.state.reports().stream().filter(r->r.id().equals(reservation.id())).findFirst();
                    h.assertTrue(TrainingService.active(actor.player)&&earlyReport.isEmpty(),
                            "The actual owner remains in its original paid session until normal stop; report="+earlyReport
                                    +"; position="+actor.player.position()+"; health="+actor.player.getHealth()
                                    +"; original lifecycle="+lifecycle[0].observations());
                    h.assertTrue(actor.player.tickCount>ownerTicksAtAdmission&&lifecycle[0].continuouslyLoaded(),
                            "The original native owner actually ticks and every original arena chunk stays loaded throughout paid practice");
                    h.assertTrue(target.getHealth()<health,"The paid personal root produces actual native health loss, not only target removal");
                    var progress=PowerProgression.get(actor.player).orElseThrow().families().get("sans");
                    h.assertTrue(!progress.completed().contains("sans_cert_blaster_personal")&&!progress.evidence().containsKey("sans_cert_blaster_personal"),
                            "Actual paid training damage cannot create any personal-combat certificate credit");
                    lifecycle[0].capture("before_normal_stop");
                    h.assertTrue(TrainingService.stop(actor.player,true,"Paid personal root training control").ok(),"The actual owner closes the paid training session normally");
                    lifecycle[0].capture("after_normal_stop");
                    h.assertTrue(acknowledgeIssuedTeleports(actor,issuedTeleports)>0,"The client acknowledges the actual native exit teleport packet");
                    var report=city.state.reports().stream().filter(r->r.id().equals(reservation.id())).findFirst().orElseThrow();
                    h.assertTrue(report.actor().equals(actor.player.getUUID())&&report.facility().equals(city.training.id())
                            &&report.scenario()==CityLifeState.Equipment.DUMMY&&report.grade()==CityLifeState.Grade.E
                            &&report.startedTick()==reservation.startedTick()&&report.completed()&&report.reason().equals("Paid personal root training control")
                            &&!TrainingService.active(actor.player)&&city.state.trainingSessions().stream().noneMatch(r->r.id().equals(reservation.id()))
                            &&report.hits()>0&&report.damage()>0&&report.damage()<=health&&actor.state().golds==980
                            &&HunterMana.current(actor.player)==mana-commits.getFirst().paidAmount(),
                            "The same reservation records normal completion, measured health loss and its 20-gold fee without refunding the native cast"
                                    +"; report="+report+"; reservation="+reservation+"; gold="+actor.state().golds
                                    +"; mana="+HunterMana.current(actor.player)+"; expected_mana="+(mana-commits.getFirst().paidAmount())
                                    +"; target_health_before="+health+"; target_health_after="+target.getHealth()
                                    +"; active="+TrainingService.active(actor.player)
                                    +"; original_mana_transitions="+lifecycle[0].manaTransitions());
                    h.succeed();
                }finally{cleanup.run();}
            });
                }catch(ReflectiveOperationException error){throw new AssertionError("Cannot observe the actual paid training session",error);}
            },cleanup,()->NativeFixtureReadiness.describe(city.level,originalForced.keySet(),room.minY(),setupStarted)
                    +"/owner_ticks="+actor.player.tickCount+"/owner_position="+actor.player.position()
                    +"/native_login_server_tick="+nativeLoginServerTick
                    +"/native_server_ticks_since_login="+(actor.player.server.getTickCount()-nativeLoginServerTick));
        }catch(Exception|Error error){cleanup.run();throw error;}
    }

    private static int acknowledgeIssuedTeleports(TestHunters actor,ArrayList<Integer> issued){
        var channel=(io.netty.channel.embedded.EmbeddedChannel)actor.player.connection.getConnection().channel();
        channel.runPendingTasks();channel.checkException();
        var observed=java.util.List.copyOf(issued);issued.clear();
        for(int id:observed)actor.player.connection.handleAcceptTeleportPacket(
                new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(id));
        return observed.size();
    }

    /** Read only the exact original session and guard predicates; never request a chunk or advance a clock. */
    private static final class TrainingLifecycleTrace implements AutoCloseable {
        private final TestHunters actor;
        private final java.lang.reflect.Field active;
        private final java.lang.reflect.Method loaded;
        private final Object original;
        private final CityLifeState.TrainingReservation reservation;
        private final net.minecraft.server.level.ServerLevel level;
        private final net.minecraft.world.phys.AABB bounds;
        private final ArrayList<String> rows=new ArrayList<>();
        private final ArrayList<String> manaChanges=new ArrayList<>();
        private double previousMana=Double.NaN;
        private final java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Pre> beforeTick;
        private final java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Post> beforePost,afterPost;
        private boolean ended;
        private boolean continuouslyLoaded=true;

        TrainingLifecycleTrace(TestHunters actor)throws ReflectiveOperationException{
            this.actor=actor;
            active=TrainingService.class.getDeclaredField("ACTIVE");active.setAccessible(true);
            loaded=TrainingService.class.getDeclaredMethod("loaded",net.minecraft.server.level.ServerLevel.class,net.minecraft.world.phys.AABB.class);loaded.setAccessible(true);
            original=session();if(original==null)throw new AssertionError("Missing actual training session at observation start");
            reservation=(CityLifeState.TrainingReservation)field(original,"reservation");
            level=(net.minecraft.server.level.ServerLevel)field(original,"level");
            bounds=(net.minecraft.world.phys.AABB)field(original,"bounds");
            beforeTick=event->{if(event.getServer()==actor.player.server)capture("server_pre");};
            beforePost=event->{if(event.getServer()==actor.player.server)capture("before_native_post");};
            afterPost=event->{if(event.getServer()==actor.player.server)capture("after_native_post");};
            var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
            bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,false,net.neoforged.neoforge.event.tick.ServerTickEvent.Pre.class,beforeTick);
            bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,false,net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,beforePost);
            bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,false,net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,afterPost);
            capture("after_native_start_before_ack");
        }
        private Object session()throws IllegalAccessException{
            var servers=(java.util.Map<?,?>)active.get(null);var sessions=(java.util.Map<?,?>)servers.get(actor.player.server);
            return sessions==null?null:sessions.get(actor.player.getUUID());
        }
        private static Object field(Object owner,String name)throws ReflectiveOperationException{
            var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);
        }
        void capture(String phase){
            if(ended||rows.size()>=200)return;
            try{
                boolean live=session()==original;
                var mapped=actor.player.server.getPlayerList().getPlayer(reservation.actor());
                boolean nativeLoaded=(boolean)loaded.invoke(null,level,bounds);continuouslyLoaded&=nativeLoaded;
                var missing=new ArrayList<String>();
                for(int x=Math.floorDiv((int)Math.floor(bounds.minX),16);x<=Math.floorDiv((int)Math.floor(bounds.maxX),16);x++)
                    for(int z=Math.floorDiv((int)Math.floor(bounds.minZ),16);z<=Math.floorDiv((int)Math.floor(bounds.maxZ),16);z++)
                        if(!level.hasChunk(x,z))missing.add(x+","+z);
                var feet=actor.player.blockPosition();var chunk=level.getChunkSource().getChunkNow(Math.floorDiv(feet.getX(),16),Math.floorDiv(feet.getZ(),16));
                double mana=HunterMana.current(actor.player);
                if(manaChanges.size()<66&&Double.compare(mana,previousMana)!=0){
                    var state=actor.state();
                    manaChanges.add("phase="+phase+"; game_tick="+level.getGameTime()+"; player_ticks="+actor.player.tickCount
                            +"; mana="+mana+"; raw_mp="+state.MP+"; native_maximum="+state.Mana
                            // Observe the pinned cooldown's actual deadline directly;
                            // its public remaining-time getter may clear expired metadata.
                            +"; refresh_deadline="+actor.player.getPersistentData().getLong("cd_mana_refresh")
                            +"; level="+state.Level+"; previous_level="+state.prevLevel+"; xp="+state.Xp
                            +"; original_session_live="+live);
                    previousMana=mana;
                }
                rows.add("phase="+phase+"; game_tick="+actor.player.server.overworld().getGameTime()
                        +"; session="+reservation.id()+"; original_session_live="+live+"; mapped_owner_present="+(mapped!=null)
                        +"; mapped_owner_same="+(mapped==actor.player)+"; player_list_contains="+actor.player.server.getPlayerList().getPlayers().contains(actor.player)
                        +"; mapped_alive="+(mapped!=null&&mapped.isAlive())+"; fixture_removed="+actor.player.isRemoved()
                        +"; mapped_same_level="+(mapped!=null&&mapped.level()==level)+"; mapped_in_bounds="+(mapped!=null&&bounds.contains(mapped.position()))
                        +"; native_loaded="+nativeLoaded+"; missing_chunks="+missing+"; native_bounds="+bounds
                        +"; fixture_position="+actor.player.position()+"; fixture_ticks="+actor.player.tickCount+"; health="+actor.player.getHealth()
                        +"; connected="+actor.player.connection.getConnection().isConnected()+"; changing_dimension="+actor.player.isChangingDimension()
                        +"; floor="+(chunk==null?"unloaded":chunk.getBlockState(feet.below())));
                if(!live)ended=true;
            }catch(ReflectiveOperationException error){throw new AssertionError("Cannot observe original training lifecycle",error);}
        }
        boolean continuouslyLoaded(){return continuouslyLoaded;}
        java.util.List<String> observations(){return java.util.List.copyOf(rows);}
        java.util.List<String> manaTransitions(){return java.util.List.copyOf(manaChanges);}
        @Override public void close(){
            var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;bus.unregister(beforeTick);bus.unregister(beforePost);bus.unregister(afterPost);
        }
    }
}
