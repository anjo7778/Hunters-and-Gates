package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerEngine;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Bounded source arbitration. Only canonical ability teleports enter this boundary; admin travel never does. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansSpatialFields {
    private static final Set<SansSpatialFieldController> FIELDS=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<LivingEntity,Double> SLOWED=new WeakHashMap<>();
    private static final ResourceLocation SLOW=ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_spatial_field_slow");
    private SansSpatialFields(){}
    static boolean add(SansSpatialFieldController field){if(FIELDS.size()>=128)return false;return FIELDS.add(field);}
    static void remove(SansSpatialFieldController field){if(FIELDS.remove(field)&&field.getServer()!=null)refresh(field.getServer());}
    public static boolean blocksTeleport(LivingEntity instigator,LivingEntity traveller,Vec3 destination,PowerEngine.StepLease source){
        if(instigator==null||traveller==null||destination==null||source==null||!source.planningValid(instigator)
                ||!Double.isFinite(destination.lengthSqr())||instigator.level().isClientSide)return false;
        for(var field:List.copyOf(FIELDS))if(field.blocksTeleport(instigator,traveller,destination))return true;
        return com.huntersandgates.platform.PowerRuntime.authorityBlocksTeleport(instigator,traveller,destination,source);
    }
    /** Cross-world arrival cannot infer allegiance from an entity in another level. Respect the live bounded field. */
    public static boolean interdictedDestination(net.minecraft.server.level.ServerLevel destination,Vec3 at){
        if(destination==null||at==null||!destination.getServer().isSameThread()||!Double.isFinite(at.lengthSqr()))return true;
        return FIELDS.stream().anyMatch(field->field.level()==destination&&field.active()&&field.contains(at)&&field.visible(at))
                ||com.huntersandgates.platform.PowerRuntime.authorityInterdictedArrival(destination,at);
    }
    private static void refresh(MinecraftServer server){
        Map<LivingEntity,Double> strongest=new IdentityHashMap<>();
        FIELDS.removeIf(field->field.isRemoved());
        for(var field:List.copyOf(FIELDS))if(field.getServer()==server&&field.active()&&field.mode().slow>0){
            var targets=field.level().getEntitiesOfClass(LivingEntity.class,field.getBoundingBox().inflate(field.mode().radius),field::slows)
                    .stream().sorted(Comparator.comparingDouble(field::distanceToSqr)).limit(32).toList();
            for(var target:targets)if(strongest.size()<256||strongest.containsKey(target))strongest.merge(target,field.mode().slow,Math::max);
        }
        var all=Collections.newSetFromMap(new IdentityHashMap<LivingEntity,Boolean>());all.addAll(SLOWED.keySet());all.addAll(strongest.keySet());
        for(var target:all)if(target.getServer()==server){
            var attribute=target.getAttribute(Attributes.MOVEMENT_SPEED);if(attribute==null){SLOWED.remove(target);continue;}
            attribute.removeModifier(SLOW);
            double requested=strongest.getOrDefault(target,0.0);
            if(requested<=0||target.isRemoved()||!target.isAlive()){SLOWED.remove(target);continue;}
            var modifiers=attribute.getModifiers().stream().map(m->new SansSlowRules.Modifier(m.amount(),switch(m.operation()){
                case ADD_VALUE->SansSlowRules.Operation.ADD;case ADD_MULTIPLIED_BASE->SansSlowRules.Operation.BASE;case ADD_MULTIPLIED_TOTAL->SansSlowRules.Operation.TOTAL;
            })).toList();
            double baseline=SansSlowRules.positiveBaseline(attribute.getBaseValue(),modifiers);
            double amount=SansSlowRules.additionalMultiplier(attribute.getValue(),baseline,requested);
            if(amount<-.0000001)attribute.addTransientModifier(new AttributeModifier(SLOW,amount,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            SLOWED.put(target,requested);
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){if(event.getServer().getTickCount()%10==0)refresh(event.getServer());}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var target:List.copyOf(SLOWED.keySet())){var attribute=target.getAttribute(Attributes.MOVEMENT_SPEED);if(attribute!=null)attribute.removeModifier(SLOW);}
        SLOWED.clear();FIELDS.clear();
    }
}
