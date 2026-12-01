package com.huntersandgates.entity;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.appearance.SansAppearance;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Short-lived networked geometry. No world edits, items, player skeleton changes or saves. */
public final class PowerEffectEntity extends Entity {
    public static final int ARC=0,WAVE=1,AURA=2,DOME=3,SHORTCUT=4;
    private static final EntityDataAccessor<Integer> COLOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT), AURA_COLOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT), SOUL_COLOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<java.util.Optional<UUID>> VISUAL_OWNER=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> EYE_COLOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STYLE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT),AGE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT),LIFE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> X=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),Y=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),Z=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),RADIUS=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT);
    private UUID owner,session;
    public PowerEffectEntity(EntityType<? extends PowerEffectEntity> type,Level level){super(type,level);noPhysics=true;}
    public static void spawn(LivingEntity actor,int style,Vec3 from,Vec3 to,float radius,int life){
        spawn(actor,style,from,to,radius,life,0xFFFFFFFF,0xFF253A59,0,0);
    }

    /** Cosmetic endpoints only. Call after an already validated successful Shortcut. */
    public static boolean spawnShortcut(LivingEntity actor,Vec3 from,Vec3 to,SansAppearance palette){
        if(palette==null||!finite(from)||!finite(to))return false;
        double distance=from.distanceToSqr(to);
        if(distance<1e-6||distance>64*64)return false;
        return spawn(actor,SHORTCUT,from,to,.72f,16,
                palette.glowArgb(SansAppearance.Channel.SHORTCUT),palette.opaqueArgb(SansAppearance.Channel.AURA),
                palette.glowArgb(SansAppearance.Channel.SOUL),palette.glowArgb(SansAppearance.Channel.EYE));
    }
    private static boolean finite(Vec3 point){
        return point!=null&&Double.isFinite(point.x)&&Double.isFinite(point.y)&&Double.isFinite(point.z);
    }
    private static boolean spawn(LivingEntity actor,int style,Vec3 from,Vec3 to,float radius,int life,int color,int aura,int soul,int eye){
        if(!(actor.level() instanceof ServerLevel level)||level.getEntitiesOfClass(PowerEffectEntity.class,actor.getBoundingBox().inflate(128)).size()>=128)return false;
        PowerEffectEntity e=new PowerEffectEntity(PowerEntities.EFFECT.get(),level);e.owner=actor.getUUID();e.session=PowerCombat.castSession(actor);e.setPos(from);
        e.entityData.set(STYLE,style);e.entityData.set(LIFE,Math.max(1,Math.min(40,life)));e.entityData.set(RADIUS,Math.min(64,Math.max(.01f,radius)));
        e.entityData.set(COLOR,color);e.entityData.set(AURA_COLOR,aura);e.entityData.set(SOUL_COLOR,soul);
        if(style==SHORTCUT&&(eye>>>24)>0&&actor instanceof net.minecraft.server.level.ServerPlayer){
            e.entityData.set(VISUAL_OWNER,java.util.Optional.of(actor.getUUID()));e.entityData.set(EYE_COLOR,eye);
        }
        Vec3 d=to.subtract(from);e.entityData.set(X,(float)d.x);e.entityData.set(Y,(float)d.y);e.entityData.set(Z,(float)d.z);
        return level.addFreshEntity(e);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(STYLE,0);b.define(AGE,0);b.define(LIFE,8);b.define(X,0f);b.define(Y,0f);b.define(Z,0f);b.define(RADIUS,.1f);b.define(COLOR,0xFFFFFFFF);b.define(AURA_COLOR,0xFF253A59);b.define(SOUL_COLOR,0);b.define(VISUAL_OWNER,java.util.Optional.empty());b.define(EYE_COLOR,0);}
    public int style(){return entityData.get(STYLE);}public int age(){return entityData.get(AGE);}public int lifetime(){return entityData.get(LIFE);}
    public int colorArgb(){return entityData.get(COLOR);}public int auraArgb(){return entityData.get(AURA_COLOR);}
    /** Immutable optional soul-echo color; not a mechanical soul-state marker. */
    public int soulArgb(){return entityData.get(SOUL_COLOR);}
    public int eyeArgb(){return entityData.get(EYE_COLOR);}
    public java.util.Optional<UUID> visualOwner(){return entityData.get(VISUAL_OWNER);}
    public boolean ownedBy(LivingEntity actor){return actor.getUUID().equals(owner);}
    public float radius(){return entityData.get(RADIUS);}public Vec3 end(){return new Vec3(entityData.get(X),entityData.get(Y),entityData.get(Z));}
    @Override public void tick(){super.tick();if(level() instanceof ServerLevel l){int age=age()+1;entityData.set(AGE,age);Entity o=owner==null?null:l.getEntity(owner);if(age>=lifetime()||!(o instanceof LivingEntity living)||!living.isAlive()||!PowerCombat.isCurrentSession(living,session))discard();}}
    @Override protected void readAdditionalSaveData(CompoundTag tag){owner=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public boolean isPickable(){return false;}
    @Override public AABB getBoundingBoxForCulling(){return super.getBoundingBoxForCulling().expandTowards(end()).inflate(radius()+1);}
}
