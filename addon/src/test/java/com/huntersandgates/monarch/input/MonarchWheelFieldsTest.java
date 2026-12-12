package com.huntersandgates.monarch.input;

import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.families.sans.ranged.*;
import org.junit.jupiter.api.Test;

final class MonarchWheelFieldsTest {
    @Test void manualQuantityCannotNarrowAnOverflowOrMintARevision(){
        var before=manual();var original=before.encode();
        assertThrows(IllegalArgumentException.class,()->RangedManualFields.BLASTER_QUANTITY.apply(before,Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class,()->RangedManualFields.BONE_QUANTITY.apply(before,385));
        assertThrows(IllegalArgumentException.class,()->RangedManualFields.fromWire(63));assertEquals(original,before.encode());
    }
    @Test void fractionalOutputRejectsRoundingAndNonfiniteInput(){
        assertEquals(370,RangedManualFields.BLASTER_OUTPUT.parse("0.37"));
        for(String bad:new String[]{"NaN","Infinity","-0.1","1.001","0.0001","99999999999999999999999999999999999"})
            assertThrows(IllegalArgumentException.class,()->RangedManualFields.BLASTER_OUTPUT.parse(bad));
    }
    @Test void manualEditKeepsOriginalOtherSectionsAndNativeExpectedRevision(){
        var before=manual();var after=RangedManualFields.BONE_COLOR.apply(before,RangedPreferences.BoneColor.BLUE.ordinal());
        assertEquals(before.revision(),after.revision());assertEquals(before.gaster(),after.gaster());assertEquals(before.gravity(),after.gravity());
        assertEquals(before.bones().quantity(),after.bones().quantity());assertEquals(before.bones().outputFraction(),after.bones().outputFraction());
        assertEquals(before.reserveMana(),after.reserveMana());assertEquals(before.spending(),after.spending());assertEquals(before.automaticDodge(),after.automaticDodge());
        assertEquals(before,RangedManualFields.BONE_COLOR.apply(after,before.bones().color().ordinal()));
    }
    @Test void originalManualFractionIsNotSilentlyQuantizedByAnUnrelatedEdit(){
        var before=manual();var changed=RangedManualFields.RESERVE.apply(before,1024);
        assertEquals(.37,changed.gaster().outputFraction());assertEquals(.2,changed.bones().outputFraction());assertEquals(.4,changed.gravity().intensity());
        assertEquals(before.revision(),changed.revision());assertEquals(1024,changed.reserveMana());
    }
    private RangedPreferences manual(){
        return new RangedPreferences(17,new RangedPreferences.Gaster(RangedPreferences.Formation.CROSSFIRE,RangedPreferences.Firing.DELAYED,
                RangedPreferences.BlasterType.TITAN,5,.37,RangedPreferences.Targeting.MANUAL,RangedPreferences.Persistence.STATION),
                new RangedPreferences.Bones(RangedPreferences.BonePattern.ORBIT,RangedPreferences.RandomStyle.CHAOTIC,RangedPreferences.BoneSize.HEAVY,RangedPreferences.BoneColor.ORANGE,3,.2),
                new RangedPreferences.Gravity(RangedPreferences.GravityAction.GRIP,2,.4,45),RangedPreferences.Utility.RESISTANCE,
                RangedPreferences.Authority.FINAL_VERDICT,RangedPreferences.Spending.CONSERVATIVE,512,false);
    }
    @Test void firingReleasePreservesEveryUnrelatedManualSettingAndExpectedRevision(){
        var before=manual();var after=RangedWheelFields.FIRING.apply(before,RangedPreferences.Firing.CHARGED.ordinal());
        assertEquals(17,after.revision());assertEquals(RangedPreferences.Firing.CHARGED,after.gaster().firing());
        assertEquals(before,new RangedPreferences(after.revision(),new RangedPreferences.Gaster(after.gaster().formation(),before.gaster().firing(),after.gaster().type(),after.gaster().quantity(),
                after.gaster().outputFraction(),after.gaster().targeting(),after.gaster().persistence()),after.bones(),after.gravity(),after.utility(),after.authority(),after.spending(),after.reserveMana(),after.automaticDodge()));
    }
    @Test void hugeWireValueIsRejectedBeforeIntegerNarrowingAndCannotResetManualChoices(){
        var before=manual();var original=before.encode();
        for(var field:RangedWheelFields.values()){
            assertThrows(IllegalArgumentException.class,()->field.apply(before,9_007_199_254_740_991L));
            assertThrows(IllegalArgumentException.class,()->field.apply(before,-1));
        }
        assertEquals(original,before.encode());
    }
    @Test void authoritySelectionPreservesOtherSettingsWithoutAdvancingRevision(){
        var before=manual();var after=RangedWheelFields.AUTHORITY.apply(before,RangedPreferences.Authority.MANIFESTATION.ordinal());
        assertEquals(before.revision(),after.revision());assertEquals(before.gaster(),after.gaster());assertEquals(before.bones(),after.bones());
        assertEquals(before.gravity(),after.gravity());assertEquals(before.spending(),after.spending());
        assertEquals(RangedPreferences.Authority.MANIFESTATION,after.authority());
    }
    @Test void primaryActionCannotBeInterpretedAsASettingsWheel(){
        assertThrows(IllegalArgumentException.class,()->RangedWheelFields.forAction(MonarchInputArbiter.Action.PRIMARY_CAST));
    }
}
