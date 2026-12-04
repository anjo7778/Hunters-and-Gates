package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/** Source-bound soul channels. Follow-up payment, damage, refunds and forced motion use shared native owners. */
@net.neoforged.fml.common.EventBusSubscriber(modid=HuntersGates.ID)
public final class SansSoulController extends LeasedFamilyController {
    public enum Mode {
        DRAIN("soul_drain",10,60), LEVITATION("soul_levitation",1,1200), MARIONETTE("soul_marionette",5,120);
        public final String handler;public final double percent;public final int lifetime;
        Mode(String handler,double percent,int lifetime){this.handler=handler;this.percent=percent;this.lifetime=lifetime;}
        static Mode forHandler(String id){for(var m:values())if(("sans:"+m.handler).equals(id))return m;return null;}
    }
    public enum Impulse {PUSH,PULL,LEFT,RIGHT,UP,DOWN}
    private static final ResourceLocation FLIGHT=ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_soul_levitation");
    private Mode mode;private FamilyExecution retained;private UUID targetId;private Vec3 channelOrigin,capturedView;
    private com.huntersandgates.power.NativeCastCommits.Subscription casts;
    private float startHealth,oldFlyingSpeed,appliedFlyingSpeed;private boolean flightOwned,oldFlying;
    private int lastImpulse=-15;private double displaced,damageBudget,linkRange;private PowerEffectEntity link;
    private final java.util.List<UUID> parallel=new java.util.ArrayList<>();private final java.util.List<PowerEffectEntity> parallelLinks=new java.util.ArrayList<>();
    private boolean parallelPaid;
    public SansSoulController(EntityType<? extends SansSoulController> type,Level level){super(type,level);}
    public SansSoulController(EntityType<? extends SansSoulController> type,Level level,Mode mode){this(type,level);this.mode=mode;}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean sustainedLifetime(){return mode==Mode.LEVITATION;}
    @Override protected boolean followsOwner(){return mode==Mode.LEVITATION||mode==Mode.MARIONETTE;}
    @Override protected boolean initialize(FamilyExecution e){
        var declared=Mode.forHandler(e.step().text("handler",""));if(mode!=null&&declared!=mode)return false;
        mode=declared;retained=e;channelOrigin=e.actor().position();startHealth=e.actor().getHealth()+e.actor().getAbsorptionAmount();
        if(mode==null||!(e.actor() instanceof ServerPlayer player)||player.isPassenger())return false;
        capturedView=horizontalView(player);
        linkRange=mode==Mode.MARIONETTE?marionetteRange(player):16;
        if(mode==Mode.LEVITATION)return !player.mayFly()&&!player.isNoGravity()&&!PowerOperations.externalMotionBlocked(player)&&supported(player);
        var target=PowerTargets.aimed(player,linkRange);if(target==null)return false;targetId=target.getUUID();
        if(mode==Mode.MARIONETTE){
            int requested=SansV2Loadouts.soulTargets(player);
            if(requested>1&&!SansV2Loadouts.parallelSoulQualified(player))return false;
            for(var candidate:PowerTargets.hostiles(player,linkRange,16))if(parallel.size()<requested-1&&!candidate.getUUID().equals(targetId)
                    &&target(e,candidate.getUUID())!=null)parallel.add(candidate.getUUID());
        }
        if(mode==Mode.DRAIN){var source=PowerCatalog.get().abilities().get("sans_soul_impact");
            if(source==null||source.steps().size()!=1)return false;damageBudget=PowerEngine.damage(player,source.steps().getFirst().number("damage",0));}
        return target(e)!=null;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){
        return mode!=null&&e.planningValid()&&!(e.actor().isPassenger())&&(mode==Mode.LEVITATION
                ?e.actor() instanceof ServerPlayer p&&!p.mayFly()&&!p.isNoGravity()&&supported(p):target(e)!=null);
    }
    private LivingEntity target(FamilyExecution e){
        return target(e,targetId);
    }
    private LivingEntity target(FamilyExecution e,UUID id){
        var entity=id==null?null:e.level().getEntity(id);
        double range=mode==Mode.MARIONETTE?Math.min(linkRange,marionetteRange((ServerPlayer)e.actor())):16;
        return entity instanceof LivingEntity victim&&victim.isAlive()&&!victim.isRemoved()&&!victim.isPassenger()
                &&victim.level()==e.level()&&e.actor().distanceToSqr(victim)<=range*range
                &&NativeHunterAccess.isValidTarget(e.actor(),victim)&&PowerCombat.hasLoadedLineOfSight(e.actor(),victim)
                &&!victim.getPersistentData().getBoolean("huntersgates_temporary_summon")?victim:null;
    }
    private static double marionetteRange(ServerPlayer player){
        if(SansQualification.godQualified(player))return 128;if(SansQualification.trueAuthority(player))return 96;
        if(SansQualification.newTranscendent(player))return 64;
        return com.huntersandgates.progression.PowerProgression.earned(player,"sans").ordinal()
                >=com.huntersandgates.policy.PowerMastery.MASTER.ordinal()?32:24;
    }
    private static boolean supported(ServerPlayer owner){
        if(owner.isInWater()||owner.isInLava()||owner.isFallFlying()||owner.getBoundingBox().maxY>owner.level().getMaxBuildHeight())return false;
        var feet=BlockPos.containing(owner.position());
        for(int down=0;down<=16;down++){
            var pos=feet.below(down);if(!owner.serverLevel().hasChunkAt(pos))return false;
            if(owner.serverLevel().getBlockState(pos).isFaceSturdy(owner.serverLevel(),pos,Direction.UP))return true;
        }
        return false;
    }
    private boolean startFlight(ServerPlayer owner){
        var attribute=owner.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);if(attribute==null||attribute.getModifier(FLIGHT)!=null||owner.mayFly())return false;
        oldFlying=owner.getAbilities().flying;oldFlyingSpeed=owner.getAbilities().getFlyingSpeed();
        attribute.addTransientModifier(new AttributeModifier(FLIGHT,1,AttributeModifier.Operation.ADD_VALUE));flightOwned=true;
        // Vanilla air drag is .91 and sprint doubles flight acceleration. This cap keeps even sprint flight below walking speed.
        appliedFlyingSpeed=(float)Math.min(.01,Math.max(.0001,owner.getAttributeValue(Attributes.MOVEMENT_SPEED)*.09));
        owner.getAbilities().setFlyingSpeed(appliedFlyingSpeed);
        owner.getAbilities().flying=true;owner.onUpdateAbilities();return true;
    }
    @Override protected void serverTick(FamilyExecution e,int age){
        setPos(e.actor().position());
        if(PowerOperations.externalMotionBlocked(e.actor())){discard();return;}
        if(mode==Mode.LEVITATION){
            var owner=(ServerPlayer)e.actor();
            if(age==1&&!startFlight(owner)){discard();return;}
            if(!supported(owner)||owner.isPassenger()||PowerOperations.externalMotionBlocked(owner)
                    ||!owner.getAbilities().flying||age>1&&age%20==1&&!e.spend("upkeep",SansAutomaticControls.reserve(owner))){discard();return;}
            if(age==1||age%20==1){if(link!=null)link.discard();link=e.effect(PowerEffectEntity.AURA,owner.position(),owner.getEyePosition(),.75f,20);if(link!=null)link.follow().mode("soul_levitation");}
            return;
        }
        var victim=target(e);if(victim==null){discard();return;}
        if(mode==Mode.MARIONETTE&&!parallel.isEmpty()&&(age==1||age%20==1)){
            if(!SansV2Loadouts.parallelSoulQualified((ServerPlayer)e.actor())||!e.spend("parallel",SansAutomaticControls.reserve((ServerPlayer)e.actor()))){discard();return;}
            parallelPaid=true;
        }
        if(mode==Mode.DRAIN&&age==1){
            casts=com.huntersandgates.power.NativeCastCommits.observe((ServerPlayer)e.actor(),70,this::leaseValid,
                    receipt->{if(!receipt.abilityId().equals(sourceAbility()))discard();}).orElse(null);
            if(casts==null){discard();return;}
        }
        if(mode==Mode.DRAIN&&(e.actor().position().distanceToSqr(channelOrigin)>.16||e.actor().getHealth()+e.actor().getAbsorptionAmount()<startHealth
                ||e.actor().swinging||e.actor().isUsingItem())){discard();return;}
        if(mode==Mode.MARIONETTE&&age>1&&age%20==1&&!e.spend("upkeep",SansAutomaticControls.reserve((ServerPlayer)e.actor()))){discard();return;}
        if(age==1||age%5==0){if(link!=null)link.discard();link=e.effect(PowerEffectEntity.TETHER,e.actor().getEyePosition(),victim.getEyePosition(),.22f,6);}
        if(mode==Mode.MARIONETTE&&(age==1||age%5==0)){
            parallelLinks.forEach(PowerEffectEntity::discard);parallelLinks.clear();
            parallel.removeIf(id->target(e,id)==null);
            for(var id:parallel){var t=target(e,id);var cue=e.effect(PowerEffectEntity.TETHER,e.actor().getEyePosition(),t.getEyePosition(),.18f,6);if(cue!=null)parallelLinks.add(cue);}
        }
        if(mode==Mode.DRAIN&&age%10==0){
            // One same-caster Soul Impact is the total source budget, including native scaling; not six separately scaled impacts.
            e.hitAndRefund(victim,e.step().number("damage",0)/6.0,damageBudget);
        }
    }
    public boolean impulse(ServerPlayer owner,Impulse intent){
        if(mode!=Mode.MARIONETTE||retained==null||!ownedBy(owner)||!fundedActive()||!leaseValid()
                ||controllerAge()-lastImpulse<15||displaced>=SansV2Scaling.parallelDisplacement(retained.lease().sansRefinement())||!parallel.isEmpty()&&!parallelPaid)return false;
        var target=target(retained);if(target==null||com.huntersandgates.platform.extensions.NewControlAdmission.freedomTicks(target)<15)return false;
        Vec3 forward=capturedView;
        Vec3 direction=switch(intent){case PUSH->forward;case PULL->forward.scale(-1);case LEFT->new Vec3(forward.z,0,-forward.x);
            case RIGHT->new Vec3(-forward.z,0,forward.x);case UP->new Vec3(0,1,0);case DOWN->new Vec3(0,-1,0);};
        double length=Math.min(3,(SansV2Scaling.parallelDisplacement(retained.lease().sansRefinement())-displaced)/(1+parallel.size()));lastImpulse=controllerAge();boolean moved=false;
        var selected=new java.util.ArrayList<LivingEntity>();selected.add(target);
        for(var id:parallel){var t=target(retained,id);if(t!=null)selected.add(t);}
        for(var t:selected){Vec3 before=t.position();
            if(com.huntersandgates.platform.extensions.NewControlAdmission.freedomTicks(t)>=15&&retained.moveTarget(t,direction.scale(length),15)){
                displaced+=Math.min(length,before.distanceTo(t.position()));moved=true;
            }
        }
        return moved;
    }
    private static Vec3 horizontalView(ServerPlayer owner){
        double yaw=Math.toRadians(owner.getYRot());return new Vec3(-Math.sin(yaw),0,Math.cos(yaw));
    }
    public boolean captureView(ServerPlayer owner){
        if(mode!=Mode.MARIONETTE||retained==null||!ownedBy(owner)||!fundedActive()||!leaseValid())return false;
        capturedView=horizontalView(owner);return true;
    }
    public boolean release(ServerPlayer owner){if(!ownedBy(owner)||!fundedActive()||!leaseValid())return false;discard();return true;}
    public Mode mode(){return mode;}
    @Override protected void cleanup(FamilyExecution e){
        if(link!=null)link.discard();
        parallelLinks.forEach(PowerEffectEntity::discard);parallelLinks.clear();parallel.clear();
        if(casts!=null){casts.close();casts=null;}
        if(flightOwned&&e.actor() instanceof ServerPlayer owner){
            var attribute=owner.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
            if(attribute!=null)attribute.removeModifier(FLIGHT);
            if(!owner.mayFly())owner.getAbilities().flying=oldFlying;
            if(owner.getAbilities().getFlyingSpeed()==appliedFlyingSpeed)owner.getAbilities().setFlyingSpeed(oldFlyingSpeed);owner.onUpdateAbilities();
        }
    }
    static void otherCast(LivingEntity actor,PowerCatalog.Ability ability){
        if(actor instanceof ServerPlayer player&&ability!=null&&!ability.id().equals("sans_soul_drain"))
            player.serverLevel().getEntitiesOfClass(SansSoulController.class,player.getBoundingBox().inflate(24),
                    controller->controller.ownedBy(player)&&controller.mode==Mode.DRAIN).forEach(SansSoulController::discard);
    }
    @net.neoforged.bus.api.SubscribeEvent public static void damage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        if(event.getNewDamage()>0&&event.getEntity() instanceof ServerPlayer player)
            player.serverLevel().getEntitiesOfClass(SansSoulController.class,player.getBoundingBox().inflate(24),
                    controller->controller.ownedBy(player)&&controller.mode==Mode.DRAIN).forEach(SansSoulController::discard);
    }
}
