package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedPresence;
import com.huntersandgates.immersion.ManaPerceptionPolicy;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedPresenceTest {
    @Test void concealedAndUnknownChoicesNeverPublishASecretSignal(){
        for(boolean combat:new boolean[]{false,true}){
            assertEquals(ManaPerceptionPolicy.Signal.NONE,RangedPresence.signal(RangedPresence.Mode.CONCEALED,combat));
            assertEquals(ManaPerceptionPolicy.Signal.NONE,RangedPresence.signal(null,combat));
        }
    }
    @Test void naturalPresenceRequiresActualCombatWhileOpenPresenceIsDeliberate(){
        assertEquals(ManaPerceptionPolicy.Signal.NONE,RangedPresence.signal(RangedPresence.Mode.NATURAL,false));
        assertEquals(ManaPerceptionPolicy.Signal.INDETERMINATE,RangedPresence.signal(RangedPresence.Mode.NATURAL,true));
        assertEquals(ManaPerceptionPolicy.Signal.STRONG,RangedPresence.signal(RangedPresence.Mode.UNRESTRICTED,false));
    }
}
