package com.huntersandgates.society.raid;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Optional;

/** Read only the pinned optional expansion's public boss accessors. No compile-time expansion dependency.
 * The caller must already have verified a current visible hostile; unknown APIs remain neutral. */
public final class NativeBossObservation {
    private static final String BOSS="fr.saruki.slrdungeons.entity.boss.DungeonBossEntity";
    private static final String STATE="fr.saruki.slrdungeons.entity.ai.MobState";
    private static final String CONTROLLER="fr.saruki.slrdungeons.combat.ability.AbilityController";
    private record Reader(Method phase,Method state,Method controller,Method busy) {}
    private static final ClassValue<Optional<Reader>> READERS=new ClassValue<>() {
        @Override protected Optional<Reader> computeValue(Class<?> type){
            try{
                Class<?> base=type;
                while(base!=null&&!base.getName().equals(BOSS))base=base.getSuperclass();
                if(base==null||!Modifier.isPublic(base.getModifiers()))return Optional.empty();
                var phase=base.getMethod("phase");
                var state=base.getMethod("state");
                var controller=base.getMethod("abilityController");
                if(phase.getReturnType()!=int.class||!state.getReturnType().isEnum()
                        ||!state.getReturnType().getName().equals(STATE)
                        ||!controller.getReturnType().getName().equals(CONTROLLER))return Optional.empty();
                var busy=controller.getReturnType().getMethod("isBusy");
                if(busy.getReturnType()!=boolean.class)return Optional.empty();
                for(var method:new Method[]{phase,state,controller,busy})
                    if(Modifier.isStatic(method.getModifiers())||!Modifier.isPublic(method.getDeclaringClass().getModifiers()))return Optional.empty();
                return Optional.of(new Reader(phase,state,controller,busy));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unsupported){return Optional.empty();}
        }
    };
    private NativeBossObservation(){}
    public static ObservedBossActivity observe(Object visibleHostile){
        if(visibleHostile==null)return ObservedBossActivity.UNKNOWN;
        try{
            var reader=READERS.get(visibleHostile.getClass()).orElse(null);
            if(reader==null)return ObservedBossActivity.UNKNOWN;
            int phase=(Integer)reader.phase().invoke(visibleHostile);
            Object state=reader.state().invoke(visibleHostile),controller=reader.controller().invoke(visibleHostile);
            if(phase<0||!(state instanceof Enum<?> value)||controller==null)return ObservedBossActivity.UNKNOWN;
            return new ObservedBossActivity(phase,value.name().equals("PHASE_TRANSITION"),
                    (Boolean)reader.busy().invoke(controller));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unsupported){return ObservedBossActivity.UNKNOWN;}
    }
}
