package com.huntersandgates.formation;

import java.util.*;
import net.minecraft.world.entity.LivingEntity;

/** Transient per-character exposure/reaction limits shared by every formation. */
public final class FormationCombatBudget {
    private static final Map<LivingEntity,Map<UUID,Long>> HITS=new WeakHashMap<>();
    private static final Map<LivingEntity,Long> REACTIONS=new WeakHashMap<>();
    private FormationCombatBudget(){}
    public static boolean mayHit(LivingEntity actor,UUID victim){
        var entries=HITS.computeIfAbsent(actor,k->new HashMap<>());long now=actor.level().getGameTime();
        entries.entrySet().removeIf(e->now-e.getValue()>100);
        var previous=entries.get(victim);
        return previous==null?entries.size()<64:now-previous>=10;
    }
    public static void hit(LivingEntity actor,UUID victim){HITS.computeIfAbsent(actor,k->new HashMap<>()).put(victim,actor.level().getGameTime());}
    public static boolean mayReact(LivingEntity actor){
        long now=actor.level().getGameTime();var previous=REACTIONS.get(actor);
        return previous==null||now-previous>=5;
    }
    public static boolean react(LivingEntity actor){
        if(!mayReact(actor))return false;long now=actor.level().getGameTime();
        REACTIONS.put(actor,now);return true;
    }
    public static void clear(LivingEntity actor){HITS.remove(actor);REACTIONS.remove(actor);}
}
