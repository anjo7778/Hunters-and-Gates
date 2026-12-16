package com.huntersandgates.society.commerce;

import com.nexshey.huntersociety.data.GuildMemberGrade;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GuildOfficerTenureTest {
    private static final UUID GUILD = new UUID(2, 7);

    private static SocietyHunterProfile officer(long joined) {
        var p = new SocietyHunterProfile(new UUID(1, 3), GUILD, "Probe", "E", "FIGHTER");
        p.guildGrade = GuildMemberGrade.OFFICER;
        p.canonical = false;
        p.joinedGuildCycle = joined;
        return p;
    }

    @Test void officerProfileMustMatchTheExactRosterSeatAfterReload() {
        var officer = SocietyHunterProfile.load(officer(1).save());
        UUID seat = officer.hunterId;
        assertTrue(GuildOrganizationService.eligibleOfficer(officer, 16));
        assertSame(officer, GuildOrganizationService.rosterProfile(seat, officer));
        assertNull(GuildOrganizationService.rosterProfile(new UUID(1, 4), officer));
        assertNull(GuildOrganizationService.rosterProfile(null, officer));
        assertNull(GuildOrganizationService.rosterProfile(seat, null));
        assertEquals(GuildMemberGrade.OFFICER, officer.guildGrade);
    }

    @Test void nativeMissingMembershipDateCannotAgeIntoOfficeOrAuthorizeAnOlderTerm() {
        var saved = officer(1).save();
        saved.remove("joinedGuildCycle");
        var restored = SocietyHunterProfile.load(saved);
        assertEquals(GUILD, restored.slrGuildId);
        assertEquals(GuildMemberGrade.OFFICER, restored.guildGrade);
        assertEquals(-1, restored.joinedGuildCycle);
        assertFalse(GuildOrganizationService.eligibleOfficer(restored, 16));
        assertFalse(GuildOrganizationService.joinedBy(restored, 16));
        assertFalse(GuildOrganizationService.eligibleOfficer(restored, Long.MAX_VALUE));
        assertEquals(-1, restored.joinedGuildCycle);
        assertFalse(saved.contains("joinedGuildCycle"));
    }

    @Test void knownDayZeroCountsOnlyAfterTwelveCompletedCycles() {
        var p = SocietyHunterProfile.load(officer(0).save());
        assertTrue(GuildOrganizationService.joinedBy(p, 0));
        assertFalse(GuildOrganizationService.eligibleOfficer(p, 11));
        assertTrue(GuildOrganizationService.eligibleOfficer(p, 12));
        assertTrue(GuildOrganizationService.eligibleOfficer(p, Long.MAX_VALUE));
    }

    @Test void laterMembershipCannotQualifyAtAnEarlierBallotOrGrant() {
        var p = officer(17);
        assertFalse(GuildOrganizationService.joinedBy(p, 16));
        assertFalse(GuildOrganizationService.eligibleOfficer(p, 16));
        assertTrue(GuildOrganizationService.joinedBy(p, 17));
        assertTrue(GuildOrganizationService.eligibleOfficer(p, 31));
        assertFalse(GuildOrganizationService.eligibleOfficer(p, 16));
        assertFalse(GuildOrganizationService.joinedBy(null, 16));
    }

    @Test void gradeAndCanonicalChecksStillApplyToEstablishedMembers() {
        var p = officer(1);
        p.guildGrade = GuildMemberGrade.ELITE_HUNTER;
        assertFalse(GuildOrganizationService.eligibleOfficer(p, 16));
        p.guildGrade = GuildMemberGrade.VICE_MASTER;
        assertTrue(GuildOrganizationService.eligibleOfficer(p, 16));
        p.canonical = true;
        assertFalse(GuildOrganizationService.eligibleOfficer(p, 16));
        assertFalse(GuildOrganizationService.eligibleOfficer(null, 16));
    }
}
