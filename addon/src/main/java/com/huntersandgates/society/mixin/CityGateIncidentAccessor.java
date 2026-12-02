package com.huntersandgates.society.mixin;

import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateBreakResponseManager$Incident",remap=false)
public interface CityGateIncidentAccessor {
    @Accessor("id") UUID hg$cityIncidentId();
}
