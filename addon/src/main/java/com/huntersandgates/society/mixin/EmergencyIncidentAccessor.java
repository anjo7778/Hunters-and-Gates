package com.huntersandgates.society.mixin;

import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateBreakResponseManager",remap=false)
public interface EmergencyIncidentAccessor {
    @Accessor("INCIDENTS") static Map<UUID,?> hg$rescueIncidents() {
        throw new AssertionError("Native incident map unavailable");
    }
}
