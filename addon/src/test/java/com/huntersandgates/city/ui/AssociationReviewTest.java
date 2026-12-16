package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityInstitutionService.Review;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicState.LicenseStatus;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AssociationReviewTest {
    private final CivicState civic = new CivicState();
    private final UUID actor = UUID.randomUUID(), staff = UUID.randomUUID();
    private final UUID body = UUID.randomUUID(), token = UUID.randomUUID();

    private Review current() {
        return new Review(token,body,5,civic.registration(actor),civic.registration(staff));
    }

    private Review offer() {
        civic.observe(actor,true,"Hunter",0,"E",LicenseStatus.ACTIVE,5);
        civic.observe(staff,false,"Evaluator",0,"B",LicenseStatus.ACTIVE,5);
        civic.conceal(actor,true);
        return current();
    }

    @Test void aRestoredDisclosureSettingDoesNotRestoreOldConsent() {
        var shown = offer();
        assertTrue(current().continues(shown));
        civic.conceal(actor,false);
        assertFalse(current().continues(shown));
        civic.conceal(actor,true);
        assertEquals(shown.hunter(),current().hunter());
        assertFalse(current().continues(shown));
    }

    @Test void requireTheSameRequestOfficerPresenceAndDay() {
        var shown = offer();
        assertFalse(shown.continues(null));
        assertFalse(shown.continues(new Review(UUID.randomUUID(),body,5,shown.hunter(),shown.staff())));
        assertFalse(shown.continues(new Review(token,UUID.randomUUID(),5,shown.hunter(),shown.staff())));
        assertFalse(shown.continues(new Review(token,body,6,shown.hunter(),shown.staff())));
        civic.conceal(staff,true);
        civic.conceal(staff,false);
        assertFalse(current().continues(shown));
    }

    @Test void expireAtTheSameBoundaryAsTheImportedClick() {
        assertFalse(Review.fresh(-1,0));
        assertFalse(Review.fresh(51,50));
        assertTrue(Review.fresh(51,51));
        assertTrue(Review.fresh(51,1250));
        assertFalse(Review.fresh(51,1251));
        assertFalse(Review.fresh(51,Long.MAX_VALUE));
    }
}
