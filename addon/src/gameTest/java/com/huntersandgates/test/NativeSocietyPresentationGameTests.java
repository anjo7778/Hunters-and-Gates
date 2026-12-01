package com.huntersandgates.test;

import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativePowerCodec;
import com.huntersandgates.society.NativeSocietyPresentationBridge;
import com.huntersandgates.society.NpcGrowthProfile;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.nexshey.huntersociety.network.HunterSocietyNetwork;
import com.nexshey.huntersociety.presence.HunterAppearanceResolver;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.presence.HunterSkinLibrary;
import com.nexshey.huntersociety.ui.HunterSocietyHubService;
import io.netty.buffer.Unpooled;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.huntersandgates.test.NativeSocietyCombatGameTests.fixture;
import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;

/** Real native name/snapshot paths expose registration without changing combat rank domains. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPresentationGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeNameplatesShowRegisteredExtendedRankAndRetainSkinIdentity(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.SANS)) {
            var profile = fixture.profile();
            var hunter = fixture.hunter();
            profile.name = "Registered Hunter";
            // The shared combat fixture joins after syncIdentity. SLR's actual
            // EntityLoadedLevelPresetProcedure rewrites a new Hunter's name as
            // an unstyled literal during that join. Observe the native visual
            // path after join, as its subsequent presence refresh does.
            HunterPresenceManager.applyVisualIdentity(hunter, profile);
            String skin = HunterAppearanceResolver.syncedSkinKey(hunter);
            helper.assertTrue(!skin.isBlank() && HunterSkinLibrary.isPackSkin(profile.appearanceSkinId)
                            && skin.equals(HunterAppearanceResolver.skinKey(profile)),
                    "The actual native packaged-skin path provides its synchronized skin identity");
            for (HumanRank registered : new HumanRank[]{SS, SSS, EX, X}) {
                setGrowth(fixture, new NpcGrowthProfile(E, X, X, X, registered, 0));
                profile.rank = "S";
                HunterPresenceManager.syncIdentity(profile, hunter, helper.getLevel().getGameTime());
                String visible = hunter.getCustomName().getString();
                helper.assertTrue(showsRank(hunter, registered) && visible.endsWith("] Registered Hunter")
                                && visible.equals(hunter.getPersistentData().getString(HunterPresenceManager.TAG_DISPLAY_NAME)),
                        "The actual native nameplate and its persistent refresh source show registered " + registered);
                helper.assertTrue(profile.rank.equals("S")
                                && hunter.getEntityData().get(HunterEntity.DATA_Rank).equals("S")
                                && hunter.getPersistentData().getString(HunterPresenceManager.TAG_RANK).equals("S"),
                        "Display labels never replace the native functional E..S rank fields");
                helper.assertTrue(skin.equals(HunterAppearanceResolver.syncedSkinKey(hunter)),
                        "The public name retains the native Component insertion used to select its skin");
            }
            profile.nationalLevel = true;
            HunterPresenceManager.applyVisualIdentity(hunter, profile);
            helper.assertTrue(hunter.getCustomName().getString().startsWith("[X • NATION"),
                    "National recognition remains visible alongside the registered human rank");
            var expected = hunter.getCustomName().copy();
            hunter.setCustomName(Component.literal("stale presentation"));
            hunter.baseTick();
            helper.assertTrue(expected.equals(hunter.getCustomName()),
                    "The real native base-tick restoration retains the extended label and skin instead of reverting to S");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeRosterAndDossierPayloadsReuseRegisteredRankWithoutChangingGuildData(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.SANS); var playerFixture = TestHunters.awakened(helper)) {
            var player = playerFixture.player;
            var profile = fixture.profile();
            profile.rank = "S";
            profile.name = "HG registered dossier fixture";
            setGrowth(fixture, new NpcGrowthProfile(E, EX, X, X, SS, 0));
            var originalGrowth = carrier(fixture).hg$getGrowth();
            var guilds = GuildSavedData.get(helper.getLevel());
            var guild = guilds.createGuild("HG presentation " + UUID.randomUUID(), player.getUUID(), "HG_Test");
            helper.assertTrue(guild != null, "The native guild service creates the test viewer's owned guild");
            try {
                var entry = new GuildHunter(profile.hunterId, profile.name, "S", profile.hunterClass);
                guild.hunters.add(entry);
                profile.joinGuild(guild.id);
                guilds.markDirty();
                var roster = HunterSocietyHubService.buildSnapshot(player, "hunters", 1, "", "", "COMPUTER");
                var rows = roster.getCompound("view").getList("hunters", Tag.TAG_COMPOUND);
                helper.assertTrue(roster.getString("tab").equals("hunters") && rows.size() == 1
                                && rows.getCompound(0).getString("rank").equals("SS"),
                        "The real authorized native guild roster emits the extended registered rank");
                var dossier = HunterSocietyHubService.buildSnapshot(player, "hunter_profile", 1,
                        profile.hunterId.toString(), "", "COMPUTER");
                var view = dossier.getCompound("view");
                helper.assertTrue(view.getBoolean("found") && view.getString("rank").equals("SS"),
                        "The existing native inspection route uses the same registered label");
                helper.assertTrue(view.getInt("potential") == profile.potential
                                && view.getLong("power") == profile.power && view.getLong("powerCeiling") == profile.powerCeiling,
                        "Preexisting native numeric dossier fields retain their original contract");
                helper.assertTrue(profile.rank.equals("S") && entry.rank.equals("S") && entry.rankScore() == 6
                                && originalGrowth.equals(carrier(fixture).hg$getGrowth()),
                        "Building public snapshots neither changes native rank-dependent rules nor reassesses hidden growth");
                assertNoPrivateExtension(helper, roster);
                assertNoPrivateExtension(helper, dossier);
                var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
                try {
                    HunterSocietyNetwork.HubDataPayload.STREAM_CODEC.encode(buffer,
                            new HunterSocietyNetwork.HubDataPayload(dossier));
                    var decoded = HunterSocietyNetwork.HubDataPayload.STREAM_CODEC.decode(buffer).data();
                    helper.assertTrue(decoded.equals(dossier) && buffer.readableBytes() == 0
                                    && decoded.getCompound("view").getString("rank").equals("SS"),
                            "The unmodified native payload codec transports the registered label to its existing viewer");
                    assertNoPrivateExtension(helper, decoded);
                } finally { buffer.release(); }
                var debug = HunterSocietyHubService.buildSnapshot(player, "debug", 1, profile.name, "", "COMPUTER");
                var debugRows = debug.getCompound("view").getList("hunterRows", Tag.TAG_COMPOUND);
                helper.assertTrue(debug.getString("tab").equals("debug") && debugRows.size() == 1
                                && debugRows.getCompound(0).getString("rank").equals("S"),
                        "The native editable debug field remains a functional native rank, not a display-only extension");
            } finally {
                guilds.deleteGuild(guild.id);
                var viewerProfile = fixture.data().getPlayerProfile(player.getUUID());
                if (viewerProfile != null) fixture.data().allPlayerProfiles().remove(viewerProfile);
                fixture.data().setDirty();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unregisteredGrowthAndQuarantineCannotLeakThroughPublicPresentation(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.SANS)) {
            var server = helper.getLevel().getServer();
            var profile = fixture.profile();
            profile.rank = "S";
            setGrowth(fixture, new NpcGrowthProfile(E, SSS, EX, X, SS, 0));
            HunterPresenceManager.syncIdentity(profile, fixture.hunter(), helper.getLevel().getGameTime());
            helper.assertTrue(NativeSocietyPresentationBridge.publicStatus(server, profile.hunterId)
                            .orElseThrow().registeredRank() == SS,
                    "The offscreen public API returns registration, not current strength or fixed potential");
            setGrowth(fixture, new NpcGrowthProfile(E, EX, X, X, SS, 0));
            HunterPresenceManager.applyVisualIdentity(fixture.hunter(), profile);
            helper.assertTrue(showsRank(fixture.hunter(), SS)
                            && NativeSocietyPresentationBridge.publicStatus(server, profile.hunterId)
                                    .orElseThrow().registeredRank() == SS,
                    "Advancing hidden current strength does not announce it before reassessment");
            var state = carrier(fixture).hg$getGrowth();
            carrier(fixture).hg$setGrowth(state.reassess(state.lastEvaluationCycle() + 7));
            HunterPresenceManager.applyVisualIdentity(fixture.hunter(), profile);
            helper.assertTrue(showsRank(fixture.hunter(), EX)
                            && profile.rank.equals("S"),
                    "An actual registered reassessment changes the visible label without changing its native compatibility rank");
            carrier(fixture).hg$setQuarantinedGrowth(new CompoundTag());
            HunterPresenceManager.applyVisualIdentity(fixture.hunter(), profile);
            helper.assertTrue(NativeSocietyPresentationBridge.publicStatus(server, profile.hunterId).isEmpty()
                            && showsRank(fixture.hunter(), S),
                    "Quarantined growth falls back to native presentation and exposes no extended state");
            helper.assertTrue(NativeSocietyPresentationBridge.publicStatus(server, UUID.randomUUID()).isEmpty(),
                    "An unknown native identity cannot create public or private growth by being queried");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void snapshotProjectionPreservesIntegerStandingsPlayersAndActionIdentity(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.SANS); var playerFixture = TestHunters.unawakened(helper)) {
            setGrowth(fixture, new NpcGrowthProfile(E, X, X, X, SSS, 0));
            var root = new CompoundTag();
            root.putString("tab", "ranking");
            var view = new CompoundTag();
            var ranking = new CompoundTag();
            ranking.putString("key", fixture.profile().hunterId.toString());
            ranking.putInt("rank", 17);
            ranking.putString("hunterRank", "S");
            var player = ranking.copy();
            player.putBoolean("player", true);
            var unknown = ranking.copy();
            unknown.putString("key", UUID.randomUUID().toString());
            var transfer = new CompoundTag();
            transfer.putString("key", "offer123");
            transfer.putString("hunterKey", fixture.profile().hunterId.toString());
            transfer.putString("rank", "S");
            var rows = new ListTag();
            rows.add(ranking); rows.add(player); rows.add(unknown); rows.add(transfer);
            view.put("rows", rows);
            root.put("view", view);
            var before = root.copy();
            var projected = NativeSocietyPresentationBridge.projectHubSnapshot(playerFixture.player, root);
            var result = projected.getCompound("view").getList("rows", Tag.TAG_COMPOUND);
            helper.assertTrue(result.getCompound(0).getInt("rank") == 17
                            && result.getCompound(0).getString("hunterRank").equals("SSS")
                            && result.getCompound(1).equals(player) && result.getCompound(2).equals(unknown),
                    "NPC registered labels do not rewrite integer world standings, player rows or unknown identities");
            helper.assertTrue(result.getCompound(3).getString("rank").equals("SSS")
                            && result.getCompound(3).getString("key").equals("offer123")
                            && result.getCompound(3).getString("hunterKey").equals(fixture.profile().hunterId.toString())
                            && before.equals(root),
                    "Transfer labels resolve the separate native hunter key while preserving actions and the original snapshot");
            assertNoPrivateExtension(helper, projected);
        }
        helper.succeed();
    }

    private static NativeGrowthCarrier carrier(NativeSocietyCombatGameTests.Fixture fixture) {
        return (NativeGrowthCarrier) (Object) fixture.profile();
    }

    private static boolean showsRank(HunterEntity hunter, HumanRank rank) {
        String name = hunter.getCustomName().getString();
        return name.startsWith("[" + rank.name() + "]") || name.startsWith("[" + rank.name() + " • ");
    }

    private static void setGrowth(NativeSocietyCombatGameTests.Fixture fixture, NpcGrowthProfile growth) {
        NativeGrowthState source = carrier(fixture).hg$getGrowth();
        carrier(fixture).hg$setGrowth(new NativeGrowthState(source.hunterId(), growth, source.curve(),
                source.baseAwakeningPower(), source.basePowerCeiling(), source.nativeMasteryPotential(),
                source.trainingSessions(), source.raids(), source.wins(), source.lastEvaluationCycle(), source.sequence()));
    }

    private static void assertNoPrivateExtension(GameTestHelper helper, Tag tag) {
        if (tag instanceof CompoundTag compound) {
            var forbidden = Set.of(NativeGrowthCodec.TAG_KEY, NativePowerCodec.TAG_KEY,
                    "currentRank", "unlockedCeiling", "potentialCeiling", "trainingProgress");
            helper.assertTrue(compound.getAllKeys().stream().noneMatch(forbidden::contains),
                    "Public native presentation must not serialize the addon's private growth or power records");
            for (String key : compound.getAllKeys()) assertNoPrivateExtension(helper, compound.get(key));
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) assertNoPrivateExtension(helper, child);
        }
    }
}
