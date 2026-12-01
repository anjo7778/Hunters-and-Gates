package com.huntersandgates.platform;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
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
    private static final class Active {
        final String id;final PowerCatalog.Step spec;final long until;final ServerLevel level;final List<LivingEntity> summons;final PowerEffectEntity effect;
        String damageType="";int repeatedHits;
        Active(String id,PowerCatalog.Step spec,long until,ServerLevel level,List<LivingEntity> summons,PowerEffectEntity effect){this.id=id;this.spec=spec;this.until=until;this.level=level;this.summons=summons;this.effect=effect;}
    }
    private PowerRuntime() {}
    public static int activeCount(){return ACTIVE.values().stream().mapToInt(List::size).sum();}
    public static int activeCount(LivingEntity actor){return ACTIVE.getOrDefault(actor,List.of()).size();}
    public static boolean activate(LivingEntity actor,String id,PowerCatalog.Step spec){
        return switch(spec.type()){
            case TRANSFORMATION -> buff(actor,id,spec);
            case DEBUFF -> debuff(actor,spec);
            case AREA_ATTACK -> area(actor,spec,actor.position());
            case SUMMON -> summon(actor,id,spec);
            case BARRIER,DOMAIN,AURA -> timed(actor,id,spec,new ArrayList<>());
            case AUTOMATIC_DEFENSE -> spec.text("mode","").isBlank()?timed(actor,id,spec,new ArrayList<>()):PowerOperations.reactive(actor,id,spec);
            default -> false;
        };
    }
    private static boolean timed(LivingEntity actor,String id,PowerCatalog.Step spec,List<LivingEntity> summons){
        List<Active> states=ACTIVE.computeIfAbsent(actor,key->new ArrayList<>());
        if(states.size()+PowerOperations.activeCount(actor)>=4||activeCount()>=512||states.stream().anyMatch(state->state.id.equals(id)))return false;
        int style=switch(spec.type()){case BARRIER->PowerEffectEntity.DOME;case TRANSFORMATION->PowerEffectEntity.FORM;case DOMAIN->spec.text("mode","").equals("shrine")?PowerEffectEntity.SHRINE:PowerEffectEntity.VORTEX;default->PowerEffectEntity.SIGIL;};
        int duration=Math.max(1,Math.min(1200,spec.integer("duration_ticks",100)));
        var effect=PowerEffectEntity.spawn(actor,style,actor.position(),actor.position().add(0,2,0),(float)spec.number("radius",2),duration);
        if(effect!=null)effect.follow().mode(spec.text("mode",""));
        states.add(new Active(id,spec,actor.level().getGameTime()+duration,(ServerLevel)actor.level(),summons,effect));
        return true;
    }
    public static boolean buff(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(!timed(actor,id,spec,new ArrayList<>()))return false;
        ResourceLocation key=ResourceLocation.fromNamespaceAndPath("huntersgates",id);
        for(var entry:Map.of(Attributes.MOVEMENT_SPEED,spec.number("movement_speed",0),Attributes.ATTACK_DAMAGE,spec.number("attack_damage",0),Attributes.SCALE,spec.type()==PowerCatalog.Operator.TRANSFORMATION?spec.number("scale",spec.number("radius",1))-1:0,Attributes.ARMOR,spec.number("armor",0),Attributes.ATTACK_SPEED,spec.number("attack_speed",0),Attributes.KNOCKBACK_RESISTANCE,spec.number("knockback_resistance",0)).entrySet()){
            var attribute=actor.getAttribute(entry.getKey());if(attribute!=null){attribute.removeModifier(key);if(entry.getValue()!=0)attribute.addTransientModifier(new AttributeModifier(key,entry.getValue(),entry.getKey()==Attributes.ARMOR||entry.getKey()==Attributes.KNOCKBACK_RESISTANCE?AttributeModifier.Operation.ADD_VALUE:AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));}
        }
        if(spec.integer("slow_falling",0)>0)actor.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING,spec.integer("duration_ticks",160)),actor);
        if(spec.integer("resistance",0)>0)actor.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,spec.integer("duration_ticks",160),Math.min(3,spec.integer("resistance",1)-1)),actor);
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
            if(spec.text("mode","").equals("cone")&&target.position().subtract(actor.position()).normalize().dot(PowerTargets.aim(actor))<.2)continue;
            if(spec.number("damage",3)>0&&PowerTargets.hit(actor,target,PowerEngine.damage(actor,spec.number("damage",3)),spec))hits++;
            String mode=spec.text("mode","");
            if(Set.of("root","stasis","pull","suppress","confuse").contains(mode))PowerOperations.applyControl(actor,target,mode,Math.max(25,spec.integer("pulse_ticks",20)+5));
            if(mode.equals("poison")||mode.equals("weakness"))PowerTargets.effects(actor,target,spec);
        }
        PowerEffectEntity.spawn(actor,PowerEffectEntity.BURST,origin.add(0,.7,0),origin.add(PowerTargets.aim(actor)),(float)radius,18);
        return hits>0;
    }
    public static boolean chain(LivingEntity actor,PowerCatalog.Step spec){
        List<LivingEntity> possible=targets(actor,spec.number("range",18));if(possible.isEmpty())return false;
        LivingEntity current=possible.getFirst();Vec3 previous=actor.getEyePosition();Set<UUID> hit=new HashSet<>();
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
        ServerLevel level=(ServerLevel)actor.level();Vec3 aim=PowerTargets.aim(actor).multiply(1,0,1).normalize();if(aim.lengthSqr()<.01)return false;
        Vec3 allowed=PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),actor.getEyePosition().add(aim.scale(range)));
        for(double distance=Math.min(range,actor.getEyePosition().distanceTo(allowed)-.4);distance>=1;distance-=.5){
            Vec3 dest=actor.position().add(aim.scale(distance));BlockPos feet=BlockPos.containing(dest);AABB body=actor.getBoundingBox().move(dest.subtract(actor.position()));
            if(!PowerCombat.isLoadedAndUnobstructed(level,actor,body)||!level.hasChunkAt(feet.below()))continue;
            if(!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)||level.containsAnyLiquid(body))continue;
            Vec3 start=actor.position();
            if(actor instanceof ServerPlayer p)p.connection.teleport(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());else actor.teleportTo(dest.x,dest.y,dest.z);
            PowerEffectEntity.spawn(actor,PowerEffectEntity.PORTAL,start,start.add(0,2,0),1,25);
            PowerEffectEntity.spawn(actor,PowerEffectEntity.PORTAL,dest,dest.add(0,2,0),1,25);
            actor.setDeltaMovement(Vec3.ZERO);actor.fallDistance=0;return true;
        }
        return false;
    }
    private static boolean summon(LivingEntity actor,String id,PowerCatalog.Step spec){
        // A reviewed bounded summon allowlist prevents data packs spawning destructive bosses.
        String type=spec.text("entity","minecraft:wolf");if(!Set.of("minecraft:wolf","minecraft:iron_golem","minecraft:skeleton","minecraft:phantom","minecraft:allay","minecraft:armor_stand").contains(type))return false;
        if(ACTIVE.getOrDefault(actor,List.of()).size()+PowerOperations.activeCount(actor)>=4||activeCount()>=512||ACTIVE.getOrDefault(actor,List.of()).stream().anyMatch(s->s.id.equals(id)))return false;
        ServerLevel level=(ServerLevel)actor.level();List<LivingEntity> created=new ArrayList<>();
        for(int i=0;i<Math.min(4,spec.integer("count",1));i++){
            Vec3 pos=actor.position().add(actor.getLookAngle().multiply(1,0,1).normalize().scale(2)).add(i,0,0);
            if(!PowerCombat.isLoadedAndUnobstructed(level,actor,new AABB(pos.subtract(.7,0,.7),pos.add(.7,2.8,.7))))continue;
            EntityType<?> entityType=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(type));Entity entity=entityType.create(level);
            if(!(entity instanceof LivingEntity living))continue;
            living.setPos(pos);if(living instanceof TamableAnimal pet){pet.setOwnerUUID(actor.getUUID());pet.setTame(true,false);}
            if(living instanceof Mob mob){mob.setNoAi(true);mob.setPersistenceRequired();}
            if(type.equals("minecraft:phantom")||type.equals("minecraft:allay"))living.setNoGravity(true);
            if(living instanceof net.minecraft.world.entity.decoration.ArmorStand puppet)puppet.setShowArms(true);
            living.getPersistentData().putBoolean("huntersgates_temporary_summon",true);
            living.getPersistentData().putString("huntersgates_summon_session",SUMMON_SESSION);
            living.getPersistentData().putString("huntersgates_summoner",actor.getUUID().toString());
            living.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,1200),actor);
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
        for(Active state:states)if(actor.isAlive()&&state.level==actor.level()&&actor.level().getGameTime()<state.until
                &&(state.spec.type()==PowerCatalog.Operator.BARRIER||state.spec.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE)){
            float blocked=(float)Math.min(event.getAmount(),state.spec.number("capacity",8));
            if(state.spec.text("mode","").equals("adaptation")){
                String type=event.getSource().getMsgId();state.repeatedHits=type.equals(state.damageType)?Math.min(5,state.repeatedHits+1):0;state.damageType=type;
                blocked=(float)Math.min(event.getAmount(),blocked+event.getAmount()*Math.min(.6,state.repeatedHits*.1));
            }
            event.setAmount(Math.max(0,event.getAmount()-blocked));
            if(state.spec.text("mode","").equals("mana_absorption")&&event.getSource().getEntity() instanceof LivingEntity enemy&&NativeHunterAccess.isValidTarget(actor,enemy))PowerOperations.restoreMana(actor,blocked*.25);
            if(state.spec.text("mode","").equals("kinetic_guard"))PowerCombat.recordGuard(actor,blocked);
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
                if(!actor.isAlive()||actor.isRemoved()||actor.level()!=state.level||now>=state.until){cleanup(actor,state);return true;}
                int pulse=Math.max(10,state.spec.integer("pulse_ticks",20));
                tickSummons(actor,state);
                if(now%pulse==0){
                    if(state.spec.type()==PowerCatalog.Operator.DOMAIN)area(actor,state.spec,actor.position());
                    if(state.spec.type()==PowerCatalog.Operator.AURA){
                        double heal=state.spec.number("heal",0);
                        for(var ally:PowerTargets.allies(actor,state.spec.number("radius",5))){if(heal>0)ally.heal((float)Math.min(8,heal));if(state.spec.integer("cleanse",0)>0)PowerTargets.cleanse(ally);}
                    }
                    if(state.spec.type()==PowerCatalog.Operator.TRANSFORMATION&&state.spec.number("heal",0)>0)actor.heal((float)Math.min(8,state.spec.number("heal",0)));
                }
                return false;
            });
            if(entry.getValue().isEmpty())iterator.remove();
        }
    }
    private static void tickSummons(LivingEntity actor,Active state){
        for(var pet:state.summons){
            if(!pet.isAlive()||pet.isRemoved())continue;
            pet.clearFire();LivingEntity target=PowerTargets.hostiles(actor,12,8).stream().filter(t->t.distanceToSqr(pet)<100&&PowerCombat.hasLoadedLineOfSight(pet,t)).findFirst().orElse(null);
            boolean healer=state.spec.text("mode","").equals("healer");
            Vec3 goal=target!=null&&!healer?target.position():actor.position().add(1,0,1);
            Vec3 delta=goal.subtract(pet.position());
            if(delta.lengthSqr()>3){Vec3 move=delta.normalize().scale(.18);if(!pet.isNoGravity())move=move.multiply(1,0,1);if(PowerCombat.isLoadedAndUnobstructed(state.level,pet,pet.getBoundingBox().move(move)))pet.move(MoverType.SELF,move);}
            if(pet instanceof Mob mob){mob.setAggressive(target!=null);mob.getLookControl().setLookAt(target!=null?target:actor,30,30);}
            if(actor.level().getGameTime()%20!=0)continue;
            if(healer){actor.heal(1);PowerEffectEntity.spawn(actor,PowerEffectEntity.TETHER,pet.getEyePosition(),actor.getEyePosition(),.08f,15);}
            else if(target!=null){
                boolean ranged=state.spec.text("mode","").equals("ranged");
                if(ranged||pet.distanceToSqr(target)<6){pet.swing(net.minecraft.world.InteractionHand.MAIN_HAND);PowerTargets.hit(actor,target,PowerEngine.damage(actor,state.spec.number("damage",3)),state.spec);PowerEffectEntity.spawn(actor,ranged?PowerEffectEntity.ARC:PowerEffectEntity.SLASH,pet.getEyePosition(),target.getEyePosition(),.1f,12);}
            }
            if(state.spec.text("mode","").equals("puppet"))PowerEffectEntity.spawn(actor,PowerEffectEntity.TETHER,actor.getEyePosition(),pet.getEyePosition(),.04f,25);
        }
    }
    @SubscribeEvent public static void drops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event){if(event.getEntity().getPersistentData().getBoolean("huntersgates_temporary_summon"))event.setCanceled(true);}
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void defeatedSummon(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event){
        if(!event.getEntity().level().isClientSide&&event.getEntity().getPersistentData().getBoolean("huntersgates_temporary_summon")){
            // Defeated constructs disappear before native/addon death rewards.
            // Cancelling only vanilla XP drops would leave custom progression payouts.
            event.setCanceled(true);event.getEntity().discard();
        }
    }
    @SubscribeEvent public static void experience(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event){if(event.getEntity().getPersistentData().getBoolean("huntersgates_temporary_summon"))event.setDroppedExperience(0);}
    public static void clear(LivingEntity actor){var states=ACTIVE.remove(actor);if(states!=null)states.forEach(state->cleanup(actor,state));PowerOperations.clear(actor);}
    private static void cleanup(LivingEntity actor,Active state){
        ResourceLocation id=ResourceLocation.fromNamespaceAndPath("huntersgates",state.id);
        for(var attribute:List.of(Attributes.MOVEMENT_SPEED,Attributes.ATTACK_DAMAGE,Attributes.SCALE,Attributes.ARMOR,Attributes.ATTACK_SPEED,Attributes.KNOCKBACK_RESISTANCE))if(actor.getAttribute(attribute)!=null)actor.getAttribute(attribute).removeModifier(id);
        if(state.effect!=null)state.effect.discard();
        state.summons.forEach(Entity::discard);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.forEach((actor,states)->states.forEach(state->cleanup(actor,state)));ACTIVE.clear();}
}
