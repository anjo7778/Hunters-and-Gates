package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.recognition.PublicRecognitionRules;
import com.huntersandgates.society.recognition.PublicRecognitionService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.ranker.RankerCareerManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Real native clear producers, physical presences, delivered packets, and the native save owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRecognitionGameTests {
    private static final String BATCH = "huntersgates_society_recognition";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 120)
    public static void automaticScanReachesDisclosedHunterBeyondTwoFullCandidatePages(GameTestHelper helper) {
        new CrowdScanSequence(helper).schedule();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void automaticScanFindsLoggedInPublicHunterOnce(GameTestHelper helper) {
        long now = helper.getLevel().getServer().overworld().getGameTime();
        long delay = PublicRecognitionService.SCAN_INTERVAL_TICKS
                - Math.floorMod(now, PublicRecognitionService.SCAN_INTERVAL_TICKS);
        // Only schedule the callback here. Shared state is acquired and restored within one server tick.
        helper.runAfterDelay(delay, () -> {
            try (Fixture f = new Fixture(helper); var player = TestHunters.opposing(helper);
                 var scan = new ScanCursorIsolation(f.server)) {
                f.players.add(player.player.getUUID());
                player.observeNativePresences();
                BlockPos position = helper.absolutePos(new BlockPos(1, 1, 1));
                player.player.connection.teleport(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0, 0);
                player.acknowledgeNativeTeleports();
                helper.assertTrue(f.server.getPlayerList().getPlayers().size() == 1
                                && f.server.getPlayerList().getPlayer(player.player.getUUID()) == player.player,
                        "The automatic scan sees the fixture through the real singleplayer-style login list");
                helper.assertTrue(f.server.overworld().getGameTime() % PublicRecognitionService.SCAN_INTERVAL_TICKS == 0,
                        "The fixture runs on the natural automatic scan boundary without changing the world clock");
                var observer = f.hunter("Nearby public witness");
                f.body(observer, 4, 1, true);
                f.register(player);
                f.nativeClears(player, 25);
                f.life().setPublicRecognitionEnabled(true);
                player.drainOutboundPackets();

                PublicRecognitionService.advance(f.server, f.data, f.carrier.hg$getServices());
                var greetings = player.drainOutboundPackets().stream()
                        .filter(NativeSocietyRecognitionGameTests::isRecognitionPacket)
                        .map(ClientboundSystemChatPacket.class::cast).toList();
                helper.assertTrue(greetings.size() == 1
                                && ((TranslatableContents) greetings.getFirst().content().getContents())
                                .getKey().equals("message.huntersgates.recognition.raids")
                                && f.life().person(observer.hunterId).memories().stream()
                                .anyMatch(memory -> memory.kind().equals("PUBLIC_RECOGNITION")
                                        && player.player.getUUID().equals(memory.other())),
                        "The automatic player scan and real entity query deliver the nearby Hunter's veteran greeting");
                long checkpoint = f.life().lastPublicRecognitionTick();
                int memories = f.life().person(observer.hunterId).memories().size();
                PublicRecognitionService.advance(f.server, f.data, f.carrier.hg$getServices());
                helper.assertTrue(player.drainOutboundPackets().stream()
                                .noneMatch(NativeSocietyRecognitionGameTests::isRecognitionPacket)
                                && f.life().lastPublicRecognitionTick() == checkpoint
                                && f.life().person(observer.hunterId).memories().size() == memories,
                        "Repeating the automatic pass in the same tick delivers and records no duplicate");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void nativePublicClearsProduceOneGreetingWithoutRewards(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper); var player = TestHunters.awakened(helper)) {
            var observer = f.hunter("Public witness");
            var body = f.body(observer, 4, 1, true);
            f.register(player);
            f.nativeClears(player, 25);
            f.life().setPublicRecognitionEnabled(true);
            var nativePlayer = f.data.getPlayerProfile(player.player.getUUID());
            helper.assertTrue(nativePlayer.soloGateClears == 25
                            && f.civic().publicProfile(player.player.getUUID()).orElseThrow().raids() == 25,
                    "Twenty-five actual native clear callbacks provide the disclosed veteran record");
            CompoundTag observerBefore = observer.save();
            String civicBefore = f.civic().toJson();
            double gold = player.state().golds, xp = player.state().Xp;
            player.drainOutboundPackets();

            var result = PublicRecognitionService.recognize(player.player, body).orElseThrow();
            var greetings = player.drainOutboundPackets().stream()
                    .filter(NativeSocietyRecognitionGameTests::isRecognitionPacket)
                    .map(ClientboundSystemChatPacket.class::cast).toList();
            helper.assertTrue(result.observerId().equals(observer.hunterId)
                            && result.subjectId().equals(player.player.getUUID())
                            && result.observerName().equals(observer.name)
                            && result.subjectName().equals(f.civic().publicProfile(player.player.getUUID()).orElseThrow().name())
                            && result.reason() == PublicRecognitionRules.Reason.RAIDS,
                    "The physical witness recognizes the disclosed identity for its actual recorded accomplishment");
            helper.assertTrue(greetings.size() == 1
                            && greetings.getFirst().content().getContents() instanceof TranslatableContents,
                    "The real native connection receives one localizable recognition message");
            var memory = f.life().person(observer.hunterId).memories().getLast();
            helper.assertTrue(memory.kind().equals("PUBLIC_RECOGNITION")
                            && memory.other().equals(player.player.getUUID()) && !memory.publicRecord(),
                    "The observer keeps a private bounded memory of this encounter");
            helper.assertTrue(observerBefore.equals(observer.save()) && civicBefore.equals(f.civic().toJson())
                            && nativePlayer.soloGateClears == 25
                            && player.state().golds == gold && player.state().Xp == xp
                            && f.life().relationship(observer.hunterId, player.player.getUUID()) == null,
                    "Being recognized changes no native wallet, XP, reputation record, raid total, or relationship");
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty()
                            && player.drainOutboundPackets().stream().noneMatch(NativeSocietyRecognitionGameTests::isRecognitionPacket),
                    "Repeated observation in the same tick delivers no second greeting");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void hiddenUnknownAndRankOnlyProfilesCannotBeRecognized(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper); var player = TestHunters.awakened(helper)) {
            var observer = f.hunter("Discreet witness");
            var body = f.body(observer, 4, 1, true);
            f.life().setPublicRecognitionEnabled(true);
            player.drainOutboundPackets();
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty()
                            && f.civic().registration(player.player.getUUID()) == null,
                    "Meeting an unknown player cannot fabricate a public Hunter identity");

            f.register(player);
            f.civic().observe(player.player.getUUID(), true, "Public high rank", 0, "GOD",
                    CivicState.LicenseStatus.ACTIVE, f.cycle);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "Even the highest registered rank alone does not manufacture accomplishment-based celebrity");
            f.nativeClears(player, 25);
            f.civic().conceal(player.player.getUUID(), true);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "Existing hidden accomplishments do not bypass the same civic disclosure gate used by the public roster");
            f.civic().conceal(player.player.getUUID(), false);
            f.civic().conceal(observer.hunterId, true);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "Recognition must not leak the concealed observer's native name");
            helper.assertTrue(f.life().lastPublicRecognitionTick() == -1
                            && f.life().person(observer.hunterId).memories().stream()
                            .noneMatch(m -> m.kind().equals("PUBLIC_RECOGNITION"))
                            && player.drainOutboundPackets().stream().noneMatch(NativeSocietyRecognitionGameTests::isRecognitionPacket),
                    "Every privacy rejection leaves recognition memory and notification checkpoints untouched");
            f.civic().conceal(observer.hunterId, false);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isPresent(),
                    "A deliberate disclosure enables the ordinary nearby interaction without changing strength");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void physicalPresenceAvailabilityAndSightGateRecognition(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper); var player = TestHunters.awakened(helper)) {
            var observer = f.hunter("Available witness");
            var body = f.body(observer, 4, 1, true);
            f.register(player);
            f.nativeClears(player, 25);
            f.life().setPublicRecognitionEnabled(true);
            player.drainOutboundPackets();

            observer.operationalState = HunterOperationalState.RAIDING;
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "An observer committed to a native raid cannot stop for a social reaction");
            observer.operationalState = HunterOperationalState.IDLE;
            observer.injuryDaysRemaining = 1;
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "An injured native Hunter is unavailable for ambient recognition");
            observer.injuryDaysRemaining = 0;
            var hostile = net.minecraft.world.entity.EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(hostile != null, "The native hostile target factory is available");
            try {
                hostile.setPos(body.getX(), body.getY(), body.getZ() + 2);
                hostile.setNoGravity(true);
                hostile.setNoAi(true);
                helper.assertTrue(helper.getLevel().addFreshEntity(hostile), "The hostile target enters the real test level");
                body.setTarget(hostile);
                helper.assertTrue(body.getTarget() == hostile,
                        "Native hostility rules accept the real monster as this Hunter's combat target");
                helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                        "An actual combat target takes precedence over ambient recognition");
            } finally {
                hostile.discard();
                body.setTarget(null);
            }

            BlockPos near = helper.absolutePos(new BlockPos(4, 1, 1));
            body.setPos(near.getX() + 16.5, near.getY(), near.getZ() + 0.5);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "A distant presence cannot recognize the player through a global identity lookup");
            body.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
            f.block(new BlockPos(2, 1, 1), Blocks.STONE.defaultBlockState());
            f.block(new BlockPos(2, 2, 1), Blocks.STONE.defaultBlockState());
            f.block(new BlockPos(2, 3, 1), Blocks.STONE.defaultBlockState());
            helper.assertTrue(!body.hasLineOfSight(player.player)
                            && PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "Actual world geometry blocks recognition through the wall");
            f.restoreBlocks();

            var duplicate = f.body(observer, 3, 1, false);
            helper.assertTrue(!observer.presenceEntityId.equals(duplicate.getUUID())
                            && PublicRecognitionService.recognize(player.player, duplicate).isEmpty(),
                    "A second body with copied native identity cannot act as the authoritative presence");
            player.player.setInvisible(true);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "An invisible player is not automatically identified from private state");
            player.player.setInvisible(false);
            player.player.setGameMode(GameType.SPECTATOR);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "A spectator does not become an ambient physical encounter");
            player.player.setGameMode(GameType.SURVIVAL);
            helper.assertTrue(f.life().lastPublicRecognitionTick() == -1
                            && player.drainOutboundPackets().stream().noneMatch(NativeSocietyRecognitionGameTests::isRecognitionPacket),
                    "Rejected physical situations cannot consume a greeting or produce a message");
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isPresent(),
                    "The available original presence recognizes the now-visible nearby Hunter");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void optInAndGlobalCooldownSurviveActualNativeSaveLoad(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper); var player = TestHunters.awakened(helper)) {
            var first = f.hunter("First witness");
            var second = f.hunter("Second witness");
            var firstBody = f.body(first, 4, 1, true);
            var secondBody = f.body(second, 3, 2, true);
            f.register(player);
            f.nativeClears(player, 25);
            helper.assertTrue(!f.life().publicRecognitionEnabled()
                            && PublicRecognitionService.recognize(player.player, firstBody).isEmpty(),
                    "Existing and new society state starts with ambient recognition disabled");
            f.life().setPublicRecognitionEnabled(true);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, firstBody).isPresent()
                            && PublicRecognitionService.recognize(player.player, secondBody).isEmpty(),
                    "The first real encounter commits the shared notification cooldown before another NPC can speak");
            long recognizedTick = f.server.overworld().getGameTime();
            var saved = f.data.save(new CompoundTag(), helper.getLevel().registryAccess());
            var loaded = load(saved, helper.getLevel().registryAccess());
            var restored = ((SocietyServicesCarrier) (Object) loaded).hg$getServices();
            helper.assertTrue(restored != null && restored.life().publicRecognitionEnabled()
                            && restored.life().lastPublicRecognitionTick() == recognizedTick
                            && restored.life().person(first.hunterId).lastPublicRecognitionTick() == recognizedTick
                            && restored.life().person(second.hunterId).lastPublicRecognitionTick() == -1
                            && loaded.getPlayerProfile(player.player.getUUID()).soloGateClears == 25,
                    "The real transformed native save retains enablement, both cooldown scopes, and native achievements together");
            // Rebind exactly the services decoded by the native load, without inventing a second save owner.
            f.carrier.hg$setServices(restored);
            player.drainOutboundPackets();
            helper.assertTrue(PublicRecognitionService.recognize(player.player, firstBody).isEmpty()
                            && PublicRecognitionService.recognize(player.player, secondBody).isEmpty()
                            && player.drainOutboundPackets().stream().noneMatch(NativeSocietyRecognitionGameTests::isRecognitionPacket),
                    "Using the native-decoded checkpoint cannot replay the greeting after a reload");
            long before = restored.life().lastPublicRecognitionTick();
            restored.life().setPublicRecognitionEnabled(false);
            restored.life().setPublicRecognitionEnabled(true);
            helper.assertTrue(restored.life().lastPublicRecognitionTick() == before
                            && PublicRecognitionService.recognize(player.player, secondBody).isEmpty(),
                    "Toggling the feature cannot reset the existing recognition cooldown");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void undisclosedEventsAndInactiveLicensesDoNotProduceFame(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper); var player = TestHunters.awakened(helper)) {
            var observer = f.hunter("Evidence-aware witness");
            var body = f.body(observer, 4, 1, true);
            f.register(player);
            f.life().setPublicRecognitionEnabled(true);
            for (int i = 0; i < 10; i++) {
                helper.assertTrue(CivicService.recordAchievement(f.server, UUID.randomUUID(), player.player.getUUID(),
                                0, CivicState.Topic.RESCUE, false),
                        "The existing civic owner accepts this fixture's private committed rescue observation");
            }
            helper.assertTrue(f.civic().publicProfile(player.player.getUUID()).orElseThrow().rescues() == 0
                            && PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "Private event receipts alone cannot be converted into public fame");
            f.nativeClears(player, 25);
            f.civic().observe(player.player.getUUID(), true, "Suspended veteran", 0, "E",
                    CivicState.LicenseStatus.SUSPENDED, f.cycle);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty(),
                    "An inactive public license does not receive the active-Hunter greeting");
            f.civic().observe(player.player.getUUID(), true, "Unregistered veteran", 0, "E",
                    CivicState.LicenseStatus.UNREGISTERED, f.cycle);
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty()
                            && f.life().lastPublicRecognitionTick() == -1,
                    "Retained historical achievements do not reveal an unregistered person's identity");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void nonOwnerCannotEnableRecognitionThroughGuiOrDirectService(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper); var player = TestHunters.awakened(helper)) {
            f.players.add(player.player.getUUID());
            helper.assertTrue(!CountryServer.canEdit(player.player),
                    "The real server does not designate this fixture player as its world owner");
            var initial = com.huntersandgates.society.SocietyPortal.handle(player.player,
                    new com.huntersandgates.society.network.SocietyNetwork.Request(1, 0,
                            com.huntersandgates.society.network.SocietyView.Page.SETTINGS,
                            0, "browse", "simulation", ""));
            String before = f.life().toJson();
            long revision = f.carrier.hg$getServices().policyRevision();
            var denied = com.huntersandgates.society.SocietyPortal.handle(player.player,
                    new com.huntersandgates.society.network.SocietyNetwork.Request(2, initial.revision(),
                            com.huntersandgates.society.network.SocietyView.Page.SETTINGS,
                            0, "public_recognition_toggle", "public_recognition", ""));
            helper.assertTrue(denied.status().equals("denied")
                            && !PublicRecognitionService.configure(player.player, true)
                            && !f.life().publicRecognitionEnabled()
                            && before.equals(f.life().toJson())
                            && revision == f.carrier.hg$getServices().policyRevision(),
                    "A forged policy request and direct service call both preserve the owner's disabled setting and revision");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void quarantinedNativeSocietyDataCannotBeReplacedByRecognition(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper); var player = TestHunters.awakened(helper)) {
            var observer = f.hunter("Preserved witness");
            var body = f.body(observer, 4, 1, true);
            f.register(player);
            f.nativeClears(player, 25);
            f.life().setPublicRecognitionEnabled(true);
            var saved = f.data.save(new CompoundTag(), helper.getLevel().registryAccess());
            var future = saved.getCompound(SocietyServicesStorage.TAG_KEY);
            future.putInt("schema", 99);
            future.putString("future_recognition_record", "preserve this exact extension");
            var loaded = load(saved, helper.getLevel().registryAccess());
            var restored = (SocietyServicesCarrier) (Object) loaded;
            helper.assertTrue(restored.hg$getServices() == null && restored.hg$getQuarantinedServices() != null,
                    "The actual native loader quarantines unsupported services before exposing mutable state");
            f.carrier.hg$setServices(restored.hg$getServices());
            f.carrier.hg$setQuarantinedServices(restored.hg$getQuarantinedServices());
            player.drainOutboundPackets();
            helper.assertTrue(PublicRecognitionService.recognize(player.player, body).isEmpty()
                            && f.carrier.hg$getServices() == null
                            && future.equals(f.carrier.hg$getQuarantinedServices())
                            && player.drainOutboundPackets().stream().noneMatch(NativeSocietyRecognitionGameTests::isRecognitionPacket),
                    "Ambient recognition neither synthesizes defaults nor discloses a preserved unreadable identity");
            var written = f.data.save(new CompoundTag(), helper.getLevel().registryAccess());
            helper.assertTrue(future.equals(written.get(SocietyServicesStorage.TAG_KEY)),
                    "The original future extension remains intact after the failed interaction and native save");
        }
        helper.succeed();
    }

    private static boolean isRecognitionPacket(Packet<?> packet) {
        return packet instanceof ClientboundSystemChatPacket chat
                && chat.content().getContents() instanceof TranslatableContents text
                && text.getKey().startsWith("message.huntersgates.recognition.");
    }

    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }

    /** Only stable identity specifications and the detached runtime cursor survive between callbacks. */
    private static final class CrowdScanSequence {
        final GameTestHelper helper;
        final UUID playerId = UUID.randomUUID();
        final List<UUID> profileIds;
        final List<UUID> bodyIds;
        Object cursorCheckpoint;
        int pass;

        CrowdScanSequence(GameTestHelper helper) {
            this.helper = helper;
            var profiles = new ArrayList<UUID>();
            var bodies = new ArrayList<UUID>();
            long namespace = UUID.randomUUID().getMostSignificantBits();
            for (int index = 0; index < PublicRecognitionService.MAX_CANDIDATES * 2 + 1; index++) {
                profiles.add(UUID.randomUUID());
                bodies.add(new UUID(namespace, index + 1L));
            }
            profileIds = List.copyOf(profiles);
            bodyIds = List.copyOf(bodies);
        }

        void schedule() {
            long now = helper.getLevel().getServer().overworld().getGameTime();
            long delay = PublicRecognitionService.SCAN_INTERVAL_TICKS
                    - Math.floorMod(now, PublicRecognitionService.SCAN_INTERVAL_TICKS);
            helper.runAfterDelay(delay, this::scan);
        }

        void scan() {
            // Rebuild the same physical identities and positions, and restore the production world before yielding.
            try (Fixture f = new Fixture(helper); var player = TestHunters.opposing(helper, playerId);
                 var scan = new ScanCursorIsolation(f.server, cursorCheckpoint)) {
                f.players.add(playerId);
                player.observeNativePresences();
                BlockPos position = helper.absolutePos(new BlockPos(1, 1, 1));
                player.player.connection.teleport(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0, 0);
                player.acknowledgeNativeTeleports();
                helper.assertTrue(player.player.getGameProfile().getId().equals(playerId)
                                && f.server.getPlayerList().getPlayers().size() == 1
                                && f.server.getPlayerList().getPlayer(playerId) == player.player,
                        "Each pass uses the same genuine logged-in identity without retaining an online fixture between ticks");
                helper.assertTrue(f.server.overworld().getGameTime() % PublicRecognitionService.SCAN_INTERVAL_TICKS == 0,
                        "Every crowd scan runs on a natural scan boundary without changing the world clock");
                for (int index = 0; index < bodyIds.size(); index++) {
                    boolean last = index == bodyIds.size() - 1;
                    var profile = f.hunter(profileIds.get(index), last ? "Final crowd witness" : "Private crowd witness " + index);
                    var body = f.body(profile, 4, 1, true, bodyIds.get(index));
                    helper.assertTrue(helper.getLevel().getEntity(bodyIds.get(index)) == body,
                            "Every stable crowd identity is a current physical native presence");
                    if (!last) f.civic().conceal(profile.hunterId, true);
                }
                f.register(player);
                f.nativeClears(player, 25);
                f.life().setPublicRecognitionEnabled(true);
                player.drainOutboundPackets();

                PublicRecognitionService.advance(f.server, f.data, f.carrier.hg$getServices());
                var greetings = player.drainOutboundPackets().stream()
                        .filter(NativeSocietyRecognitionGameTests::isRecognitionPacket)
                        .map(ClientboundSystemChatPacket.class::cast).toList();
                if (pass < 2) {
                    helper.assertTrue(greetings.isEmpty() && f.life().lastPublicRecognitionTick() == -1,
                            "The first two bounded passes cannot disclose the private Hunters or reach beyond their sixteen candidates");
                } else {
                    helper.assertTrue(greetings.size() == 1
                                    && ((TranslatableContents) greetings.getFirst().content().getContents()).getKey()
                                    .equals("message.huntersgates.recognition.raids")
                                    && ((TranslatableContents) greetings.getFirst().content().getContents()).getArgs()[0]
                                    .equals("Final crowd witness")
                                    && f.life().person(profileIds.getLast()).memories().stream()
                                    .anyMatch(memory -> memory.kind().equals("PUBLIC_RECOGNITION") && playerId.equals(memory.other()))
                                    && f.life().lastPublicRecognitionTick() == f.server.overworld().getGameTime(),
                            "The third real pass reaches the disclosed thirty-third Hunter instead of repeating the first sixteen forever");
                }
                cursorCheckpoint = scan.checkpoint();
                helper.assertTrue(cursorCheckpoint != null, "The real dispatcher retains its progress between these isolated passes");
            }
            if (++pass == 3) helper.succeed();
            else schedule();
        }
    }

    /** Preserve the world's cursor while this test exercises the actual automatic dispatcher. */
    private static final class ScanCursorIsolation implements AutoCloseable {
        final MinecraftServer server;
        final Map<MinecraftServer, Object> cursors;
        final boolean priorPresent;
        final Object prior;

        ScanCursorIsolation(MinecraftServer server) { this(server, null); }

        @SuppressWarnings("unchecked")
        ScanCursorIsolation(MinecraftServer server, Object checkpoint) {
            this.server = server;
            try {
                var field = PublicRecognitionService.class.getDeclaredField("CURSORS");
                field.setAccessible(true);
                cursors = (Map<MinecraftServer, Object>) field.get(null);
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("Recognition cursor isolation seam changed", failure);
            }
            priorPresent = cursors.containsKey(server);
            prior = cursors.remove(server);
            if (checkpoint != null) cursors.put(server, checkpoint);
        }

        Object checkpoint() { return cursors.get(server); }

        @Override public void close() {
            cursors.remove(server);
            if (priorPresent) cursors.put(server, prior);
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final HunterSocietySavedData data;
        final SocietyServicesCarrier carrier;
        final SocietyServicesState prior;
        final Tag quarantine;
        final Map<MinecraftServer, CountrySavedData> countryCache;
        final CountrySavedData priorCountries;
        final long cycle;
        final List<SocietyHunterProfile> profiles = new ArrayList<>();
        final List<HunterEntity> bodies = new ArrayList<>();
        final Set<UUID> players = new LinkedHashSet<>();
        final Map<BlockPos, BlockState> changedBlocks = new LinkedHashMap<>();

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) {
            this.helper = helper;
            server = helper.getLevel().getServer();
            data = HunterSocietySavedData.get(server.overworld());
            NpcGuildBootstrap.ensureNpcGuildsNow(server);
            for (int attempts = 0; attempts < 366 && !data.isWorldAgeInitialized(); attempts++) {
                HunterSocietySimulation.tick(server);
            }
            helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                    "Recognition fixture requires the ordinary native society bootstrap");
            carrier = (SocietyServicesCarrier) (Object) data;
            prior = carrier.hg$getServices();
            quarantine = carrier.hg$getQuarantinedServices();
            priorCountries = CountryServer.data(server);
            try {
                var field = CountryServer.class.getDeclaredField("ACTIVE");
                field.setAccessible(true);
                countryCache = (Map<MinecraftServer, CountrySavedData>) field.get(null);
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("Pinned country fixture seam changed", failure);
            }
            countryCache.put(server, new CountrySavedData(new CountryState(56, new CountryConfig(2, 4096, 1))));
            carrier.hg$setServices(new SocietyServicesState());
            carrier.hg$setQuarantinedServices(null);
            cycle = Math.max(0, data.getSimulationCycle());
            life().settings(false, true);
        }

        LifeState life() { return carrier.hg$getServices().life(); }
        CivicState civic() { return carrier.hg$getServices().civic(); }

        SocietyHunterProfile hunter(String name) { return hunter(UUID.randomUUID(), name); }

        SocietyHunterProfile hunter(UUID id, String name) {
            var profile = new SocietyHunterProfile(id, null, name, "E", "Fighter");
            profile.level = 1;
            profile.potential = 50;
            profile.awakeningPower = 100;
            profile.powerCeiling = 500;
            profile.marketGold = 100;
            profile.combatFatigue = 0;
            profile.status = HunterLifeStatus.ACTIVE;
            profile.operationalState = HunterOperationalState.IDLE;
            profile.markIndependent();
            HunterProgressionRules.recalculatePower(profile);
            data.putHunterProfile(profile);
            profiles.add(profile);
            var countries = CountryServer.data(server).state();
            var city = countries.country(0).cities().getFirst();
            countries.enroll(profile.hunterId, false, "", city.x(), city.z(), true, null, cycle);
            civic().observe(profile.hunterId, false, name, 0, "E", CivicState.LicenseStatus.ACTIVE, cycle);
            life().enroll(profile.hunterId, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE,
                    "Protect neighbors", false, 25, false, cycle, 0, 0);
            life().observe(profile.hunterId, cycle, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
            return profile;
        }

        HunterEntity body(SocietyHunterProfile profile, int x, int z, boolean authoritative) {
            return body(profile, x, z, authoritative, null);
        }

        HunterEntity body(SocietyHunterProfile profile, int x, int z, boolean authoritative, UUID bodyId) {
            var body = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(body != null, "The pinned native Hunter entity factory is available");
            if (bodyId != null) body.setUUID(bodyId);
            BlockPos position = helper.absolutePos(new BlockPos(x, 1, z));
            body.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
            body.setNoGravity(true);
            body.setNoAi(true);
            HunterPresenceManager.syncIdentity(profile, body, helper.getLevel().getGameTime());
            helper.getLevel().addFreshEntity(body);
            if (authoritative) profile.presenceEntityId = body.getUUID();
            bodies.add(body);
            return body;
        }

        void register(TestHunters player) {
            players.add(player.player.getUUID());
            player.state().HunterRank = player.state().prevRank = player.state().rankingnum = 1;
            player.state().ranking = net.solocraft.util.HunterEvaluationRules.rankName(1);
            var countries = CountryServer.data(server).state();
            var city = countries.country(0).cities().getFirst();
            countries.enroll(player.player.getUUID(), true, "", city.x(), city.z(), true, null, cycle);
            String receipt = CivicService.registerPlayer(player.player);
            var published = civic().publicProfile(player.player.getUUID());
            helper.assertTrue(published.isPresent() && published.get().license() == CivicState.LicenseStatus.ACTIVE,
                    "Actual native awakening and Association registration publish the fixture Hunter: " + receipt);
        }

        void nativeClears(TestHunters player, int count) {
            for (int i = 0; i < count; i++) {
                RankerCareerManager.recordGateClear(player.player, UUID.randomUUID(), 1, false, true);
            }
            helper.assertTrue(civic().publicProfile(player.player.getUUID()).orElseThrow().raids() == count,
                    "The real native clear producer publishes each distinct completed-clear callback once");
        }

        void block(BlockPos local, BlockState replacement) {
            BlockPos position = helper.absolutePos(local).immutable();
            changedBlocks.putIfAbsent(position, helper.getLevel().getBlockState(position));
            helper.getLevel().setBlock(position, replacement, 3);
        }

        void restoreBlocks() {
            changedBlocks.forEach((position, state) -> helper.getLevel().setBlock(position, state, 3));
            changedBlocks.clear();
        }

        @Override public void close() {
            try {
                restoreBlocks();
                bodies.forEach(HunterEntity::discard);
                profiles.forEach(profile -> data.allHunterProfiles().remove(profile));
                data.allPlayerProfiles().removeIf(profile -> players.contains(profile.playerId));
                carrier.hg$setServices(prior);
                carrier.hg$setQuarantinedServices(quarantine);
                data.setDirty();
            } finally {
                countryCache.put(server, priorCountries);
            }
        }
    }
}
