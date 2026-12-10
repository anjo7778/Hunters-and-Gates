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
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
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
    private static volatile Fixture activeFixture;
    private SansRemoteCueClientProbe() {}
    public static Map<String,Object> diagnostic(){var f=activeFixture;return f==null?Map.of("planned",false):f.diagnostic();}
    public static void plan(FamilyClientProbe.Host host){
        var f=new Fixture();
        host.action("install bounded read-only remote fixture observations",()->{activeFixture=f;NeoForge.EVENT_BUS.addListener(f::serverFrame);});
        host.observeFrames(f::observerFrame);
        host.action("apply native eight-chunk view for the remote tracking boundary",f::prepareView);
        host.serverAwait("actual client information and integrated server view distance are synchronized",player->f.viewSynchronized(player,VIEW_CHUNKS));
        host.serverAwait("prepare a second actual survival Sans caster and bounded loaded ray corridor",f::prepare);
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
        // Tracking acknowledgement can precede rendering at the new observer
        // transform. Require actual settled world frames, with no remote head
        // or paid cue prerequisite before the native payment.
        host.await("actual observer world frames settle at "+distance,()->f.observerSettled(distance));
        host.armFrameCapture("probe_sans_gaster_constellation_remote_"+distance+"_warning",ID,()->f.ready(distance,tracked,false),()->{
            f.warningCaptured.add(distance);f.warningFrames.put(distance,FamilyRenderAudit.frame());return f.details("remote_charge_warning_"+distance,tracked);
        });
        host.armFrameCapture("probe_sans_gaster_constellation_remote_"+distance+"_firing",ID,()->f.ready(distance,tracked,true),()->{
            f.firingCaptured.add(distance);return f.details("remote_paid_firing_"+distance,tracked);
        });
        host.serverAwait("commit one real paid Titan volley with current native cadence and exact target at "+distance,player->{
            if(f.source==null||f.source.isRemoved()||f.source.controllerAge()<f.lastVolley+45
                    ||!SansCombatStates.safeExit(f.owner)||!f.targetReady())return false;
            // Native target acquisition and payment share this server task, so
            // an earlier readiness observation cannot credit a different target.
            f.volley(player,distance);return true;
        });
        host.serverAwait("the actual newly paid node generations are published at "+distance,player->f.publishIdentity(distance));
        host.await("actual remote warning framebuffer saved at "+distance,()->f.warningCaptured.contains(distance));
        host.await("actual remote firing framebuffer saved at "+distance,()->f.firingCaptured.contains(distance));
    }
    /** Existing global smoke cleanup calls this on the server thread after a failed step. */
    public static void failureCleanup(ServerPlayer viewer){var f=activeFixture;if(f!=null&&!f.closed)f.close(viewer);}
    private static final class Fixture {
        private record PaidVolley(int distance,int serial,int sourceAge,UUID target,List<Integer> slots,double cost,Map<String,Object> admission) {}
        private record Volley(PaidVolley paid,long born) {}
        ServerPlayer owner;EmbeddedChannel transport;SansGasterController source;Husk target;
        com.huntersandgates.test.monarch.MonarchQualificationFixture.Scope nativeJob;
        PlayerTeam team,priorTeam;Vec3 returned;float yaw,pitch;boolean gravity;CameraType camera;int previousRenderDistance;
        final Set<Long> forced=new HashSet<>();final Set<Integer> warningCaptured=new HashSet<>(),firingCaptured=new HashSet<>();
        final Map<Integer,Long> warningFrames=new HashMap<>();
        final Map<BlockPos,net.minecraft.world.level.block.state.BlockState> terrain=new HashMap<>();
        volatile int sourceId=-1,lastVolley=-100;volatile UUID sourceUuid;volatile Vec3 observerPoint=Vec3.ZERO,origin=Vec3.ZERO;
        volatile double deploymentPaid,volleyPaid;volatile Map<String,Object> qualification=Map.of(),nativeView=Map.of(),lastAdmission=Map.of();volatile boolean nearCaptured;
        int volleySerial;PaidVolley pendingVolley;volatile Volley currentVolley;
        long ownerJoinedAt;int ownerJoinedAge;boolean deploymentAttempted;
        volatile Map<String,Object> deploymentState=Map.of();
        ServerPlayer observer;volatile int observationDistance;volatile Vec3 lookPoint=Vec3.ZERO;volatile boolean closed;
        int observerDistance,settledFrames;long observerFrame=-1;
        Map<String,Object> observerState=Map.of();
        final Map<String,Map<String,Object>> firstReadiness=new LinkedHashMap<>(),lastReadiness=new LinkedHashMap<>(),firstPaidDraw=new LinkedHashMap<>();
        final Map<String,Integer> rejectionCounts=new LinkedHashMap<>();
        final Map<String,List<Integer>> paidAgeRanges=new LinkedHashMap<>();
        volatile Map<String,Object> serverState=Map.of();volatile Map<String,Map<String,Object>> serverWindows=Map.of();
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
        boolean prepare(ServerPlayer viewer){
            if(owner==null){
            observer=viewer;
            require(viewSynchronized(viewer,VIEW_CHUNKS),"Remote fixture uses actual synchronized native view settings");
            returned=viewer.position();yaw=viewer.getYRot();pitch=viewer.getXRot();gravity=viewer.isNoGravity();priorTeam=viewer.getTeam();
            // Existing client journeys retain live Society actors in the shared
            // arena. Translate this entire disposable corridor beyond their
            // acquisition range without changing any relative test geometry.
            PowerCombat.clear(viewer);origin=viewer.position().add(0,0,1024+8);viewer.setNoGravity(true);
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
            ownerJoinedAt=level.getGameTime();ownerJoinedAge=owner.tickCount;
            return false;
            }
            // Keep the original host step and its deadline. The original 61-player-
            // tick precondition must run under the world owner, allowing native
            // entity sections to settle before the one paid registry invocation.
            var level=viewer.serverLevel();
            boolean entitiesLoaded=level.areEntitiesLoaded(new ChunkPos(owner.blockPosition()).toLong());
            boolean entityTicking=level.isPositionEntityTicking(owner.blockPosition());
            var deployment=new LinkedHashMap<String,Object>();
            deployment.put("world_ticks_since_join",level.getGameTime()-ownerJoinedAt);
            deployment.put("owner_ticks_since_join",owner.tickCount-ownerJoinedAge);
            deployment.put("owner_entity_present",level.getEntity(owner.getUUID())==owner);
            deployment.put("entities_loaded",entitiesLoaded);deployment.put("entity_ticking",entityTicking);
            deployment.put("owner_uuid",owner.getUUID().toString());deployment.put("owner_alive",owner.isAlive());
            deployment.put("owner_position",point(owner.position()));deployment.put("owner_no_gravity",owner.isNoGravity());
            deploymentState=Map.copyOf(deployment);
            require(owner.isAlive()&&!owner.isRemoved()&&owner.serverLevel()==level,"The original remote caster remains live in its native world");
            if(level.getGameTime()-ownerJoinedAt<61||owner.tickCount-ownerJoinedAge<61
                    ||level.getEntity(owner.getUUID())!=owner||!entitiesLoaded||!entityTicking)return false;
            require(!deploymentAttempted,"The remote fixture invokes the original paid registry only once");deploymentAttempted=true;
            var state=owner.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
            state.Level=100;state.prevLevel=100;state.Intelligence=100;
            nativeJob=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepareJob(owner,"judgment");
            PowerProfiles.ensureAwakening(owner);
            require(com.huntersandgates.classes.HunterAdvancements.definition(owner).filter(job->job.id().equals("judgment")).isPresent()
                    &&!owner.hasData(PowerProfiles.FAMILY),"The separate paid remote caster owns the actual native Soul Warden job and unique claim");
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
            deployment.put("registry_invocations",1);deployment.put("controllers",sources.size());
            deployment.put("mana_before",before);deployment.put("mana_after",HunterMana.current(owner));
            deploymentState=Map.copyOf(deployment);
            require(sources.size()==1,"The native registry admitted exactly one real paid controller; native setup="+deploymentState);source=sources.getFirst();sourceId=source.getId();sourceUuid=source.getUUID();
            int nativeRange=viewer.server.getScaledTrackingDistance(source.getType().clientTrackingRange()*16);
            int trackingRange=Math.min(nativeRange,Math.min(viewer.requestedViewDistance(),viewer.server.getPlayerList().getViewDistance())*16);
            require(trackingRange==128,"Native eight-chunk tracking includes110 blocks and excludes180 without injected tracking");
            nativeView=Map.of("previous_render_chunks",previousRenderDistance,"render_chunks",VIEW_CHUNKS,
                    "server_requested_chunks",viewer.requestedViewDistance(),"server_limit_chunks",viewer.server.getPlayerList().getViewDistance(),
                    "entity_native_range_blocks",nativeRange,"effective_tracking_blocks",trackingRange);
            deploymentPaid=before-HunterMana.current(owner);require(deploymentPaid==Math.ceil(HunterMana.maximum(owner)*.1),"Original exact10% native deployment payment");
            move(viewer,origin.add(0,0,-8),origin.add(0,3.5,0));
            return true;
        }
        void observe(ServerPlayer viewer,int distance){
            observerPoint=origin.add(6,2,distance);lookPoint=origin.add(0,3.5,166);move(viewer,observerPoint,lookPoint);observationDistance=distance;
        }
        void observerFrame(RenderLevelStageEvent event){
            var mc=Minecraft.getInstance();int distance=observationDistance;
            if(closed||distance==0||mc.level==null||mc.player==null)return;
            long frame=FamilyRenderAudit.frame();if(frame==observerFrame)return;
            if(observerDistance!=distance){observerDistance=distance;settledFrames=0;}
            var camera=event.getCamera();var position=camera.getPosition();var look=camera.getLookVector();
            Vec3 actualLook=new Vec3(look.x(),look.y(),look.z()),expectedLook=lookPoint.subtract(position).normalize();
            var entity=mc.level.getEntity(sourceId);boolean tracked=entity!=null&&entity.getUUID().equals(sourceUuid);
            double playerError=mc.player.position().distanceToSqr(observerPoint);
            double cameraError=position.distanceToSqr(observerPoint.add(0,mc.player.getEyeHeight(),0));
            double lookDot=actualLook.dot(expectedLook);
            boolean settled=mc.options.getCameraType()==CameraType.FIRST_PERSON&&mc.screen==null&&mc.getOverlay()==null
                    &&playerError<.04&&cameraError<.04&&lookDot>.999&&tracked==(distance==110);
            settledFrames=settled?Math.min(2,settledFrames+1):0;observerFrame=frame;
            var state=new LinkedHashMap<String,Object>();state.put("distance",distance);state.put("frame",frame);
            state.put("settled_frames",settledFrames);state.put("native_source_present",tracked);state.put("camera",mc.options.getCameraType().name());
            state.put("player_position",point(mc.player.position()));state.put("camera_position",point(position));state.put("expected_position",point(observerPoint));
            state.put("player_error_squared",playerError);state.put("camera_error_squared",cameraError);state.put("look_dot",lookDot);
            observerState=Map.copyOf(state);
        }
        boolean observerSettled(int distance){return observerDistance==distance&&settledFrames>=2&&observerFrame==FamilyRenderAudit.frame();}
        void serverFrame(ServerTickEvent.Post event){
            if(closed||activeFixture!=this||source==null||owner==null||target==null||observer==null||observationDistance==0)return;
            long now=owner.level().getGameTime();if(now%SansRemoteCues.REFRESH!=0)return;
            var volley=currentVolley;var paid=volley==null?pendingVolley:volley.paid();
            var state=new LinkedHashMap<String,Object>();state.put("tick",now);state.put("distance",observationDistance);
            state.put("source",Map.of("uuid",source.getUUID().toString(),"age",source.controllerAge(),"removed",source.isRemoved(),
                    "funded",source.fundedActive(),"lease_valid",source.leaseValid()));
            state.put("owner",Map.of("alive",owner.isAlive(),"removed",owner.isRemoved(),"position",point(owner.position()),"mana",HunterMana.current(owner)));
            state.put("observer_eye",point(observer.getEyePosition()));
            state.put("target",Map.of("uuid",target.getUUID().toString(),"alive",target.isAlive(),"removed",target.isRemoved(),
                    "health",target.getHealth(),"maximum_health",target.getMaxHealth(),"absorption",target.getAbsorptionAmount(),
                    "position",point(target.position()),"velocity",point(target.getDeltaMovement()),"tick_count",target.tickCount));
            String phase="unpublished";
            var published=SansRemoteCues.auditFrame(source).orElse(null);
            if(published!=null){
                var packet=published.snapshot();var nodes=paid==null?List.<SansRemoteCues.Node>of():packet.nodes().stream().filter(n->paid.slots().contains(n.slot())).toList();
                state.put("published_tick",packet.tick());state.put("published_controller_age",published.controllerAge());
                // These are geometric eligibility observations, not delivery or
                // acknowledgement. Actual receipt/draw proof stays client-side.
                state.put("published_geometry_near_observer",SansRemoteCues.near(observer.getEyePosition(),packet.nodes()));
                state.put("published_paid_geometry_near_observer",SansRemoteCues.near(observer.getEyePosition(),nodes));
                state.put("published_paid_nodes",nodes.stream().map(n->Map.of("slot",n.slot(),"born",packet.tick()-n.age(),"age",n.age(),"charge",n.charge(),
                        "origin",point(n.origin()),"direction",point(n.direction()),"length",n.length(),"preview_length",n.previewLength())).toList());
                if(volley!=null&&volley.paid().distance()==observationDistance&&nodes.size()==3&&nodes.stream().allMatch(n->packet.tick()-n.age()==volley.born()))
                    phase=nodes.stream().allMatch(n->n.age()<n.charge())?"charging":"firing";
            }
            state.put("phase",phase);serverState=Map.copyOf(state);
            String key=observationDistance+"_"+phase;
            if(!serverWindows.containsKey(key)&&serverWindows.size()<8){var windows=new LinkedHashMap<>(serverWindows);windows.put(key,serverState);serverWindows=Map.copyOf(windows);}
        }
        Map<String,Object> diagnostic(){
            var out=new LinkedHashMap<String,Object>();out.put("planned",true);out.put("source_uuid",sourceUuid==null?"":sourceUuid.toString());
            out.put("observer",observerState);out.put("first_readiness",Map.copyOf(firstReadiness));out.put("latest_readiness",Map.copyOf(lastReadiness));
            out.put("first_same_volley_charging_draw",Map.copyOf(firstPaidDraw));out.put("paid_draw_age_ranges",Map.copyOf(paidAgeRanges));
            out.put("rejection_counts",Map.copyOf(rejectionCounts));out.put("server",serverState);out.put("server_windows",serverWindows);
            out.put("latest_native_admission",lastAdmission);out.put("native_deployment_setup",deploymentState);return Map.copyOf(out);
        }
        private static List<Double> point(Vec3 p){return List.of(p.x,p.y,p.z);}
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
            double before=HunterMana.current(owner);
            var admitted=SansBlasterProfiles.aimed(owner,Math.min(512,SansBlasterProfiles.generalRange(owner)));
            require(admitted==target,"Native acquisition must select the original remote hostile at payment; admission="+lastAdmission);
            require(source.volley(owner),
                    "Original native source admitted its observed hostile target and charged volley; admission="+lastAdmission);
            volleyPaid=before-HunterMana.current(owner);lastVolley=source.controllerAge();
            require(volleyPaid==SansBlasterProfiles.weightedPrice((int)Math.ceil(HunterMana.maximum(owner)*.02),2.75),"Original exact three-Titan weighted volley payment");
            pendingVolley=new PaidVolley(distance,++volleySerial,start,admitted.getUUID(),slots,volleyPaid,lastAdmission);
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
            observed.put("health",target.getHealth());observed.put("maximum_health",target.getMaxHealth());observed.put("absorption",target.getAbsorptionAmount());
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
            var mc=Minecraft.getInstance();var volley=currentVolley;
            var draw=sourceUuid==null?null:SansRemoteCuesClient.lastDraw(sourceUuid).orElse(null);
            String reason=rejection(mc,volley,draw,distance,tracked,firing);
            recordReadiness(mc,volley,draw,distance,tracked,firing,reason);
            return reason.equals("READY");
        }
        private String rejection(Minecraft mc,Volley volley, SansRemoteCuesClient.Draw draw,int distance,boolean tracked,boolean firing){
            if(mc.level==null||sourceUuid==null)return "WORLD_ABSENT";
            if(volley==null||volley.paid().distance()!=distance)return "VOLLEY_UNPUBLISHED";
            if(draw==null)return "DRAW_ABSENT";
            if(draw.frame()!=FamilyRenderAudit.frame())return "FRAME_STALE";
            if(draw.tick()!=mc.level.getGameTime())return "CLIENT_TICK_STALE";
            if(draw.heads()<1)return "HEADS_ABSENT";
            if(draw.nativeSourcePresent()!=tracked)return "TRACKING_STATE";
            if(tracked&&!draw.nativeDistanceCulled())return "NATIVE_DISTANCE_VISIBLE";
            var nodes=draw.nodes().stream().filter(node->volley.paid().slots().contains(node.slot())).toList();
            if(nodes.size()!=3)return "PAID_SLOTS_ABSENT";
            if(nodes.stream().anyMatch(node->!node.headDrawn()))return "PAID_HEAD_NOT_DRAWN";
            if(nodes.stream().anyMatch(node->node.born()!=volley.born()))return "PAID_BIRTH_MISMATCH";
            if(nodes.stream().anyMatch(node->draw.packetTick()-node.age()!=volley.born()))return "PACKET_BIRTH_MISMATCH";
            if(!firing){
                if(draw.chargingNodes()<=0)return "NOT_CHARGING";
                if(draw.warningSegments()<=0)return "WARNINGS_ABSENT";
                if(nodes.stream().anyMatch(node->node.age()<=0||node.age()>=node.charge()))return "PAID_CHARGE_WINDOW";
                if(nodes.stream().anyMatch(node->node.warningSegments()<=0))return "PAID_WARNINGS_ABSENT";
            }else{
                if(!warningCaptured.contains(distance))return "WARNING_NOT_CAPTURED";
                if(warningFrames.getOrDefault(distance,Long.MAX_VALUE)>=draw.frame())return "WARNING_FRAME_NOT_EARLIER";
                if(draw.firingNodes()<=0)return "NOT_FIRING";
                if(!(draw.longestBeam()>256))return "LONG_BEAM_ABSENT";
                if(!FamilyRenderAudit.inFrame(ID,"long_beam_geometry"))return "LONG_GEOMETRY_ABSENT";
                if(nodes.stream().anyMatch(node->!(node.age()>=node.charge()&&node.length()>0&&node.firstRayQuads()>0)))return "PAID_FIRE_GEOMETRY_ABSENT";
                if(nodes.stream().noneMatch(node->node.length()>256))return "PAID_LONG_BEAM_ABSENT";
            }
            return "READY";
        }
        private void recordReadiness(Minecraft mc,Volley volley, SansRemoteCuesClient.Draw draw,int distance,boolean tracked,boolean firing,String reason){
            String stage=distance+"_"+(firing?"firing":"warning"),key=stage+":"+reason;
            if(rejectionCounts.containsKey(key)||rejectionCounts.size()<64)rejectionCounts.merge(key,1,(a,b)->Math.min(20000,a+b));
            var nodes=draw==null||volley==null?List.<SansRemoteCuesClient.NodeDraw>of():draw.nodes().stream().filter(n->volley.paid().slots().contains(n.slot())).toList();
            boolean samePaid=volley!=null&&volley.paid().distance()==distance&&nodes.size()==3&&nodes.stream().allMatch(n->n.born()==volley.born());
            boolean firstCharging=samePaid&&nodes.stream().allMatch(n->n.age()>0&&n.age()<n.charge())&&!firstPaidDraw.containsKey(stage);
            if(samePaid){
                int low=nodes.stream().mapToInt(SansRemoteCuesClient.NodeDraw::age).min().orElse(0),high=nodes.stream().mapToInt(SansRemoteCuesClient.NodeDraw::age).max().orElse(0);
                var old=paidAgeRanges.get(stage);paidAgeRanges.put(stage,List.of(old==null?low:Math.min(old.get(0),low),old==null?high:Math.max(old.get(1),high)));
            }
            if(firstReadiness.containsKey(key)&&!firstCharging&&FamilyRenderAudit.frame()%4!=0)return;
            var state=new LinkedHashMap<String,Object>();state.put("reason",reason);state.put("distance",distance);state.put("firing",firing);
            state.put("frame",FamilyRenderAudit.frame());state.put("client_tick",mc.level==null?-1:mc.level.getGameTime());state.put("native_source_expected",tracked);
            state.put("observer",observerState);
            if(volley!=null)state.put("paid_identity",Map.of("distance",volley.paid().distance(),"serial",volley.paid().serial(),"source_age",volley.paid().sourceAge(),
                    "born",volley.born(),"slots",volley.paid().slots(),"target",volley.paid().target().toString(),"cost",volley.paid().cost()));
            if(draw!=null){
                var seen=new LinkedHashMap<String,Object>();seen.put("frame",draw.frame());seen.put("tick",draw.tick());seen.put("packet_tick",draw.packetTick());
                seen.put("heads",draw.heads());seen.put("warnings",draw.warningSegments());seen.put("charging",draw.chargingNodes());seen.put("firing",draw.firingNodes());
                seen.put("longest_beam",draw.longestBeam());seen.put("native_source_present",draw.nativeSourcePresent());seen.put("native_distance_culled",draw.nativeDistanceCulled());
                seen.put("selected_nodes",nodes.stream().map(n->Map.of("slot",n.slot(),"born",n.born(),"age",n.age(),"charge",n.charge(),
                        "length",n.length(),"head_drawn",n.headDrawn(),"warning_segments",n.warningSegments(),"first_ray_quads",n.firstRayQuads())).toList());
                state.put("actual_last_draw",Map.copyOf(seen));
            }
            var snapshot=Map.copyOf(state);lastReadiness.put(stage,snapshot);
            if(firstReadiness.size()<64)firstReadiness.putIfAbsent(key,snapshot);
            if(firstCharging)firstPaidDraw.put(stage,snapshot);
        }
        Map<String,Object> details(String phase,boolean tracked){
            var volley=currentVolley;
            var result=new LinkedHashMap<String,Object>();result.put("phase",phase);result.put("source",ID);result.put("source_uuid",sourceUuid.toString());
            result.put("native_job_fixture",nativeJob.evidence());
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
            closed=true;
            if(owner!=null){try{PowerCombat.clear(owner);}finally{try{var scope=nativeJob;nativeJob=null;if(scope!=null)scope.close();}finally{owner.discard();}}}if(target!=null)target.discard();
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
