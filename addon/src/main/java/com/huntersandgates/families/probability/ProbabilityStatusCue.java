package com.huntersandgates.families.probability;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Presentation observer for one native debuff. Owns no effect, damage, cleanup, resources or progression. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class ProbabilityStatusCue {
    private static final String SOURCE="probability_unlucky_opening";
    private ProbabilityStatusCue() {}
    @SubscribeEvent public static void added(MobEffectEvent.Added event) {
        if(!(event.getEntity().level() instanceof ServerLevel level) || !(event.getEffectSource() instanceof LivingEntity actor)
                || !SOURCE.equals(PowerEngine.currentAbility(actor)) || !event.getEffectInstance().getEffect().equals(MobEffects.WEAKNESS)
                || event.getOldEffectInstance()!=null) return;
        var ability=PowerCatalog.get().abilities().get(SOURCE); if(ability==null) return;
        var step=ability.steps().stream().filter(value -> value.type()==PowerCatalog.Operator.DEBUFF
                && value.text("effect","").equals("minecraft:weakness")).findFirst().orElse(null);
        if(step==null || PowerTargets.aimed(actor,step.number("range",12))!=event.getEntity()) return;
        var lease=PowerEngine.lease(actor,SOURCE,step); if(lease==null) return;
        var target=event.getEntity(); var applied=event.getEffectInstance();
        // Added notifications can precede the final vanilla admission. Defer observation;
        // a native veto or cleanup must not receive a successful-status visual.
        level.getServer().tell(new TickTask(level.getServer().getTickCount()+1,()-> {
            if(!lease.valid(actor) || PowerOperations.suppressed(actor) || target.isRemoved() || target.level()!=level
                    || target.getEffect(MobEffects.WEAKNESS)!=applied || !PowerCombat.hasLoadedLineOfSight(actor,target)) return;
            PowerEffectEntity.spawn(actor,SOURCE,PowerEffectEntity.TETHER,actor.getEyePosition(),target.getEyePosition(),.12f,24);
        }));
    }
}
