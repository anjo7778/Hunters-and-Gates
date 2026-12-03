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
    private SansRemoteCueClientProbe() {}
    public static void plan(FamilyClientProbe.Host host){
        var f=new Fixture();
        host.action("retain camera before remote Sans acceptance",()->{f.camera=Minecraft.getInstance().options.getCameraType();Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);});
        host.serverAction("prepare a second actual survival Sans caster and bounded loaded ray corridor",f::prepare);
        host.await("owner-near native source appears on the actual client",()->{
            var mc=Minecraft.getInstance();return mc.level!=null&&mc.level.getEntity(f.sourceId) instanceof SansGasterController source
                    &&source.getUUID().equals(f.sourceUuid)&&FamilyRenderAudit.inFrame(ID,"paid_gaster_nodes_12");
        });
        host.armFrameCapture("probe_sans_remote_owner_near",ID,()->{
            var mc=Minecraft.getInstance();return mc.level!=null&&mc.level.getEntity(f.sourceId) instanceof SansGasterController source
                    &&source.getUUID().equals(f.sourceUuid)&&source.distanceToSqr(mc.player)<96*96&&FamilyRenderAudit.inFrame(ID,"paid_gaster_nodes_12");
        },()->{f.nearCaptured=true;return f.details("ordinary_native_source",false);});
        host.await("ordinary owner-near production frame saved",()->f.nearCaptured);
        stage(host,f,110,true);
        stage(host,f,180,false);
        host.serverAction("retire the paid remote source and restore the disposable observer fixture",f::close);
        host.await("source-owned remote cues expire after actual native removal",()->!SansRemoteCuesClient.active(f.sourceUuid));
        host.action("restore camera after remote Sans acceptance",()->Minecraft.getInstance().options.setCameraType(f.camera));
    }
    private static void stage(FamilyClientProbe.Host host,Fixture f,int distance,boolean tracked){
        host.serverAction("move the real observer to "+distance+" blocks without moving the paid caster",player->f.observe(player,distance));
        host.await("native tracking reaches the "+distance+" block observation state",()->{
            var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||Math.abs(mc.player.getZ()-f.observerPoint.z)>1)return false;
            var source=mc.level.getEntity(f.sourceId);return tracked?source!=null&&source.getUUID().equals(f.sourceUuid):source==null;
        });
        host.armFrameCapture("probe_sans_remote_"+distance+"_warning",ID,()->f.ready(tracked,false),()->{
            f.warningCaptured.add(distance);return f.details("remote_charge_warning_"+distance,tracked);
        });
        host.armFrameCapture("probe_sans_remote_"+distance+"_firing",ID,()->f.ready(tracked,true),()->{
            f.firingCaptured.add(distance);return f.details("remote_paid_firing_"+distance,tracked);
        });
        host.serverAwait("real native volley cadence and action state are ready at "+distance,player->f.source!=null&&!f.source.isRemoved()
                &&f.source.controllerAge()>=f.lastVolley+45&&SansCombatStates.safeExit(f.owner));
        host.serverAction("commit one real paid Titan volley at "+distance,f::volley);
        host.await("actual remote warning framebuffer saved at "+distance,()->f.warningCaptured.contains(distance));
        host.await("actual remote firing framebuffer saved at "+distance,()->f.firingCaptured.contains(distance));
    }
    private static final class Fixture {
        ServerPlayer owner;EmbeddedChannel transport;SansGasterController source;Husk target;
        PlayerTeam team,priorTeam;Vec3 returned;float yaw,pitch;boolean gravity;CameraType camera;
        final Set<Long> forced=new HashSet<>();final Set<Integer> warningCaptured=new HashSet<>(),firingCaptured=new HashSet<>();
        final Map<BlockPos,net.minecraft.world.level.block.state.BlockState> terrain=new HashMap<>();
        volatile int sourceId=-1,lastVolley=-100;volatile UUID sourceUuid;volatile Vec3 observerPoint=Vec3.ZERO,origin=Vec3.ZERO;
        volatile double deploymentPaid,volleyPaid;volatile Map<String,Object> qualification=Map.of();volatile boolean nearCaptured;
        void prepare(ServerPlayer viewer){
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
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);target.setHealth(10000);level.addFreshEntity(target);
            double before=HunterMana.current(owner);HunterAbilityRegistry.cast(owner,PowerCatalog.get().abilities().get(ID).name());
            var sources=level.getEntitiesOfClass(SansGasterController.class,owner.getBoundingBox().inflate(8),e->e.ownedBy(owner));
            require(sources.size()==1,"The native registry admitted exactly one real paid controller");source=sources.getFirst();sourceId=source.getId();sourceUuid=source.getUUID();
            deploymentPaid=before-HunterMana.current(owner);require(deploymentPaid==Math.ceil(HunterMana.maximum(owner)*.1),"Original exact10% native deployment payment");
            move(viewer,origin.add(0,0,-8),origin.add(0,3.5,0));
        }
        void observe(ServerPlayer viewer,int distance){
            observerPoint=origin.add(6,2,distance);move(viewer,observerPoint,origin.add(0,3.5,166));
        }
        void volley(ServerPlayer viewer){
            require(source!=null&&!source.isRemoved()&&source.ownedBy(owner),"Actual original source remains live");
            double before=HunterMana.current(owner);require(source.volley(owner),"Original native source admitted its observed hostile target and charged volley");
            volleyPaid=before-HunterMana.current(owner);lastVolley=source.controllerAge();
            require(volleyPaid==SansBlasterProfiles.weightedPrice((int)Math.ceil(HunterMana.maximum(owner)*.02),2.75),"Original exact three-Titan weighted volley payment");
        }
        boolean ready(boolean tracked,boolean firing){
            var mc=Minecraft.getInstance();if(mc.level==null||sourceUuid==null)return false;
            var draw=SansRemoteCuesClient.lastDraw(sourceUuid).orElse(null);
            return draw!=null&&draw.tick()==mc.level.getGameTime()&&draw.heads()>0&&draw.nativeSourcePresent()==tracked
                    &&(!tracked||draw.nativeDistanceCulled())&&(firing?draw.firingNodes()>0:draw.chargingNodes()>0&&draw.warningSegments()>0);
        }
        Map<String,Object> details(String phase,boolean tracked){
            var result=new LinkedHashMap<String,Object>();result.put("phase",phase);result.put("source",ID);result.put("source_uuid",sourceUuid.toString());
            result.put("native_paid_deployment",deploymentPaid);result.put("native_paid_volley",volleyPaid);result.put("qualification_fixture",qualification);
            result.put("real_client_observer",true);result.put("second_survival_server_player",true);result.put("allied_observer_hostile_husk_target",true);
            result.put("native_source_expected_present",tracked);result.put("source_owner_stationary",true);result.put("production_draws",FamilyRenderAudit.snapshot().getOrDefault(ID,Set.of()));
            SansRemoteCuesClient.lastDraw(sourceUuid).ifPresent(draw->{result.put("remote_heads",draw.heads());result.put("warning_segments",draw.warningSegments());
                result.put("charging_nodes",draw.chargingNodes());result.put("firing_nodes",draw.firingNodes());result.put("longest_first_ray",draw.longestBeam());
                result.put("native_source_present",draw.nativeSourcePresent());result.put("native_source_distance_culled",draw.nativeDistanceCulled());});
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
