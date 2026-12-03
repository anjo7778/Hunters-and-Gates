package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneCivicSourcesTest {
    private static final UUID OWNER = new UUID(0,1), OTHER = new UUID(0,2), EVENT = new UUID(0,3);
    @Test void associationOnlyReadsVerifiedOwnRecordsAndActualLicense() {
        assertNull(PhoneCivicSources.license(OWNER, OTHER, "S", "ACTIVE", 1, 5));
        assertNull(PhoneCivicSources.license(OWNER, OWNER, "E", "UNREGISTERED", 1, 5));
        var license = PhoneCivicSources.license(OWNER, OWNER, "B", "ACTIVE", 1, 5);
        assertNotNull(license);
        assertEquals(license, PhoneCivicSources.license(OWNER, OWNER, "B", "ACTIVE", 1, 5));
        assertNull(PhoneCivicSources.civic(OWNER, OTHER, EVENT, "REASSESSMENT", "Rank S", 5, true));
        assertNull(PhoneCivicSources.civic(OWNER, OWNER, EVENT, "REASSESSMENT", "Rank S", 5, false));
        assertNull(PhoneCivicSources.civic(OWNER, OWNER, EVENT, "WARRANT", "Private investigation", 5, true));
        var news = PhoneCivicSources.civic(OWNER, OWNER, EVENT, "REASSESSMENT", "Registered rank B", 5, true);
        assertNotNull(news);
        var view = PhoneInbox.observe(OWNER, PhoneInbox.empty(), List.of(license, news, news));
        assertEquals(2, view.state().history().size());
        assertEquals(0, view.alerts());
    }
    @Test void guildOwnerOnlyAndRealRecruitmentOutcomeDoesNotReplay() {
        assertNull(PhoneCivicSources.recruitment(OTHER, OWNER, EVENT, "Guild", 1, 2, "THINKING", true));
        var pending = PhoneCivicSources.recruitment(OWNER, OWNER, EVENT, "Guild", 1, 2, "THINKING", true);
        var accepted = PhoneCivicSources.recruitment(OWNER, OWNER, EVENT, "Guild", 1, 5, "ACCEPTED", false);
        var s = PhoneInbox.observe(OWNER, PhoneInbox.empty().withAlerts(true), List.of(pending)).state();
        var done = PhoneInbox.observe(OWNER, s, List.of(accepted));
        assertEquals(1, done.alerts());
        assertEquals(PhoneInbox.Status.ACCEPTED, done.state().history().getFirst().status());
        var replay = PhoneInbox.observe(OWNER, done.state(), List.of(pending, accepted));
        assertEquals(done.state(), replay.state());
        assertEquals(0, replay.alerts());
    }
    @Test void contactsAreDisclosedDeduplicatedAndRecent() {
        var contacts = PhoneContacts.project(List.of(
                new PhoneContacts.Known(OWNER, 2, "Known Hunter", "In-person conversation"),
                new PhoneContacts.Known(OWNER, 6, "Known Hunter", "COMMISSION"),
                new PhoneContacts.Known(OTHER, 8, "", "Concealed"),
                new PhoneContacts.Known(EVENT, -1, "Never met", "Conversation")));
        assertEquals(List.of(new PhoneInbox.Contact("Known Hunter", "COMMISSION")), contacts);
    }
}
