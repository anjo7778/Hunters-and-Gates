package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;

/** Source-specific native identity and persistence checks, not a full Monarch gameplay acceptance receipt. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchIdentityGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void shadowUsesItsNativeIdentityAndUniqueSelectionCannotCreateASecondHolder(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var before = PowerPolicyServer.policy(server);
        var occupiedBy = UUID.randomUUID();
        var definition = MonarchRoster.byId("shadow").orElseThrow();
        var key = MonarchNativeAccess.claimKey(definition).orElseThrow();
        var claims = VesselClaimSavedData.get(helper.getLevel());
        try (var fixture = TestHunters.awakened(helper)) {
            helper.assertTrue(MonarchNativeAccess.vessel(definition).orElseThrow().kind() == Vessel.Kind.RULER,
                    "Pinned native Ashborn uses RULER kind; the roster resolves its exact identity");
            helper.assertTrue(key.equals("ruler:ashborn"), "Shadow uniqueness uses the existing native claim key");
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), before.withMonarchs(
                    new MonarchRules(MonarchRules.Mode.UNIQUE, false, 1000)));
            claims.tryClaim(key, occupiedBy, 0);
            fixture.state().Player = true;
            fixture.state().jobtimer = JobChangeQuestManager.STATE_SELECTION;
            fixture.state().jobadvpoint = JobChangeQuestManager.requiredPoints(fixture.player);
            double level = fixture.state().Level, mana = fixture.state().MP;
            JobChangeQuestManager.selectVessel(fixture.player, "ruler", "ashborn");
            helper.assertTrue(fixture.state().JOB == 0 && MonarchNativeAccess.identity(fixture.player).isEmpty()
                            && !MonarchNativeAccess.holdsClaim(server, fixture.player.getUUID(), key),
                    "Actual native selection is denied when another holder owns the unique Authority");
            helper.assertTrue(fixture.state().Level == level && fixture.state().MP == mana,
                    "Rejected selection grants no levels and consumes no mana");
            helper.assertTrue(MonarchNativeAccess.selectionDenial(fixture.player, "monarch", "baran").isPresent(),
                    "Non-roster native Monarchs are frozen for new selection without registering replacement kits");
            int baranClaimsBefore = claims.count("monarch:baran");
            JobChangeQuestManager.selectVessel(fixture.player, "monarch", "baran");
            helper.assertTrue(fixture.state().JOB == 0 && claims.count("monarch:baran") == baranClaimsBefore,
                    "Actual native Baran selection cannot bypass the revised roster");
            helper.assertTrue(MonarchNativeAccess.selectionDenial(fixture.player, "ruler", "thomas_andre").isEmpty(),
                    "Other native Ruler jobs keep their original admission owner");
            fixture.state().JOB = 4;
            fixture.state().vesselIdentity = "baran";
            helper.assertTrue(MonarchNativeAccess.selectionDenial(fixture.player, "monarch", "baran").isEmpty()
                            && fixture.state().JOB == 4 && fixture.state().vesselIdentity.equals("baran"),
                    "Existing retired Monarch holders keep their saved native identity");
            fixture.state().JOB = 1;
            fixture.state().vesselIdentity = "ashborn";
            helper.assertTrue(MonarchNativeAccess.identity(fixture.player).orElseThrow().equals("shadow"),
                    "Existing native Shadow ownership is read without assigning another job");
        } finally {
            claims.release(occupiedBy);
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), before);
        }
        helper.succeed();
    }

}
