package com.huntersandgates.test;

import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeSocietyHubProgressionBridge;
import com.huntersandgates.society.NpcHubProgressionText;
import com.nexshey.huntersociety.network.HunterSocietyNetwork;
import com.nexshey.huntersociety.ui.HunterSocietyHubService;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;

import static com.huntersandgates.test.NativeSocietyCombatGameTests.fixture;

/** Actual native authorization and payload transport for public NPC experience labels. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyHubProgressionGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeHubTransportsPublicExperienceWithoutRewritingNpcOrGuildLevels(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.SANS); var viewer = TestHunters.awakened(helper)) {
            var profile = fixture.profile();
            var carrier = (NativeGrowthCarrier) (Object) profile;
            profile.level = 42;
            profile.trainingSessions = 20;
            carrier.hg$setGrowth(carrier.hg$getGrowth().adoptBounded(profile.trainingSessions, profile.raids, profile.wins));
            var growth = carrier.hg$getGrowth();
            var denied = HunterSocietyHubService.buildSnapshot(viewer.player, "hunter_profile", 1,
                    profile.hunterId.toString(), "", "COMPUTER");
            helper.assertTrue(!denied.getCompound("view").getBoolean("found") && !hasMetadata(denied),
                    "The existing native service must authorize the dossier before public metadata can appear");
            var guilds = GuildSavedData.get(helper.getLevel());
            var guild = guilds.createGuild("HG Hub experience " + UUID.randomUUID(), viewer.player.getUUID(), "HG_Test");
            helper.assertTrue(guild != null, "The native service creates the disposable viewer's guild");
            try {
                var entry = new GuildHunter(profile.hunterId, profile.name, profile.rank, profile.hunterClass);
                guild.hunters.add(entry);
                profile.joinGuild(guild.id);
                guilds.markDirty();
                for (String tab : new String[]{"my_guild", "hunters"}) {
                    var roster = HunterSocietyHubService.buildSnapshot(viewer.player, tab, 1, "", "", "COMPUTER");
                    var view = roster.getCompound("view");
                    var rows = view.getList("hunters", Tag.TAG_COMPOUND);
                    // The pinned Guild Master router canonicalizes both requests to hunters.
                    helper.assertTrue(roster.getString("tab").equals("hunters") && rows.size() == 1,
                            "The native Guild Master route retains its canonical hunters page and one authorized NPC row");
                    helper.assertTrue(rows.getCompound(0).getString(NpcHubProgressionText.LABEL_KEY).equals("Experienced Fighter")
                                    && rows.getCompound(0).getString(NpcHubProgressionText.SHORT_KEY).equals("Exp.")
                                    && rows.getCompound(0).getInt("level") == 42
                                    && rows.getCompound(0).getString("key").equals(profile.hunterId.toString())
                                    && !view.contains(NpcHubProgressionText.LABEL_KEY) && view.contains("level", Tag.TAG_INT),
                            "The real roster carries NPC experience beside its native level while the guild keeps its own level");
                }
                var dossier = HunterSocietyHubService.buildSnapshot(viewer.player, "hunter_profile", 1,
                        profile.hunterId.toString(), "", "COMPUTER");
                var view = dossier.getCompound("view");
                helper.assertTrue(view.getBoolean("found") && view.getInt("level") == 42
                                && view.getLong("xp") == profile.xp && view.getLong("power") == profile.power
                                && view.getString(NpcHubProgressionText.LABEL_KEY).equals("Experienced Fighter")
                                && !view.contains(NativeGrowthCodec.TAG_KEY) && growth.equals(carrier.hg$getGrowth()),
                        "The actual authorized dossier adds only public words without changing mastery, combat data or saved growth");
                var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
                try {
                    HunterSocietyNetwork.HubDataPayload.STREAM_CODEC.encode(buffer,
                            new HunterSocietyNetwork.HubDataPayload(dossier));
                    var decoded = HunterSocietyNetwork.HubDataPayload.STREAM_CODEC.decode(buffer).data();
                    helper.assertTrue(decoded.equals(dossier) && buffer.readableBytes() == 0
                                    && decoded.getCompound("view").getInt("level") == 42,
                            "The pinned native Hub codec round-trips the additive labels and unchanged functional fields");
                } finally { buffer.release(); }
            } finally {
                guilds.deleteGuild(guild.id);
                var playerProfile = fixture.data().getPlayerProfile(viewer.player.getUUID());
                if (playerProfile != null) fixture.data().allPlayerProfiles().remove(playerProfile);
                fixture.data().setDirty();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void hubExperienceProjectionExcludesPlayersLegacyQuarantineAndDebug(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.SANS); var viewer = TestHunters.awakened(helper)) {
            var profile = fixture.profile();
            var carrier = (NativeGrowthCarrier) (Object) profile;
            var legacy = carrier.hg$getGrowth();
            var row = new CompoundTag();
            row.putString("key", profile.hunterId.toString());
            row.putString("rank", profile.rank);
            row.putString("class", profile.hunterClass);
            row.putInt("level", profile.level);
            var legacySnapshot = snapshot("recruitment", row);
            NativeSocietyHubProgressionBridge.annotateProjectedSnapshot(viewer.player, legacySnapshot);
            helper.assertTrue(!hasMetadata(legacySnapshot) && legacy.equals(carrier.hg$getGrowth()),
                    "Reading a legacy NPC cannot silently adopt new progression or replace its native display");
            carrier.hg$setGrowth(legacy.adoptBounded(profile.trainingSessions, profile.raids, profile.wins));
            var player = row.copy(); player.putBoolean("player", true);
            var unknown = row.copy(); unknown.putString("key", UUID.randomUUID().toString());
            var numericRank = row.copy(); numericRank.putInt("rank", 3);
            var recruitment = snapshot("recruitment", row, player, unknown, numericRank);
            var nativeFields = recruitment.copy();
            NativeSocietyHubProgressionBridge.annotateProjectedSnapshot(viewer.player, recruitment);
            var rows = recruitment.getCompound("view").getList("rows", Tag.TAG_COMPOUND);
            helper.assertTrue(rows.getCompound(0).getString(NpcHubProgressionText.LABEL_KEY).equals("Novice Fighter")
                            && rows.getCompound(1).equals(player) && rows.getCompound(2).equals(unknown)
                            && rows.getCompound(3).equals(numericRank),
                    "Recruitment metadata resolves an adopted canonical NPC only, excluding player and unrelated native rows");
            var projectedRow = rows.getCompound(0).copy();
            projectedRow.remove(NpcHubProgressionText.LABEL_KEY); projectedRow.remove(NpcHubProgressionText.SHORT_KEY);
            helper.assertTrue(projectedRow.equals(nativeFields.getCompound("view").getList("rows", Tag.TAG_COMPOUND).getCompound(0)),
                    "Every native recruitment field and action key survives the additive projection exactly");
            for (String tab : new String[]{"debug", "profile", "ranking", "guild_profile", "management"}) {
                var untouched = snapshot(tab, row);
                var before = untouched.copy();
                NativeSocietyHubProgressionBridge.annotateProjectedSnapshot(viewer.player, untouched);
                helper.assertTrue(untouched.equals(before), "Unrelated native tab remains byte-for-byte unchanged: " + tab);
            }
            carrier.hg$setQuarantinedGrowth(new CompoundTag());
            var quarantined = snapshot("recruitment", row);
            NativeSocietyHubProgressionBridge.annotateProjectedSnapshot(viewer.player, quarantined);
            helper.assertTrue(!hasMetadata(quarantined), "A quarantined NPC retains its safe native presentation");
        }
        helper.succeed();
    }

    private static CompoundTag snapshot(String tab, CompoundTag... rows) {
        var root = new CompoundTag(); root.putString("tab", tab);
        var view = new CompoundTag(); var list = new ListTag();
        for (var row : rows) list.add(row.copy());
        view.put("rows", list); root.put("view", view);
        return root;
    }

    private static boolean hasMetadata(Tag node) {
        if (node instanceof CompoundTag compound) {
            if (compound.contains(NpcHubProgressionText.LABEL_KEY) || compound.contains(NpcHubProgressionText.SHORT_KEY)) return true;
            for (String key : compound.getAllKeys()) if (hasMetadata(compound.get(key))) return true;
        } else if (node instanceof ListTag list) {
            for (Tag child : list) if (hasMetadata(child)) return true;
        }
        return false;
    }
}
