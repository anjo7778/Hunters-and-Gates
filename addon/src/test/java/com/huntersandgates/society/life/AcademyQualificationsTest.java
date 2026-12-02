package com.huntersandgates.society.life;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.life.AcademyQualifications.*;

class AcademyQualificationsTest {
    @Test void specialtyRequiresFreshPaidStudyAndFieldExperience() {
        UUID mentor = new UUID(1, 2);
        for (Track track : Track.values()) {
            var field = new Credential(Tier.FIELD_READY, 20, mentor, 0, 20, 24, 5, 2);
            for (int lessons = 20; lessons <= 48; lessons++)
                for (int raids = 5; raids <= 20; raids++)
                    for (int wins = 2; wins <= raids && wins - 2 <= raids - 5; wins++) {
                        int training = lessons + 4;
                        boolean fresh = lessons - 20 >= track.lessons && raids - 5 >= track.raids
                                && wins - 2 >= track.wins;
                        boolean expected = fresh && lessons >= 40 && raids >= 12 && wins >= 6;
                        var earned = assess(field, track, 50, mentor, 0, lessons, training, raids, wins);
                        assertEquals(expected, earned.tier() == Tier.ADVANCED);
                        if (expected) {
                            assertEquals(track, earned.specialization().track());
                            assertEquals(20, earned.specialization().fieldCycle());
                            assertEquals(5, earned.specialization().fieldRaids());
                            assertSame(earned, assess(earned, track, 51, mentor, 0,
                                    lessons + 1, training + 1, raids + 1, wins + 1));
                        }
                        boolean fieldReady = raids >= 12 && wins >= 6
                                && raids - 5 >= track.raids && wins - 2 >= track.wins;
                        assertEquals(lessons + 1 >= Math.max(40, 20 + track.lessons) && !fieldReady,
                                deferTuition(field, track, lessons, training, raids, wins));
                    }
        }
        var field = new Credential(Tier.FIELD_READY, 20, mentor, 0, 20, 20, 5, 2);
        assertTrue(deferTuition(field, Track.SCOUT, 39, 39, 14, 6));
        assertFalse(deferTuition(field, Track.SCOUT, 39, 39, 15, 6));
        assertTrue(deferTuition(field, Track.SCOUT, 20, 19, 5, 2));
        assertThrows(IllegalArgumentException.class, () -> new Credential(Tier.ADVANCED,
                40, mentor, 0, 40, 40, 12, 6, new Specialization(Track.SCOUT, 20, 20, 20, 5, 2)));
        var old = new Credential(Tier.ADVANCED, 40, mentor, 0, 40, 40, 12, 6);
        assertNull(old.specialization());
        assertTrue(deferTuition(old, Track.MEDIC, 40, 40, 12, 6));
        var late = new Credential(Tier.FIELD_READY, 20, mentor, 0, 24, 50, 50, 40);
        assertSame(late, assess(late, Track.FRONTLINE, 50, mentor, 0, 44, 70, 50, 40));
        assertEquals(Tier.ADVANCED, assess(late, Track.FRONTLINE, 50, mentor, 0, 44, 70, 57, 44).tier());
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
                        assertSame(b, c, "Lifetime totals alone cannot replace new field experience");
                    }
                }
        assertThrows(IllegalArgumentException.class, () -> assess(null, 1, mentor, 0, 8, 7, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Credential(Tier.ADVANCED, 1, mentor, 0, 8, 8, 0, 0));
    }
}
