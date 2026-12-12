package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedPreferences;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.families.sans.ranged.RangedPreferences.*;

class RangedPreferencesTest {
    @Test void manualChoicesRoundTripWithoutActivatingOrAuthorizingAnything(){
        var manual=new RangedPreferences(17,new Gaster(Formation.AMBUSH,Firing.DELAYED,BlasterType.TITAN,3,.25,Targeting.FOCUS,Persistence.STATION),
                new Bones(BonePattern.PRISON,RandomStyle.CHAOTIC,BoneSize.HEAVY,BoneColor.ORANGE,8,.5),
                new Gravity(GravityAction.CRUSH,3,.75,20),Utility.EYE,Authority.GATE,Spending.CONSERVATIVE,123,true);
        var raw=manual.encode();assertEquals(manual,RangedPreferences.decode(raw).orElseThrow());
        assertEquals(raw,manual.encode());assertEquals(18,manual.nextRevision().revision());
        assertFalse(raw.contains("active"));assertFalse(raw.contains("mana"));assertFalse(raw.contains("paid"));
        assertFalse(raw.contains("target_uuid"));assertFalse(raw.contains("soundtrack"));
    }
    @Test void malformedFutureAndUnknownSelectionsAreQuarantinedWithoutOverwritingTheirOriginalTag(){
        for(String defect:new String[]{"future","extra","unknown","wrong_type","nan","toggle"}){
            var raw=RangedPreferences.DEFAULT.encode();
            switch(defect){
                case "future"->raw.putInt("schema",2);
                case "extra"->raw.putString("future_selection","manual");
                case "unknown"->raw.getCompound("gaster").putString("formation","new_future_manual");
                case "wrong_type"->raw.getCompound("gaster").putDouble("quantity",3);
                case "nan"->raw.getCompound("bones").putDouble("output",Double.NaN);
                case "toggle"->raw.putByte("automatic_dodge",(byte)2);
            }
            var original=raw.copy();assertTrue(RangedPreferences.decode(raw).isEmpty(),defect);assertEquals(original,raw,defect);
        }
    }
    @Test void defaultChoicesRequestAutomationAndNeverContainAnActiveDeployment(){
        var defaults=RangedPreferences.DEFAULT;
        assertEquals(Formation.AUTO,defaults.gaster().formation());assertEquals(0,defaults.gaster().quantity());
        assertEquals(Firing.AUTO,defaults.gaster().firing());assertEquals(BlasterType.AUTO,defaults.gaster().type());
        assertEquals(BonePattern.ADAPTIVE,defaults.bones().pattern());assertEquals(GravityAction.WELL,defaults.gravity().action());
        assertEquals(defaults,RangedPreferences.decode(defaults.encode()).orElseThrow());
    }
}
