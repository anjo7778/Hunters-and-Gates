package com.huntersandgates.client.settings;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarPhoneFormTest {
    @Test void explicitCalendarChangesUseReviewInsteadOfAnImmediateDirectAction() {
        for (String verb : List.of("calendar_preset", "calendar_enable", "calendar_disable", "calendar_notice_remove"))
            assertEquals(SocietyActionForm.Kind.CONFIRM, SocietyActionForm.of(verb).kind());
        for (String verb : List.of("calendar_offset", "calendar_notice", "calendar_holiday", "calendar_shops", "calendar_restaurants", "calendar_academy", "calendar_workshops", "calendar_transport", "calendar_durations")) {
            var form = SocietyActionForm.of(verb); assertTrue(form.hasInput()); assertFalse(form.valid("")); assertFalse(form.valid("x".repeat(129)));
        }
        assertTrue(SocietyActionForm.of("calendar_offset").valid("-840"));
    }
}
