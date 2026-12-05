package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import yesman.epicfight.world.damagesource.ExtraDamageInstance;

@Mixin(value = ExtraDamageInstance.ExtraDamage.class, remap = false)
public abstract class EpicPhysicalExtraDefinitionMixin implements NativeEpicPhysicalAccess.ExtraDefinition {
    @Shadow ExtraDamageInstance.ExtraDamageFunction extraDamage;
    @Override public ExtraDamageInstance.ExtraDamageFunction hg$epicPhysicalFunction() { return extraDamage; }
}
