package com.huntersandgates.society.mixin;

import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Read the donor's actual adjusted cost; never copy its rank/injury formula. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.combat.HunterCombatAIManager",remap=false)
public interface NativeCombatCostInvoker {
    @Invoker("finalFatigueCost")
    static int hg$cost(SocietyHunterProfile profile,HunterSkillLibrary.Skill skill){throw new AssertionError();}
}
