package com.huntersandgates.platform;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.solocraft.util.MageCombatHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Shared world operations with bounded lifetimes, native damage/target rules and explicit cleanup. */
public final class PowerRuntime {
    private static final Map<LivingEntity,List<Active>> ACTIVE=new WeakHashMap<>();
    private static final ThreadLocal<Boolean> REFLECTING=ThreadLocal.withInitial(()->false);
    private static final String SUMMON_SESSION=UUID.randomUUID().toString();
    private record Active(String id,PowerCatalog.Step spec,long until,ServerLevel level,List<LivingEntity> summons,String npcFamily) {}
    private PowerRuntime() {}
    public static int activeCount(){return ACTIVE.values().stream().mapToInt(List::size).sum();}
    public static int activeCount(LivingEntity actor){return ACTIVE.getOrDefault(actor,List.of()).size();}
    public static boolean activate(LivingEntity actor,String id,PowerCatalog.Step spec){
        return switch(spec.type()){
            case TRANSFORMATION -> buff(actor,id,spec);
            case DEBUFF -> debuff(actor,spec);
            case AREA_ATTACK -> area(actor,spec,actor.position());
            case SUMMON -> summon(actor,id,spec);
            case BARRIER,AUTOMATIC_DEFENSE,DOMAIN,AURA -> timed(actor,id,spec,new ArrayList<>());
            default -> false;
        };
    }
    private static boolean timed(LivingEntity actor,String id,PowerCatalog.Step spec,List<LivingEntity> summons){
        String npcFamily=null;
        if(actor instanceof net.solocraft.entity.HunterEntity hunter){
            var family=NpcPowerProfiles.family(hunter).orElse(null);
            if(!PowerCombat.eligible(hunter,family))return false;
            npcFamily=family.id();
            // A family change can clear the previous session and its timed state.
            // Do that before inserting this effect, not from its visual spawn below.
            PowerCombat.castSession(hunter);
        }
        List<Active> states=ACTIVE.computeIfAbsent(actor,key->new ArrayList<>());
        if(states.size()>=4||activeCount()>=512||states.stream().anyMatch(state->state.id.equals(id)))return false;
        states.add(new Active(id,spec,actor.level().getGameTime()+Math.max(1,Math.min(1200,spec.integer("duration_ticks",100))),(ServerLevel)actor.level(),summons,npcFamily));
        PowerEffectEntity.spawn(actor,spec.type()==PowerCatalog.Operator.BARRIER?PowerEffectEntity.DOME:PowerEffectEntity.AURA,
                actor.position().add(0,.9,0),actor.position().add(0,2,0),(float)spec.number("radius",2),12);
        return true;
    }
    public static boolean buff(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(!timed(actor,id,spec,new ArrayList<>()))return false;
        ResourceLocation key=ResourceLocation.fromNamespaceAndPath("huntersgates",id);
        for(var entry:Map.of(Attributes.MOVEMENT_SPEED,spec.number("movement_speed",0),Attributes.ATTACK_DAMAGE,spec.number("attack_damage",0),Attributes.SCALE,spec.type()==PowerCatalog.Operator.TRANSFORMATION?spec.number("radius",1)-1:0).entrySet()){
            var attribute=actor.getAttribute(entry.getKey());if(attribute!=null){attribute.removeModifier(key);if(entry.getValue()!=0)attribute.addTransientModifier(new AttributeModifier(key,entry.getValue(),AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));}
        }
        return true;
    }
    private static boolean debuff(LivingEntity actor,PowerCatalog.Step spec){
        var targets=targets(actor,spec.number("range",12));if(targets.isEmpty())return false;
        var key=ResourceLocation.tryParse(spec.text("effect","minecraft:slowness"));if(key==null)return false;
        var effect=BuiltInRegistries.MOB_EFFECT.getHolder(key);if(effect.isEmpty())return false;
        targets.getFirst().addEffect(new MobEffectInstance(effect.get(),Math.min(1200,spec.integer("duration_ticks",100)),Math.min(4,spec.integer("amplifier",0))),actor);return true;
    }
    public static boolean area(LivingEntity actor,PowerCatalog.Step spec,Vec3 origin){
        int hits=0;double radius=spec.number("radius",5);
        for(var target:targets(actor,radius).stream().limit(spec.integer("target_limit",8)).toList()){
            if(target.position().distanceToSqr(origin)>radius*radius)continue;
            if(NativeHunterAccess.hurt(actor,target,PowerEngine.damage(actor,spec.number("damage",3))))hits++;
        }
        PowerEffectEntity.spawn(actor,PowerEffectEntity.WAVE,origin.add(0,.7,0),origin.add(actor.getLookAngle()),(float)radius,12);
        return hits>0;
    }
    public static boolean chain(LivingEntity actor,PowerCatalog.Step spec){
        List<LivingEntity> possible=targets(actor,spec.number("range",18));if(possible.isEmpty())return false;
        LivingEntity current=possible.getFirst();Vec3 previous=actor.getEyePosition();Set<UUID> hit=new HashSet<>();
        if(actor instanceof net.solocraft.entity.HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)){
            current=hunter.getTarget();
            if(current==null||!possible.contains(current))return false;
        }
        for(int i=0;i<spec.integer("jumps",3)&&current!=null;i++){
            hit.add(current.getUUID());PowerEffectEntity.spawn(actor,PowerEffectEntity.ARC,previous,current.getEyePosition(),.08f,8);
            NativeHunterAccess.hurt(actor,current,(float)(PowerEngine.damage(actor,spec.number("damage",5))*Math.max(0,1-i*spec.number("falloff",.2))));
            LivingEntity origin=current;previous=current.getEyePosition();
            current=possible.stream().filter(t->!hit.contains(t.getUUID())&&t.distanceTo(origin)<=spec.number("jump_range",4)&&PowerCombat.hasLoadedLineOfSight(origin,t)).findFirst().orElse(null);
        }
        return true;
    }
    private static List<LivingEntity> targets(LivingEntity actor,double range){
        return actor.level().getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(range),
                t->NativeHunterAccess.isValidTarget(actor,t)&&PowerCombat.hasLoadedLineOfSight(actor,t))
                .stream().sorted(Comparator.comparingDouble(actor::distanceToSqr)).toList();
    }
    public static boolean teleport(LivingEntity actor,double range){
        if(actor instanceof ServerPlayer p&&range==6)return PowerCombat.shortcut(p);
        ServerLevel level=(ServerLevel)actor.level();
        Vec3 direction=actor instanceof net.solocraft.entity.HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)
                ?PowerCombat.aim(actor):actor.getLookAngle();
        Vec3 aim=direction.multiply(1,0,1).normalize();if(aim.lengthSqr()<.01)return false;
        Vec3 allowed=PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),actor.getEyePosition().add(aim.scale(range)));
        for(double distance=Math.min(range,actor.getEyePosition().distanceTo(allowed)-.4);distance>=1;distance-=.5){
            Vec3 dest=actor.position().add(aim.scale(distance));BlockPos feet=BlockPos.containing(dest);AABB body=actor.getBoundingBox().move(dest.subtract(actor.position()));
            if(!PowerCombat.isLoadedAndUnobstructed(level,actor,body)||!level.hasChunkAt(feet.below()))continue;
            if(!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)||level.containsAnyLiquid(body))continue;
            if(actor instanceof ServerPlayer p)p.connection.teleport(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());else actor.teleportTo(dest.x,dest.y,dest.z);
            actor.setDeltaMovement(Vec3.ZERO);actor.fallDistance=0;return true;
        }
        return false;
    }
    private static boolean summon(LivingEntity actor,String id,PowerCatalog.Step spec){
        // A reviewed bounded summon allowlist prevents data packs spawning destructive bosses.
        String type=spec.text("entity","minecraft:wolf");if(!Set.of("minecraft:wolf","minecraft:iron_golem").contains(type))return false;
        if(ACTIVE.getOrDefault(actor,List.of()).size()>=4||activeCount()>=512||ACTIVE.getOrDefault(actor,List.of()).stream().anyMatch(s->s.id.equals(id)))return false;
        ServerLevel level=(ServerLevel)actor.level();List<LivingEntity> created=new ArrayList<>();
        for(int i=0;i<Math.min(4,spec.integer("count",1));i++){
            Vec3 pos=actor.position().add(actor.getLookAngle().multiply(1,0,1).normalize().scale(2)).add(i,0,0);
            if(!PowerCombat.isLoadedAndUnobstructed(level,actor,new AABB(pos.subtract(.7,0,.7),pos.add(.7,2.8,.7))))continue;
            EntityType<?> entityType=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(type));Entity entity=entityType.create(level);
            if(!(entity instanceof LivingEntity living))continue;
            living.setPos(pos);if(living instanceof TamableAnimal pet)pet.setOwnerUUID(actor.getUUID());
            living.getPersistentData().putBoolean("huntersgates_temporary_summon",true);
            living.getPersistentData().putString("huntersgates_summon_session",SUMMON_SESSION);
            if(level.addFreshEntity(living))created.add(living);
        }
        if(created.isEmpty())return false;
        if(timed(actor,id,spec,created))return true;
        created.forEach(Entity::discard);return false;
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        // Vanilla mobs may be saved before server shutdown. They must never become permanent pets.
        if(!event.getLevel().isClientSide&&event.getEntity().getPersistentData().getBoolean("huntersgates_temporary_summon")
                &&(event.loadedFromDisk()||!SUMMON_SESSION.equals(event.getEntity().getPersistentData().getString("huntersgates_summon_session")))){
            event.setCanceled(true);event.getEntity().discard();
        }
    }
    @SubscribeEvent public static void damage(LivingIncomingDamageEvent event){
        if(REFLECTING.get())return;
        var actor=event.getEntity();var states=ACTIVE.get(actor);if(states==null)return;
        for(Active state:states)if(valid(actor,state,actor.level().getGameTime())
                &&(state.spec.type()==PowerCatalog.Operator.BARRIER||state.spec.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE)){
            float blocked=(float)Math.min(event.getAmount(),state.spec.number("capacity",8));
            event.setAmount(Math.max(0,event.getAmount()-blocked));
            if(event.getSource().getEntity() instanceof LivingEntity attacker&&state.spec.number("reflection",0)>0){
                try{REFLECTING.set(true);NativeHunterAccess.hurt(actor,attacker,(float)(blocked*Math.min(1,state.spec.number("reflection",0))));}finally{REFLECTING.set(false);}
            }
            break;
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var iterator=ACTIVE.entrySet().iterator();
        while(iterator.hasNext()){
            var entry=iterator.next();LivingEntity actor=entry.getKey();long now=actor.level().getGameTime();
            entry.getValue().removeIf(state->{
                if(!valid(actor,state,now)){cleanup(actor,state);return true;}
                int pulse=Math.max(10,state.spec.integer("pulse_ticks",20));
                if(now%pulse==0){
                    if(state.spec.type()==PowerCatalog.Operator.DOMAIN)area(actor,state.spec,actor.position());
                    if(state.spec.type()==PowerCatalog.Operator.AURA){
                        double heal=state.spec.number("heal",0);if(heal>0)actor.heal((float)Math.min(8,heal));
                        PowerEffectEntity.spawn(actor,PowerEffectEntity.AURA,actor.position().add(0,1,0),actor.getEyePosition(),(float)state.spec.number("radius",1),12);
                    }
                }
                return false;
            });
            if(entry.getValue().isEmpty())iterator.remove();
        }
    }
    public static void clear(LivingEntity actor){var states=ACTIVE.remove(actor);if(states!=null)states.forEach(state->cleanup(actor,state));}
    private static boolean valid(LivingEntity actor,Active state,long now){
        return actor.isAlive()&&!actor.isRemoved()&&actor.level()==state.level&&now<state.until
                &&(!(actor instanceof net.solocraft.entity.HunterEntity)
                    ||PowerCombat.eligible(actor,PowerFamily.fromId(state.npcFamily).orElse(null)));
    }
    private static void cleanup(LivingEntity actor,Active state){
        ResourceLocation id=ResourceLocation.fromNamespaceAndPath("huntersgates",state.id);
        for(var attribute:List.of(Attributes.MOVEMENT_SPEED,Attributes.ATTACK_DAMAGE,Attributes.SCALE))if(actor.getAttribute(attribute)!=null)actor.getAttribute(attribute).removeModifier(id);
        state.summons.forEach(Entity::discard);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.forEach((actor,states)->states.forEach(state->cleanup(actor,state)));ACTIVE.clear();}
}
