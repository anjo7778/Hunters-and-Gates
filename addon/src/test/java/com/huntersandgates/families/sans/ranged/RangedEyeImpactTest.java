package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.families.sans.ranged.RangedUtilityRules.Impact;
import java.util.IdentityHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

final class RangedEyeImpactTest {
    @Test void mostRecentVisibleHitWinsEvenWhenFarthestWasHitEarlier() {
        var near = new Object();
        var far = new Object();
        var older = new Impact(10, 1, 35, 40);
        var newer = new Impact(18, 2, 3, 4);
        var hits = new IdentityHashMap<Object, Impact>();
        hits.put(near, newer);
        hits.put(far, older);
        assertSame(newer, RangedUtilityRules.lastVisible(hits, List.of(near, far), 20));
        assertSame(newer, RangedUtilityRules.lastVisible(hits, List.of(far, near), 20));
        assertSame(older, RangedUtilityRules.lastVisible(hits, List.of(far), 20));
        assertNull(RangedUtilityRules.lastVisible(hits, List.of(), 20));
    }

    @Test void sameTickUsesReceiptOrderAndNeverAnUnseenOrSubstitutedBody() {
        var a = new String("same");
        var b = new String("same");
        var hits = new IdentityHashMap<String, Impact>();
        var last = new Impact(20, 7, 2, 5);
        hits.put(a, last);
        hits.put(b, new Impact(20, 6, 50, 55));
        assertSame(last, RangedUtilityRules.lastVisible(hits, List.of(a, b), 20));
        assertSame(last, RangedUtilityRules.lastVisible(hits, List.of(b, a), 20));
        assertNull(RangedUtilityRules.lastVisible(hits, List.of(new String("same")), 20));
    }

    @Test void ageIsBoundedEvenAtTickRollover() {
        var body = new Object();
        var hits = new IdentityHashMap<Object, Impact>();
        var hit = new Impact(Integer.MAX_VALUE, 1, 5, 12);
        hits.put(body, hit);
        assertNull(RangedUtilityRules.lastVisible(hits, List.of(body), Integer.MAX_VALUE - 1));
        assertSame(hit, RangedUtilityRules.lastVisible(hits, List.of(body), Integer.MIN_VALUE));
        assertNull(RangedUtilityRules.lastVisible(hits, List.of(body), Integer.MIN_VALUE + RangedUtilityRules.EYE_TICKS));
    }
}
