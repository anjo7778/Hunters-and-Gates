package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.power.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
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
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Additional paid mobile-body proof, after the original four-root Authority
 * fixture has completed. Native gravity, hurt reactions, resistance and source
 * scheduling remain authoritative. Only voluntary AI goals and walking speed
 * are isolated before admission; the fixture never moves its victim afterward. */
public final class SansVictimMotionClientProbe {
    private static final String ID="sans_final_judgment",CLAIM="vessel:"+JudgmentNativeAccess.SOUL_WARDEN;
    private static final int MAX_SOURCE_SAMPLES=256,MAX_BODY_DRAWS=1024,MAX_TICKS=320;
    private static final Map<String,Map<String,Object>> COMPLETED=new ConcurrentHashMap<>();
    private static volatile Fixture active;
    private SansVictimMotionClientProbe() {}

    public static void plan(Host host){
        host.action("start independent native mobile-victim acceptance",()->{
            require(active==null&&COMPLETED.isEmpty(),"Mobile-victim acceptance cannot reuse an earlier receipt");
        });
        plan(host,new Fixture("clear",false));
        plan(host,new Fixture("ceiling",true));
    }
    private static void plan(Host host,Fixture f){
        host.action("save the original mobile-victim observer view "+f.name,f::beginView);
        host.serverAction("prepare a fresh paid native mobile-victim fixture "+f.name,f::prepare);
        host.observeFrames(f::worldFrame);
        host.serverAwait("ordinary action readiness for the mobile-victim cast "+f.name,p->f.ready());
        host.await("receive actual supported mobile-victim actors and native body draws "+f.name,f::trackedReady);
        for(String phase:f.phases())host.armFrameCapture(f.captureName(phase),ID,()->f.drawn(phase),()->f.frame(phase));
        host.serverAction("pay the actual native mobile-victim cast "+f.name,f::cast);
        for(String phase:f.phases())host.awaitCapture(f.captureName(phase));
        host.serverAwait("observe native mobile-victim retirement and fall cleanup "+f.name,p->f.retiredReady());
        host.serverAction("release only the mobile fixture owner and native claim "+f.name,f::close);
        host.await("receive removal of the exact mobile fixture actors "+f.name,f::clientActorsGone);
        host.action("restore the exact observer view after mobile-victim acceptance "+f.name,f::finishView);
    }
    public static Map<String,Object> evidence(){
        var cases=new LinkedHashMap<String,Object>();cases.putAll(COMPLETED);var f=active;
        if(f!=null&&!COMPLETED.containsKey(f.name))cases.put(f.name,f.published);
        return Map.of("schema",1,"completed",COMPLETED.keySet().equals(Set.of("clear","ceiling")),
                "failure",f==null||f.failure==null?"":f.failure.toString(),"cases",Map.copyOf(cases));
    }

    /** Called only after the pinned native renderer has submitted this body's
     * SkinnedMesh.draw. It neither changes a pose nor installs another renderer. */
    public static void bodyDrawn(LivingEntity entity,LivingEntityPatch<?> patch,PoseStack pose,float partial){
        var f=active;if(f==null||f.closed||f.target==null||entity==null||patch.getOriginal()!=entity
                ||entity.getId()!=f.target.getId()||!entity.getUUID().equals(f.target.getUUID()))return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.level.getEntity(entity.getId())!=entity||entity.getType()!=EntityType.HUSK)return;
        f.bodyDrawn(entity,pose,partial);
    }

    private static final class Fixture {
        final String name;final boolean ceiling;
        final Map<BlockPos,BlockState> terrain=new LinkedHashMap<>();final Set<Long> forced=new LinkedHashSet<>();
        final List<Map<String,Object>> samples=new ArrayList<>();final Set<String> captured=ConcurrentHashMap.newKeySet();
        final Map<String,Long> capturedFrames=new ConcurrentHashMap<>();
        final Consumer<EntityTickEvent.Post> entityObserver=e->{if(e.getEntity()==this.source&&!this.closed)guard(this::sourceSample);};
        final Consumer<ServerTickEvent.Post> serverObserver=e->{if(this.owner!=null&&e.getServer()==this.owner.server&&!this.closed)guard(this::serverTick);};
        final Consumer<LivingFallEvent> fallObserver=this::fallEvent;
        final Consumer<LivingDamageEvent.Post> damageObserver=this::damageEvent;
        ServerPlayer owner,observer;Husk target;SansGasterController source;FamilyExecution execution;EmbeddedChannel transport;
        Vec3 origin,start,returned,observerPoint,lookPoint;float returnedYaw,returnedPitch;boolean returnedGravity;
        JudgmentNativeAccess.View observerNative;CompoundTag observerProgression;
        Set<UUID> priorClaims=Set.of();Set<String> priorObserverClaims=Set.of();
        int claimLimit,claimLimitAfter=-1,claimLimitCleanup=-1,claimBefore,claimAfter=-1,claimCleanup=-1;
        boolean otherClaimsPreserved,observerClaimsPreserved,observerStatePreserved,terrainRestored,nativeAuthority,fragmentConsumed,cooldownRetained;
        Map<String,Object> bodyFixture=Map.of();
        double maximumMana,manaBefore,manaAfterOpening,manaAfterCleanup,paid,damageBudget,ceilingBottom;
        int nativeCommits,cooldownOpening,lastAge=-1;
        long castTick=-1;volatile long retiredTick=-1;int retiredAge=-1;
        LivingFallEvent pendingFall;double rawFall,rawMultiplier,fallHealth;long fallTick;
        Map<String,Object> pendingImpact=Map.of();AABB impactBody;
        volatile boolean closed,clientSourceGone,clientActorsRemoved,ownerProfileRemoved,viewRestored,retirementReady;
        volatile AssertionError failure;
        volatile Map<String,Object> published=Map.of(),latest=Map.of(),fall=Map.of(),impact=Map.of();
        volatile Map<String,Object> body=Map.of(),camera=Map.of();
        CameraType originalCamera;boolean originalHideGui;Vec3 referenceCamera,referenceLook,lastBodyPosition;
        float[] referenceProjection;int stableCameraFrames,draws,distinctPositions;long lastDrawFrame=Long.MIN_VALUE;
        Fixture(String name,boolean ceiling){this.name=name;this.ceiling=ceiling;}
        List<String> phases(){return ceiling?List.of("grounded","lift","landed","cleanup")
                :List.of("grounded","lift","landed","left","impact","cleanup");}
        String captureName(String phase){return "probe_"+ID+"_mobile_"+name+"_"+phase;}
        void beginView(){
            require(active==null,"The preceding fixture has completed its native cleanup");active=this;
            var options=Minecraft.getInstance().options;originalCamera=options.getCameraType();originalHideGui=options.hideGui;
            options.setCameraType(CameraType.FIRST_PERSON);options.hideGui=true;
        }
        void prepare(ServerPlayer viewer){
            observer=viewer;returned=viewer.position();returnedYaw=viewer.getYRot();returnedPitch=viewer.getXRot();returnedGravity=viewer.isNoGravity();
            observerNative=JudgmentNativeAccess.view(viewer).orElseThrow();observerProgression=viewer.getData(PowerProfiles.PROGRESSION).copy();
            origin=returned.add(ceiling?2304:2048,0,0);var level=viewer.serverLevel();var base=BlockPos.containing(origin);
            for(int x=(base.getX()>>4)-1;x<=(base.getX()>>4)+1;x++)for(int z=(base.getZ()>>4)-1;z<=(base.getZ()>>4)+1;z++){
                long key=ChunkPos.asLong(x,z);if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}level.getChunk(x,z);
            }
            for(int x=-16;x<=16;x++)for(int z=-6;z<=24;z++)for(int y=-1;y<=14;y++){
                var pos=base.offset(x,y,z);var before=level.getBlockState(pos);var after=y==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState();
                if(!before.equals(after)){terrain.put(pos,before);level.setBlock(pos,after,2);}
            }
            var profile=new GameProfile(UUID.randomUUID(),ceiling?"HG_MoveCeiling":"HG_MoveClear");
            var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            owner=new ServerPlayer(viewer.server,level,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);
            transport=new EmbeddedChannel(connection);NetworkRegistry.configureMockConnection(connection);
            owner.connection=new ServerGamePacketListenerImpl(viewer.server,connection,owner,cookie);owner.setGameMode(GameType.SURVIVAL);
            owner.getAbilities().instabuild=false;owner.getAbilities().invulnerable=false;
            owner.setPos(origin);owner.setNoGravity(false);owner.setOnGround(true);owner.setYRot(0);owner.setXRot(0);
            require(HunterClassRegistry.assign(owner,HunterClassRegistry.FIGHTER),"The new paid owner has its actual native class");
            viewer.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(owner)));level.addNewPlayer(owner);
            for(int i=0;i<61;i++)owner.tick();
            var vars=vars();vars.Level=100;vars.prevLevel=100;vars.Intelligence=100;vars.Player=true;
            PowerProfiles.assignForTest(owner,PowerFamily.SANS);PowerProfiles.ensureAwakening(owner);
            claimLimit=VesselManager.vesselLimit(owner);claimBefore=VesselClaimSavedData.get(level).count(CLAIM);
            priorClaims=claimOwners();priorObserverClaims=claimKeys(observer.getUUID());
            require(priorClaims.size()==claimBefore&&(claimLimit<=0||claimBefore<claimLimit)&&claimKeys(owner.getUUID()).isEmpty(),
                    "A fresh mobile fixture must respect the existing native claim capacity");
            SansAuthorityClientQualification.qualifyAuthority(owner);PowerProfiles.ensureAwakening(owner);
            require(SansQualification.trueAuthority(owner)&&!SansQualification.godQualified(owner),"The mobile owner earns actual Authority without pre-granting God");
            nativeAuthority=SansQualification.trueAuthority(owner);fragmentConsumed=SansAuthorityProgression.hasAttunement(owner);
            require(nativeAuthority&&fragmentConsumed,"The live owner completed the real fragment-backed Authority transaction");
            claimAfter=VesselClaimSavedData.get(level).count(CLAIM);claimLimitAfter=VesselManager.vesselLimit(owner);
            var expected=new HashSet<>(priorClaims);expected.add(owner.getUUID());
            otherClaimsPreserved=claimOwners().equals(expected);observerClaimsPreserved=claimKeys(observer.getUUID()).equals(priorObserverClaims);
            require(claimAfter==claimBefore+1&&claimLimitAfter==claimLimit&&otherClaimsPreserved&&observerClaimsPreserved,
                    "Only the fresh mobile owner acquires one real native Soul Warden claim");
            var patch=EpicFightCapabilities.getServerPlayerPatch(owner);require(patch!=null,"The mobile caster has its real Epic Fight patch");
            patch.toEpicFightMode(true);patch.setModelYRot(0,true);patch.setStamina(patch.getMaxStamina());
            SansAutomaticControls.configure(owner,20,false);SansAutomaticControls.configureBones(owner,false);
            SansBlasterProfiles.preferred(owner,SansBlasterProfiles.Profile.STANDARD);SansBlasterProfiles.clearMix(owner,ID);
            SansBlasterProfiles.extended(owner,false);SansBlasterPlacement.mode(owner,SansBlasterPlacement.Mode.PERSONAL);
            target=new Husk(EntityType.HUSK,level);target.setBaby(false);target.setPos(origin.add(0,0,10));
            target.removeFreeWill();target.setNoAi(false);target.setNoGravity(false);target.setOnGround(true);target.setPersistenceRequired();
            target.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            require(level.addFreshEntity(target),"The actual mobile Husk entered the native world");start=target.position();
            bodyFixture=Map.of("entity_type",EntityType.getKey(target.getType()).toString(),"no_gravity",target.isNoGravity(),"no_ai",target.isNoAi(),
                    "knockback_resistance",target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),"voluntary_motion","native_goals_removed_and_speed_zero");
            if(ceiling){
                ceilingBottom=start.y+3;require(Math.abs(ceilingBottom-Math.rint(ceilingBottom))<.000001,"The ceiling uses an actual integral block underside");
                var roof=BlockPos.containing(start.x,ceilingBottom,start.z);
                for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
                    var pos=roof.offset(x,0,z);terrain.putIfAbsent(pos,level.getBlockState(pos));level.setBlock(pos,Blocks.STONE.defaultBlockState(),2);
                }
            }
            observerPoint=origin.add(3,0,4);lookPoint=start.add(-2.4,1.7,0);
            require(PowerTargets.standable(viewer,observerPoint),"The fixed mobile-victim camera uses real loaded support");
            viewer.setNoGravity(false);move(viewer,observerPoint,lookPoint);
            NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class,entityObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ServerTickEvent.Post.class,serverObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH,true,LivingFallEvent.class,fallObserver);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,damageObserver);
            publish();
        }
        boolean ready(){checkFailure();return owner!=null&&target!=null&&owner.isAlive()&&target.isAlive()
                &&owner.serverLevel().isPositionEntityTicking(owner.blockPosition())&&owner.serverLevel().isPositionEntityTicking(target.blockPosition())
                &&target.onGround()&&!target.isNoGravity()&&!target.isNoAi()&&SansCombatStates.safeExit(owner)
                &&!EpicFightGuardBridge.isActionLocked(owner)&&!owner.isUsingItem();}
        boolean observerReady(){
            var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||observerPoint==null||owner==null||target==null)return false;
            var caster=mc.level.getEntity(owner.getId());var victim=mc.level.getEntity(target.getId());
            return caster!=null&&caster.getUUID().equals(owner.getUUID())&&victim!=null&&victim.getUUID().equals(target.getUUID())
                    &&mc.player.getUUID().equals(observer.getUUID())&&mc.player.position().distanceToSqr(observerPoint)<.0001
                    &&!mc.player.isNoGravity()&&mc.player.onGround()&&mc.level.getBlockState(BlockPos.containing(observerPoint).below()).is(Blocks.STONE)
                    &&mc.options.getCameraType()==CameraType.FIRST_PERSON&&mc.options.hideGui;
        }
        boolean trackedReady(){
            checkFailure();if(!observerReady()||camera.isEmpty()||body.isEmpty()||draws<2)return false;
            var mc=Minecraft.getInstance();var actor=mc.level.getEntity(owner.getId());
            var patch=EpicFightCapabilities.getEntityPatch(actor,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
            return patch!=null&&!patch.isVanillaMode()&&mc.getConnection().getPlayerInfo(owner.getUUID())!=null
                    &&(long)body.get("frame")>=FamilyRenderAudit.frame()-1&&Boolean.TRUE.equals(camera.get("fixed"));
        }
        void cast(ServerPlayer viewer){
            require(viewer==observer&&ready()&&target.position().distanceToSqr(start)<.000001&&!hasFallCredit(target),
                    "The real mobile victim starts grounded without an inherited fall allowance");
            require(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)==0&&target.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,
                    "Only voluntary walking is isolated; the actual victim retains zero native knockback resistance");
            require(SansBlasterProfiles.aimed(owner,64)==target&&NativeHunterAccess.isValidTarget(owner,target),
                    "The fixed observer does not substitute for the exact native aimed hostile");
            var ability=PowerCatalog.get().abilities().get(ID);require(NativeHunterAccess.hasLearned(owner,ability.name()),"Actual Authority learned the real native root");
            var vars=vars();vars.Mana=HunterMana.maximum(owner);vars.MP=vars.Mana;net.solocraft.util.CooldownManager.set(owner,"mana_refresh",12000);
            maximumMana=HunterMana.maximum(owner);manaBefore=HunterMana.current(owner);
            require(!HunterMana.isFree(owner)&&owner.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                    &&!AbilityCooldowns.isOnCooldown(owner,"huntersgates",ID),"A fresh mobile fixture uses paid survival admission without clearing a cooldown");
            var commits=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(owner,20,()->true,commits::add).orElseThrow()){HunterAbilityRegistry.cast(owner,ability.name());}
            manaAfterOpening=HunterMana.current(owner);paid=manaBefore-manaAfterOpening;nativeCommits=commits.size();
            cooldownOpening=AbilityCooldowns.remainingTicks(owner,"huntersgates",ID);
            require(nativeCommits==1&&paid==Math.ceil(maximumMana*.30)&&commits.getFirst().paidAmount()==paid&&cooldownOpening==2400,
                    "Exactly one native opening debit and original cooldown own the mobile cast");
            var found=owner.serverLevel().getEntitiesOfClass(SansGasterController.class,owner.getBoundingBox().inflate(8),s->s.ownedBy(owner)&&s.sourceAbility().equals(ID));
            require(found.size()==1,"Exactly one paid native mobile source was admitted");source=found.getFirst();
            require(source.fundedActive()&&source.leaseValid()&&source.renderAdmitted()
                    &&target.getUUID().equals(field(SansGasterController.class,"targetId",source)),"The paid source captures the exact mobile victim");
            execution=(FamilyExecution)field(SansGasterController.class,"retained",source);castTick=owner.level().getGameTime();
            damageBudget=3*PowerEngine.damage(owner,12)*(1+SansPassiveRules.stage(owner).magic());sourceSample();
        }
        void sourceSample(){
            if(source==null)return;int age=source.controllerAge();if(age==lastAge)return;
            require(age==lastAge+1&&samples.size()<MAX_SOURCE_SAMPLES,"Every source sample follows an ordinary consecutive native controller tick");lastAge=age;
            require(!target.isNoGravity()&&!target.noPhysics&&target.isAlive(),"Production motion retains the real living victim's native gravity and collision");
            var motion=(FamilyExecution.TargetMotion)field(SansGasterController.class,"judgmentMotion",source);
            var data=new LinkedHashMap<String,Object>();data.put("age",age);data.put("tick",owner.level().getGameTime());data.put("position",point(target.position()));
            data.put("health",target.getHealth());data.put("no_gravity",target.isNoGravity());data.put("no_ai",target.isNoAi());
            data.put("controlled",PowerOperations.controlledBy(owner,target,"interrupt",execution.lease()));
            data.put("body_clear",PowerCombat.loadedClearance(owner.serverLevel(),target,target.getBoundingBox())==PowerCombat.LoadedClearance.CLEAR);
            data.put("motion_state",motion==null?"NONE":motion.status().name());data.put("motion_ticks",motion==null?0:motion.actualTicks());
            require(Boolean.TRUE.equals(data.get("body_clear")),"The actual swept mobile body never enters native solid collision");
            latest=Map.copyOf(data);samples.add(latest);
            if(!pendingImpact.isEmpty()&&impact.isEmpty()){
                // The source publishes its current firing geometry after its
                // native damage dispatch; observe it after that same real tick.
                boolean overlap=source.visualNodes().stream().anyMatch(n->n.kind()==PowerConstructEntity.BONE&&n.age()>=n.charge()
                        &&SansJudgmentBones.touches(n.position(),n.direction(),impactBody));
                require(overlap,"Actual attributed damage shares the published firing bone and victim body");
                var hit=new LinkedHashMap<>(pendingImpact);hit.put("bone_touches",true);impact=Map.copyOf(hit);
            }
            publish();
        }
        void serverTick(){
            // The embedded transport is deliberately not a live connection;
            // advance its real player once per ordinary server tick, as the
            // existing Authority fixture does. Never tick the victim/source.
            owner.doTick();
            if(source==null)return;long now=owner.level().getGameTime();
            require(now-castTick<=MAX_TICKS,"Mobile-victim observation exceeds its bounded ordinary-tick deadline");
            if(source.isRemoved()&&source.controllerAge()!=lastAge)sourceSample();
            require(!target.isNoGravity()&&!target.noPhysics&&target.isAlive(),"Native gravity and collision remain enabled outside custody too");
            if(pendingFall!=null&&fall.isEmpty()&&target.onGround()&&PowerTargets.standable(target,target.position())){
                require(Math.abs(target.getY()-start.y)<.001&&!hasFallCredit(target),"The actual first landing retires its finite fall allowance");
                var data=new LinkedHashMap<String,Object>();data.put("raw_distance",rawFall);data.put("adjusted_distance",pendingFall.getDistance());
                data.put("multiplier_before",rawMultiplier);data.put("multiplier_after",pendingFall.getDamageMultiplier());
                data.put("canceled_before",false);data.put("canceled_after",pendingFall.isCanceled());data.put("event_tick",fallTick);
                data.put("landing_tick",now);data.put("landing_age",source.controllerAge());data.put("landing_position",point(target.position()));
                data.put("health_before",fallHealth);data.put("health_after",target.getHealth());data.put("credit_retired",true);
                require(!pendingFall.isCanceled()&&pendingFall.getDistance()<=.001&&pendingFall.getDamageMultiplier()==rawMultiplier
                        &&target.getHealth()==fallHealth&&source.controllerAge()<37,"A real ordinary landing consumes only added height before the first bone warning");
                fall=Map.copyOf(data);publish();
            }
            if(ceiling&&!source.isRemoved()&&source.controllerAge()>=30){
                require(!fall.isEmpty()&&target.onGround()&&!target.isNoAi(),"The low-ceiling case waits for real landing and normal native release");
                if(captured.contains("landed"))source.discard();
                else require(source.controllerAge()<36,"The low-ceiling landing must be drawn before its bounded cancellation");
            }
            if(source.isRemoved()&&retiredTick<0){retiredTick=now;retiredAge=source.controllerAge();publish();}
            if(retiredTick>=0){
                require(!PowerOperations.controlledBy(owner,target,"interrupt",execution.lease())&&!target.isNoAi()&&!target.isNoGravity()
                        &&!hasFallCredit(target),"Retiring the exact source leaves no AI, gravity, control or fall-credit custody");
                manaAfterCleanup=HunterMana.current(owner);cooldownRetained=AbilityCooldowns.isOnCooldown(owner,"huntersgates",ID);
                require(manaAfterCleanup==manaAfterOpening&&cooldownRetained,
                        "Source retirement preserves its exact original native payment and cooldown");
                retirementReady=now-retiredTick>=8&&target.onGround();
                publish();
            }
        }
        void fallEvent(LivingFallEvent event){
            if(closed||source==null||event.getEntity()!=target||pendingFall!=null)return;
            guard(()->{
                require(!event.isCanceled()&&event.getDistance()>0&&hasFallCredit(target),"The fall observation is the real native first landing with source-added height");
                pendingFall=event;rawFall=event.getDistance();rawMultiplier=event.getDamageMultiplier();fallHealth=target.getHealth();fallTick=owner.level().getGameTime();
            });
        }
        void damageEvent(LivingDamageEvent.Post event){
            if(closed||source==null||event.getEntity()!=target||event.getSource().getEntity()!=owner||!pendingImpact.isEmpty())return;
            guard(()->{
                if(ceiling)return;
                require(source.controllerAge()==49&&event.getNewDamage()>0,"The first impact is actual owner-attributed native damage at the ordinary bone boundary");
                impactBody=target.getBoundingBox();pendingImpact=Map.of("age",source.controllerAge(),"owner_uuid",owner.getUUID().toString(),"target_uuid",target.getUUID().toString(),
                        "source_uuid",source.getUUID().toString(),"damage",event.getNewDamage(),"health_before",target.getHealth()+event.getNewDamage(),"health_after",target.getHealth());
            });
        }
        void bodyDrawn(LivingEntity entity,PoseStack pose,float partial){
            if(closed||lastDrawFrame==FamilyRenderAudit.frame())return;lastDrawFrame=FamilyRenderAudit.frame();
            require(++draws<=MAX_BODY_DRAWS,"The mobile body observation is bounded");
            Vec3 world=new Vec3(Mth.lerp(partial,entity.xOld,entity.getX()),Mth.lerp(partial,entity.yOld,entity.getY()),Mth.lerp(partial,entity.zOld,entity.getZ()));
            if(lastBodyPosition==null||world.distanceToSqr(lastBodyPosition)>.00000001){distinctPositions++;lastBodyPosition=world;}
            var data=new LinkedHashMap<String,Object>();data.put("target_uuid",entity.getUUID().toString());data.put("entity_id",entity.getId());
            data.put("renderer","epicfight_skinned_mesh");data.put("frame",lastDrawFrame);data.put("partial",partial);
            data.put("world_position",point(world));data.put("entity_position",point(entity.position()));data.put("pose_matrix",matrix(pose.last().pose().get(new float[16])));
            data.put("draw_count",draws);data.put("distinct_positions",distinctPositions);data.put("hurt_time",entity.hurtTime);body=Map.copyOf(data);
        }
        void worldFrame(RenderLevelStageEvent event){
            if(closed||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||!observerReady())return;
            var mc=Minecraft.getInstance();var nativeCamera=event.getCamera();var at=nativeCamera.getPosition();var v=nativeCamera.getLookVector();
            Vec3 look=new Vec3(v.x(),v.y(),v.z());var projection=event.getProjectionMatrix().get(new float[16]);
            boolean settled=at.distanceToSqr(observerPoint.add(0,mc.player.getEyeHeight(),0))<.0001&&look.dot(lookPoint.subtract(at).normalize())>.9999;
            stableCameraFrames=settled?stableCameraFrames+1:0;if(stableCameraFrames<2)return;
            if(referenceCamera==null){referenceCamera=at;referenceLook=look;referenceProjection=projection.clone();}
            boolean fixed=at.distanceToSqr(referenceCamera)<.00000001&&look.distanceToSqr(referenceLook)<.00000001&&difference(projection,referenceProjection)<.000001;
            var entity=mc.level.getEntity(target.getId());boolean visible=entity!=null&&entity.getUUID().equals(target.getUUID())&&event.getFrustum().isVisible(entity.getBoundingBox());
            camera=Map.of("frame",FamilyRenderAudit.frame(),"position",point(at),"look",point(look),"projection",matrix(projection),"fixed",fixed,"target_visible",visible);
        }
        boolean sourcePresent(){
            var mc=Minecraft.getInstance();var entity=mc.level==null||source==null?null:mc.level.getEntity(source.getId());
            return entity instanceof SansGasterController g&&g.getUUID().equals(source.getUUID())&&g.sourceAbility().equals(ID)
                    &&g.renderAdmitted()&&g.visualOwner().filter(owner.getUUID()::equals).isPresent();
        }
        boolean drawn(String phase){
            checkFailure();if(source==null||latest.isEmpty()||body.isEmpty()||camera.isEmpty()||!observerReady())return false;
            long frame=FamilyRenderAudit.frame();if((long)body.get("frame")!=frame||(long)camera.get("frame")!=frame
                    ||!Boolean.TRUE.equals(camera.get("fixed"))||!Boolean.TRUE.equals(camera.get("target_visible")))return false;
            boolean present=sourcePresent();if(!phase.equals("cleanup")&&!present)return false;
            int age=((Number)latest.get("age")).intValue();var p=vector(body.get("world_position"));double rise=ceiling?ceilingBottom-(start.y+target.getBbHeight())-.02:2.4;
            return switch(phase){
                case "grounded"->age<8&&Math.abs(p.y-start.y)<.03&&p.distanceToSqr(start)<.01;
                case "lift"->age>=8&&age<=20&&p.y-start.y>rise*.5&&p.y-start.y<=rise+.04&&distinctPositions>=2;
                case "landed"->!fall.isEmpty()&&age>12&&age<37&&Math.abs(p.y-start.y)<.06&&captured.contains("lift");
                case "left"->age>=45&&age<=52&&start.x-p.x>1&&start.x-p.x<=4.9&&Math.abs(p.z-start.z)<.025
                        &&Math.abs(p.y-start.y)<.08&&distinctPositions>=3;
                case "impact"->!impact.isEmpty()&&age>=49&&age<=60&&((Number)body.get("hurt_time")).intValue()>0
                        &&frame>capturedFrames.getOrDefault("left",Long.MAX_VALUE);
                case "cleanup"->{if(!present&&retiredTick>=0)clientSourceGone=true;yield retiredReady()&&!present&&captured.contains("landed");}
                default->false;
            };
        }
        Map<String,Object> frame(String phase){
            require(drawn(phase),"The mobile capture retains its current native body draw and fixed camera");captured.add(phase);
            capturedFrames.put(phase,FamilyRenderAudit.frame());
            var data=new LinkedHashMap<String,Object>();data.put("fixture","native_mobile_victim");data.put("case",name);data.put("phase",phase);
            data.put("owner_uuid",owner.getUUID().toString());data.put("target_uuid",target.getUUID().toString());data.put("source_uuid",source.getUUID().toString());
            data.put("current_frame",FamilyRenderAudit.frame());data.put("source_present",sourcePresent());data.put("server_sample",latest);data.put("body",body);data.put("camera",camera);
            return Map.copyOf(data);
        }
        boolean retiredReady(){
            checkFailure();return retirementReady;
        }
        void close(ServerPlayer viewer){
            require(viewer==observer&&retiredReady()&&captured.containsAll(phases())&&clientSourceGone,"Every mobile phase precedes complete native retirement");
            require(ceiling?retiredAge>=30&&retiredAge<=36:retiredAge==241&&!impact.isEmpty(),"The source follows its declared natural or post-landing retirement");
            require(target.getHealth()>=1000-damageBudget-.001&&!fall.isEmpty(),"Native mobile damage retains the original paid package budget");
            SansAuthorityClientQualification.releaseNativeClaim(owner);claimCleanup=VesselClaimSavedData.get(owner.serverLevel()).count(CLAIM);claimLimitCleanup=VesselManager.vesselLimit(owner);
            otherClaimsPreserved&=claimOwners().equals(priorClaims);observerClaimsPreserved&=claimKeys(observer.getUUID()).equals(priorObserverClaims);
            require(claimCleanup==claimBefore&&claimLimitCleanup==claimLimit&&otherClaimsPreserved&&observerClaimsPreserved&&claimKeys(owner.getUUID()).isEmpty(),
                    "Mobile cleanup releases only its owner claim without changing native capacity");
            closed=true;NeoForge.EVENT_BUS.unregister(entityObserver);NeoForge.EVENT_BUS.unregister(serverObserver);NeoForge.EVENT_BUS.unregister(fallObserver);NeoForge.EVENT_BUS.unregister(damageObserver);
            PowerCombat.clear(owner);owner.discard();target.discard();viewer.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(owner.getUUID())));
            terrain.forEach((pos,state)->viewer.serverLevel().setBlock(pos,state,2));
            require(terrain.entrySet().stream().allMatch(e->viewer.serverLevel().getBlockState(e.getKey()).equals(e.getValue())),"Every mobile fixture block restores its original terrain");
            terrain.clear();for(long key:forced)viewer.serverLevel().setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);forced.clear();terrainRestored=true;
            transport.finishAndReleaseAll();viewer.setNoGravity(returnedGravity);viewer.connection.teleport(returned.x,returned.y,returned.z,returnedYaw,returnedPitch);
            observerStatePreserved=observerNative.equals(JudgmentNativeAccess.view(viewer).orElseThrow())&&observerProgression.equals(viewer.getData(PowerProfiles.PROGRESSION));
            require(observerStatePreserved,"The independent mobile fixture preserves the real observer's native progression");publish();
        }
        boolean clientActorsGone(){
            checkFailure();var mc=Minecraft.getInstance();if(!closed||mc.level==null||mc.getConnection()==null)return false;
            boolean gone=List.of(owner.getId(),target.getId(),source.getId()).stream().allMatch(id->mc.level.getEntity(id)==null);
            ownerProfileRemoved=mc.getConnection().getPlayerInfo(owner.getUUID())==null;
            clientActorsRemoved=gone&&ownerProfileRemoved&&mc.getConnection().getPlayerInfo(observer.getUUID())!=null;return clientActorsRemoved;
        }
        void finishView(){
            require(clientActorsRemoved,"The real client receives all mobile actor removals");var options=Minecraft.getInstance().options;
            options.setCameraType(originalCamera);options.hideGui=originalHideGui;
            viewRestored=options.getCameraType()==originalCamera&&options.hideGui==originalHideGui;require(viewRestored,"Mobile capture restores exact original camera and HUD options");
            // Native fields were finalized on the server during close. Add
            // only client-observed retirement/options here, without reading a
            // server-owned weak map or native claim store on the render thread.
            var data=new LinkedHashMap<>(published);var prior=(Map<?,?>)data.get("cleanup");var cleanup=new LinkedHashMap<String,Object>();
            prior.forEach((key,value)->cleanup.put((String)key,value));cleanup.put("client_actors_removed",clientActorsRemoved);
            cleanup.put("owner_profile_removed",ownerProfileRemoved);cleanup.put("view_restored",viewRestored);data.put("cleanup",Map.copyOf(cleanup));
            published=Map.copyOf(data);COMPLETED.put(name,published);active=null;
        }
        void publish(){
            if(owner==null||target==null)return;var data=new LinkedHashMap<String,Object>();
            data.put("owner_uuid",owner.getUUID().toString());data.put("target_uuid",target.getUUID().toString());data.put("observer_uuid",observer.getUUID().toString());
            data.put("source_uuid",source==null?"":source.getUUID().toString());data.put("target_entity_id",target.getId());data.put("source_entity_id",source==null?-1:source.getId());
            data.put("dimension",owner.level().dimension().location().toString());data.put("start",point(start));data.put("target_height",target.getBbHeight());data.put("ceiling_bottom",ceilingBottom);
            data.put("qualification_fixture",Map.of("setup","synthetic_prior_mastery_and_room_witnesses","native_authority",nativeAuthority,"real_fragment_consumed",fragmentConsumed));
            data.put("body_fixture",bodyFixture);
            data.put("native_claim",Map.of("limit_before",claimLimit,"limit_after_claim",claimLimitAfter,"limit_after_cleanup",claimLimitCleanup,
                    "count_before",claimBefore,"count_after_claim",claimAfter,"count_after_cleanup",claimCleanup,"other_claims_preserved",otherClaimsPreserved,"observer_claims_preserved",observerClaimsPreserved));
            var payment=new LinkedHashMap<String,Object>();payment.put("commits",nativeCommits);payment.put("maximum_mana",maximumMana);payment.put("mana_before",manaBefore);
            payment.put("mana_after_opening",manaAfterOpening);payment.put("paid",paid);payment.put("cooldown_opening",cooldownOpening);payment.put("mana_after_cleanup",manaAfterCleanup);
            payment.put("cooldown_retained",cooldownRetained);data.put("payment",Map.copyOf(payment));
            data.put("samples",List.copyOf(samples));data.put("fall",fall);data.put("impact",impact);
            var cleanup=new LinkedHashMap<String,Object>();cleanup.put("retirement",ceiling?"after_ceiling_landing":"natural");cleanup.put("retired_age",retiredAge);
            cleanup.put("observed_ticks",retiredTick<0?0:owner.level().getGameTime()-retiredTick);
            cleanup.put("native_control_released",execution!=null&&!PowerOperations.controlledBy(owner,target,"interrupt",execution.lease()));
            cleanup.put("no_ai_restored",!target.isNoAi());cleanup.put("no_gravity_restored",!target.isNoGravity());cleanup.put("fall_allowance_retired",!hasFallCredit(target));
            cleanup.put("source_removed",source!=null&&source.isRemoved());cleanup.put("client_source_removed",clientSourceGone);cleanup.put("owner_removed",owner.isRemoved());cleanup.put("target_removed",target.isRemoved());
            cleanup.put("client_actors_removed",clientActorsRemoved);cleanup.put("owner_profile_removed",ownerProfileRemoved);cleanup.put("observer_state_preserved",observerStatePreserved);
            cleanup.put("terrain_restored",terrainRestored);cleanup.put("view_restored",viewRestored);data.put("cleanup",Map.copyOf(cleanup));published=Map.copyOf(data);
        }
        private Set<UUID> claimOwners(){var out=new HashSet<UUID>();for(var item:claimSnapshot().getList("Claims",Tag.TAG_COMPOUND)){
            var tag=(CompoundTag)item;if(CLAIM.equals(tag.getString("Key")))out.add(tag.getUUID("Owner"));}return Set.copyOf(out);}
        private Set<String> claimKeys(UUID id){var out=new HashSet<String>();for(var item:claimSnapshot().getList("Claims",Tag.TAG_COMPOUND)){
            var tag=(CompoundTag)item;if(id.equals(tag.getUUID("Owner")))out.add(tag.getString("Key"));}return Set.copyOf(out);}
        private CompoundTag claimSnapshot(){return VesselClaimSavedData.get(owner.serverLevel()).save(new CompoundTag(),owner.serverLevel().registryAccess());}
        SololevelingModVariables.PlayerVariables vars(){return owner.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();}
        void checkFailure(){if(failure!=null)throw failure;}
        void guard(Runnable action){try{action.run();}catch(AssertionError error){failure=error;}catch(RuntimeException error){failure=new AssertionError("Native mobile-victim observation failed",error);}}
    }
    private static Object field(Class<?> owner,String name,Object receiver){try{Field f=owner.getDeclaredField(name);f.setAccessible(true);return f.get(receiver);}
        catch(ReflectiveOperationException error){throw new AssertionError("Cannot read exact native observation field "+name,error);}}
    private static boolean hasFallCredit(LivingEntity entity){return ((Map<?,?>)field(SansJudgmentFalls.class,"TRACKED",null)).containsKey(entity);}
    private static List<Double> point(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static Vec3 vector(Object value){var list=(List<?>)value;return new Vec3(((Number)list.get(0)).doubleValue(),((Number)list.get(1)).doubleValue(),((Number)list.get(2)).doubleValue());}
    private static List<Float> matrix(float[] values){var out=new ArrayList<Float>(16);for(float value:values){require(Float.isFinite(value),"Native draw matrices remain finite");out.add(value);}return List.copyOf(out);}
    private static double difference(float[] left,float[] right){double out=0;for(int i=0;i<left.length;i++)out=Math.max(out,Math.abs(left[i]-right[i]));return out;}
    private static void move(ServerPlayer viewer,Vec3 at,Vec3 look){Vec3 delta=look.subtract(at.add(0,viewer.getEyeHeight(),0));
        viewer.connection.teleport(at.x,at.y,at.z,(float)(Math.toDegrees(Math.atan2(delta.z,delta.x))-90),
                (float)-Math.toDegrees(Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z))));viewer.setDeltaMovement(Vec3.ZERO);}
    private static void require(boolean valid,String message){if(!valid)throw new AssertionError(message);}
}
