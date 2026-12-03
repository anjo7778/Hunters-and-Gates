package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.client.SansRemoteCuesClient;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.network.SololevelingModVariables;

/** A real rendered client observes a second survival ServerPlayer's paid casts.
 * The source uses the production registry/controller/cue path, never injected
 * client packets or a test renderer. Prior progression is synthetic and disclosed. */
public final class SansRemoteCueClientProbe {
    private static final String ID="sans_gaster_constellation";
    private static final int VIEW_CHUNKS=8;
    private SansRemoteCueClientProbe() {}
    public static void plan(FamilyClientProbe.Host host){
        var f=new Fixture();
        host.action("apply native eight-chunk view for the remote tracking boundary",f::prepareView);
        host.serverAwait("actual client information and integrated server view distance are synchronized",player->f.viewSynchronized(player,VIEW_CHUNKS));
        host.serverAction("prepare a second actual survival Sans caster and bounded loaded ray corridor",f::prepare);
        host.await("owner-near native source appears on the actual client",()->{
            var mc=Minecraft.getInstance();return mc.level!=null&&mc.level.getEntity(f.sourceId) instanceof SansGasterController source
                    &&source.getUUID().equals(f.sourceUuid)&&FamilyRenderAudit.inFrame(ID,"paid_gaster_nodes_12");
        });
        host.armFrameCapture("probe_sans_gaster_constellation_remote_owner_near",ID,()->{
            var mc=Minecraft.getInstance();return mc.level!=null&&mc.level.getEntity(f.sourceId) instanceof SansGasterController source
                    &&source.getUUID().equals(f.sourceUuid)&&source.distanceToSqr(mc.player)<96*96&&FamilyRenderAudit.inFrame(ID,"paid_gaster_nodes_12");
        },()->{f.nearCaptured=true;return f.details("ordinary_native_source",true);});
        host.await("ordinary owner-near production frame saved",()->f.nearCaptured);
        stage(host,f,110,true);
        stage(host,f,180,false);
        host.serverAction("retire the paid remote source and restore the disposable observer fixture",f::close);
        host.await("source-owned remote cues expire after actual native removal",()->!SansRemoteCuesClient.active(f.sourceUuid));
        host.action("restore camera and native view distance after remote Sans acceptance",f::restoreView);
        host.serverAwait("original native client and server view distance are restored",player->f.viewSynchronized(player,f.previousRenderDistance));
    }
    private static void stage(FamilyClientProbe.Host host,Fixture f,int distance,boolean tracked){
        host.serverAction("move the real observer to "+distance+" blocks without moving the paid caster",player->f.observe(player,distance));
        host.await("native tracking reaches the "+distance+" block observation state",()->{
            var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||Math.abs(mc.player.getZ()-f.observerPoint.z)>1)return false;
            var source=mc.level.getEntity(f.sourceId);return tracked?source!=null&&source.getUUID().equals(f.sourceUuid):source==null;
        });
        host.serverAwait("the original remote hostile is alive, loaded, ticking and observed at "+distance,player->f.targetReady());
        host.armFrameCapture("probe_sans_gaster_constellation_remote_"+distance+"_warning",ID,()->f.ready(distance,tracked,false),()->{
            f.warningCaptured.add(distance);f.warningFrames.put(distance,FamilyRenderAudit.frame());return f.details("remote_charge_warning_"+distance,tracked);
        });
        host.armFrameCapture("probe_sans_gaster_constellation_remote_"+distance+"_firing",ID,()->f.ready(distance,tracked,true),()->{
            f.firingCaptured.add(distance);return f.details("remote_paid_firing_"+distance,tracked);
        });
        host.serverAwait("real native volley cadence and action state are ready at "+distance,player->f.source!=null&&!f.source.isRemoved()
                &&f.source.controllerAge()>=f.lastVolley+45&&SansCombatStates.safeExit(f.owner));
        host.serverAction("commit one real paid Titan volley at "+distance,player->f.volley(player,distance));
        host.serverAwait("the actual newly paid node generations are published at "+distance,player->f.publishIdentity(distance));
        host.await("actual remote warning framebuffer saved at "+distance,()->f.warningCaptured.contains(distance));
        host.await("actual remote firing framebuffer saved at "+distance,()->f.firingCaptured.contains(distance));
    }
    private static final class Fixture {
        private record PaidVolley(int distance,int serial,int sourceAge,UUID target,List<Integer> slots,double cost,Map<String,Object> admission) {}
        private record Volley(PaidVolley paid,long born) {}
        ServerPlayer owner;EmbeddedChannel transport;SansGasterController source;Husk target;
        PlayerTeam team,priorTeam;Vec3 returned;float yaw,pitch;boolean gravity;CameraType camera;int previousRenderDistance;
        final Set<Long> forced=new HashSet<>();final Set<Integer> warningCaptured=new HashSet<>(),firingCaptured=new HashSet<>();
        final Map<Integer,Long> warningFrames=new HashMap<>();
        final Map<BlockPos,net.minecraft.world.level.block.state.BlockState> terrain=new HashMap<>();
        volatile int sourceId=-1,lastVolley=-100;volatile UUID sourceUuid;volatile Vec3 observerPoint=Vec3.ZERO,origin=Vec3.ZERO;
        volatile double deploymentPaid,volleyPaid;volatile Map<String,Object> qualification=Map.of(),nativeView=Map.of(),lastAdmission=Map.of();volatile boolean nearCaptured;
        int volleySerial;PaidVolley pendingVolley;volatile Volley currentVolley;
        void prepareView(){
            var options=Minecraft.getInstance().options;camera=options.getCameraType();previousRenderDistance=options.renderDistance().get();
            options.setCameraType(CameraType.FIRST_PERSON);options.renderDistance().set(VIEW_CHUNKS);options.broadcastOptions();
        }
        void restoreView(){
            var options=Minecraft.getInstance().options;options.setCameraType(camera);options.renderDistance().set(previousRenderDistance);options.broadcastOptions();
        }
        boolean viewSynchronized(ServerPlayer viewer,int distance){
            return viewer.requestedViewDistance()==distance&&viewer.server.getPlayerList().getViewDistance()==distance;
        }
        void prepare(ServerPlayer viewer){
            require(viewSynchronized(viewer,VIEW_CHUNKS),"Remote fixture uses actual synchronized native view settings");
            returned=viewer.position();yaw=viewer.getYRot();pitch=viewer.getXRot();gravity=viewer.isNoGravity();priorTeam=viewer.getTeam();
            PowerCombat.clear(viewer);origin=viewer.position().add(0,0,8);viewer.setNoGravity(true);
            var level=viewer.serverLevel();var base=BlockPos.containing(origin);
            // Explicit disposable fixture loading only. Production cue/placement
            // code never generates or force-loads any chunk.
            for(int x=(base.getX()>>4)-1;x<=(base.getX()>>4)+1;x++)for(int z=(base.getZ()>>4)-1;z<=((base.getZ()+560)>>4)+1;z++){
                long key=ChunkPos.asLong(x,z);if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}level.getChunk(x,z);
            }
            for(int x=-6;x<=6;x++)for(int y=0;y<=7;y++)for(int z=-10;z<=560;z++){
                var pos=base.offset(x,y,z);var old=level.getBlockState(pos);if(!old.isAir()){terrain.put(pos,old);level.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2);}
            }
            var profile=new GameProfile(UUID.randomUUID(),"HG_RemoteCaster");var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            owner=new ServerPlayer(viewer.server,level,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);
            transport=new EmbeddedChannel(connection);NetworkRegistry.configureMockConnection(connection);
            owner.connection=new ServerGamePacketListenerImpl(viewer.server,connection,owner,cookie);owner.setGameMode(GameType.SURVIVAL);
            owner.getAbilities().instabuild=false;owner.getAbilities().invulnerable=false;owner.setPos(origin);owner.setNoGravity(true);owner.setYRot(0);owner.setXRot(0);
            require(HunterClassRegistry.assign(owner,HunterClassRegistry.FIGHTER),"Second caster has the original native class");level.addNewPlayer(owner);
            for(int i=0;i<61;i++)owner.tick();
            var state=owner.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
            state.Level=100;state.prevLevel=100;state.Intelligence=100;PowerProfiles.assignForTest(owner,PowerFamily.SANS);PowerProfiles.ensureAwakening(owner);
            qualification=SansClientQualificationFixture.prepare(owner,ID);PowerProfiles.ensureAwakening(owner);
            state.Mana=HunterMana.maximum(owner);state.MP=state.Mana;net.solocraft.util.CooldownManager.set(owner,"mana_refresh",12000);
            require(SansBlasterProfiles.preferred(owner,SansBlasterProfiles.Profile.TITAN)&&SansBlasterProfiles.extended(owner,true),"Earned Titan range preference");
            require(SansBlasterPlacement.mode(owner,SansBlasterPlacement.Mode.BLIND_SPOT),"Observed remote muzzle mode");
            team=level.getScoreboard().addPlayerTeam("HGRemote"+owner.getUUID().toString().substring(0,6));team.setAllowFriendlyFire(false);
            level.getScoreboard().addPlayerToTeam(owner.getScoreboardName(),team);level.getScoreboard().addPlayerToTeam(viewer.getScoreboardName(),team);
            target=new Husk(EntityType.HUSK,level);target.setPos(origin.add(0,2,170));target.setNoAi(true);target.setNoGravity(true);target.setYRot(0);
            // The owner-near observation deliberately leaves both real players
            // beyond vanilla's 128-block despawn distance from this test hostile.
            target.setPersistenceRequired();
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);target.setHealth(10000);
            require(level.addFreshEntity(target),"The original remote hostile entered the actual server world");
            double before=HunterMana.current(owner);HunterAbilityRegistry.cast(owner,PowerCatalog.get().abilities().get(ID).name());
            var sources=level.getEntitiesOfClass(SansGasterController.class,owner.getBoundingBox().inflate(8),e->e.ownedBy(owner));
            require(sources.size()==1,"The native registry admitted exactly one real paid controller");source=sources.getFirst();sourceId=source.getId();sourceUuid=source.getUUID();
            int nativeRange=viewer.server.getScaledTrackingDistance(source.getType().clientTrackingRange()*16);
            int trackingRange=Math.min(nativeRange,Math.min(viewer.requestedViewDistance(),viewer.server.getPlayerList().getViewDistance())*16);
            require(trackingRange==128,"Native eight-chunk tracking includes110 blocks and excludes180 without injected tracking");
            nativeView=Map.of("previous_render_chunks",previousRenderDistance,"render_chunks",VIEW_CHUNKS,
                    "server_requested_chunks",viewer.requestedViewDistance(),"server_limit_chunks",viewer.server.getPlayerList().getViewDistance(),
                    "entity_native_range_blocks",nativeRange,"effective_tracking_blocks",trackingRange);
            deploymentPaid=before-HunterMana.current(owner);require(deploymentPaid==Math.ceil(HunterMana.maximum(owner)*.1),"Original exact10% native deployment payment");
            move(viewer,origin.add(0,0,-8),origin.add(0,3.5,0));
        }
        void observe(ServerPlayer viewer,int distance){
            observerPoint=origin.add(6,2,distance);move(viewer,observerPoint,origin.add(0,3.5,166));
        }
        boolean targetReady(){
            require(target!=null&&target.isAlive()&&!target.isRemoved(),
                    "The original remote hostile must survive until its actual native volley; admission="+(target==null?"missing":admissionState()));
            var level=owner.serverLevel();double range=Math.min(512,SansBlasterProfiles.generalRange(owner));
            return target.tickCount>0&&level.getEntity(target.getUUID())==target&&level.hasChunkAt(target.blockPosition())
                    &&level.isPositionEntityTicking(target.blockPosition())&&SansBlasterProfiles.observed(owner,target,range)
                    &&SansBlasterProfiles.aimed(owner,range)==target;
        }
        void volley(ServerPlayer viewer,int distance){
            require(source!=null&&!source.isRemoved()&&source.ownedBy(owner),"Actual original source remains live");
            require(!SansAutomaticControls.blasters(owner),"Only the two explicit native manual volleys select this fixture's slots");
            currentVolley=null;int start=source.controllerAge();
            var slots=java.util.stream.IntStream.range(0,3).map(i->(volleySerial*3+i)%12).boxed().toList();
            lastAdmission=admissionState();
            double before=HunterMana.current(owner);require(source.volley(owner),
                    "Original native source admitted its observed hostile target and charged volley; admission="+lastAdmission);
            volleyPaid=before-HunterMana.current(owner);lastVolley=source.controllerAge();
            require(volleyPaid==SansBlasterProfiles.weightedPrice((int)Math.ceil(HunterMana.maximum(owner)*.02),2.75),"Original exact three-Titan weighted volley payment");
            pendingVolley=new PaidVolley(distance,++volleySerial,start,target.getUUID(),slots,volleyPaid,lastAdmission);
        }
        /** Runs only as a server task. Match the new paid slots against a real
         * published frame and its exact publish-time controller age. */
        boolean publishIdentity(int distance){
            var paid=pendingVolley;require(paid!=null&&paid.distance()==distance,"Expected the exact just-paid native volley");
            var published=SansRemoteCues.auditFrame(source).orElse(null);if(published==null)return false;
            var packet=published.snapshot();int age=published.controllerAge()-paid.sourceAge();
            if(age<=0||!packet.source().equals(sourceUuid)||!packet.owner().equals(owner.getUUID()))return false;
            var nodes=packet.nodes().stream().filter(node->paid.slots().contains(node.slot())).toList();
            if(nodes.size()!=3||nodes.stream().anyMatch(node->node.age()!=age))return false;
            require(nodes.stream().allMatch(node->node.profile()==SansBlasterProfiles.Profile.TITAN.ordinal()&&node.age()<node.charge()),
                    "The newly paid native Titan slots must publish their own charging phase");
            currentVolley=new Volley(paid,packet.tick()-age);return true;
        }
        /** Read-only native predicates from immediately before the actual volley.
         * These observations neither repair the fixture nor bypass admission. */
        Map<String,Object> admissionState(){
            var level=owner.serverLevel();double range=Math.min(512,SansBlasterProfiles.generalRange(owner));
            var aimed=SansBlasterProfiles.aimed(owner,range);Vec3 eye=target.getEyePosition();
            int cost=SansBlasterProfiles.weightedPrice((int)Math.ceil(HunterMana.maximum(owner)*.02),2.75);
            var state=new LinkedHashMap<String,Object>();
            state.put("source",Map.of("live",!source.isRemoved(),"owned",source.ownedBy(owner),"funded",source.fundedActive(),
                    "lease_valid",source.leaseValid(),"age",source.controllerAge(),"last_fixture_volley_age",lastVolley,
                    "fixture_cadence_ready",source.controllerAge()>=lastVolley+45));
            var observed=new LinkedHashMap<String,Object>();
            observed.put("uuid",target.getUUID().toString());observed.put("alive",target.isAlive());observed.put("removed",target.isRemoved());
            observed.put("removal_reason",String.valueOf(target.getRemovalReason()));observed.put("persistent",target.isPersistenceRequired());
            observed.put("tick_count",target.tickCount);observed.put("entity_loaded",level.getEntity(target.getUUID())==target);
            observed.put("chunk_loaded",level.hasChunkAt(target.blockPosition()));observed.put("entity_ticking",level.isPositionEntityTicking(target.blockPosition()));
            observed.put("native_valid",com.huntersandgates.integration.NativeHunterAccess.isValidTarget(owner,target));
            observed.put("distance",owner.distanceTo(target));observed.put("range",range);
            observed.put("loaded_line_clear",PowerCombat.blockedEnd(level,owner,owner.getEyePosition(),eye).distanceToSqr(eye)<.001);
            observed.put("observed",SansBlasterProfiles.observed(owner,target,range));observed.put("aimed_exact_target",aimed==target);
            observed.put("aimed_uuid",aimed==null?"none":aimed.getUUID().toString());
            state.put("target",Map.copyOf(observed));
            state.put("native_owner",Map.of("alive",owner.isAlive(),"removed",owner.isRemoved(),"action_safe",SansCombatStates.safeExit(owner),
                    "mana",HunterMana.current(owner),"maximum",HunterMana.maximum(owner),"free",HunterMana.isFree(owner),
                    "manual_volley_cost",cost,"manual_reserve_percent",0,"automatic_reserve_percent",SansAutomaticControls.reserve(owner),
                    "automatic_offense",SansAutomaticControls.blasters(owner)));
            return Map.copyOf(state);
        }
        boolean ready(int distance,boolean tracked,boolean firing){
            var mc=Minecraft.getInstance();if(mc.level==null||sourceUuid==null)return false;
            var volley=currentVolley;if(volley==null||volley.paid().distance()!=distance)return false;
            var draw=SansRemoteCuesClient.lastDraw(sourceUuid).orElse(null);
            if(draw==null||draw.frame()!=FamilyRenderAudit.frame()||draw.tick()!=mc.level.getGameTime()||draw.heads()<1
                    ||draw.nativeSourcePresent()!=tracked||tracked&&!draw.nativeDistanceCulled())return false;
            var nodes=draw.nodes().stream().filter(node->volley.paid().slots().contains(node.slot())).toList();
            if(nodes.size()!=3||nodes.stream().anyMatch(node->!node.headDrawn()||node.born()!=volley.born()
                    ||draw.packetTick()-node.age()!=volley.born()))return false;
            if(!firing)return draw.chargingNodes()>0&&draw.warningSegments()>0
                    &&nodes.stream().allMatch(node->node.age()>0&&node.age()<node.charge()&&node.warningSegments()>0);
            return warningCaptured.contains(distance)&&warningFrames.getOrDefault(distance,Long.MAX_VALUE)<draw.frame()
                    &&draw.firingNodes()>0&&draw.longestBeam()>256&&FamilyRenderAudit.inFrame(ID,"long_beam_geometry")
                    &&nodes.stream().allMatch(node->node.age()>=node.charge()&&node.length()>0&&node.firstRayQuads()>0)
                    &&nodes.stream().anyMatch(node->node.length()>256);
        }
        Map<String,Object> details(String phase,boolean tracked){
            var volley=currentVolley;
            var result=new LinkedHashMap<String,Object>();result.put("phase",phase);result.put("source",ID);result.put("source_uuid",sourceUuid.toString());
            result.put("native_paid_deployment",deploymentPaid);result.put("native_paid_volley",volley==null?0:volley.paid().cost());result.put("qualification_fixture",qualification);
            result.put("real_client_observer",true);result.put("second_survival_server_player",true);result.put("allied_observer_hostile_husk_target",true);
            result.put("native_source_expected_present",tracked);result.put("source_owner_stationary",true);result.put("production_draws",FamilyRenderAudit.snapshot().getOrDefault(ID,Set.of()));
            result.put("native_view",nativeView);
            result.put("native_volley_admission",volley==null?Map.of():volley.paid().admission());
            result.put("native_volley_identity",volley==null?Map.of():Map.of("distance",volley.paid().distance(),"serial",volley.paid().serial(),
                    "source_uuid",sourceUuid.toString(),"target_uuid",volley.paid().target().toString(),"source_age",volley.paid().sourceAge(),
                    "server_birth_tick",volley.born(),"slots",volley.paid().slots(),"native_cost",volley.paid().cost(),"paid",true));
            SansRemoteCuesClient.lastDraw(sourceUuid).ifPresent(draw->{
                var observed=new LinkedHashMap<String,Object>();
                observed.put("remote_heads",draw.heads());observed.put("warning_segments",draw.warningSegments());
                observed.put("charging_nodes",draw.chargingNodes());observed.put("firing_nodes",draw.firingNodes());observed.put("longest_first_ray",draw.longestBeam());
                observed.put("long_ray_geometry_submitted",FamilyRenderAudit.inFrame(ID,"long_beam_geometry"));
                observed.put("native_source_present",draw.nativeSourcePresent());observed.put("native_source_distance_culled",draw.nativeDistanceCulled());
                observed.put("frame",draw.frame());observed.put("packet_tick",draw.packetTick());
                observed.put("nodes",draw.nodes().stream().map(node->Map.of("slot",node.slot(),"born",node.born(),"age",node.age(),"charge",node.charge(),
                        "length",node.length(),"first_ray_quads",node.firstRayQuads(),"warning_segments",node.warningSegments(),"head_drawn",node.headDrawn())).toList());
                result.put("remote_draw",observed);
            });
            return result;
        }
        void close(ServerPlayer viewer){
            if(owner!=null){PowerCombat.clear(owner);owner.discard();}if(target!=null)target.discard();
            if(team!=null){var board=viewer.serverLevel().getScoreboard();board.removePlayerFromTeam(viewer.getScoreboardName(),team);if(priorTeam!=null)board.addPlayerToTeam(viewer.getScoreboardName(),priorTeam);board.removePlayerTeam(team);}
            terrain.forEach((pos,state)->viewer.serverLevel().setBlock(pos,state,2));terrain.clear();
            for(long key:forced)viewer.serverLevel().setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
            forced.clear();if(transport!=null)transport.finishAndReleaseAll();viewer.setNoGravity(gravity);
            viewer.connection.teleport(returned.x,returned.y,returned.z,yaw,pitch);
        }
        private static void move(ServerPlayer viewer,Vec3 destination,Vec3 look){
            Vec3 delta=look.subtract(destination.add(0,viewer.getEyeHeight(),0));float yaw=(float)(Math.toDegrees(Math.atan2(delta.z,delta.x))-90);
            float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z)));
            viewer.connection.teleport(destination.x,destination.y,destination.z,yaw,pitch);viewer.setDeltaMovement(Vec3.ZERO);
        }
        private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    }
}
