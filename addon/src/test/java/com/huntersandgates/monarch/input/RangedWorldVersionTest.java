package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedWorldVersion;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedWorldVersionTest {
    private static CompoundTag policy(int schema){var tag=new CompoundTag();tag.putInt("schema",schema);return tag;}
    @Test void originalLegacyAndSharedOnlyPoliciesRemainUnadopted(){
        var tag=policy(1);assertEquals(0,RangedWorldVersion.read(tag));
        tag.putInt("shared_progression_version",1);assertEquals(0,RangedWorldVersion.read(tag));
        tag.putInt(RangedWorldVersion.KEY,0);assertEquals(0,RangedWorldVersion.read(tag));
    }
    @Test void rangedRequiresBothExplicitVersionAndTheQualifiedSharedDependency(){
        var tag=policy(2);assertThrows(IllegalArgumentException.class,()->RangedWorldVersion.read(tag));
        tag.putInt(RangedWorldVersion.KEY,1);assertThrows(IllegalArgumentException.class,()->RangedWorldVersion.read(tag));
        tag.putInt("shared_progression_version",1);assertEquals(1,RangedWorldVersion.read(tag));
    }
    @Test void malformedFutureAndIncompleteRecordsAreNeverInterpretedAsLegacy(){
        for(int schema:new int[]{0,1,2,3})for(int version:new int[]{-1,0,1,2}){
            var tag=policy(schema);tag.putInt(RangedWorldVersion.KEY,version);tag.putInt("shared_progression_version",1);
            var original=tag.copy();
            if(schema==1&&version==0||schema==2&&version==1)continue;
            assertThrows(IllegalArgumentException.class,()->RangedWorldVersion.read(tag));
            assertEquals(original,tag);
        }
        var tag=policy(2);tag.putString(RangedWorldVersion.KEY,"1");tag.putInt("shared_progression_version",1);
        var original=tag.copy();assertThrows(IllegalArgumentException.class,()->RangedWorldVersion.read(tag));assertEquals(original,tag);
    }
}
