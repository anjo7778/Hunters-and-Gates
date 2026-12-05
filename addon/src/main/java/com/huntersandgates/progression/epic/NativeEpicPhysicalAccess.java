package com.huntersandgates.progression.epic;

import com.huntersandgates.progression.NativeEpicPhysicalMath;
import java.util.Set;
import yesman.epicfight.world.damagesource.ExtraDamageInstance;

/** Read-only views of the exact pinned native fields, implemented by optional mixins. */
public final class NativeEpicPhysicalAccess {
    public interface Calculator {
        NativeEpicPhysicalMath.Calculator hg$epicPhysicalFields();
    }
    public interface Source {
        Set<ExtraDamageInstance> hg$epicPhysicalExtras();
    }
    public interface Extra {
        ExtraDamageInstance.ExtraDamage hg$epicPhysicalDefinition();
    }
    public interface ExtraDefinition {
        ExtraDamageInstance.ExtraDamageFunction hg$epicPhysicalFunction();
    }
    private NativeEpicPhysicalAccess() {}
}
