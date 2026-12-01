package com.huntersandgates.entity;
import com.huntersandgates.power.PowerCombat;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Short-lived networked geometry. No world edits, items, player skeleton changes or saves. */
public final class PowerEffectEntity extends Entity {
    public static final int ARC=0,WAVE=1,AURA=2,DOME=3;
    public static final int SIGIL=4,BURST=5,VORTEX=6,SLASH=7,FORM=8,PORTAL=9,TETHER=10,SHRINE=11;
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ACTOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FOLLOW=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> MODE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> STYLE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT),AGE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT),LIFE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> X=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),Y=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),Z=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),RADIUS=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT);
    private UUID owner,session;
    private String abilityId;
    public PowerEffectEntity(EntityType<? extends PowerEffectEntity> type,Level level){super(type,level);noPhysics=true;}
    public static PowerEffectEntity spawn(LivingEntity actor,int style,Vec3 from,Vec3 to,float radius,int life){
        return spawn(actor,com.huntersandgates.platform.PowerEngine.currentAbility(),style,from,to,radius,life);
    }
    public static PowerEffectEntity spawn(LivingEntity actor,String abilityId,int style,Vec3 from,Vec3 to,float radius,int life){
        if(!PowerCombat.canUseAbility(actor,abilityId))return null;
        if(!(actor.level() instanceof ServerLevel level)||level.getEntitiesOfClass(PowerEffectEntity.class,actor.getBoundingBox().inflate(128)).size()>=128)return null;
        PowerEffectEntity e=new PowerEffectEntity(PowerEntities.EFFECT.get(),level);e.owner=actor.getUUID();e.abilityId=abilityId;e.session=PowerCombat.castSession(actor);e.setPos(from);
        e.entityData.set(FAMILY,actor instanceof net.minecraft.server.level.ServerPlayer p?com.huntersandgates.power.PowerProfiles.family(p).map(f->f.id()).orElse("sans"):actor instanceof net.solocraft.entity.HunterEntity h?com.huntersandgates.platform.NpcPowerProfiles.family(h).map(f->f.id()).orElse("sans"):"sans");
        e.entityData.set(ACTOR,actor.getId());
        e.entityData.set(SOURCE,com.huntersandgates.platform.PowerEngine.currentAbility());
        e.entityData.set(STYLE,style);e.entityData.set(LIFE,Math.max(1,Math.min(style>=DOME?1200:40,life)));e.entityData.set(RADIUS,Math.min(64,Math.max(.01f,radius)));
        Vec3 d=to.subtract(from);e.entityData.set(X,(float)d.x);e.entityData.set(Y,(float)d.y);e.entityData.set(Z,(float)d.z);if(!level.addFreshEntity(e)){e.discard();return null;}PowerCombat.trackEffect(actor,e);return e;
    }
    public PowerEffectEntity follow(){entityData.set(FOLLOW,true);return this;}
    public PowerEffectEntity mode(String mode){entityData.set(MODE,mode);return this;}
    public String mode(){return entityData.get(MODE);}
    public String sourceAbility(){return entityData.get(SOURCE);}
    public String family(){return entityData.get(FAMILY);}
    public Entity actor(){return level().getEntity(entityData.get(ACTOR));}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(STYLE,0);b.define(AGE,0);b.define(LIFE,8);b.define(X,0f);b.define(Y,0f);b.define(Z,0f);b.define(RADIUS,.1f);b.define(FAMILY,"sans");b.define(ACTOR,0);b.define(FOLLOW,false);b.define(MODE,"");b.define(SOURCE,"");}
    public int style(){return entityData.get(STYLE);}public int age(){return entityData.get(AGE);}public int lifetime(){return entityData.get(LIFE);}
    public float radius(){return entityData.get(RADIUS);}public Vec3 end(){return new Vec3(entityData.get(X),entityData.get(Y),entityData.get(Z));}
    public boolean ownedBy(LivingEntity actor){return actor.getUUID().equals(owner);}
    public String abilityId(){return abilityId;}
    @Override public void tick(){super.tick();if(level() instanceof ServerLevel l){int age=age()+1;entityData.set(AGE,age);Entity o=owner==null?null:l.getEntity(owner);if(age>=lifetime()||!(o instanceof LivingEntity living)||!living.isAlive()||!PowerCombat.canUseAbility(living,abilityId)||!PowerCombat.isCurrentSession(living,session))discard();else if(entityData.get(FOLLOW))setPos(living.position());}}
    @Override protected void readAdditionalSaveData(CompoundTag tag){owner=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public boolean isPickable(){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){
        // The network entity is deliberately tiny, while its art can surround a
        // scaled hunter or cover a whole domain. Vanilla's .1-sized distance
        // heuristic otherwise hides Titan's effects from its own third-person camera.
        double range=Math.min(128,Math.max(32,radius()*4+end().length()));return distance<range*range;
    }
    @Override public AABB getBoundingBoxForCulling(){return super.getBoundingBoxForCulling().expandTowards(end()).inflate(radius()+1);}
}
