package com.huntersandgates.society.recognition;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicState.LicenseStatus;
import com.huntersandgates.society.civic.CivicState.PublicProfile;
import com.huntersandgates.society.civic.CivicState.Topic;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.recognition.PublicRecognitionRules.Reason.*;
import static org.junit.jupiter.api.Assertions.*;

final class PublicRecognitionRulesTest {
    private static final UUID HUNTER = new UUID(91, 1);

    @Test void onlyActualDisclosedAchievementsEstablishRecognition() {
        CivicState civic = registered("GOD");
        assertTrue(PublicRecognitionRules.reason(civic.publicProfile(HUNTER).orElseThrow()).isEmpty(),
                "Even the highest registered rank does not fabricate an accomplishment");
        achieve(civic, Topic.RAID_SUCCESS, 25, false, 100);
        assertEquals(0, civic.publicProfile(HUNTER).orElseThrow().raids());
        assertTrue(PublicRecognitionRules.reason(civic.publicProfile(HUNTER).orElseThrow()).isEmpty());
        achieve(civic, Topic.RAID_SUCCESS, 24, true, 200);
        assertTrue(PublicRecognitionRules.reason(civic.publicProfile(HUNTER).orElseThrow()).isEmpty());
        achieve(civic, Topic.RAID_SUCCESS, 1, true, 300);
        assertEquals(RAIDS, PublicRecognitionRules.reason(civic.publicProfile(HUNTER).orElseThrow()).orElseThrow());
    }

    @Test void concealedAndUnregisteredIdentitiesNeverProduceAPublicRecognitionCandidate() {
        CivicState civic = registered("E");
        achieve(civic, Topic.RESCUE, 10, true, 100);
        assertEquals(RESCUE, civic.publicProfile(HUNTER).flatMap(PublicRecognitionRules::reason).orElseThrow());
        civic.conceal(HUNTER, true);
        assertTrue(civic.publicProfile(HUNTER).flatMap(PublicRecognitionRules::reason).isEmpty());
        civic = CivicState.fromJson(civic.toJson());
        assertTrue(civic.publicProfile(HUNTER).flatMap(PublicRecognitionRules::reason).isEmpty());
        civic.conceal(HUNTER, false);
        civic.observe(HUNTER, true, "Public Hunter", 0, "E", LicenseStatus.UNREGISTERED, 2);
        assertTrue(civic.publicProfile(HUNTER).flatMap(PublicRecognitionRules::reason).isEmpty());
        assertTrue(PublicRecognitionRules.reason(null).isEmpty());
    }

    @Test void publicTitleKeepsTheExistingCivicPriority() {
        CivicState civic = registered("E");
        achieve(civic, Topic.RAID_SUCCESS, 25, true, 100);
        achieve(civic, Topic.DISCOVERY, 3, true, 200);
        assertEquals(EXPLORATION, civic.publicProfile(HUNTER).flatMap(PublicRecognitionRules::reason).orElseThrow());
        achieve(civic, Topic.RESCUE, 10, true, 300);
        assertEquals(RESCUE, civic.publicProfile(HUNTER).flatMap(PublicRecognitionRules::reason).orElseThrow());
        assertEquals(COMPETITION, PublicRecognitionRules.reason(profile("Raid Circuit Winner", 0, 0, 0)).orElseThrow());
        assertEquals(COMPETITION, PublicRecognitionRules.reason(profile("Raid Circuit Champion", 100, 0, 3)).orElseThrow());
    }

    @Test void nonActiveLicensesAndUnsupportedTitlesCannotTriggerAdmiration() {
        for (LicenseStatus status : LicenseStatus.values()) {
            if (status == LicenseStatus.ACTIVE) continue;
            var profile = new PublicProfile(HUNTER, "Public Hunter", 0, "S", status,
                    "Rescue Vanguard", 100, 10, 3);
            assertTrue(PublicRecognitionRules.reason(profile).isEmpty(), status.name());
        }
        assertTrue(PublicRecognitionRules.reason(profile("Unverified Legend", 100, 100, 100)).isEmpty());
        assertTrue(PublicRecognitionRules.reason(profile("Rescue Vanguard", 0, 9, 0)).isEmpty());
        assertTrue(PublicRecognitionRules.reason(profile("Verified Explorer", 0, 0, 2)).isEmpty());
        assertTrue(PublicRecognitionRules.reason(profile("Veteran Hunter", 24, 0, 0)).isEmpty());
        assertTrue(PublicRecognitionRules.reason(profile("Raid Circuit Winner", -1, 0, 0)).isEmpty());
    }

    private static CivicState registered(String rank) {
        CivicState state = new CivicState();
        state.observe(HUNTER, true, "Public Hunter", 0, rank, LicenseStatus.ACTIVE, 0);
        return state;
    }

    private static void achieve(CivicState state, Topic topic, int count, boolean publish, int serial) {
        for (int i = 0; i < count; i++)
            assertTrue(state.achievement(new UUID(91, serial + i), HUNTER, 0, topic, 1, publish));
    }

    private static PublicProfile profile(String title, long raids, long rescues, long discoveries) {
        return new PublicProfile(HUNTER, "Public Hunter", 0, "E", LicenseStatus.ACTIVE,
                title, raids, rescues, discoveries);
    }
}
