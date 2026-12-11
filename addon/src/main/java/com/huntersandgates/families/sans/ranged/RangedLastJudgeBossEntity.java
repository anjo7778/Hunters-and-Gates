package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.solocraft.api.AbilityCooldowns;

/** One real vulnerable trial body and its first, finite resource owner.
 * No player capability, Society profile, permanent claim or saved XP exists
 * here. The registered entity is noSave/noSummon; a restart aborts its attempt. */
public final class RangedLastJudgeBossEntity extends Skeleton {
    private static final EntityDataAccessor<Integer> RESERVE=SynchedEntityData.defineId(RangedLastJudgeBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> CUES=SynchedEntityData.defineId(RangedLastJudgeBossEntity.class,EntityDataSerializers.COMPOUND_TAG);
    private RangedLastJudgmentTrial.BossPermit custody;
    private boolean initialized,closed,paying;
    private int spent,paidActions;
    RangedLastJudgeBoss.State engine;

    public record Cue(int kind,Vec3 from,Vec3 to,double width,int color,boolean active){
        public Cue{
            if(kind<0||kind>5||from==null||to==null||!Double.isFinite(from.lengthSqr())||!Double.isFinite(to.lengthSqr())
                    ||from.distanceToSqr(to)>128*128||!Double.isFinite(width)||width<=0||width>32)
                throw new IllegalArgumentException("Finite bounded boss cue required");
        }
    }
    /** Opaque paid action identity. A public observation never exposes one. */
    static final class Debit {
        final RangedLastJudgeBossEntity body;final RangedLastJudgmentTrial.BossPermit permit;
        final UUID source;final RangedLastJudgeRules.Action action;final int amount,tick,serial;
        private Debit(RangedLastJudgeBossEntity body,RangedLastJudgmentTrial.BossPermit permit,UUID source,
                RangedLastJudgeRules.Action action,int amount,int tick,int serial){
            this.body=body;this.permit=permit;this.source=source;this.action=action;this.amount=amount;this.tick=tick;this.serial=serial;
        }
    }
    public RangedLastJudgeBossEntity(EntityType<? extends Skeleton> type,Level level){super(type,level);xpReward=0;setCanPickUpLoot(false);}
    public static AttributeSupplier.Builder attributes(){return Skeleton.createAttributes().add(Attributes.MAX_HEALTH,RangedLastJudgeRules.MAX_HEALTH)
            .add(Attributes.MOVEMENT_SPEED,.25).add(Attributes.FOLLOW_RANGE,48);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(RESERVE,0);builder.define(CUES,new CompoundTag());}
    @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));goalSelector.addGoal(8,new LookAtPlayerGoal(this,Player.class,48));goalSelector.addGoal(9,new RandomLookAroundGoal(this));}
    /** Ordinary movement/physics remain active. The private paid engine owns
     * offense; the vanilla constructor must not add an unpaid bow/melee goal. */
    @Override public void reassessWeaponGoal(){}
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean removeWhenFarAway(double distance){return false;}
    public int remainingReserve(){return entityData.get(RESERVE);}
    public int spentReserve(){return spent;}
    public int paidActions(){return paidActions;}
    boolean initializeResource(RangedLastJudgmentTrial.BossPermit permit){
        if(initialized||closed||permit==null||permit.boss()!=this||!permit.current()||permit.baseline()!=RangedLastJudgeRules.BASELINE
                ||isAddedToLevel()||isRemoved()||!isAlive())return false;
        custody=permit;initialized=true;entityData.set(RESERVE,RangedLastJudgeRules.capacity());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(RangedLastJudgeRules.MAX_HEALTH);setHealth(getMaxHealth());setPersistenceRequired();return true;
    }
    boolean owns(RangedLastJudgmentTrial.BossPermit permit){return initialized&&custody==permit&&permit!=null&&permit.boss()==this;}
    boolean canAct(RangedLastJudgmentTrial.BossPermit permit){return owns(permit)&&!closed&&permit.mayAct()&&isAlive()&&!isRemoved()
            &&isAddedToLevel()&&!isNoAi()&&!isNoGravity()&&!noPhysics&&!isInvulnerable();}
    static String clock(RangedLastJudgeRules.Action action){return "last_judge_"+action.name().toLowerCase(Locale.ROOT);}
    Debit debit(RangedLastJudgmentTrial.BossPermit permit,UUID source,RangedLastJudgeRules.Action action,int amount){
        if(source==null||action==null||amount<1||paying||!canAct(permit)||paidActions>=4096
                ||remainingReserve()<amount||AbilityCooldowns.remainingTicks(this,HuntersGates.ID,clock(action))>0)return null;
        paying=true;
        try{
            int before=remainingReserve();entityData.set(RESERVE,before-amount);spent=Math.addExact(spent,amount);paidActions++;
            AbilityCooldowns.set(this,HuntersGates.ID,clock(action),RangedLastJudgeRules.cooldown(action));
            if(!canAct(permit)||remainingReserve()!=before-amount)return null;
            return new Debit(this,permit,source,action,amount,getServer().getTickCount(),paidActions);
        }finally{paying=false;}
    }
    boolean funded(RangedLastJudgmentTrial.BossPermit permit,Debit paid){return canAct(permit)&&paid!=null&&paid.body==this&&paid.permit==permit
            &&paid.amount>0&&paid.serial>0&&paid.serial<=paidActions&&spent>=paid.amount;}
    void closeResource(RangedLastJudgmentTrial.BossPermit permit){if(owns(permit)){closed=true;getNavigation().stop();setTarget(null);publish(List.of());}}
    void publish(List<Cue> values){
        if(values==null||values.size()>RangedLastJudgeRules.MAX_CUES)throw new IllegalArgumentException("Bounded current boss cues required");
        var list=new ListTag();
        for(var cue:values){var tag=new CompoundTag();tag.putInt("kind",cue.kind());tag.putDouble("x",cue.from().x);tag.putDouble("y",cue.from().y);tag.putDouble("z",cue.from().z);
            tag.putDouble("ex",cue.to().x);tag.putDouble("ey",cue.to().y);tag.putDouble("ez",cue.to().z);tag.putDouble("width",cue.width());tag.putInt("color",cue.color());tag.putBoolean("active",cue.active());list.add(tag);}
        var tag=new CompoundTag();tag.put("cues",list);entityData.set(CUES,tag);
    }
    public List<Cue> visualCues(){
        var list=entityData.get(CUES).getList("cues",Tag.TAG_COMPOUND);if(list.size()>RangedLastJudgeRules.MAX_CUES)return List.of();
        var result=new ArrayList<Cue>();
        try{for(int i=0;i<list.size();i++){var t=list.getCompound(i);result.add(new Cue(t.getInt("kind"),new Vec3(t.getDouble("x"),t.getDouble("y"),t.getDouble("z")),
                new Vec3(t.getDouble("ex"),t.getDouble("ey"),t.getDouble("ez")),t.getDouble("width"),t.getInt("color"),t.getBoolean("active")));}}
        catch(IllegalArgumentException invalid){return List.of();}return List.copyOf(result);
    }
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(64);}
}
