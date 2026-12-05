package com.huntersandgates.test;

import com.huntersandgates.monster.trial.AdaptiveTrialProfile;
import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.gate.AdaptiveTrialSocietyRewards;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;

/** Admission controls exercise genuine native contracts and preserve existing paid ownership. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAdaptiveOperationsGameTests {
    private static final String BATCH = "huntersgates_adaptive_native_operations";
    private static final ResourceLocation ORDINARY = ResourceLocation.parse("huntersgates:ore_gallery_trial");

    @BeforeBatch(batch = BATCH) public static void prepare(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = BATCH) public static void restore(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void actualNativeMiningDeploymentAndHelperContractsKeepPracticeOutsideTheirAdmissions(GameTestHelper helper) {
        long began = System.nanoTime(); boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            helper.assertTrue(System.nanoTime() - began < TimeUnit.SECONDS.toNanos(90), "The actual original Society capital must initialize within the fixture bound");
            if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
            done[0] = true;
            try (var fixture = new Fixture(helper)) { fixture.run(); }
            catch (Exception failure) { throw new IllegalStateException("Original Adaptive operation admission failed", failure); }
            helper.succeed();
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyGateRightsGameTests.Fixture civic;
        final List<SocietyHunterProfile> created = new ArrayList<>();
        final List<GuildData> deployed = new ArrayList<>();
        final Map<TestHunters, DatapackGateEntity> pending = new LinkedHashMap<>();
        final CompoundTag proof = new CompoundTag();
        TestHunters owner, visitor;
        boolean closed;

        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            civic = new NativeSocietyGateRightsGameTests.Fixture(helper);
        }
        void run() throws Exception {
            owner = player(); visitor = player();
            var guild = civic.guild(owner);
            for (int i = 0; i < 3; i++) {
                var member = hunter("Existing B guild member " + i, guild);
                var roster = new GuildHunter(member.hunterId, member.name, member.rank, member.hunterClass);
                roster.status = "idle"; guild.hunters.add(roster); guild.teams.getFirst().memberIds.add(member.hunterId);
            }
            var npcGuild = civic.guilds.createGuild("Adaptive NPC control " + UUID.randomUUID().toString().substring(0, 8),
                    UUID.randomUUID(), "Existing autonomous master");
            helper.assertTrue(npcGuild != null, "Original guild owner creates the controlled NPC guild prerequisite");
            civic.createdGuilds.add(npcGuild); npcGuild.level = 10;
            var npcProfile = new SocietyGuildProfile(npcGuild.id, "hg_adaptive_npc_" + npcGuild.id, GuildStrategy.ECONOMIC, 1_000_000, 90);
            npcProfile.targetRosterSize = 50; civic.data.putProfile(npcProfile); civic.countries.registerGuild(npcGuild.id, 0);
            civic.data.getOrCreateGuildEconomyAccount(npcGuild.id).treasury = 1_000_000;

            // Establish a real paid claim before this unbound manual gate is offered as practice.
            var retained = gate(null, owner); long opening = GuildTreasuryManager.balance(guild, civic.data);
            civic.claim(owner, guild, retained);
            long paid = opening - GuildTreasuryManager.balance(guild, civic.data);
            var reserved = civic.operation(retained).save(); var originalGate = retained.getPersistentData().copy();
            helper.assertTrue(paid > 0 && civic.operation(retained).reserve > 0 && GuildGateHelper.isGateReserved(retained)
                            && AdaptiveTrialSocietyRewards.hasOriginalOperation(retained),
                    "The original treasury, mining owner and positive native reserve establish a genuine paid preexisting operation");
            var blocked = DatapackDungeonGateHandler.bindSelection(owner.player, retained, AdaptiveTrialProfile.DUNGEON, ProceduralDungeonRank.D);
            helper.assertTrue(DatapackDungeonGateHandler.binding(retained).isEmpty()
                            && DatapackDungeonGateHandler.isAwaitingSelection(retained)
                            && originalGate.equals(retained.getPersistentData()) && reserved.equals(civic.operation(retained).save())
                            && GuildTreasuryManager.balance(guild, civic.data) == opening - paid,
                    "Practice selection cannot reinterpret the exact paid native operation or its reserved stock: " + blocked);
            var accepted = DatapackDungeonGateHandler.bindSelection(owner.player, retained, ORDINARY, ProceduralDungeonRank.D);
            helper.assertTrue(DatapackDungeonGateHandler.binding(retained).filter(ORDINARY::equals).isPresent()
                            && reserved.equals(civic.operation(retained).save()) && GateOperationsManager.isOwnedBy(retained, guild),
                    "The same original owned gate retains ordinary selection and its exact native mining identity: " + accepted);
            proof.putLong("real_preexisting_claim_paid", paid); proof.put("retained_native_operation", reserved);

            var practice = gate(AdaptiveTrialProfile.DUNGEON, owner);
            var ordinaryCandidate = gate(ORDINARY, owner);
            helper.assertTrue(selector("com.nexshey.huntersociety.gate.GateWorldRuntime", "isAvailableForNpcRaid", ordinaryCandidate)
                            && selector("com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", "canClaimForIndependentRaid", ordinaryCandidate),
                    "Both actual native autonomous selectors accept the ordinary unowned same-rank control");
            helper.assertTrue(!selector("com.nexshey.huntersociety.gate.GateWorldRuntime", "isAvailableForNpcRaid", practice)
                            && !selector("com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", "canClaimForIndependentRaid", practice),
                    "Both transformed original selectors refuse the exact manually selected practice identity");

            var humanBefore = guild.save(helper.getLevel().registryAccess());
            var npcBefore = npcGuild.save(helper.getLevel().registryAccess());
            var profileBefore = profiles(); var gateBefore = practice.getPersistentData().copy();
            long humanFunds = GuildTreasuryManager.balance(guild, civic.data), npcFunds = GuildTreasuryManager.balance(npcGuild, civic.data);
            civic.near(owner.player, practice);
            String claim = GateOperationsManager.claim(owner.player, guild, practice.getStringUUID(), civic.guilds);
            String deploy = GateOperationsManager.deploy(owner.player, guild, practice.getStringUUID(), guild.teams.getFirst().id.toString(), civic.guilds);
            boolean npcClaim = GateOperationsManager.claimForNpc(civic.server, npcGuild, npcProfile, practice);
            helper.assertTrue(claim.equals(AdaptiveTrialSocietyRewards.OPERATIONS_BLOCKED)
                            && deploy.equals(AdaptiveTrialSocietyRewards.OPERATIONS_BLOCKED) && !npcClaim
                            && civic.data.getGateMiningOperation(practice.getUUID()) == null
                            && humanBefore.equals(guild.save(helper.getLevel().registryAccess()))
                            && npcBefore.equals(npcGuild.save(helper.getLevel().registryAccess()))
                            && profileBefore.equals(profiles()) && gateBefore.equals(practice.getPersistentData())
                            && humanFunds == GuildTreasuryManager.balance(guild, civic.data)
                            && npcFunds == GuildTreasuryManager.balance(npcGuild, civic.data)
                            && !GuildGateHelper.isGateReserved(practice) && !GateEntryManager.isOccupied(practice),
                    "Genuine eligible mining/deployment callers cannot debit or reserve practice, alter native rosters, or create an abstract reserve");

            helper.assertTrue(GateOperationsManager.claimForNpc(civic.server, npcGuild, npcProfile, ordinaryCandidate)
                            && GateOperationsManager.isOwnedBy(ordinaryCandidate, npcGuild)
                            && civic.operation(ordinaryCandidate).reserve > 0
                            && GuildTreasuryManager.balance(npcGuild, civic.data) < npcFunds,
                    "The same funded original NPC guild still pays for its ordinary native mining claim");
            proof.putLong("ordinary_npc_claim_paid", npcFunds - GuildTreasuryManager.balance(npcGuild, civic.data));
            proof.put("ordinary_native_npc_operation", civic.operation(ordinaryCandidate).save());

            var deploymentGate = gate(ORDINARY, owner); civic.near(owner.player, deploymentGate); deployed.add(guild);
            String launched = GateOperationsManager.deploy(owner.player, guild, deploymentGate.getStringUUID(), guild.teams.getFirst().id.toString(), civic.guilds);
            var deployment = guild.getDeploymentForTeam(guild.teams.getFirst().id);
            helper.assertTrue(deployment != null && deployment.gateEntityUUID.equals(deploymentGate.getStringUUID())
                            && GuildGateHelper.isGateReserved(deploymentGate) && GateEntryManager.isOccupied(deploymentGate)
                            && guild.teams.getFirst().memberIds.stream().allMatch(id -> "deployed".equals(guild.getHunter(id).status)),
                    "The same idle, naturally bounded B roster creates its real native ordinary deployment and reservation: " + launched);
            proof.putUUID("actual_ordinary_deployment", deployment.id);
            String recalled = GateOperationsManager.recall(owner.player, guild, deployment.id.toString(), civic.guilds);
            helper.assertTrue(guild.getDeploymentForTeam(guild.teams.getFirst().id) == null
                            && !GuildGateHelper.isGateReserved(deploymentGate) && !GateEntryManager.isOccupied(deploymentGate),
                    "Original recall and occupancy cleanup remain available after the real ordinary deployment: " + recalled);

            // Explicit existing, available helpers. Only the native service chooses
            // and reserves the actual contract identities used by the positive control.
            for (int i = 0; i < 8; i++) hunter("Existing B public helper " + i, null);
            var helperGate = gate(ORDINARY, visitor);
            helperControls(practice, helperGate);
            var output = Path.of("adaptive-native-proof", "operations-" + owner.player.getUUID()); Files.createDirectories(output);
            proof.putUUID("practice_gate", practice.getUUID()); proof.putBoolean("original_helper_contract_control", true);
            NbtIo.writeCompressed(proof, output.resolve("result.nbt"));
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_ADAPTIVE_OPERATIONS claimPaid={} npcClaimPaid={} deployment={} helperContracts={} proof={}",
                    paid, proof.getLong("ordinary_npc_claim_paid"), deployment.id, proof.getInt("real_helper_contracts"), output);
        }

        void helperControls(DatapackGateEntity practice, DatapackGateEntity ordinary) {
            civic.near(visitor.player, practice);
            var nativePlayer = visitor.player.getPersistentData().copy(); var originalGate = practice.getPersistentData().copy();
            var originalProfiles = profiles(); long wallet = PlayerGuildFunds.balance(visitor.player);
            for (String action : List.of("guild_help", "public_team", "confirm_public_team")) {
                GateEntryManager.handleAction(visitor.player, practice.getStringUUID(), action);
                helper.assertTrue(nativePlayer.equals(visitor.player.getPersistentData()) && originalGate.equals(practice.getPersistentData())
                                && originalProfiles.equals(profiles()) && PlayerGuildFunds.balance(visitor.player) == wallet
                                && !visitor.state().dungeoning && !GateEntryManager.isOccupied(practice),
                        "Practice " + action + " cannot create a helper contract, charge a wallet, or alter native entry state");
            }
            String remote = GateEntryManager.startRemoteMatchmaking(visitor.player, practice.getStringUUID());
            helper.assertTrue(remote.equals(AdaptiveTrialRuntime.NPC_HELPERS_BLOCKED)
                            && nativePlayer.equals(visitor.player.getPersistentData()) && originalProfiles.equals(profiles())
                            && PlayerGuildFunds.balance(visitor.player) == wallet,
                    "The actual remote helper-search owner also refuses practice before reservation or payment");

            civic.near(visitor.player, ordinary); pending.put(visitor, ordinary);
            GateEntryManager.handleAction(visitor.player, ordinary.getStringUUID(), "public_team");
            var rows = visitor.player.getPersistentData().getList("hs_gate_pending_helpers", Tag.TAG_COMPOUND);
            var assessment = GateEntryManager.buildSnapshot(visitor.player, ordinary, "");
            helper.assertTrue(!rows.isEmpty() && rows.size() >= assessment.getInt("publicMinimumHunters")
                            && assessment.getBoolean("publicPartySelected") && assessment.getBoolean("publicPartyReady"),
                    "The same original native public-helper selector can actually choose a ready ordinary contract: " + assessment);
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getCompound(i); helper.assertTrue(row.hasUUID("id"), "Original pending helper row carries its native UUID");
                var profile = civic.data.getHunterProfile(row.getUUID("id"));
                helper.assertTrue(profile != null && profile.isIndependent()
                                && profile.publicContractReservationMatches(visitor.player.getUUID(), ordinary.getUUID())
                                && profile.hasActivePublicContractReservation(helper.getLevel().getGameTime()),
                        "Only the actual original helper owner reserves each selected identity");
            }
            proof.putInt("real_helper_contracts", rows.size()); proof.put("original_reserved_helpers", rows.copy());
            helper.assertTrue(PlayerGuildFunds.balance(visitor.player) == wallet && !visitor.state().dungeoning,
                    "This positive control claims real contract reservation, not unobserved admission fees or dungeon entry");
            GateEntryManager.handleAction(visitor.player, ordinary.getStringUUID(), "cancel");
            pending.remove(visitor);
            helper.assertTrue(!visitor.player.getPersistentData().hasUUID("hs_gate_pending_gate")
                            && originalProfiles.equals(profiles()) && PlayerGuildFunds.balance(visitor.player) == wallet,
                    "Original cancellation releases exactly those native helper reservations without rewards or a fee");
        }

        TestHunters player() {
            var value = TestHunters.opposing(helper); civic.players.add(value); value.observeNativePresences();
            value.player.setGameMode(GameType.SURVIVAL);
            value.player.connection.getConnection().setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(civic.server.registryAccess(), value.player.connection.getConnectionType())), value.player.connection);
            value.acknowledgeNativeTeleports();
            value.state().HunterRank = 4; value.state().ranking = "B"; value.state().Level = 60; value.state().golds = 1_000_000;
            value.player.setNoGravity(true);
            value.player.connection.teleport(civic.fixtureOrigin.getX() + .5, civic.fixtureOrigin.getY(), civic.fixtureOrigin.getZ() + .5, 0, 0);
            value.acknowledgeNativeTeleports();
            civic.data.getOrCreatePlayerProfile(value.player.getUUID());
            civic.countries.enroll(value.player.getUUID(), true, "", value.player.getX(), value.player.getZ(), true, null, civic.cycle());
            CivicService.registerPlayer(value.player);
            helper.assertTrue(civic.server.getPlayerList().getPlayer(value.player.getUUID()) == value.player
                            && civic.state.registration(value.player.getUUID()) != null && !value.player.isCreative(),
                    "Actual native login and original licence precede every measured operation");
            return value;
        }
        SocietyHunterProfile hunter(String name, GuildData guild) {
            var value = new SocietyHunterProfile(UUID.randomUUID(), guild == null ? null : guild.id, name, "B", "Fighter");
            value.level = HunterProgressionRules.naturalMaxLevel(value.rank); value.potential = 100;
            HunterProgressionRules.ensureAwakeningPowerModel(value); HunterProgressionRules.recalculatePower(value);
            value.marketGold = 100_000; value.greed = 20; value.aggression = 0;
            if (guild == null) value.markIndependent(); else value.joinGuild(guild.id, civic.cycle());
            civic.data.putHunterProfile(value); created.add(value);
            civic.countries.enroll(value.hunterId, false, "", civic.fixtureOrigin.getX(), civic.fixtureOrigin.getZ(), true, null, civic.cycle());
            helper.assertTrue(value.isAvailable() && (guild != null || value.isAvailableForPublicContract(helper.getLevel().getGameTime())),
                    "Controlled prerequisites remain inside the native B rank, availability, and public-contract policy");
            return value;
        }
        DatapackGateEntity gate(ResourceLocation definition, TestHunters actor) {
            var value = SololevelingModEntities.DATAPACK_GATE.get().create(helper.getLevel()); helper.assertTrue(value != null, "Original datapack gate exists");
            value.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(1 + civic.gates.size() % 3, 0, 0)));
            value.setNoGravity(true); value.setNoAi(true); DatapackDungeonGateHandler.initializeSpawn(value, MobSpawnType.SPAWN_EGG);
            helper.assertTrue(helper.getLevel().addFreshEntity(value) && DatapackDungeonGateHandler.isManual(value)
                            && DatapackDungeonGateHandler.isAwaitingSelection(value)
                            && GuildGateHelper.findGate(helper.getLevel(), value.getUUID()) == value,
                    "Native manual selection and original server gate lookup use the same real entity");
            civic.gates.add(value); civic.near(actor.player, value);
            if (definition != null) {
                var result = DatapackDungeonGateHandler.bindSelection(actor.player, value, definition, ProceduralDungeonRank.D);
                helper.assertTrue(DatapackDungeonGateHandler.binding(value).filter(definition::equals).isPresent(), "Actual manual selection: " + result);
            }
            return value;
        }
        Map<UUID, CompoundTag> profiles() {
            var result = new LinkedHashMap<UUID, CompoundTag>();
            helper.assertTrue(civic.data.allHunterProfiles().size() <= 4096, "The native profile comparison stays within its explicit fixture bound");
            for (var profile : civic.data.allHunterProfiles()) result.put(profile.hunterId, profile.save());
            return result;
        }
        boolean selector(String className, String name, Entity gate) throws ReflectiveOperationException {
            Method method = Class.forName(className).getDeclaredMethod(name, Entity.class, GuildSavedData.class); method.setAccessible(true);
            return (boolean) method.invoke(null, gate, civic.guilds);
        }
        @Override public void close() throws Exception {
            if (closed) return; closed = true;
            try {
                for (var entry : pending.entrySet()) if (!entry.getValue().isRemoved()) {
                    civic.near(entry.getKey().player, entry.getValue());
                    GateEntryManager.handleAction(entry.getKey().player, entry.getValue().getStringUUID(), "cancel");
                }
                if (owner != null) for (var guild : deployed) for (var deployment : List.copyOf(guild.deployments))
                    GateOperationsManager.recall(owner.player, guild, deployment.id.toString(), civic.guilds);
                for (var profile : created) { HunterPresenceManager.clearProfile(civic.server, profile); civic.data.allHunterProfiles().remove(profile); }
            } finally { civic.close(); }
        }
    }
    private NativeSocietyAdaptiveOperationsGameTests() {}
}
