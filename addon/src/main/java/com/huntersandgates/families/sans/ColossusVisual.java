package com.huntersandgates.families.sans;

import com.huntersandgates.appearance.SansAppearance;
import net.minecraft.nbt.CompoundTag;

/** The same original rig can present a funded companion or a hostile trial body.
 * Neither entity shares the other's resource, AI, custody or reward owner.
 */
public interface ColossusVisual {
    CompoundTag visualFrame();
    SansAppearance appearance();
    default String renderSource(){return ColossusSkillRules.ID;}
}
