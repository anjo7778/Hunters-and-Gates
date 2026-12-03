package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.story.StoryJournal;
import com.huntersandgates.story.StoryNetwork;
import com.huntersandgates.story.campaign.CampaignState;
import com.huntersandgates.story.campaign.CampaignRules;
import com.huntersandgates.story.campaign.CampaignCodec;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native attachment and service boundaries; fixture preparation is not earned story gameplay. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class StoryJournalGameTests {
    private StoryJournalGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void startingJournalPreservesPowerAndNativeProgressionAndSerializes(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            // Explicit fixture identity, not an awakening or power-acquisition claim.
            player.setData(PowerProfiles.FAMILY, "1:sans");
            fixture.state().Level = 23; fixture.state().Xp = 49;
            var nativeClass = NativeHunterAccess.hunterClass(player);
            String rank = NativeHunterAccess.rank(player);
            double mana = NativeHunterAccess.mana(player);
            helper.assertTrue(!player.hasData(StoryJournal.HISTORY), "Journal starts absent");
            var preview = StoryJournal.view(player);
            helper.assertTrue(preview.healthy() && !preview.started() && !player.hasData(StoryJournal.HISTORY),
                    "Viewing an unstarted journal does not opt in or attach a record");
            var reply = StoryJournal.handle(player, new StoryNetwork.Request(1, 0, StoryNetwork.Action.TRACK));
            var state = StoryJournal.read(player).orElseThrow();
            helper.assertTrue(reply.accepted() && state.started() && state.has(CampaignState.Milestone.AWAKENED)
                            && !state.has(CampaignState.Milestone.NATIVE_SYSTEM_OBSERVED),
                    "Starting observes actual awakening and does not claim System acquisition");
            helper.assertTrue("1:sans".equals(player.getData(PowerProfiles.FAMILY))
                            && nativeClass.equals(NativeHunterAccess.hunterClass(player))
                            && rank.equals(NativeHunterAccess.rank(player))
                            && NativeHunterAccess.mana(player) == mana && fixture.state().Level == 23
                            && fixture.state().Xp == 49 && !NativeHunterAccess.isSystemPlayer(player),
                    "Story actions preserve Sans, native class, rank, mana, level, XP and System ownership");
            String original = player.getData(StoryJournal.HISTORY);
            CompoundTag saved = player.saveWithoutId(new CompoundTag());
            player.removeData(StoryJournal.HISTORY);
            player.load(saved);
            helper.assertTrue(original.equals(player.getData(StoryJournal.HISTORY)),
                    "Native entity serialization restores the exact journal attachment");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unreadableJournalIsRetainedAndCannotBeReinitialized(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            String future = "{\"schema\":999,\"future\":\"retain this original\"}";
            fixture.player.setData(StoryJournal.HISTORY, future);
            var reply = StoryJournal.handle(fixture.player, new StoryNetwork.Request(1, 0, StoryNetwork.Action.TRACK));
            helper.assertTrue(!reply.accepted() && !reply.view().healthy()
                            && future.equals(fixture.player.getData(StoryJournal.HISTORY))
                            && !NativeHunterAccess.isSystemPlayer(fixture.player),
                    "Unsupported save stays untouched with no new story or System state");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void staleAndUnstartedChoicesCannotCreateAStoryReceipt(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var denied = StoryJournal.handle(fixture.player, new StoryNetwork.Request(1, 99, StoryNetwork.Action.ACCEPT));
            helper.assertTrue(!denied.accepted() && !fixture.player.hasData(StoryJournal.HISTORY)
                            && !NativeHunterAccess.isSystemPlayer(fixture.player),
                    "Stale mutation leaves an unopened journal and native System unchanged");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void newNativeEvidenceDoesNotReportAnUnavailableChoiceAsAccepted(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var prior = CampaignRules.start(CampaignState.empty(), "", 0);
            fixture.player.setData(StoryJournal.HISTORY, CampaignCodec.write(prior));
            var reply = StoryJournal.handle(fixture.player, new StoryNetwork.Request(1, prior.revision(), StoryNetwork.Action.BOLD));
            var next = StoryJournal.read(fixture.player).orElseThrow();
            helper.assertTrue(!reply.accepted() && next.has(CampaignState.Milestone.AWAKENED)
                            && next.approach() == CampaignState.Approach.UNDECIDED
                            && next.offer() == CampaignState.Offer.AVAILABLE,
                    "New native awakening refreshes the journal but does not accept an unavailable approach");
        }
        helper.succeed();
    }
}
