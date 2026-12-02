package com.huntersandgates.society.life;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.life.AcademyQualifications.*;

class AcademyQualificationsTest {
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
