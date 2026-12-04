package com.huntersandgates.society.life;

import java.math.BigInteger;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.life.AcademyQualifications.*;

class AcademyQualificationsTest {
    @Test void continuedTeachingUsesExactLevelDifferencesBeyondPrimitivePrecision() {
        var enormous = BigInteger.TEN.pow(300);
        for (var pupil : new BigInteger[]{BigInteger.ONE, BigInteger.valueOf(100),
                BigInteger.valueOf(Long.MAX_VALUE), enormous}) {
            assertFalse(mentorLevelGap(pupil, pupil));
            assertFalse(mentorLevelGap(pupil, pupil.add(BigInteger.valueOf(4))));
            assertTrue(mentorLevelGap(pupil, pupil.add(BigInteger.valueOf(5))));
            assertTrue(mentorLevelGap(pupil, pupil.add(BigInteger.valueOf(6))));
            assertFalse(mentorLevelGap(pupil, pupil.subtract(BigInteger.ONE)));
        }
        assertFalse(mentorLevelGap(null, enormous));
        assertFalse(mentorLevelGap(enormous, null));
        assertFalse(mentorLevelGap(BigInteger.ZERO, BigInteger.TEN));
        assertFalse(mentorLevelGap(BigInteger.ONE.negate(), BigInteger.TEN));
    }

    @Test void continuedStudyNeverRewritesOrPromotesAFinishedCredential() {
        UUID mentor = new UUID(1, 2);
        var advanced = new Credential(Tier.ADVANCED, 40, mentor, 0, 40, 40, 12, 6);
        assertNull(next(advanced));
        assertFalse(acceptsLessons(advanced, false));
        assertTrue(acceptsLessons(advanced, true));
        assertTrue(acceptsLessons(null, false));
        assertSame(advanced, assess(advanced, 41, mentor, 0, 41, 41, 12, 6));
        assertSame(advanced, assess(advanced, Long.MAX_VALUE, mentor, 0,
                Integer.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE));
    }

    @Test void exhaustiveQualificationRequirementsAndReplay() {
        UUID mentor = new UUID(1, 2);
        for (int lessons = 0; lessons <= 50; lessons++)
            for (int raids = 0; raids <= 20; raids++)
                for (int wins = 0; wins <= raids; wins++) {
                    var a = assess(null, 1, mentor, 0, lessons, lessons, raids, wins);
                    assertEquals(lessons >= 8, a != null);
                    if (a == null) continue;
                    assertEquals(Tier.FOUNDATIONS, a.tier());
                    assertSame(a, assess(a, 1, mentor, 0, lessons + 1, lessons + 1, raids, wins));
                    var b = assess(a, 2, mentor, 0, lessons + 1, lessons + 1, raids, wins);
                    assertEquals(lessons + 1 >= 20 && raids >= 5 && wins >= 2, b.tier() == Tier.FIELD_READY);
                    if (b.tier() == Tier.FIELD_READY) {
                        var c = assess(b, 3, mentor, 0, lessons + 2, lessons + 2, raids, wins);
                        assertEquals(lessons + 2 >= 40 && raids >= 12 && wins >= 6, c.tier() == Tier.ADVANCED);
                    }
                }
        assertThrows(IllegalArgumentException.class, () -> assess(null, 1, mentor, 0, 8, 7, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Credential(Tier.ADVANCED, 1, mentor, 0, 8, 8, 0, 0));
    }
}
