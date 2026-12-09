package com.huntersandgates.society.mixin;

import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Ask the original movement owner whether it supplies ordinary uncharged melee.
 * This neither starts an attack nor grants fatigue, reach or a successful hit. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.combat.HunterCombatMovementManager",remap=false)
public interface NativeMovementAttackInvoker {
    @Invoker("isMelee")
    static boolean hg$hasBasicMelee(SocietyHunterProfile profile){throw new AssertionError();}
}
