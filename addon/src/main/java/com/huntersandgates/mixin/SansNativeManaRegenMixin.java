package com.huntersandgates.mixin;
import com.huntersandgates.families.sans.SansNativePassives;
import com.huntersandgates.families.sans.ranged.RangedNativeRecovery;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import net.solocraft.api.HunterMana;
import net.solocraft.procedures.ManaRegenProcedure;
import org.spongepowered.asm.mixin.Mixin;

/** Preserve original and stage recovery before checking paid Manifestation. */
@Mixin(value=ManaRegenProcedure.class,remap=false)
public abstract class SansNativeManaRegenMixin {
    @WrapMethod(method="execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/entity/Entity;)V")
    private static void hg$sansNativeRegen(Event event,Entity actor,Operation<Void> original){
        double before=actor==null?Double.NaN:HunterMana.current(actor);
        try(var observation=RangedNativeRecovery.begin(actor)){
            original.call(event,actor);
            if(observation!=null)observation.baseFinished();
            SansNativePassives.afterManaRegen(actor,before);
            if(observation!=null){
                observation.stageFinished();
                observation.manifestation(event);
            }
        }
    }
}
