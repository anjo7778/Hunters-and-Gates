package com.huntersandgates.families.sans;

import static org.junit.jupiter.api.Assertions.*;

import com.huntersandgates.families.sans.SansBlasterProfiles.Profile;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SansBlasterProfilesTest {
    @Test void repeatedArmageddonProfilesResolveCurrentEligibilityAndRangeOnce() {
        int[] calls={0,0};
        assertTrue(SansBlasterProfiles.Quote.profilesEligible(
                Collections.nCopies(48,Profile.STANDARD),Collections.nCopies(48,512.0),true,
                profile->{calls[0]++;return true;},profile->{calls[1]++;return 512;}));
        assertArrayEquals(new int[]{1,1},calls,
                "One 48-node validation must read current eligibility and range only once for Standard");
    }

    @Test void mixedCompositionResolvesEachDistinctProfileOnce() {
        var profiles=IntStream.range(0,48).mapToObj(i->Profile.values()[i%4]).toList();
        var ranges=profiles.stream().map(SansBlasterProfilesTest::godRange).toList();
        var eligibilityCalls=new EnumMap<Profile,Integer>(Profile.class);
        var rangeCalls=new EnumMap<Profile,Integer>(Profile.class);
        assertTrue(SansBlasterProfiles.Quote.profilesEligible(profiles,ranges,true,
                profile->{eligibilityCalls.merge(profile,1,Integer::sum);return true;},
                profile->{rangeCalls.merge(profile,1,Integer::sum);return godRange(profile);}));
        for(var profile:Profile.values()){
            assertEquals(1,eligibilityCalls.get(profile),profile+" eligibility is checked once");
            assertEquals(1,rangeCalls.get(profile),profile+" range is checked once");
        }
    }

    @Test void laterRepeatedNodeCannotBorrowTheFirstNodesSmallerCapturedRange() {
        int[] calls={0,0};
        assertFalse(SansBlasterProfiles.Quote.profilesEligible(
                List.of(Profile.STANDARD,Profile.TITAN,Profile.STANDARD),List.of(128.0,512.0,512.0),true,
                profile->{calls[0]++;return true;},profile->{calls[1]++;return profile==Profile.TITAN?512:256;}),
                "The final Standard node must reject its captured 512 range even though the earlier Standard needs only 128");
        assertArrayEquals(new int[]{2,2},calls,
                "All captured node ranges are checked without repeating either distinct profile query");
    }

    @Test void eachInvocationRechecksRevocationAndChangedCurrentRange() {
        var profiles=List.of(Profile.STANDARD,Profile.TITAN,Profile.STANDARD,Profile.TITAN);
        var captured=List.of(256.0,512.0,256.0,512.0);
        var available=EnumSet.of(Profile.STANDARD,Profile.TITAN);
        var current=new EnumMap<Profile,Double>(Profile.class);
        current.put(Profile.STANDARD,512.0);current.put(Profile.TITAN,1024.0);
        Predicate<Profile> eligibility=available::contains;
        ToDoubleFunction<Profile> range=profile->current.get(profile);

        assertTrue(SansBlasterProfiles.Quote.profilesEligible(profiles,captured,true,eligibility,range));
        available.remove(Profile.TITAN);
        assertFalse(SansBlasterProfiles.Quote.profilesEligible(profiles,captured,true,eligibility,range),
                "An earlier successful validation cannot retain revoked Titan eligibility");
        available.add(Profile.TITAN);
        assertTrue(SansBlasterProfiles.Quote.profilesEligible(profiles,captured,true,eligibility,range),
                "A prior denial also cannot be cached into later validations");
        current.put(Profile.STANDARD,128.0);
        assertFalse(SansBlasterProfiles.Quote.profilesEligible(profiles,captured,true,eligibility,range),
                "Lower current range invalidates the same captured composition immediately");
        current.put(Profile.STANDARD,256.0);current.put(Profile.TITAN,512.0);
        assertTrue(SansBlasterProfiles.Quote.profilesEligible(profiles,captured,true,eligibility,range),
                "Fresh restored ranges admit the unchanged quote without refreshing its captured nodes");
    }

    @Test void exactExistingRangeToleranceAppliesToEveryRepeatedNode() {
        var profiles=List.of(Profile.STANDARD,Profile.STANDARD);
        assertTrue(SansBlasterProfiles.Quote.profilesEligible(profiles,List.of(100.0,100.0+1e-6),true,
                profile->true,profile->100));
        assertFalse(SansBlasterProfiles.Quote.profilesEligible(profiles,List.of(100.0,100.0+2e-6),true,
                profile->true,profile->100));
    }

    @Test void localProfilesStillCheckEligibilityWithoutQueryingExtendedRange() {
        var profiles=List.of(Profile.STANDARD,Profile.TITAN,Profile.TITAN,Profile.STANDARD);
        var ranges=Collections.nCopies(4,24.0);
        var available=EnumSet.of(Profile.STANDARD,Profile.TITAN);
        var calls=new EnumMap<Profile,Integer>(Profile.class);
        Predicate<Profile> eligibility=profile->{calls.merge(profile,1,Integer::sum);return available.contains(profile);};
        ToDoubleFunction<Profile> range=profile->{throw new AssertionError("Local quotes never request an extended range");};
        assertTrue(SansBlasterProfiles.Quote.profilesEligible(profiles,ranges,false,eligibility,range));
        assertEquals(1,calls.get(Profile.STANDARD));assertEquals(1,calls.get(Profile.TITAN));
        available.remove(Profile.TITAN);
        assertFalse(SansBlasterProfiles.Quote.profilesEligible(profiles,ranges,false,eligibility,range));
    }

    private static double godRange(Profile profile) {
        return switch(profile){case STANDARD->512;case PHANTOM->256;case TITAN->1024;case JUDGMENT->768;};
    }
}
