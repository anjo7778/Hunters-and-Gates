package com.huntersandgates.families.fire;

import com.huntersandgates.platform.*;

import com.huntersandgates.integration.NativeHunterAccess;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** Short owned imprints coexist with physical controls; they never become progression or inventory. */
public final class PowerMarks {
    private record Mark(UUID target,String kind,long until,PowerEngine.StepLease lease){}
    private static final Map<LivingEntity,Map<String,Mark>> MARKS=new WeakHashMap<>();
    private PowerMarks(){}
    public static boolean kindle(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,int ticks){
        if(!(actor.level()instanceof ServerLevel level)||lease==null||!lease.valid(actor)||ticks<1||ticks>200
                ||!NativeHunterAccess.isValidTarget(actor,target)||!PowerCombatDistance.allowed(actor,target,16))return false;
        var definition=PowerCatalog.get().abilities().get(lease.abilityId());var spec=lease.step();
        if(definition==null||!definition.family().equals("fire")||!(spec.type()==PowerCatalog.Operator.FIELD_ACTION&&spec.text("mode","").equals("kindle")
                ||spec.type()==PowerCatalog.Operator.FIELD&&spec.text("mode","").equals("primordial")))return false;
        prune(actor);var marks=MARKS.computeIfAbsent(actor,k->new HashMap<>());String key=target.getUUID()+"/fire";
        if(!marks.containsKey(key)&&(marks.size()>=32||MARKS.values().stream().mapToInt(Map::size).sum()>=512))return false;
        marks.put(key,new Mark(target.getUUID(),"fire",level.getGameTime()+ticks,lease));
        FireResearchAccess.markCreated(actor,target,lease);return true;
    }
    public static boolean has(LivingEntity actor,LivingEntity target,String kind){prune(actor);return MARKS.getOrDefault(actor,Map.of()).containsKey(target.getUUID()+"/"+kind);}
    public static boolean consume(LivingEntity actor,LivingEntity target,String kind){
        return consume(actor,target,kind,null,null);
    }
    /** The original removal is authoritative; the additional arguments can only observe a paid field outcome. */
    public static boolean consume(LivingEntity actor,LivingEntity target,String kind,LivingEntity secondary,PowerEngine.StepLease field){
        prune(actor);var marks=MARKS.get(actor);if(marks==null)return false;var mark=marks.remove(target.getUUID()+"/"+kind);if(mark==null)return false;
        if(marks.isEmpty())MARKS.remove(actor);com.huntersandgates.progression.PowerMasteryEvents.control(actor,target,mark.lease().abilityId(),true);
        if(secondary!=null&&field!=null)FireResearchAccess.consumed(actor,target,secondary,mark.lease(),field);return true;
    }
    /** Read-only exact original mark identity; this method neither prunes nor extends a mark. */
    public static boolean matches(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease){
        var mark=MARKS.getOrDefault(actor,Map.of()).get(target.getUUID()+"/fire");
        return mark!=null&&mark.lease()==lease&&mark.target().equals(target.getUUID())&&actor.level()==target.level()
                &&actor.level().getGameTime()<mark.until()&&lease.valid(actor);
    }
    public static void release(LivingEntity actor,PowerEngine.StepLease lease){var marks=MARKS.get(actor);if(marks!=null){marks.values().removeIf(m->m.lease()==lease);if(marks.isEmpty())MARKS.remove(actor);}}
    public static void sweep(){for(var actor:List.copyOf(MARKS.keySet()))prune(actor);}
    public static void clearAll(){MARKS.clear();}
    private static void prune(LivingEntity actor){
        var marks=MARKS.get(actor);if(marks==null)return;
        marks.values().removeIf(m->actor.level().getGameTime()>=m.until()||!m.lease().valid(actor)
                ||!(actor.level()instanceof ServerLevel level)||!(level.getEntity(m.target())instanceof LivingEntity target)||!NativeHunterAccess.isValidTarget(actor,target));
        if(marks.isEmpty())MARKS.remove(actor);
    }
    public static void clear(LivingEntity actor){MARKS.remove(actor);}
    private static final class PowerCombatDistance{
        static boolean allowed(LivingEntity actor,LivingEntity target,double range){return actor.level()==target.level()&&actor.distanceToSqr(target)<=range*range&&com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(actor,target);}
    }
}
