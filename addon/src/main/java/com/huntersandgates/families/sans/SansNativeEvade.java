package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.api.AbilityCooldowns;
import yesman.epicfight.api.animation.*;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.*;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.api.utils.datastructure.ParameterizedHashMap;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Bounded native dodge actions. Native source immunity, animation state and
 * stamina remain authoritative; no vanilla invulnerability field is written. */
public final class SansNativeEvade {
    public static final String ROOT="sans_instinctive_dodge",MOVEMENT_RECOVERY="sans_movement_reaction";
    private enum Profile { REFLEX, PHANTOM }
    private record Permit(UUID source,Profile profile,ResourceKey<Level> dimension,long begin,long end,
                          long retire,boolean armed,BooleanSupplier custody) {}
    private record Commitment(UUID source,ResourceKey<Level> dimension,long until,long retire,BooleanSupplier custody) {}
    private static final Map<ServerPlayer,Permit> ACTIVE=new WeakHashMap<>();
    private static final Map<ServerPlayer,Commitment> COMMITMENTS=new WeakHashMap<>();
    private static AnimationAccessor<BoundedDodge> REFLEX,PHANTOM;
    private static AnimationAccessor<JudgmentCommitment> JUDGMENT;
    private static boolean registered;
    private SansNativeEvade() {}

    static void register(IEventBus bus) {
        if(registered)return;
        NeoForge.EVENT_BUS.register(SansNativeEvade.class);registered=true;
    }
    static void build(AnimationManager.AnimationBuilder builder) {
        REFLEX=builder.nextAccessor("families/sans/reflex",a->new BoundedDodge(a,false));
        PHANTOM=builder.nextAccessor("families/sans/phantom_step",a->new BoundedDodge(a,true));
        JUDGMENT=builder.nextAccessor("families/sans/judgment_commitment",JudgmentCommitment::new);
    }
    private static boolean owner(ServerPlayer p) {
        return p!=null&&p.getServer()!=null&&p.getServer().isSameThread()&&p.isAlive()&&!p.isRemoved()
                &&!p.isSpectator()&&SansPassiveRules.awakened(p)
                &&!com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(p);
    }
    static boolean ready(ServerPlayer p) {
        if(!owner(p)||p.swinging||p.isUsingItem()||p.isPassenger()||p.isVehicle()
                ||p.containerMenu!=p.inventoryMenu||PowerOperations.externalMotionBlocked(p))return false;
        expire(p);
        if(ACTIVE.containsKey(p)||committed(p)||REFLEX==null||PHANTOM==null)return false;
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        if(patch==null||patch.isVanillaMode()||patch.isHoldingAny())return false;
        patch.updateEntityState();var state=patch.getEntityState();
        return !patch.isStunned()&&!state.inaction()&&!state.attacking()&&!state.hurt()&&!state.knockDown()
                &&state.canUseSkill()&&state.canSwitchHoldingItem();
    }
    static float staminaPrice(ServerPlayer p) {
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        float maximum=patch==null?0:patch.getMaxStamina();
        return Float.isFinite(maximum)&&maximum>0?maximum*.05f:0;
    }
    static boolean canPay(ServerPlayer p) {
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);float cost=staminaPrice(p);
        return patch!=null&&cost>0&&Skill.Resource.STAMINA.predicate.canExecute(patch.getSkill(SkillSlots.DODGE),patch,cost);
    }
    private static boolean reflexQualified(ServerPlayer p){
        // The manual Intermediate profile shares the legacy root's clock,
        // not its Expert automatic-stance unlock. Keep the actual native job,
        // family custody, world mode, sanctuary and tournament restrictions.
        return SansPassiveRules.qualified(p,25,PowerMastery.INTERMEDIATE)
                &&!com.huntersandgates.endgame.PrivateSanctuary.isSanctuary(p.level())
                &&com.huntersandgates.classes.HunterClassAccess.permits(p,ROOT);
    }
    /** Explicit manual profile, sharing the existing root's actual native clock. */
    public static boolean requestReflex(ServerPlayer p) {
        if(!reflexQualified(p)||!ready(p)||!canPay(p)
                ||AbilityCooldowns.isOnCooldown(p,"huntersgates",ROOT)
                ||AbilityCooldowns.isOnCooldown(p,"huntersgates",MOVEMENT_RECOVERY))return false;
        var root=PowerCatalog.get().abilities().get(ROOT);if(root==null)return false;
        int duration=SansQualification.newTranscendent(p)?5:3;
        if(!begin(p,UUID.randomUUID(),Profile.REFLEX,0,duration,()->reflexQualified(p)))return false;
        AbilityCooldowns.set(p,"huntersgates",ROOT,Math.max(160,root.cooldown()));
        AbilityCooldowns.set(p,"huntersgates",MOVEMENT_RECOVERY,160);return true;
    }
    static boolean beginPhantom(ServerPlayer p,UUID source,BooleanSupplier custody) {
        return SansPassiveRules.qualified(p,65,PowerMastery.EXPERT)&&begin(p,source,Profile.PHANTOM,3,4,custody);
    }
    /** A real paid Final Judgment source may commit its owner for sixteen ticks.
     * It supplies its own payment/qualification proof; this adds neither evade nor stamina cost. */
    public static boolean beginJudgmentCommitment(ServerPlayer p,UUID source,BooleanSupplier custody) {
        if(source==null||custody==null||JUDGMENT==null||!ready(p)||!custody.getAsBoolean()||COMMITMENTS.size()>=64)return false;
        long now=p.level().getGameTime();COMMITMENTS.put(p,new Commitment(source,p.level().dimension(),now+16,now+32,custody));
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);patch.playAnimationSynchronized(JUDGMENT,0);patch.updateEntityState();return true;
    }
    public static boolean judgmentCommitmentComplete(ServerPlayer p,UUID source) {
        var value=COMMITMENTS.get(p);
        return commitmentLive(p,value)&&value.source().equals(source)&&p.level().getGameTime()>=value.until();
    }
    public static void revokeJudgmentCommitment(ServerPlayer p,UUID source) {
        var value=COMMITMENTS.get(p);if(value!=null&&value.source().equals(source))COMMITMENTS.remove(p);
    }
    private static boolean commitmentLive(ServerPlayer p,Commitment value) {
        return value!=null&&owner(p)&&p.level().dimension().equals(value.dimension())
                &&p.level().getGameTime()<value.retire()&&value.custody().getAsBoolean();
    }
    private static boolean committed(ServerPlayer p) {
        var value=COMMITMENTS.get(p);return commitmentLive(p,value)&&p.level().getGameTime()<value.until();
    }
    private static boolean begin(ServerPlayer p,UUID source,Profile profile,int tell,int duration,BooleanSupplier custody) {
        if(source==null||!ready(p)||!canPay(p)||!custody.getAsBoolean()||ACTIVE.size()>=64)return false;
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);long now=p.level().getGameTime();
        var permit=new Permit(source,profile,p.level().dimension(),now+tell,now+tell+duration,now+20,tell==0,custody);
        ACTIVE.put(p,permit);
        // The original fixed STAMINA consumer owns subtraction, synchronization
        // and its regen delay. The existing native DODGE container is only the
        // consumer context: no native skill is installed, borrowed or replaced.
        Skill.Resource.STAMINA.consumer.consume(patch.getSkill(SkillSlots.DODGE),patch,staminaPrice(p));
        patch.playAnimationSynchronized(profile==Profile.PHANTOM?PHANTOM:REFLEX,0);
        patch.updateEntityState();return true;
    }
    static boolean phantomCommitted(ServerPlayer p,UUID source) {
        var v=ACTIVE.get(p);
        return live(p,v)&&v.source().equals(source)&&v.profile()==Profile.PHANTOM&&inAnimation(p,v)
                &&!PowerOperations.externalMotionBlocked(p)&&!p.isPassenger()&&!p.isVehicle();
    }
    static boolean armPhantom(ServerPlayer p,UUID source) {
        var v=ACTIVE.get(p);long now=p.level().getGameTime();
        if(!phantomCommitted(p,source)||now!=v.begin()||now>=v.end())return false;
        ACTIVE.put(p,new Permit(v.source(),v.profile(),v.dimension(),v.begin(),v.end(),v.retire(),true,v.custody()));return true;
    }
    static void revoke(ServerPlayer p,UUID source) {
        var v=ACTIVE.get(p);if(v!=null&&v.source().equals(source))ACTIVE.remove(p);
        // Let the original native animation finish its recovery; never cancel it.
    }
    public static void clear(ServerPlayer p) { ACTIVE.remove(p);COMMITMENTS.remove(p); }
    private static boolean live(ServerPlayer p,Permit v) {
        return v!=null&&owner(p)&&p.level().dimension().equals(v.dimension())
                &&p.level().getGameTime()<v.retire()&&v.custody().getAsBoolean();
    }
    private static boolean inAnimation(ServerPlayer p,Permit v) {
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        if(patch==null||patch.isVanillaMode()||patch.isStunned())return false;
        var accessor=v.profile()==Profile.PHANTOM?PHANTOM:REFLEX;
        return patch.getServerAnimator().getPlayerFor(accessor).getRealAnimation()==accessor;
    }
    private static void expire(ServerPlayer p) {
        var v=ACTIVE.get(p);
        if(v!=null&&(!live(p,v)||p.level().getGameTime()>=v.end()&&!inAnimation(p,v)))ACTIVE.remove(p);
        var c=COMMITMENTS.get(p);
        if(c!=null){
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            boolean interrupted=p.level().getGameTime()<c.until()&&(patch==null
                    ||patch.getServerAnimator().animationPlayer.getRealAnimation()!=JUDGMENT);
            if(!commitmentLive(p,c)||interrupted)COMMITMENTS.remove(p);
        }
    }
    private static AttackResult.ResultType result(LivingEntityPatch<?> patch,DamageSource source) {
        if(!(patch.getOriginal() instanceof ServerPlayer p))return AttackResult.ResultType.SUCCESS;
        var v=ACTIVE.get(p);long now=p.level().getGameTime();
        return live(p,v)&&v.armed()&&now>=v.begin()&&now<v.end()&&inAnimation(p,v)
                ?DodgeAnimation.DODGEABLE_SOURCE_VALIDATOR.apply(source):AttackResult.ResultType.SUCCESS;
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(event.getEntity() instanceof ServerPlayer p)expire(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer p)clear(p);
    }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if(event.getEntity() instanceof ServerPlayer p)clear(p);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {ACTIVE.clear();COMMITMENTS.clear();}

    private static final class JudgmentCommitment extends ActionAnimation {
        JudgmentCommitment(AnimationAccessor<? extends ActionAnimation> accessor) {
            super(0,.8f,accessor,Armatures.BIPED);
            var clip=new AnimationClip();
            for(String joint:new String[]{"Torso","Arm_R","Arm_L"}){
                float rotation=joint.equals("Torso")?-.12f:-1.1f;
                clip.addJointTransform(joint,new TransformSheet(new Keyframe[]{
                        new Keyframe(0,JointTransform.empty()),
                        new Keyframe(.15f,JointTransform.rotation(new org.joml.Quaternionf().rotationX(rotation))),
                        new Keyframe(.65f,JointTransform.rotation(new org.joml.Quaternionf().rotationX(rotation))),
                        new Keyframe(.8f,JointTransform.empty())}));
            }
            clip.addJointTransform("Root",new TransformSheet(new Keyframe[]{new Keyframe(0,JointTransform.empty()),new Keyframe(.8f,JointTransform.empty())}));
            clip.setClipTime(.8f);clip.bakeKeyframes();animationClip=clip;
        }
        @Override public void loadAnimation() {}
        @Override public AnimationClip getAnimationClip(){return animationClip;}
        @Override protected boolean shouldMove(float time){return false;}
        @Override protected Vec3 getCoordVector(LivingEntityPatch<?> patch,AssetAccessor<? extends DynamicAnimation> animation){return Vec3.ZERO;}
        private static Boolean state(EntityState.StateFactor<?> factor,LivingEntityPatch<?> patch,float time){
            boolean locked=patch.getOriginal() instanceof ServerPlayer p?committed(p):time<.8f;
            if(factor==EntityState.INACTION||factor==EntityState.MOVEMENT_LOCKED||factor==EntityState.TURNING_LOCKED)return locked;
            if(factor==EntityState.COMBO_ATTACKS_DOABLE||factor==EntityState.SKILL_EXECUTABLE||factor==EntityState.CAN_USE_ITEM
                    ||factor==EntityState.CAN_SWITCH_HAND_ITEM||factor==EntityState.UPDATE_LIVING_MOTION)return !locked;
            return null;
        }
        @Override public ParameterizedHashMap<EntityState.StateFactor<?>> getStatesMap(LivingEntityPatch<?> patch,float time){
            var values=new ParameterizedHashMap<EntityState.StateFactor<?>>();values.putAll(super.getStatesMap(patch,time));
            for(var factor:java.util.List.of(EntityState.INACTION,EntityState.MOVEMENT_LOCKED,EntityState.TURNING_LOCKED,
                    EntityState.COMBO_ATTACKS_DOABLE,EntityState.SKILL_EXECUTABLE,EntityState.CAN_USE_ITEM,
                    EntityState.CAN_SWITCH_HAND_ITEM,EntityState.UPDATE_LIVING_MOTION))values.put(factor,state(factor,patch,time));
            return values;
        }
        @SuppressWarnings("unchecked")
        @Override public <T>T getState(EntityState.StateFactor<T> factor,LivingEntityPatch<?> patch,float time){
            var value=state(factor,patch,time);return value==null?super.getState(factor,patch,time):(T)value;
        }
        @Override public Object getModifiedLinkState(EntityState.StateFactor<?> factor,Object value,LivingEntityPatch<?> patch,float time){
            var changed=state(factor,patch,time);return changed==null?super.getModifiedLinkState(factor,value,patch,time):changed;
        }
    }

    /** Original in-memory full-body gesture, executed as an actual native
     * DodgeAnimation. Immunity is bounded by paid server ticks, including link
     * frames and animation slowdowns. Root motion is zero on both sides. */
    private static final class BoundedDodge extends DodgeAnimation {
        private static final EntityState.ProjectileHitPredicate NORMAL_PROJECTILES=(projectile,hit)->true;
        BoundedDodge(AnimationAccessor<? extends DodgeAnimation> accessor,boolean tell) {
            super(0,10,accessor,.6f,1.8f,Armatures.BIPED);
            float prefix=tell?.15f:0,finish=prefix+.45f;
            var clip=new AnimationClip();
            for(String joint:new String[]{"Torso","Head","Shoulder_R","Shoulder_L","Arm_R","Arm_L"}){
                float angle=joint.equals("Torso")?.35f:joint.equals("Head")?-.18f:joint.startsWith("Arm")?-.55f:.15f;
                var frames=new java.util.ArrayList<Keyframe>();
                frames.add(new Keyframe(0,JointTransform.rotation(new org.joml.Quaternionf())));
                if(tell)frames.add(new Keyframe(prefix,JointTransform.rotation(new org.joml.Quaternionf().rotationX(angle*.35f))));
                frames.add(new Keyframe(prefix+.10f,JointTransform.rotation(new org.joml.Quaternionf().rotationX(angle))));
                frames.add(new Keyframe(finish,JointTransform.rotation(new org.joml.Quaternionf())));
                clip.addJointTransform(joint,new TransformSheet(frames));
            }
            clip.addJointTransform("Root",new TransformSheet(new Keyframe[]{
                    new Keyframe(0,JointTransform.empty()),new Keyframe(finish,JointTransform.empty())}));
            clip.setClipTime(finish);clip.bakeKeyframes();animationClip=clip;
        }
        @Override public void loadAnimation() {}
        @Override public AnimationClip getAnimationClip() {return animationClip;}
        @Override protected boolean shouldMove(float time) {return false;}
        @Override protected Vec3 getCoordVector(LivingEntityPatch<?> patch,AssetAccessor<? extends DynamicAnimation> animation) {return Vec3.ZERO;}
        @Override public ParameterizedHashMap<EntityState.StateFactor<?>> getStatesMap(LivingEntityPatch<?> patch,float time) {
            var states=new ParameterizedHashMap<EntityState.StateFactor<?>>();states.putAll(super.getStatesMap(patch,time));
            states.put(EntityState.ATTACK_RESULT,(Function<DamageSource,AttackResult.ResultType>)source->result(patch,source));
            // Preserve native damage-source exclusions for projectiles too;
            // DodgeAnimation's unconditional projectile discard would skip them.
            states.put(EntityState.PROJECTILE_IMPACT_RESULT,NORMAL_PROJECTILES);return states;
        }
        @SuppressWarnings("unchecked")
        @Override public <T>T getState(EntityState.StateFactor<T> factor,LivingEntityPatch<?> patch,float time) {
            if(factor==EntityState.ATTACK_RESULT)return(T)(Function<DamageSource,AttackResult.ResultType>)source->result(patch,source);
            if(factor==EntityState.PROJECTILE_IMPACT_RESULT)return(T)NORMAL_PROJECTILES;
            return super.getState(factor,patch,time);
        }
        @Override public Object getModifiedLinkState(EntityState.StateFactor<?> factor,Object value,LivingEntityPatch<?> patch,float time) {
            if(factor==EntityState.ATTACK_RESULT)return(Function<DamageSource,AttackResult.ResultType>)source->result(patch,source);
            if(factor==EntityState.PROJECTILE_IMPACT_RESULT)return NORMAL_PROJECTILES;
            return super.getModifiedLinkState(factor,value,patch,time);
        }
    }
}
