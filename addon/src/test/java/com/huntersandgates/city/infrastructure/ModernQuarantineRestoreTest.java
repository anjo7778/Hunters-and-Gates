package com.huntersandgates.city.infrastructure;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ModernQuarantineRestoreTest {
    private static CompoundTag state(boolean failed){var tag=new CompoundTag();tag.putInt("schema",1);tag.putBoolean("failed",failed);tag.putInt("x",failed?4:0);tag.putInt("z",failed?-3:0);tag.putString("reason",failed?"Original partial construction":"");return tag;}
    @Test void healthySavedBoundaryRemainsValidForItsSameNativeOwner(){
        var tag=state(false);var data=ModernGenerationQuarantine.load(tag,null);
        assertDoesNotThrow(()->{data.requireUsable();});assertEquals(tag,data.save(new CompoundTag(),null));
    }
    @Test void failedOrUnknownSavedBoundaryCannotAuthorizeRestoreAndRetainsOriginalBytes(){
        for(var tag:java.util.List.of(state(true),state(false))){
            if(!tag.getBoolean("failed"))tag.putBoolean("unknown",true);
            var data=ModernGenerationQuarantine.load(tag,null);assertThrows(IllegalStateException.class,data::requireUsable);
            assertEquals(tag,data.save(new CompoundTag(),null));
        }
    }
}
