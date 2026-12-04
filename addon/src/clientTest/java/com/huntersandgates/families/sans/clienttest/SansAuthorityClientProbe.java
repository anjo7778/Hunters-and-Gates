package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.client.SansCastClient;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Positive paid-render acceptance on a separate survival owner. The original
 * gallery's unqualified actor still executes every negative admission check.
 * Earlier mastery/room witnesses and God observations are explicit test data;
 * native selection, physical item consumption, journals, claims, paid casts,
 * production controllers and the observed framebuffer are real runtime paths.
 * Directional caster captures use a fully resistant victim and therefore do
 * not establish victim throw motion or the full Motion Lab presentation. */
public final class SansAuthorityClientProbe {
    public static final Set<String> ROOTS=Set.of("sans_absolute_dominion","sans_final_judgment","sans_infinite_corridor","sans_gaster_armageddon");
    private static final String DOMINION="sans_absolute_dominion",FINAL="sans_final_judgment",CORRIDOR="sans_infinite_corridor",ARMAGEDDON="sans_gaster_armageddon";
    private static volatile Fixture active;
    private SansAuthorityClientProbe() {}
    public static Map<String,Object> evidence(){var f=active;if(f==null)return Map.of();
        var data=new LinkedHashMap<>(f.published);data.put("native_progress_diagnostic",f.progress);
        data.put("observer_arrival_diagnostic",f.arrivalDiagnostic);return Map.copyOf(data);}
    public static void plan(Function<String,Host> hosts){
        var f=new Fixture();var first=hosts.apply(DOMINION);
        first.action("prepare separate earned Authority render observation",()->{
            active=f;f.camera=Minecraft.getInstance().options.getCameraType();f.hideGuiBefore=Minecraft.getInstance().options.hideGui;
            var mc=Minecraft.getInstance();var info=mc.getConnection().getPlayerInfo(mc.player.getUUID());
            Fixture.require(info!=null,"The real observer has its native player profile before the separate-owner fixture");f.viewerProfile=info.getProfile();
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);Minecraft.getInstance().options.hideGui=true;
            NeoForge.EVENT_BUS.addListener(f::tick);
        });
        first.serverAction("create a separate survival owner and commit actual Authority transactions",f::prepare);
        first.serverAwait("the actual Authority render arena becomes entity ticking",viewer->f.ready());
        first.await("the real client receives supported Authority terrain and native actors",()->f.observerAt(f.arrival,"supported_ground"));
        first.serverAction("place the observer on the received physical camera support",viewer->{
            Fixture.require(!viewer.isNoGravity(),"The supported observer retains normal native gravity");
            Fixture.move(viewer,f.viewpoint,f.origin.add(0,3,6));
        });
        first.await("the real observer reaches the separate Authority arena",()->f.viewerReady());
        stage(hosts.apply(DOMINION),f,DOMINION,List.of("active"));
        stage(hosts.apply(FINAL),f,FINAL,List.of("command_left","bones","command_right","command_up","command_down","firing"));
        stage(hosts.apply(CORRIDOR),f,CORRIDOR,List.of("apertures"));
        var god=hosts.apply(ARMAGEDDON);
        god.serverAction("start the real post-Authority quest with disclosed render prerequisites",viewer->f.startQuest());
        god.serverAwait("ordinary native ticks complete the disclosed God observations and separate claim",viewer->{
            if(f.failure!=null)throw f.failure;return f.godReady;
        });
        stage(god,f,ARMAGEDDON,List.of("warning","firing"));
        god.serverAction("retire the separate paid owner and preserve the original client lineage",f::close);
        god.await("all four paid controller identities disappear from the real client",f::clientSourcesGone);
        god.action("restore the original view after paid Authority acceptance",()->{
            f.restoreClientView();f.clientRemoved=true;f.publish();
        });
    }
    private static void stage(Host host,Fixture f,String id,List<String> phases){
        host.serverAction("prepare bounded native paid render case "+id,viewer->f.prepareCast(id));
        host.serverAwait("ordinary native action readiness for earned "+id,viewer->f.ready()&&SansCombatStates.safeExit(f.owner)
                &&!EpicFightGuardBridge.isActionLocked(f.owner)&&!f.owner.isUsingItem());
        if(id.equals(FINAL)){
            host.serverAction("place the real observer on the supported close Final Judgment viewpoint",f::prepareFinalView);
            host.await("the client receives the grounded close Final Judgment viewpoint",f::finalViewReady);
            host.await("the tracked paid owner receives native Epic Fight mode",f::nativeCasterReady);
        }
        host.action("reset source-specific render observations "+id,()->FamilyRenderAudit.reset(id));
        for(String phase:phases){
            String name="probe_"+id+"_earned_"+phase;
            host.armFrameCapture(name,id,()->f.drawn(id,phase),()->f.frame(id,phase));
        }
        host.serverAction("pay the real earned native cast "+id,viewer->f.cast(id));
        for(String phase:phases)host.awaitCapture("probe_"+id+"_earned_"+phase);
        host.serverAwait("observe completed native paid behavior "+id,viewer->f.completed(id));
        host.serverAction("close the exact paid controller without refund "+id,viewer->f.finishCast(id));
        host.await("paid source removal reaches the actual client "+id,()->f.clientSourceGone(id));
        host.serverAction("record owned cleanup and native payment "+id,viewer->{
            f.recordCleanup(id);host.check(Boolean.TRUE.equals(f.receipts.get(id).get("cleanup_verified")),
                    "Earned paid renderer retains native cost cooldown ownership and cleanup: "+id);
        });
        if(id.equals(FINAL)){
            host.serverAction("restore the wide physical observer viewpoint after Final Judgment",f::restoreWideView);
            host.await("the client receives the original supported wide viewpoint",f::viewerReady);
        }
    }
    private static final class Fixture {
        private static final String CLAIM_KEY="vessel:"+JudgmentNativeAccess.SOUL_WARDEN;
        private static final double OFF_RAY_MARGIN=.125;
        private record Observation(long due,String goal,UUID encounter,UUID target) {}
        ServerPlayer owner,observer;EmbeddedChannel transport;Husk target,bystander;
        GameProfile viewerProfile;
        Vec3 origin,returned,viewpoint,arrival;float yaw,pitch;boolean gravity,hideGuiBefore;CameraType camera;
        JudgmentNativeAccess.View viewerNative;CompoundTag viewerProgression;
        Set<UUID> previousWardens=Set.of();Set<String> previousObserverClaims=Set.of();
        int claimLimit,claimLimitAfter=-1,claimLimitCleanup=-1,claimsBefore,claimsAfter=-1,claimsCleanup=-1;
        boolean claimCreated,claimReleased,otherClaimsPreserved,observerClaimsPreserved,observerStatePreserved;
        final Map<BlockPos,BlockState> terrain=new LinkedHashMap<>();final Set<Long> forced=new LinkedHashSet<>();
        final List<BlockPos> observerPad=new ArrayList<>();
        final Map<String,LeasedFamilyController> sources=new LinkedHashMap<>();
        final Map<String,Map<String,Object>> receipts=new LinkedHashMap<>();
        final Set<String> captured=Collections.synchronizedSet(new HashSet<>());
        final Map<String,Long> capturedFrames=new HashMap<>();
        final Queue<Observation> observations=new ArrayDeque<>();
        volatile Map<String,Object> published=Map.of();volatile Map<String,Object> currentReceipt=Map.of(),progress=Map.of();
        volatile Map<String,Object> arrivalDiagnostic=Map.of();long lastArrivalSample;String lastArrivalPhase="";
        volatile int currentId=-1;volatile UUID currentUuid;volatile String currentAbility="";
        volatile boolean godReady,closed,clientRemoved;volatile AssertionError failure;
        volatile boolean clientOwnerProfileSeen,ownerPlayerInfoRemoved,observerPlayerInfoPreserved;
        int observedGoals,completionPolls;long questStarted,castGameTime,castStartedNanos,lastProgressTick=Long.MIN_VALUE;
        double targetSpeed,damageBudget;boolean sourceClosed;
        int armageddonObservedTicks,armageddonFiringTicks,armageddonSegments,armageddonIntersections;
        boolean armageddonHostileObserved;
        int finalSharedIntersections;boolean finalControlPlaced,finalHostileObserved,finalCapturedTargetUnchanged;
        void prepare(ServerPlayer viewer){
            observer=viewer;returned=viewer.position();yaw=viewer.getYRot();pitch=viewer.getXRot();gravity=viewer.isNoGravity();
            viewerNative=JudgmentNativeAccess.view(viewer).orElseThrow();viewerProgression=viewer.getData(PowerProfiles.PROGRESSION).copy();
            origin=returned.add(1024,0,0);var level=viewer.serverLevel();var base=BlockPos.containing(origin);
            for(int x=(base.getX()>>4)-2;x<=(base.getX()>>4)+2;x++)for(int z=(base.getZ()>>4)-2;z<=(base.getZ()>>4)+2;z++){
                long key=ChunkPos.asLong(x,z);if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}level.getChunk(x,z);
            }
            for(int x=-20;x<=20;x++)for(int z=-20;z<=24;z++)for(int y=-1;y<=14;y++){
                var pos=base.offset(x,y,z);var old=level.getBlockState(pos);var next=y==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState();
                if(!old.equals(next)){terrain.put(pos,old);level.setBlock(pos,next,2);}
            }
            var profile=new GameProfile(UUID.randomUUID(),"HG_Authority");var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            owner=new ServerPlayer(viewer.server,level,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);
            transport=new EmbeddedChannel(connection);NetworkRegistry.configureMockConnection(connection);
            owner.connection=new ServerGamePacketListenerImpl(viewer.server,connection,owner,cookie);owner.setGameMode(GameType.SURVIVAL);
            owner.getAbilities().instabuild=false;owner.getAbilities().invulnerable=false;owner.setPos(origin);owner.setNoGravity(false);owner.setOnGround(true);
            require(HunterClassRegistry.assign(owner,HunterClassRegistry.FIGHTER),"Separate paid owner retains the original native class");
            // Vanilla requires PlayerInfo before it can create the tracked PLAYER entity.
            viewer.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(owner)));level.addNewPlayer(owner);
            for(int i=0;i<61;i++)owner.tick();
            var vars=vars();vars.Level=100;vars.prevLevel=100;vars.Intelligence=100;vars.Player=true;
            PowerProfiles.assignForTest(owner,PowerFamily.SANS);PowerProfiles.ensureAwakening(owner);
            checkNativeClaimCapacity();
            SansAuthorityClientQualification.qualifyAuthority(owner);PowerProfiles.ensureAwakening(owner);
            recordNativeClaim();
            require(SansQualification.trueAuthority(owner)&&!SansQualification.godQualified(owner),"Actual fragment and Authority claim do not pre-grant God");
            target=enemy(origin.add(0,0,10));bystander=enemy(origin.add(12,0,10));
            targetSpeed=target.getAttributeValue(Attributes.MOVEMENT_SPEED);
            viewpoint=origin.add(-16,5,-16);arrival=new Vec3(viewpoint.x,origin.y,viewpoint.z);
            double supportTop=Math.rint(viewpoint.y);
            require(Math.abs(supportTop-viewpoint.y)<.0000001,"Physical support must align with the unchanged camera height");
            var support=BlockPos.containing(viewpoint.x,supportTop-1,viewpoint.z);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
                var pos=support.offset(x,0,z);var old=level.getBlockState(pos);observerPad.add(pos);terrain.putIfAbsent(pos,old);
                if(!old.is(Blocks.STONE))level.setBlock(pos,Blocks.STONE.defaultBlockState(),2);
            }
            require(observerPad.stream().allMatch(terrain::containsKey),"Every changed observer support block retains its original terrain");
            require(level.getBlockState(BlockPos.containing(arrival).below()).is(Blocks.STONE),"Initial observer arrival has real ground support");
            // Receive distant chunks while standing on the arena floor. The
            // final native teleport occurs only after this pad reaches the client.
            viewer.setNoGravity(false);move(viewer,arrival,origin.add(0,3,6));
            publish();
        }
        Husk enemy(Vec3 at){
            var mob=new Husk(EntityType.HUSK,owner.serverLevel());mob.setPos(at);mob.setNoAi(true);mob.setNoGravity(true);mob.setPersistenceRequired();
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);mob.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            require(owner.serverLevel().addFreshEntity(mob)&&mob.getHealth()==1000,"Actual persistent target has bounded native health");return mob;
        }
        boolean ready(){if(failure!=null)throw failure;return owner!=null&&owner.isAlive()&&!owner.isRemoved()&&target!=null&&target.isAlive()
                &&owner.serverLevel().isPositionEntityTicking(owner.blockPosition())&&owner.serverLevel().isPositionEntityTicking(target.blockPosition());}
        boolean observerAt(Vec3 expected,String phase){
            var mc=Minecraft.getInstance();var caster=mc.level==null?null:mc.level.getEntity(owner.getId());
            var victim=mc.level==null?null:mc.level.getEntity(target.getId());
            var info=mc.getConnection()==null?null:mc.getConnection().getPlayerInfo(owner.getUUID());
            boolean profile=info!=null&&info.getProfile().getId().equals(owner.getUUID());
            boolean support=mc.level!=null&&observerPad.size()==9&&observerPad.stream()
                    .allMatch(pos->mc.level.hasChunkAt(pos)&&mc.level.getBlockState(pos).is(Blocks.STONE));
            boolean ready=mc.player!=null&&mc.level!=null&&mc.getConnection()!=null&&caster!=null&&victim!=null&&profile&&support
                    &&mc.player.position().distanceToSqr(expected)<.04&&!mc.player.isNoGravity()&&mc.player.onGround();
            long now=System.nanoTime();
            if(ready||!phase.equals(lastArrivalPhase)||now-lastArrivalSample>=1_000_000_000L){
                lastArrivalSample=now;lastArrivalPhase=phase;var data=new LinkedHashMap<String,Object>();
                data.put("phase",phase);data.put("expected_position",point(expected));
                data.put("client_position",mc.player==null?List.of():point(mc.player.position()));
                data.put("distance_squared",mc.player==null?-1:mc.player.position().distanceToSqr(expected));
                data.put("client_no_gravity",mc.player!=null&&mc.player.isNoGravity());data.put("client_on_ground",mc.player!=null&&mc.player.onGround());
                data.put("owner_entity_seen",caster!=null);data.put("target_entity_seen",victim!=null);data.put("owner_profile_seen",profile);
                data.put("support_blocks_received",support);data.put("client_game_time",mc.level==null?-1:mc.level.getGameTime());
                arrivalDiagnostic=Map.copyOf(data);
            }
            if(!ready)return false;
            require(caster.getUUID().equals(owner.getUUID())&&victim.getUUID().equals(target.getUUID())
                    &&mc.player.getUUID().equals(observer.getUUID()),"Tracked client actors retain the exact native caster, target and observer identities");
            return true;
        }
        boolean viewerReady(){if(!observerAt(viewpoint,"final_supported_viewpoint"))return false;
            clientOwnerProfileSeen=true;publish();return true;}
        Vec3 finalViewpoint(){return origin.add(-4,0,-4);}
        void prepareFinalView(ServerPlayer viewer){
            require(viewer==observer&&!viewer.isNoGravity()&&PowerTargets.standable(viewer,finalViewpoint()),
                    "The close observer retains native gravity on the existing loaded arena floor");
            move(viewer,finalViewpoint(),origin.add(0,1,4));
            // Stay behind the unchanged caster aim, so even an eligible PvP
            // observer cannot enter the native aimed-target cone.
            require(viewer.getEyePosition().subtract(owner.getEyePosition()).normalize().dot(PowerTargets.aim(owner))<0
                    &&SansBlasterProfiles.aimed(owner,64)==target,
                    "The close observer remains behind the caster and cannot replace the selected hostile");
        }
        boolean finalViewReady(){
            if(!observerAt(finalViewpoint(),"final_grounded_close_viewpoint"))return false;
            var mc=Minecraft.getInstance();
            require(mc.level.getBlockState(BlockPos.containing(finalViewpoint()).below()).is(Blocks.STONE)
                    &&mc.options.getCameraType()==CameraType.FIRST_PERSON&&mc.options.hideGui,
                    "Final Judgment has a supported first-person view with the HUD hidden");
            return true;
        }
        void restoreWideView(ServerPlayer viewer){
            require(viewer==observer&&!viewer.isNoGravity()&&PowerTargets.standable(viewer,viewpoint),
                    "The original physical observer support remains loaded and safe");
            move(viewer,viewpoint,origin.add(0,3,6));
        }
        void restoreClientView(){
            var options=Minecraft.getInstance().options;options.setCameraType(camera);options.hideGui=hideGuiBefore;
            require(options.getCameraType()==camera&&options.hideGui==hideGuiBefore,
                    "Authority capture restores the exact original camera and HUD options");
        }
        void prepareCast(String id){
            require(ready(),"The same real paid owner and target remain alive");PowerCombat.clear(owner);SansCorridorController.clearSelection(owner);
            owner.setPos(origin);owner.setYRot(0);owner.setXRot(0);owner.setDeltaMovement(Vec3.ZERO);owner.setOnGround(true);
            var patch=EpicFightCapabilities.getServerPlayerPatch(owner);require(patch!=null,"Native Epic Fight owner exists");
            patch.toEpicFightMode(true);patch.setModelYRot(0,true);patch.setStamina(patch.getMaxStamina());
            target.setPos(origin.add(0,0,10));target.setDeltaMovement(Vec3.ZERO);target.setHealth(1000);target.invulnerableTime=0;
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(id.equals(DOMINION)?0:1);
            bystander.setHealth(1000);bystander.setPos(origin.add(12,0,10));bystander.setDeltaMovement(Vec3.ZERO);
            require(NativeHunterAccess.isValidTarget(owner,target),"Paid cast observes an actual valid hostile target");
            require(NativeHunterAccess.isValidTarget(owner,bystander),"The separate damage control remains an actual hostile, not a protected ally");
            SansAutomaticControls.configure(owner,20,false);SansAutomaticControls.configureBones(owner,false);
            SansBlasterProfiles.preferred(owner,SansBlasterProfiles.Profile.STANDARD);SansBlasterProfiles.clearMix(owner,id);
            SansBlasterProfiles.extended(owner,false);SansBlasterPlacement.mode(owner,SansBlasterPlacement.Mode.PERSONAL);
            PowerProfiles.ensureAwakening(owner);var ability=PowerCatalog.get().abilities().get(id);
            require(NativeHunterAccess.hasLearned(owner,ability.name()),"Actual earned stage learns its native root: "+id);
            var menu=SansMenuNetwork.snapshot(owner,false);require(menu.abilities().stream().anyMatch(a->a.id().equals(id)&&a.learned()&&a.lock().isBlank()),
                    "Actual earned production menu unlocks the positive render root: "+id);
            var vars=vars();vars.Mana=HunterMana.maximum(owner);vars.MP=vars.Mana;net.solocraft.util.CooldownManager.set(owner,"mana_refresh",12000);
            AbilityCooldowns.clear(owner,"huntersgates",id);sourceClosed=false;currentId=-1;currentUuid=null;currentAbility=id;
            damageBudget=(id.equals(FINAL)?3:4)*PowerEngine.damage(owner,12)*(1+SansPassiveRules.stage(owner).magic());
            if(id.equals(FINAL)){finalSharedIntersections=0;finalControlPlaced=false;finalHostileObserved=true;finalCapturedTargetUnchanged=true;}
            if(id.equals(ARMAGEDDON)){
                armageddonObservedTicks=0;armageddonFiringTicks=0;armageddonSegments=0;armageddonIntersections=0;armageddonHostileObserved=true;
                require(SansBlasterProfiles.targets(owner,SansBlasterProfiles.generalRange(owner),16).contains(bystander),
                        "Armageddon's off-ray control is one of its observed hostile candidates");
            }
            if(id.equals(CORRIDOR)){
                require(SansCorridorController.select(owner,0,true),"First aperture comes from the real owner position");
                owner.setPos(origin.add(0,0,8));require(SansCorridorController.select(owner,1,true),"Second aperture comes from a safe observed owner position");
                owner.setPos(origin);
            }
        }
        void cast(String id){
            var ability=PowerCatalog.get().abilities().get(id);var commits=new ArrayList<NativeCastCommits.Receipt>();
            double before=HunterMana.current(owner),maximum=HunterMana.maximum(owner),percent=id.equals(CORRIDOR)?10:30;
            int cooldown=id.equals(CORRIDOR)?900:id.equals(DOMINION)?1800:2400;
            require(!HunterMana.isFree(owner)&&owner.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Paid owner never uses creative/free admission");
            if(id.equals(FINAL)||id.equals(ARMAGEDDON))require(SansBlasterProfiles.aimed(owner,64)==target,"Exact selected hostile precedes the native sequence");
            try(var watch=NativeCastCommits.observe(owner,20,()->true,commits::add).orElseThrow()){HunterAbilityRegistry.cast(owner,ability.name());}
            double paid=before-HunterMana.current(owner);
            require(commits.size()==1&&paid==Math.ceil(maximum*percent/100)&&commits.getFirst().paidAmount()==paid
                    &&AbilityCooldowns.remainingTicks(owner,"huntersgates",id)==cooldown,"Exactly one native paid commit and original cooldown: "+id);
            var found=owner.serverLevel().getEntitiesOfClass(LeasedFamilyController.class,owner.getBoundingBox().inflate(48),s->s.ownedBy(owner)&&s.sourceAbility().equals(id));
            require(found.size()==1,"Exactly one production controller owns the admitted paid cast: "+id);
            var source=found.getFirst();require(source.fundedActive()&&source.leaseValid()&&source.renderAdmitted(),"Paid ownership precedes visible presentation");
            if(source instanceof SansGasterController gaster)require(capturedTarget(gaster).equals(target.getUUID()),"Controller binds the actual selected aim target");
            if(id.equals(FINAL)){
                // Only after real admission captures targetId, introduce the distinct
                // eligible hostile inside the same forthcoming attack geometry.
                bystander.setPos(target.position());bystander.setDeltaMovement(Vec3.ZERO);
                require(!bystander.getUUID().equals(target.getUUID())&&SansBlasterProfiles.targets(owner,64,16).contains(bystander)
                        &&capturedTarget((SansGasterController)source).equals(target.getUUID()),"The intersecting hostile neither substitutes nor recaptures Final Judgment's victim");
                finalControlPlaced=true;
            }
            sources.put(id,source);currentId=source.getId();currentUuid=source.getUUID();
            castGameTime=owner.serverLevel().getGameTime();castStartedNanos=System.nanoTime();completionPolls=0;lastProgressTick=Long.MIN_VALUE;
            var receipt=new LinkedHashMap<String,Object>();receipt.put("owner_uuid",owner.getUUID().toString());receipt.put("source_uuid",source.getUUID().toString());
            receipt.put("target_uuid",target.getUUID().toString());receipt.put("bystander_uuid",bystander.getUUID().toString());
            receipt.put("mana_before",before);receipt.put("mana_after_opening",HunterMana.current(owner));receipt.put("maximum_mana",maximum);receipt.put("opening_paid",paid);
            receipt.put("native_commits",commits.size());receipt.put("cooldown_ticks",cooldown);receipt.put("native_owner_qualified",true);receipt.put("source_owned",source.ownedBy(owner));
            receipt.put("native_survival",true);receipt.put("free_cast",false);receipt.put("god_qualified",SansQualification.godQualified(owner));
            receipt.put("target_scope",id.equals(FINAL)?"captured_victim":id.equals(ARMAGEDDON)?"observed_hostiles":"none");
            receipt.put("damage_budget_scope",id.equals(FINAL)?"captured_victim":id.equals(ARMAGEDDON)?"per_victim":"none");
            receipt.put("bystander_role",id.equals(FINAL)?"intersecting_unselected_hostile":id.equals(ARMAGEDDON)?"off_ray_hostile":"no_damage_control");
            receipts.put(id,Map.copyOf(receipt));currentReceipt=receipts.get(id);captureProgress(true);publish();
        }
        boolean drawn(String id,String phase){
            var mc=Minecraft.getInstance();if(!id.equals(currentAbility)||currentUuid==null||mc.level==null)return false;
            if(id.equals(FINAL)&&!finalViewReady())return false;
            var entity=mc.level.getEntity(currentId);
            if(!(entity instanceof LeasedFamilyController source)||!source.getUUID().equals(currentUuid)||!source.sourceAbility().equals(id)||!source.renderAdmitted())return false;
            if(source instanceof SansSpatialFieldController field)return field.mode()==SansSpatialFieldController.Mode.ABSOLUTE
                    &&field.visualAge()>=20&&field.visualAge()<220&&FamilyRenderAudit.inFrame(id,"absolute_dominion");
            if(source instanceof SansCorridorController corridor)return corridor.visualEndpoints().size()==2&&FamilyRenderAudit.inFrame(id,"bounded_corridor_apertures");
            if(source instanceof SansGasterController gaster){
                if(!gaster.visualOwner().filter(owner.getUUID()::equals).isPresent())return false;
                var command=commandGesture(phase);
                if(command!=SansCastGesture.NONE)return id.equals(FINAL)&&commandDraw(command)!=null;
                var nodes=gaster.visualNodes();if(nodes.isEmpty()||!FamilyRenderAudit.inFrame(id,"paid_gaster_nodes_"+nodes.size()))return false;
                if(phase.equals("bones"))return nodes.stream().anyMatch(n->n.kind()==PowerConstructEntity.BONE&&n.age()>=n.charge());
                if(phase.equals("warning"))return nodes.stream().anyMatch(n->n.kind()==PowerConstructEntity.BLASTER&&n.age()>=0&&n.age()<n.charge());
                return captured.contains(id+":"+(id.equals(FINAL)?"bones":"warning"))
                        &&FamilyRenderAudit.frame()>capturedFrames.getOrDefault(id+":"+(id.equals(FINAL)?"bones":"warning"),Long.MAX_VALUE)
                        &&nodes.stream().anyMatch(n->n.kind()==PowerConstructEntity.BLASTER&&n.age()>=n.charge()&&n.length()>0);
            }
            return false;
        }
        boolean nativeCasterReady(){
            var mc=Minecraft.getInstance();if(mc.level==null||owner==null)return false;
            var actor=mc.level.getEntity(owner.getId());
            if(!(actor instanceof net.minecraft.world.entity.LivingEntity living)||!actor.getUUID().equals(owner.getUUID()))return false;
            var patch=EpicFightCapabilities.getEntityPatch(living,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
            return patch!=null&&!patch.isVanillaMode();
        }
        private static SansCastGesture commandGesture(String phase){
            return switch(phase){case "command_left"->SansCastGesture.JUDGMENT_LEFT;case "command_right"->SansCastGesture.JUDGMENT_RIGHT;
                case "command_up"->SansCastGesture.JUDGMENT_UP;case "command_down"->SansCastGesture.JUDGMENT_DOWN;default->SansCastGesture.NONE;};
        }
        private SansCastClient.Draw commandDraw(SansCastGesture expected){
            if(!nativeCasterReady())return null;
            var actor=(net.minecraft.world.entity.LivingEntity)Minecraft.getInstance().level.getEntity(owner.getId());
            var draw=SansCastClient.lastDraw(owner.getUUID()).orElse(null);var motion=SansCastClient.motion(owner.getUUID()).orElse(null);
            if(draw==null||motion==null||!SansCastClient.active(actor)||!FINAL.equals(draw.source())||draw.gesture()!=expected
                    ||!draw.renderer().equals("epicfight_native")||draw.frame()!=SansCastClient.frame()
                    ||draw.elapsed()<5.6f||draw.elapsed()>=9||Math.abs(draw.armX())<=.1f||!draw.otherPartsUntouched()
                    ||draw.hand().length!=16||draw.root().length!=16||draw.thigh().length!=16
                    ||motion.generation()!=draw.generation()||motion.frames()<2||motion.maximumHandChange()<=.02f
                    ||motion.maximumRootChange()>=.001f||motion.maximumThighChange()>=.001f)return null;
            return draw;
        }
        private Map<String,Object> commandFrame(String phase){
            var draw=commandDraw(commandGesture(phase));require(draw!=null,"The saved frame must retain the actual directional caster draw");
            var motion=SansCastClient.motion(owner.getUUID()).orElseThrow();
            var data=new LinkedHashMap<>(SansCastClientProbe.details(draw,"paid_authority_owner"));
            data.put("owner_uuid",owner.getUUID().toString());data.put("arm",draw.gesture().arm().name());
            data.put("selected_hand_joint",draw.gesture().arm().joint("Hand"));
            data.put("draw_frame",draw.frame());data.put("current_cast_frame",SansCastClient.frame());
            data.put("fixture_scope","fully_resistant_target_caster_pose_only");
            data.put("motion",Map.of("generation",motion.generation(),"frames",motion.frames(),
                    "maximum_hand_change",motion.maximumHandChange(),"maximum_root_change",motion.maximumRootChange(),
                    "maximum_thigh_change",motion.maximumThighChange()));
            return Map.copyOf(data);
        }
        Map<String,Object> frame(String id,String phase){
            var source=(LeasedFamilyController)Minecraft.getInstance().level.getEntity(currentId);var geometry=new LinkedHashMap<String,Object>();
            geometry.put("entity_class",source.getClass().getName());geometry.put("render_admitted",source.renderAdmitted());
            if(source instanceof SansSpatialFieldController field){geometry.put("kind","dominion");geometry.put("age",field.visualAge());geometry.put("radius",field.mode().radius);}
            else if(source instanceof SansCorridorController corridor){geometry.put("kind","corridor");geometry.put("remaining",corridor.visualRemaining());
                geometry.put("endpoints",corridor.visualEndpoints().stream().map(e->Map.of("feet",point(e.feet()),"normal",point(e.normal()))).toList());}
            else if(source instanceof SansGasterController gaster){geometry.put("kind","gaster");geometry.put("owner_uuid",gaster.visualOwner().orElseThrow().toString());
                geometry.put("nodes",gaster.visualNodes().stream().map(n->Map.of("kind",n.kind(),"age",n.age(),"charge",n.charge(),"length",n.length(),"width",n.width())).toList());}
            captured.add(id+":"+phase);capturedFrames.put(id+":"+phase,FamilyRenderAudit.frame());
            var data=new LinkedHashMap<String,Object>(Map.of("ability",id,"phase",phase,"source_uuid",source.getUUID().toString(),"owner_uuid",owner.getUUID().toString(),
                    "native_paid_receipt",currentReceipt,"qualification_fixture",qualification(),"geometry",Map.copyOf(geometry),
                    "production_draws",FamilyRenderAudit.snapshot().getOrDefault(id,Set.of()),"draw_frame",FamilyRenderAudit.frame()));
            if(commandGesture(phase)!=SansCastGesture.NONE)data.put("caster_motion",commandFrame(phase));
            return Map.copyOf(data);
        }
        boolean completed(String id){
            if(failure!=null)throw failure;
            var source=sources.get(id);require(source!=null,"Expected the exact admitted source");
            completionPolls++;captureProgress(false);
            if(id.equals(DOMINION))return source instanceof SansSpatialFieldController field&&field.active()
                    &&Math.abs(target.getAttributeValue(Attributes.MOVEMENT_SPEED)-targetSpeed*.65)<.00001;
            if(id.equals(CORRIDOR))return !source.isRemoved()&&source.controllerAge()>=24;
            return source.isRemoved();
        }
        void finishCast(String id){
            var source=sources.get(id);int age=source.controllerAge();double maximum=((Number)receipts.get(id).get("maximum_mana")).doubleValue();
            double opening=((Number)receipts.get(id).get("opening_paid")).doubleValue();
            int bills=id.equals(CORRIDOR)?age/20:id.equals(ARMAGEDDON)?12:0;
            double upkeep=bills*Math.ceil(maximum*(id.equals(ARMAGEDDON)?.02:.01));
            require(HunterMana.current(owner)==maximum-opening-upkeep,"Exact native opening plus observed upkeep, without free renewal: "+id);
            if(id.equals(DOMINION))require(target.getHealth()==1000&&bystander.getHealth()==1000,"Dominion has no automatic damage");
            if(id.equals(FINAL)){
                observeFinalControl();
                require(finalControlPlaced&&finalSharedIntersections>0&&finalHostileObserved&&finalCapturedTargetUnchanged
                        &&target.getHealth()<1000&&1000-target.getHealth()<=damageBudget+.05&&bystander.getHealth()==1000,
                        "Final Judgment damages its captured victim while excluding a distinct eligible hostile intersecting the same firing bone geometry");
            }
            if(id.equals(ARMAGEDDON)){
                observeArmageddon();
                require(target.getHealth()<1000&&1000-target.getHealth()<=damageBudget+.05,
                        "Armageddon's selected aim target receives finite per-victim exposure");
                require(armageddonObservedTicks==age&&armageddonFiringTicks>0&&armageddonSegments>0&&armageddonHostileObserved
                        &&armageddonIntersections==0&&bystander.getHealth()==1000,
                        "The observed hostile outside every firing ray remains undamaged; other intersecting hostiles are not excluded");
            }
            source.discard();PowerCombat.clear(owner);SansCorridorController.clearSelection(owner);
            var receipt=new LinkedHashMap<>(receipts.get(id));receipt.put("upkeep_bills",bills);receipt.put("upkeep_paid",upkeep);
            receipt.put("mana_after_cleanup",HunterMana.current(owner));receipt.put("source_age_at_close",age);receipt.put("damage",1000-target.getHealth());
            receipt.put("damage_budget",damageBudget);receipt.put("bystander_damage",1000-bystander.getHealth());
            if(id.equals(FINAL))receipt.put("final_target_control",Map.of("geometry","server_published_firing_bone_overlap",
                    "placement","after_native_target_capture","eligible_hostile",finalHostileObserved,
                    "captured_target_unchanged",finalCapturedTargetUnchanged,"shared_intersections",finalSharedIntersections));
            if(id.equals(ARMAGEDDON))receipt.put("off_ray_control",Map.of("geometry","server_published_native_rays_with_collision_margin",
                    "collision_margin",OFF_RAY_MARGIN,"observed_source_ticks",armageddonObservedTicks,"firing_ticks",armageddonFiringTicks,
                    "beam_segments_checked",armageddonSegments,"hostile_observed",armageddonHostileObserved,"intersections",armageddonIntersections));
            receipt.put("source_removed",source.isRemoved());receipt.put("cooldown_retained",AbilityCooldowns.isOnCooldown(owner,"huntersgates",id));
            receipts.put(id,Map.copyOf(receipt));sourceClosed=true;captureProgress(true);publish();
        }
        void recordCleanup(String id){
            var source=sources.get(id);require(sourceClosed&&source.isRemoved()&&AbilityCooldowns.isOnCooldown(owner,"huntersgates",id),"Owned close retains the paid native cooldown");
            require(!(source instanceof SansGasterController g)||g.visualNodes().isEmpty(),"Retired sequence has no remaining damage or skull nodes");
            require(!(source instanceof SansCorridorController c)||c.visualEndpoints().isEmpty(),"Retired corridor has no remaining apertures");
            if(id.equals(DOMINION))require(Math.abs(target.getAttributeValue(Attributes.MOVEMENT_SPEED)-targetSpeed)<.00001,"Only the removed Dominion slow is released");
            var receipt=new LinkedHashMap<>(receipts.get(id));receipt.put("cleanup_verified",true);receipts.put(id,Map.copyOf(receipt));publish();
        }
        boolean clientSourceGone(String id){var mc=Minecraft.getInstance();var source=sources.get(id);return mc.level!=null&&source!=null&&mc.level.getEntity(source.getId())==null;}
        boolean clientSourcesGone(){
            var mc=Minecraft.getInstance();if(mc.level==null||mc.getConnection()==null||!ROOTS.stream().allMatch(this::clientSourceGone)
                    ||mc.level.getEntity(owner.getId())!=null||mc.getConnection().getPlayerInfo(owner.getUUID())!=null)return false;
            var info=mc.getConnection().getPlayerInfo(viewerProfile.getId());
            require(mc.player!=null&&mc.player.getUUID().equals(viewerProfile.getId())&&info!=null
                    &&info.getProfile().getId().equals(viewerProfile.getId())&&info.getProfile().getName().equals(viewerProfile.getName()),
                    "Removing the exact fixture profile preserves the real observer's player-info identity");
            ownerPlayerInfoRemoved=true;observerPlayerInfoPreserved=true;return true;
        }
        void startQuest(){
            for(var goal:SansGodQualificationQuest.goals())for(String id:goal.challenge().abilities()){
                var ability=PowerCatalog.get().abilities().get(id);require(ability!=null,"Synthetic prior observations refer to actual registered native roots");
                if(!NativeHunterAccess.hasLearned(owner,ability.name()))NativeHunterAccess.learn(owner,ability.name());
            }
            SansGodQualification.start(owner);require(SansAuthorityProgression.godQuest(owner).flatMap(s->SansGodQualificationQuest.decode(owner.getUUID(),s))
                    .filter(SansGodQualificationQuest::started).isPresent(),"Real post-Authority quest journal started");
            questStarted=owner.server.overworld().getGameTime();String[] forms={"spear","staff","eclipse"};
            for(int round=0;round<3;round++){
                UUID encounter=UUID.randomUUID(),targetId=UUID.randomUUID();String[] goals={"bone","blaster","soul","spatial",forms[round],"vitality"};
                for(int slot=0;slot<goals.length;slot++)observations.add(new Observation(questStarted+round*100+slot+1,"sans_god_quest_"+goals[slot],encounter,targetId));
            }
            observations.add(new Observation(questStarted+207,"sans_god_quest_defense",UUID.randomUUID(),UUID.randomUUID()));publish();
        }
        void tick(ServerTickEvent.Post event){
            if(closed||active!=this||owner==null)return;
            try{
                owner.doTick();observeFinalControl();observeArmageddon();captureProgress(false);if(questStarted==0||godReady)return;long now=owner.server.overworld().getGameTime();
                if(!observations.isEmpty()&&now>=observations.peek().due()){
                    var pending=observations.remove();var challenge=SansGodQualificationQuest.goals().stream().filter(g->g.challenge().id().equals(pending.goal())).findFirst().orElseThrow().challenge();
                    String ability=pending.goal().equals("sans_god_quest_spatial")?"shortcut":challenge.abilities().stream().sorted().findFirst().orElseThrow();
                    var kind=pending.goal().equals("sans_god_quest_spatial")?MasteryEvidence.Kind.TELEPORT:challenge.kinds().stream().min(Comparator.comparing(MasteryEvidence.Kind::name)).orElseThrow();
                    SansGodQualification.observe(owner,new MasteryEvidence(UUID.randomUUID(),pending.encounter(),pending.target(),ability,kind,now,4,
                            kind!=MasteryEvidence.Kind.HEAL,false,false,challenge.tactics()));observedGoals++;
                }
                if(observations.isEmpty()&&now>questStarted+207){
                    SansAuthorityClientQualification.qualifyGod(owner);godReady=SansQualification.godQualified(owner);
                    require(godReady&&observedGoals==19,"All disclosed observations pass the real quest and separate Ascension claim");publish();
                }
            }catch(AssertionError error){failure=error;publish();}catch(RuntimeException error){failure=new AssertionError("Actual client Authority fixture failed",error);publish();}
        }
        void close(ServerPlayer viewer){
            require(ROOTS.equals(receipts.keySet())&&receipts.values().stream().allMatch(r->Boolean.TRUE.equals(r.get("cleanup_verified"))),"All four positive paths completed");
            closed=true;PowerCombat.clear(owner);SansCorridorController.clearSelection(owner);SansAuthorityClientQualification.releaseNativeClaim(owner);
            recordNativeClaimCleanup();
            owner.discard();target.discard();bystander.discard();
            viewer.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(owner.getUUID())));
            terrain.forEach((pos,state)->viewer.serverLevel().setBlock(pos,state,2));
            require(observerPad.stream().allMatch(pos->terrain.containsKey(pos)&&viewer.serverLevel().getBlockState(pos).equals(terrain.get(pos))),
                    "Every physical observer support block restores its exact original terrain");terrain.clear();
            for(long key:forced)viewer.serverLevel().setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);forced.clear();
            transport.finishAndReleaseAll();viewer.setNoGravity(gravity);viewer.connection.teleport(returned.x,returned.y,returned.z,yaw,pitch);
            require(viewerNative.equals(JudgmentNativeAccess.view(viewer).orElseThrow())&&viewerProgression.equals(viewer.getData(PowerProfiles.PROGRESSION)),
                    "Separate positive owner never changes the original viewer's lineage or progression");observerStatePreserved=true;publish();
        }
        void checkNativeClaimCapacity(){
            claimLimit=VesselManager.vesselLimit(owner);claimsBefore=VesselClaimSavedData.get(owner.serverLevel()).count(CLAIM_KEY);
            previousWardens=claimOwners(CLAIM_KEY);previousObserverClaims=claimKeys(observer.getUUID());
            require(previousWardens.size()==claimsBefore&&claimKeys(owner.getUUID()).isEmpty(),"The fresh positive owner starts with no native vessel claim");
            require(claimLimit<=0||claimsBefore<claimLimit,"Native Soul Warden capacity is already occupied: count="+claimsBefore+", limit="+claimLimit
                    +"; the render fixture cannot release another owner or raise the native limit");
        }
        void recordNativeClaim(){
            claimsAfter=VesselClaimSavedData.get(owner.serverLevel()).count(CLAIM_KEY);claimLimitAfter=VesselManager.vesselLimit(owner);
            var expected=new HashSet<>(previousWardens);expected.add(owner.getUUID());
            otherClaimsPreserved=claimOwners(CLAIM_KEY).equals(expected);observerClaimsPreserved=claimKeys(observer.getUUID()).equals(previousObserverClaims);
            require(claimLimitAfter==claimLimit&&claimsAfter==claimsBefore+1&&otherClaimsPreserved&&observerClaimsPreserved
                    &&claimKeys(owner.getUUID()).equals(Set.of(CLAIM_KEY)),"Actual native selection adds only this owner's claim within unchanged capacity");
            claimCreated=true;
        }
        void recordNativeClaimCleanup(){
            claimsCleanup=VesselClaimSavedData.get(owner.serverLevel()).count(CLAIM_KEY);claimLimitCleanup=VesselManager.vesselLimit(owner);
            otherClaimsPreserved&=claimOwners(CLAIM_KEY).equals(previousWardens);observerClaimsPreserved&=claimKeys(observer.getUUID()).equals(previousObserverClaims);
            require(claimLimitCleanup==claimLimit&&claimsCleanup==claimsBefore&&claimKeys(owner.getUUID()).isEmpty()
                    &&otherClaimsPreserved&&observerClaimsPreserved,"Cleanup releases only the positive owner's actual native claim");claimReleased=true;
        }
        private Set<UUID> claimOwners(String key){
            var result=new HashSet<UUID>();var claims=claimSnapshot().getList("Claims",Tag.TAG_COMPOUND);
            for(int i=0;i<claims.size();i++){var claim=claims.getCompound(i);if(key.equals(claim.getString("Key")))result.add(claim.getUUID("Owner"));}
            return Set.copyOf(result);
        }
        private Set<String> claimKeys(UUID claimant){
            var result=new HashSet<String>();var claims=claimSnapshot().getList("Claims",Tag.TAG_COMPOUND);
            for(int i=0;i<claims.size();i++){var claim=claims.getCompound(i);if(claimant.equals(claim.getUUID("Owner")))result.add(claim.getString("Key"));}
            return Set.copyOf(result);
        }
        private CompoundTag claimSnapshot(){return VesselClaimSavedData.get(owner.serverLevel()).save(new CompoundTag(),owner.serverLevel().registryAccess());}
        Map<String,Object> claimAccounting(){
            var result=new LinkedHashMap<String,Object>();result.put("key",CLAIM_KEY);result.put("limit_before",claimLimit);
            result.put("limit_after_claim",claimLimitAfter);result.put("limit_after_cleanup",claimLimitCleanup);result.put("count_before",claimsBefore);
            result.put("count_after_claim",claimsAfter);result.put("count_after_cleanup",claimsCleanup);result.put("caster_claim_created",claimCreated);
            result.put("caster_claim_released",claimReleased);result.put("other_soul_warden_claims_preserved",otherClaimsPreserved);
            result.put("observer_claims_preserved",observerClaimsPreserved);return Map.copyOf(result);
        }
        void observeFinalControl(){
            if(sourceClosed||!FINAL.equals(currentAbility)||!(sources.get(FINAL) instanceof SansGasterController source))return;
            finalCapturedTargetUnchanged&=capturedTarget(source).equals(target.getUUID());
            finalHostileObserved&=SansBlasterProfiles.targets(owner,64,16).contains(bystander);
            require(finalControlPlaced&&finalCapturedTargetUnchanged&&finalHostileObserved,
                    "Final Judgment retains its captured target while the distinct intersecting control remains a native hostile");
            for(var node:source.visualNodes())if(node.kind()==PowerConstructEntity.BONE&&node.age()>=node.charge()){
                if(SansJudgmentBones.touches(node.position(),node.direction(),target.getBoundingBox())
                        &&SansJudgmentBones.touches(node.position(),node.direction(),bystander.getBoundingBox()))finalSharedIntersections++;
            }
        }
        /** Observe every native source tick, including its terminal cleanup. The
         * public server frame is quantized to 1/4096 position and 1/32767 direction;
         * an extra eighth-block collision margin conservatively covers that error
         * over the existing bounded rays. This proves an off-ray hostile control,
         * not immunity for other hostiles which intersect Armageddon's beams. */
        void observeArmageddon(){
            if(sourceClosed||!(sources.get(ARMAGEDDON) instanceof SansGasterController source))return;
            int age=source.controllerAge();if(age==0||age==armageddonObservedTicks)return;
            require(age==armageddonObservedTicks+1,"Armageddon off-ray evidence must observe every ordinary native source tick");
            armageddonObservedTicks=age;
            armageddonHostileObserved&=SansBlasterProfiles.targets(owner,SansBlasterProfiles.generalRange(owner),16).contains(bystander);
            require(armageddonHostileObserved,"The off-ray control stays eligible in Armageddon's actual observed hostile set");
            int previous=armageddonSegments;
            for(var node:source.visualNodes())if(node.kind()==PowerConstructEntity.BLASTER&&node.age()>=node.charge()&&node.length()>0)
                observeOffRaySegment(node.position(),node.position().add(node.direction().scale(node.length())),node.width());
            for(var beam:source.visualCorridorBeams())observeOffRaySegment(beam.start(),beam.end(),beam.width());
            if(armageddonSegments>previous)armageddonFiringTicks++;
            require(armageddonIntersections==0,"The off-ray hostile control intersects an actual published Armageddon firing ray");
        }
        private void observeOffRaySegment(Vec3 start,Vec3 end,double width){
            var body=bystander.getBoundingBox().inflate(.18*width+OFF_RAY_MARGIN);armageddonSegments++;
            if(body.contains(start)||body.clip(start,end).isPresent())armageddonIntersections++;
        }
        /** One bounded diagnostic snapshot, at most once per twenty ordinary
         * server ticks between admission and cleanup. Never drives acceptance,
         * revalidates a lease, changes source age or extends the host deadline. */
        void captureProgress(boolean force){
            if(owner==null||closed||sourceClosed&&!force)return;
            var source=sources.get(currentAbility);if(source==null)return;
            var level=owner.serverLevel();long now=level.getGameTime();
            if(!force&&lastProgressTick!=Long.MIN_VALUE&&now-lastProgressTick<20)return;
            lastProgressTick=now;var data=new LinkedHashMap<String,Object>();
            data.put("ability",currentAbility);data.put("source_uuid",source.getUUID().toString());data.put("source_age",source.controllerAge());
            data.put("server_game_time",now);data.put("elapsed_server_ticks",now-castGameTime);
            data.put("elapsed_wall_ms",(System.nanoTime()-castStartedNanos)/1_000_000L);data.put("completion_polls",completionPolls);
            data.put("source_entity_ticking",level.isPositionEntityTicking(source.blockPosition()));
            data.put("owner_entity_ticking",level.isPositionEntityTicking(owner.blockPosition()));
            data.put("target_entity_ticking",level.isPositionEntityTicking(target.blockPosition()));data.put("source_removed",source.isRemoved());
            data.put("observed_source_ticks",armageddonObservedTicks);data.put("firing_ticks",armageddonFiringTicks);
            data.put("beam_segments_checked",armageddonSegments);data.put("off_ray_intersections",armageddonIntersections);
            progress=Map.copyOf(data);
        }
        Map<String,Object> qualification(){return Map.of("setup","synthetic_prior_mastery_and_room_witnesses","progression_playthrough",false,
                "native_soul_warden_selected",true,"real_fragment_consumed",true,"authority_claimed",true,
                "god_observations","synthetic_outcomes_on_ordinary_server_ticks","god_observation_count",observedGoals,
                "god_quest_claimed",godReady,"ascension_claimed",godReady);}
        void publish(){var data=new LinkedHashMap<String,Object>();data.put("schema",1);data.put("owner_uuid",owner==null?"":owner.getUUID().toString());
            data.put("observer_uuid",observer==null?"":observer.getUUID().toString());data.put("qualification_fixture",qualification());
            data.put("native_claim_accounting",claimAccounting());
            data.put("receipts",Map.copyOf(receipts));data.put("owner_removed",closed&&owner!=null&&owner.isRemoved());
            data.put("client_sources_removed",clientRemoved);data.put("observer_native_state_preserved",observerStatePreserved);data.put("terrain_restored",closed&&terrain.isEmpty()&&forced.isEmpty());
            data.put("client_owner_profile_seen",clientOwnerProfileSeen);data.put("owner_player_info_removed",ownerPlayerInfoRemoved);
            data.put("observer_player_info_preserved",observerPlayerInfoPreserved);
            data.put("failure",failure==null?"":failure.toString());published=Map.copyOf(data);}
        SololevelingModVariables.PlayerVariables vars(){return owner.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();}
        private static UUID capturedTarget(SansGasterController source){try{var field=SansGasterController.class.getDeclaredField("targetId");field.setAccessible(true);return (UUID)field.get(source);}
            catch(ReflectiveOperationException error){throw new AssertionError("Cannot observe actual captured native target",error);}}
        private static List<Double> point(Vec3 point){return List.of(point.x,point.y,point.z);}
        private static void move(ServerPlayer viewer,Vec3 at,Vec3 look){Vec3 delta=look.subtract(at.add(0,viewer.getEyeHeight(),0));
            viewer.connection.teleport(at.x,at.y,at.z,(float)(Math.toDegrees(Math.atan2(delta.z,delta.x))-90),
                    (float)-Math.toDegrees(Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z))));viewer.setDeltaMovement(Vec3.ZERO);}
        private static void require(boolean valid,String message){if(!valid)throw new AssertionError(message);}
    }
}
