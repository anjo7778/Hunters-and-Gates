package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.civic.GateRightsState.Authority;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.huntersandgates.society.civic.GateRightsState.Ownership;
import com.huntersandgates.society.civic.GateRightsState.Restriction;
import com.huntersandgates.society.gate.GateAccessService;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.PlayerGuildRole;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.gate.GateRaidPartyManager;
import com.nexshey.huntersociety.gameplay.HunterSocietyGameRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.SololevelingModVariables;

/**
 * Pinned native authorization, ownership, payment, readiness and persistence contracts.
 * The entry/clear test explicitly instruments the native confirmation and recorded-clear
 * boundaries; it does not stand in for generated-dungeon, combat or rendered acceptance.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGateRightsGameTests {
    private static final String BATCH = "huntersgates_gate_rights";
    // GameTestServer can advance hundreds of ticks while asynchronous entity
    // chunk loading catches up. Only fixture preparation receives this budget.
    private static final int PREPARATION_TIMEOUT_TICKS = 9_000;
    private static final Map<Long, Boolean> ORIGINAL_FORCED_CHUNKS = new LinkedHashMap<>();

    @BeforeBatch(batch = BATCH)
    public static void loadTheActualCivicFixtureRegion(ServerLevel level) {
        var city = new CountryState(56, new CountryConfig(1, 65_536, 0)).country(0).cities().getFirst();
        ChunkPos center = new ChunkPos(new BlockPos(city.x(), 80, city.z()));
        for (int x = center.x - 1; x <= center.x + 1; x++) {
            for (int z = center.z - 1; z <= center.z + 1; z++) {
                long key = ChunkPos.asLong(x, z);
                ORIGINAL_FORCED_CHUNKS.put(key, level.getForcedChunks().contains(key));
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
    }

    @AfterBatch(batch = BATCH)
    public static void restoreTheFixtureRegionTickets(ServerLevel level) {
        for (var entry : ORIGINAL_FORCED_CHUNKS.entrySet()) {
            if (!entry.getValue()) {
                ChunkPos position = new ChunkPos(entry.getKey());
                level.setChunkForced(position.x, position.z, false);
            }
        }
        ORIGINAL_FORCED_CHUNKS.clear();
    }

    @FunctionalInterface
    private interface PreparedTest {
        void run(Fixture fixture) throws Exception;
    }

    private static int readyFixtureChunks(ServerLevel level) {
        int ready = 0;
        for (long chunk : ORIGINAL_FORCED_CHUNKS.keySet()) {
            BlockPos center = new ChunkPos(chunk).getMiddleBlockPosition(80);
            if (level.areEntitiesLoaded(chunk) && level.isPositionEntityTicking(center)) ready++;
        }
        return ready;
    }

    private static void withReadyFixture(GameTestHelper helper, PreparedTest test) {
        awaitReadyFixture(helper, helper.getTick(), test);
    }

    private static void awaitReadyFixture(GameTestHelper helper, long preparationTick, PreparedTest test) {
        helper.assertTrue(!ORIGINAL_FORCED_CHUNKS.isEmpty(), "The batch must prepare its actual capital region");
        int ready = readyFixtureChunks(helper.getLevel());
        if (ready != ORIGINAL_FORCED_CHUNKS.size()) {
            // FULL block chunks do not guarantee that native entity UUID lookup
            // and ticking are ready. Do not create actors or swap saved state yet.
            helper.assertTrue(helper.getTick() - preparationTick < PREPARATION_TIMEOUT_TICKS,
                    "The capital fixture chunks become loaded and entity-ticking before actors are created: ready="
                            + ready + "/" + ORIGINAL_FORCED_CHUNKS.size());
            helper.runAfterDelay(1, () -> awaitReadyFixture(helper, preparationTick, test));
            return;
        }
        try (Fixture fixture = new Fixture(helper)) {
            test.run(fixture);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("Native gate-rights fixture failed: " + failure, failure);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void publicUnclaimedGatePreservesNaturalFreeIndependentSolo(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var visitor = f.player(true);
            Entity gate = f.gate();
            long wallet = PlayerGuildFunds.balance(visitor.player);
            helper.assertTrue(f.state.gateRights().grants().isEmpty()
                            && f.guilds.getGuildForPlayer(visitor.player.getUUID()) == null
                            && GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed()
                            && GateEntryManager.buildSnapshot(visitor.player, gate, "").getBoolean("soloAllowed"),
                    "A naturally qualified independent Hunter needs no new permit or guild on a public unclaimed gate");
            GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), "solo");
            var session = visitor.player.getPersistentData();
            helper.assertTrue(session.hasUUID("hs_active_gate") && gate.getUUID().equals(session.getUUID("hs_active_gate"))
                            && session.getString("hs_active_gate_party_type").equals("SOLO")
                            && !session.hasUUID("hs_active_gate_guild")
                            && !session.getBoolean("hs_active_gate_permit_refund_pending")
                            && !GateOperationsManager.isOwnedGate(gate) && PlayerGuildFunds.balance(visitor.player) == wallet,
                    "The actual native public solo action begins freely without inventing guild membership or ownership");
            finish(visitor.player, f.guilds);
            f.assertNoEntry(visitor.player, gate, wallet, "Native cleanup closes the unconfirmed public transaction without a charge");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void foreignDirectActionsCannotSpendGoldOrAllocateNativeRaidState(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(false);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            visitor.state().golds = 200_000;
            visitor.player.getInventory().add(new ItemStack(Items.EMERALD, 7));
            ListTag inventory = visitor.player.getInventory().save(new ListTag()).copy();
            CompoundTag ownership = f.operation(gate).save();
            var before = GateEntryManager.buildSnapshot(visitor.player, gate, "");
            helper.assertTrue(!before.getBoolean("soloAllowed") && before.getLong("soloPermitCost") > 0,
                    "The actual underqualified native visitor would need the paid solo path if entry were lawful");
            for (String action : List.of("solo_permit", "solo", "guild_help", "public_team", "confirm_public_team",
                    "start_player_party", "join_occupied")) {
                GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), action);
                f.assertNoEntry(visitor.player, gate, 200_000,
                        "A direct native " + action + " packet cannot bypass the foreign owner's permission");
            }
            Method begin = GateEntryManager.class.getDeclaredMethod("beginRaid", ServerPlayer.class, Entity.class,
                    GuildData.class, List.class, String.class, GuildSavedData.class, long.class);
            begin.setAccessible(true);
            begin.invoke(null, visitor.player, gate, null, List.of(), "SOLO", f.guilds, before.getLong("soloPermitCost"));
            f.assertNoEntry(visitor.player, gate, 200_000,
                    "The fresh native transaction boundary also denies before preparation or debit when called without the menu dispatcher");
            helper.assertTrue(ownership.equals(f.operation(gate).save())
                            && inventory.equals(visitor.player.getInventory().save(new ListTag()))
                            && guild.deployments.isEmpty(),
                    "Denied native action packets preserve mining ownership, inventory and helper deployments");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void explicitGuildGrantOpensNativePromptWithoutConveyingOwnership(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            long wallet = PlayerGuildFunds.balance(visitor.player);
            int prompts = prompts().size();
            helper.assertTrue(Boolean.TRUE.equals(GateEntryManager.beforeGateEntry(helper.getLevel(), gate, visitor.player))
                            && prompts().size() == prompts,
                    "Foreign ownership denies a new interaction before the native prompt token is created");
            helper.assertTrue(!GateAccessService.grant(visitor.player, gate, visitor.player.getUUID(), Mode.BOTH, 3).ok(),
                    "A guildless recipient cannot issue itself the native owner's permission");
            helper.assertTrue(GateAccessService.grant(owner.player, gate, visitor.player.getUUID(), Mode.SOLO, 3).ok(),
                    "The real native guild master issues a gate-specific solo grant");
            helper.assertTrue(Boolean.TRUE.equals(GateEntryManager.beforeGateEntry(helper.getLevel(), gate, visitor.player))
                            && prompts().size() == prompts + 1,
                    "The scoped ownership redirect reaches the native prompt instead of bypassing entry preparation");
            helper.assertTrue(GateOperationsManager.isOwnedBy(gate, guild)
                            && f.guilds.getGuildForPlayer(visitor.player.getUUID()) == null
                            && !GateEntryManager.buildSnapshot(visitor.player, gate, "").getBoolean("ownedByGuild")
                            && GuildGateHelper.isGateReserved(gate),
                    "Permission leaves native ownership, truthful snapshot ownership, guildlessness and reservation intact");
            f.assertNoEntry(visitor.player, gate, wallet, "Opening the prompt cannot start or charge a raid");
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.PARTY).allowed(),
                    "A SOLO grant cannot authorize a PARTY transaction");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nearbyRaidPlanUsesOnlyVisibleNativeRankAndPermittedSquad(GameTestHelper helper) {
        withReadyFixture(helper,f->{
            var owner=f.player(true);var visitor=f.player(true);
            var guild=f.guild(owner);f.guild(visitor);
            Entity gate=f.gate();
            // Set the final fixture position BEFORE native claim. The pinned
            // persistentOperation ownership lookup synchronizes operation x/y/z
            // to the actual gate, so moving after claim invalidated the snapshot.
            gate.setPos(gate.getX(),310,gate.getZ());f.claim(owner,guild,gate);
            f.near(owner.player,gate);f.near(visitor.player,gate);
            var member=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),guild.id,
                    "HG planning NPC","S","Fighter");
            member.power=250000;member.combatFatigue=0;
            member.status=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE;
            f.data.putHunterProfile(member);
            guild.hunters.add(new net.solocraft.guild.GuildHunter(member.hunterId,member.name,member.rank,member.hunterClass));
            guild.teams.getFirst().memberIds.add(member.hunterId);
            try{
                int rank=DungeonExpansionCompatibility.gateRank(gate);
                long wallet=PlayerGuildFunds.balance(owner.player);
                var before=member.save();var ownership=f.operation(gate).save();
                var report=com.huntersandgates.society.raid.NativeTacticalRaidAdviser.describeNearby(owner.player,gate);
                helper.assertTrue(report.getFirst().contains("("+rank+"). Interior unscouted.")
                                &&report.stream().anyMatch(line->line.contains("of 1 registered Hunters"))
                                &&report.stream().anyMatch(line->line.contains("Conservative hypothetical risk"))
                                &&report.stream().anyMatch(line->line.contains("Enemy types, boss mechanics, layout and exits are not observed")),
                        "A lawful visible native gate exposes rank and a separately saved squad, not hidden interior information");
                boolean denied=false;
                try{com.huntersandgates.society.raid.NativeTacticalRaidAdviser.describeNearby(visitor.player,gate);}
                catch(IllegalArgumentException expected){denied=true;}
                helper.assertTrue(denied,"A foreign guild master without party entry permission cannot request this planning report");
                f.assertNoEntry(owner.player,gate,wallet,"Planning never creates native entry or charges gold");
                helper.assertTrue(before.equals(member.save()),
                        "Exterior assessment preserves the actual Hunter profile");
                helper.assertTrue(ownership.equals(f.operation(gate).save()),
                        "Exterior assessment preserves the fully synchronized native mining operation");
                helper.assertTrue(guild.deployments.isEmpty(),
                        "Exterior assessment never creates native deployments");
                owner.player.setPos(gate.getX()+17,gate.getY(),gate.getZ());
                denied=false;
                try{com.huntersandgates.society.raid.NativeTacticalRaidAdviser.describeNearby(owner.player,gate);}
                catch(IllegalArgumentException expected){denied=true;}
                helper.assertTrue(denied,"A remote gate does not supply a fresh exterior observation");
            }finally{f.data.allHunterProfiles().remove(member);}
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeGuildlessSoloEntryCommitAndRecordedClearBoundariesPreserveOwnership(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            Ownership ownership = f.ownership(gate);
            int gateRank = DungeonExpansionCompatibility.gateRank(gate);
            long wallet = PlayerGuildFunds.balance(visitor.player);
            helper.assertTrue(GateAccessService.grant(owner.player, gate, visitor.player.getUUID(), Mode.SOLO, 3).ok()
                            && GateEntryManager.buildSnapshot(visitor.player, gate, "").getBoolean("soloAllowed"),
                    "The independent visitor satisfies the unchanged native solo assessment and receives lawful entry");
            GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), "solo");
            var session = visitor.player.getPersistentData();
            helper.assertTrue(session.hasUUID("hs_active_gate") && session.getUUID("hs_active_gate").equals(gate.getUUID())
                            && session.getString("hs_active_gate_party_type").equals("SOLO")
                            && !session.hasUUID("hs_active_gate_guild") && !session.getBoolean("hs_active_gate_entered")
                            && gate.getPersistentData().getBoolean("hs_gate_entry_pending"),
                    "The real native solo action and portal interaction create the independent pending transaction");
            helper.assertTrue(PlayerGuildFunds.balance(visitor.player) == wallet && !GateEntryManager.isOccupied(gate),
                    "A naturally qualified solo starts free and does not claim occupancy before confirmation");

            // A boundary contract: no dungeon generation or combat is simulated by this invocation.
            confirm(visitor.player, gate, f.guilds, helper.getLevel().getGameTime());
            helper.assertTrue(session.getBoolean("hs_active_gate_entered") && GateEntryManager.isOccupied(gate)
                            && !gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                            && ownership.equals(f.ownership(gate)) && GateOperationsManager.isOwnedBy(gate, guild),
                    "The native confirmation owner commits raid occupancy without transferring mining rights");
            helper.assertTrue(GateAccessService.revoke(owner.player, gate, visitor.player.getUUID()).ok()
                            && GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Revoking future entry cannot strand the already confirmed independent raid");

            // Exercise the real recorded-clear consumer, not a combat or generated-dungeon claim.
            long before = f.data.getPlayerProfile(visitor.player.getUUID()).soloGateClears;
            GuildGateHelper.markGateCleared(helper.getLevel(), gate.getUUID().toString());
            finish(visitor.player, f.guilds);
            var profile = f.data.getPlayerProfile(visitor.player.getUUID());
            helper.assertTrue(profile.soloGateClears == before + 1 && profile.highestSoloGateRank == gateRank
                            && profile.partyGateClears == 0 && !session.hasUUID("hs_active_gate")
                            && f.guilds.getGuildForPlayer(visitor.player.getUUID()) == null,
                    "The native recorded-clear boundary credits exactly one guildless solo and closes its native session");
            finish(visitor.player, f.guilds);
            helper.assertTrue(profile.soloGateClears == before + 1,
                    "Replaying native cleanup after the session ended cannot grant another completed solo");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeRaidReconnaissanceObservesOnlyCurrentOwnedHelperTargets(GameTestHelper helper) {
        withReadyFixture(helper,f->{
            var viewer=f.player(true);var foreign=f.player(true);
            var guild=f.guild(viewer);var gate=f.gate();
            gate.setPos(gate.getX(),250,gate.getZ());f.near(viewer.player,gate);
            var profile=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),guild.id,"HG recon Hunter","S","Fighter");
            profile.level=65;profile.power=10000;profile.awakeningPower=10000;profile.powerCeiling=20000;profile.potential=50;
            profile.status=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE;
            profile.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.IDLE;
            f.data.putHunterProfile(profile);
            var row=new net.solocraft.guild.GuildHunter(profile.hunterId,profile.name,profile.rank,profile.hunterClass);
            row.status="idle";guild.hunters.add(row);
            var session=viewer.player.getPersistentData();
            net.minecraft.world.entity.monster.Husk target=null;
            try{
                var begin=GateEntryManager.class.getDeclaredMethod("beginRaid",ServerPlayer.class,Entity.class,
                        GuildData.class,List.class,String.class,GuildSavedData.class,long.class);
                begin.setAccessible(true);
                begin.invoke(null,viewer.player,gate,guild,List.of(row),"GUILD_PARTY",f.guilds,0L);
                helper.assertTrue(session.hasUUID("hs_active_gate")&&!session.getBoolean("hs_active_gate_entered"),
                        "Actual native admission first creates the pending raid session");
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,helper.getLevel().getGameTime())==null,
                        "Pending entry cannot open reconnaissance");
                // Controlled native confirmation boundary, not a generated interior.
                viewer.player.setPos(gate.getX(),gate.getY()+40,gate.getZ());
                long now=helper.getLevel().getGameTime();
                confirm(viewer.player,gate,f.guilds,now);
                var report=com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,now);
                helper.assertTrue(report!=null&&report.sightings().isEmpty()&&report.session().gate().equals(gate.getUUID()),
                        "Actual native entry confirmation creates an empty session-private record");
                // Boundary probes on the actual session's saved extension. These
                // are not evidence of a generated expansion interior.
                String proofKey="huntersgates_raid_recon_instance_v1";
                var proof=session.getCompound(proofKey).copy();
                helper.assertTrue(session.contains(proofKey,Tag.TAG_COMPOUND)&&!proof.contains("instance"),
                        "Ordinary portal confirmation records the exact session without inventing a generated instance");
                helper.assertTrue(!session.contains(com.huntersandgates.society.raid.NativeRaidTraversal.KEY)
                                &&com.huntersandgates.society.raid.NativeRaidTraversal.describe(viewer.player).getFirst()
                                .contains("No verified generated dungeon return trail"),
                        "Ordinary portal confirmation cannot invent generated-instance traversal evidence");
                session.remove(proofKey);
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,now)==null,
                        "An old or missing instance proof cannot be silently adopted");
                session.put(proofKey,proof.copy());
                session.putString("slr_dungeon_instance",UUID.randomUUID().toString());
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,now)==null,
                        "A different native dungeon binding cannot read the ordinary portal session's report");
                session.remove("slr_dungeon_instance");
                var wrong=proof.copy();wrong.putUUID("gate",UUID.randomUUID());session.put(proofKey,wrong);
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,now)==null,
                        "Saved proof cannot authorize another native gate session");
                session.put(proofKey,proof);
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,now)!=null,
                        "Restored exact ordinary session proof remains readable");
                var spawn=GateEntryManager.class.getDeclaredMethod("spawnRaidHelpers",ServerPlayer.class,GuildSavedData.class);
                spawn.setAccessible(true);spawn.invoke(null,viewer.player,f.guilds);
                var roster=session.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
                helper.assertTrue(roster.size()==1&&roster.getCompound(0).hasUUID("id"),
                        "The actual native helper transaction supplies a physical roster");
                var body=(net.solocraft.entity.HunterEntity)helper.getLevel().getEntity(roster.getCompound(0).getUUID("id"));
                helper.assertTrue(body!=null&&body.isAlive(),"The native helper body is loaded");
                body.setPos(viewer.player.getX()+2,viewer.player.getY(),viewer.player.getZ());body.setNoGravity(true);body.setNoAi(false);
                target=net.minecraft.world.entity.EntityType.HUSK.create(helper.getLevel());
                helper.assertTrue(target!=null,"Native hostile fixture exists");
                target.setNoAi(true);target.setNoGravity(true);target.setPos(body.getX()+2,body.getY(),body.getZ());
                helper.assertTrue(helper.getLevel().addFreshEntity(target),"Actual hostile body enters loaded level");
                body.setTarget(target);
                var tick=GateEntryManager.class.getDeclaredMethod("tickRaidSquad",ServerPlayer.class,long.class);
                tick.setAccessible(true);
                long sampleTick=now+(20-now%20)%20;
                var before=profile.save();
                tick.invoke(null,viewer.player,sampleTick);
                report=com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,sampleTick);
                helper.assertTrue(report!=null&&report.sightings().size()==1&&report.sightings().getFirst().entity().equals(target.getUUID())
                                &&report.sightings().getFirst().type().equals("minecraft:husk")
                                &&report.sightings().getFirst().nativeThreatPercent()==100,
                        "Native squad tick records only the actually selected and visible hostile");
                byte[] evidence=session.getByteArray(com.huntersandgates.society.raid.NativeRaidRecon.KEY).clone();
                tick.invoke(null,viewer.player,sampleTick);
                helper.assertTrue(java.util.Arrays.equals(evidence,session.getByteArray(com.huntersandgates.society.raid.NativeRaidRecon.KEY))
                                &&before.equals(profile.save()),
                        "Repeated sighting neither duplicates an enemy nor changes the native Hunter profile");
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRecon.current(foreign.player,sampleTick)==null,
                        "Another player cannot obtain this session's reconnaissance");
                f.near(viewer.player,gate);
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,sampleTick)==null,
                        "A surface return near the origin immediately hides the report");
                finish(viewer.player,f.guilds);
                helper.assertTrue(!session.contains(com.huntersandgates.society.raid.NativeRaidRecon.KEY)
                                &&!session.contains(proofKey),
                        "Native session completion releases both the scoped report and its instance proof");
            }finally{
                if(target!=null)target.discard();
                if(session.hasUUID("hs_active_gate"))finish(viewer.player,f.guilds);
                f.data.allHunterProfiles().removeIf(p->p.hunterId.equals(profile.hunterId));
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeAssaultSelectionProtectsWoundedPartyWithoutChangingBodyguardQuery(GameTestHelper helper){
        withReadyFixture(helper,f->{
            NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            var services=SocietyServices.state(f.server);
            services.autonomousTactics(false);
            var viewer=f.player(true);var guild=f.guild(viewer);var gate=f.gate();
            gate.setPos(gate.getX(),250,gate.getZ());f.near(viewer.player,gate);
            var profiles=new ArrayList<com.nexshey.huntersociety.data.SocietyHunterProfile>();
            var rows=new ArrayList<net.solocraft.guild.GuildHunter>();
            for(int i=0;i<4;i++){
                var p=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),guild.id,"HG assault "+i,"S","Fighter");
                p.level=65;p.power=10000;p.awakeningPower=10000;p.powerCeiling=20000;p.potential=50;
                p.status=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE;
                p.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.IDLE;
                f.data.putHunterProfile(p);profiles.add(p);
                var row=new net.solocraft.guild.GuildHunter(p.hunterId,p.name,p.rank,p.hunterClass);
                row.status="idle";guild.hunters.add(row);rows.add(row);
            }
            var session=viewer.player.getPersistentData();
            var monsters=new ArrayList<net.minecraft.world.entity.monster.Husk>();
            var bodies=new ArrayList<net.solocraft.entity.HunterEntity>();
            try{
                var begin=GateEntryManager.class.getDeclaredMethod("beginRaid",ServerPlayer.class,Entity.class,
                        GuildData.class,List.class,String.class,GuildSavedData.class,long.class);
                begin.setAccessible(true);begin.invoke(null,viewer.player,gate,guild,rows,"GUILD_PARTY",f.guilds,0L);
                helper.assertTrue(session.hasUUID("hs_active_gate")&&!session.getBoolean("hs_active_gate_entered"),
                        "The actual native party starts pending before confirmation");
                viewer.player.setPos(gate.getX(),gate.getY()+40,gate.getZ());
                long now=helper.getLevel().getGameTime();
                confirm(viewer.player,gate,f.guilds,now);
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRecon.current(viewer.player,now)!=null,
                        "Controlled native confirmation establishes the exact current raid session");
                var spawn=GateEntryManager.class.getDeclaredMethod("spawnRaidHelpers",ServerPlayer.class,GuildSavedData.class);
                spawn.setAccessible(true);spawn.invoke(null,viewer.player,f.guilds);
                var roster=session.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
                helper.assertTrue(roster.size()==4,"Four real native helper assignments enter the squad roster");
                for(int i=0;i<roster.size();i++){
                    var body=(net.solocraft.entity.HunterEntity)helper.getLevel().getEntity(roster.getCompound(i).getUUID("id"));
                    helper.assertTrue(body!=null&&body.isAlive(),"Every native helper has a living loaded body");
                    body.setPos(viewer.player.getX()+i*.5,viewer.player.getY(),viewer.player.getZ()+1);
                    body.setNoGravity(true);body.setNoAi(false);body.setTarget(null);bodies.add(body);
                }
                bodies.sort(java.util.Comparator.comparingInt(h->h.getPersistentData().getInt("hs_raid_slot")));
                bodies.getFirst().setHealth(bodies.getFirst().getMaxHealth()*.2f);
                for(int distance:new int[]{4,8}){
                    var hostile=net.minecraft.world.entity.EntityType.HUSK.create(helper.getLevel());
                    helper.assertTrue(hostile!=null,"Actual hostile factory is available");
                    hostile.setPos(viewer.player.getX(),viewer.player.getY(),viewer.player.getZ()+distance);
                    hostile.setNoAi(true);hostile.setNoGravity(true);
                    helper.assertTrue(helper.getLevel().addFreshEntity(hostile),"Actual hostile is present in the loaded native query");
                    monsters.add(hostile);
                }
                var nearest=monsters.getFirst();var danger=monsters.getLast();
                danger.setTarget(bodies.getFirst());
                var choose=GateEntryManager.class.getDeclaredMethod("findRaidTarget",ServerLevel.class,ServerPlayer.class,double.class);
                choose.setAccessible(true);
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==nearest,
                        "Disabled tactics preserve the native nearest target");
                services.autonomousTactics(true);
                var before=profiles.stream().map(com.nexshey.huntersociety.data.SocietyHunterProfile::save).toList();
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==danger
                                &&choose.invoke(null,helper.getLevel(),viewer.player,15.0)==nearest,
                        "The actual native assault query prefers a visible threat to its wounded bodyguard; the native bodyguard query is unchanged");
                danger.setTarget(null);
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==nearest,
                        "Without a current danger or engagement advantage the native target is retained");
                danger.setTarget(bodies.getFirst());
                danger.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY,100));
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==nearest,
                        "Concealed threats cannot obtain a tactical override");
                helper.assertTrue(before.equals(profiles.stream().map(com.nexshey.huntersociety.data.SocietyHunterProfile::save).toList())
                                &&bodies.stream().allMatch(h->h.getTarget()==null),
                        "The native target chooser only returns a preference; it does not move, cast, pay or retarget helpers itself");

                // Controlled, loaded ordinary-portal combat boundary, not an
                // actual generated-room navigation or evacuation acceptance.
                danger.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
                danger.setTarget(null);
                nearest.setTarget(null);
                nearest.setPos(viewer.player.getX()-7,viewer.player.getY(),viewer.player.getZ()+6);
                danger.setPos(viewer.player.getX()-7,viewer.player.getY(),viewer.player.getZ()-7);
                bodies.getFirst().setHealth(bodies.getFirst().getMaxHealth());
                bodies.get(2).setHealth(bodies.get(2).getMaxHealth()*.15f);
                helper.assertTrue(bodies.stream().allMatch(h->h.distanceToSqr(nearest)>64&&h.distanceToSqr(danger)>64),
                        "Both real hostile bodies are beyond the close-threat boundary");
                services.autonomousTactics(false);
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==nearest,
                        "A critical Hunter does not change the original chooser when tactics are disabled");
                services.autonomousTactics(true);
                var beforeRegroup=profiles.stream().map(com.nexshey.huntersociety.data.SocietyHunterProfile::save).toList();
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==null
                                &&choose.invoke(null,helper.getLevel(),viewer.player,15.0)==nearest,
                        "A critical unengaged assault member defers the next distant pursuit while the original bodyguard query remains native");
                danger.setTarget(viewer.player);
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)!=null,
                        "A live hostile threatening the player preserves native combat");
                danger.setTarget(null);
                bodies.get(2).setTarget(nearest);
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)!=null,
                        "An already engaged assault Hunter cannot be forced out of an active fight");
                bodies.get(2).setTarget(null);
                bodies.get(2).setHealth(bodies.get(2).getMaxHealth());
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==nearest
                                &&beforeRegroup.equals(profiles.stream().map(com.nexshey.huntersociety.data.SocietyHunterProfile::save).toList()),
                        "A recovered assault group resumes native targeting with no fabricated profile or reward changes");

                var retreat=com.huntersandgates.society.raid.NativeRaidRetreatOrder.set(viewer.player,true);
                helper.assertTrue(retreat.ok()&&choose.invoke(null,helper.getLevel(),viewer.player,28.0)==null
                                &&choose.invoke(null,helper.getLevel(),viewer.player,15.0)==nearest,
                        "A verified current owner retreat request uses native assault follow even before fatigue, leaving bodyguards native");
                danger.setTarget(viewer.player);
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)!=null,
                        "An explicit retreat request still cannot suppress immediate native danger");
                danger.setTarget(null);
                services.autonomousTactics(false);
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==nearest,
                        "Disabling the tactical policy disables the requested retreat");
                services.autonomousTactics(true);
                String retreatKey=com.huntersandgates.society.raid.NativeRaidRetreatOrder.KEY;
                var savedOrder=session.getCompound(retreatKey).copy();
                session.getCompound(retreatKey).putUUID("gate",UUID.randomUUID());
                helper.assertTrue(choose.invoke(null,helper.getLevel(),viewer.player,28.0)==nearest,
                        "Another gate's retreat order cannot apply to this raid");
                session.put(retreatKey,savedOrder);
                helper.assertTrue(com.huntersandgates.society.raid.NativeRaidRetreatOrder.set(viewer.player,false).ok()
                                &&!session.contains(retreatKey)&&choose.invoke(null,helper.getLevel(),viewer.player,28.0)==nearest
                                &&beforeRegroup.equals(profiles.stream().map(com.nexshey.huntersociety.data.SocietyHunterProfile::save).toList()),
                        "Cancelling the request resumes normal pursuit without changing native profile resources");

                // Actual native quiet squad query, not a mocked rescue state.
                for(var hostile:monsters)hostile.discard();
                for(var body:bodies)body.setTarget(null);
                for(var profile:profiles)profile.combatFatigue=0;
                var patient=bodies.get(2);var carrier=bodies.get(3);
                patient.setHealth(patient.getMaxHealth()*.15f);carrier.setHealth(carrier.getMaxHealth());
                patient.setPos(viewer.player.getX()+9,viewer.player.getY(),viewer.player.getZ());
                carrier.setPos(viewer.player.getX()+8,viewer.player.getY(),viewer.player.getZ());
                float woundedHealth=patient.getHealth();
                var squadTick=GateEntryManager.class.getDeclaredMethod("tickRaidSquad",ServerPlayer.class,long.class);
                squadTick.setAccessible(true);
                long rescueTick=now+(5-now%5)%5;
                var beforeMuster=session.copy();
                var muster=com.huntersandgates.society.raid.NativeRaidRecon.describe(viewer.player);
                helper.assertTrue(muster.contains("Squad muster: 4 assigned; 2 gathered; 2 separated; 0 unaccounted; 0 native-reported dead.")
                                &&muster.contains("Reviewed living helpers: 1 critical; 0 engaged.")
                                &&beforeMuster.equals(session),
                        "Native roster and actual loaded bodies report separated wounded helpers without mutation");
                // Remove a physical row only inside this controlled test. A still-assigned
                // Hunter without a current roster entry is not evidence of evacuation.
                var physicalRows=session.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
                var removed=physicalRows.remove(physicalRows.size()-1);
                try{
                    var incomplete=com.huntersandgates.society.raid.NativeRaidRecon.describe(viewer.player);
                    helper.assertTrue(incomplete.stream().anyMatch(line->line.startsWith("Squad muster: 4 assigned;")
                                    &&line.contains("1 unaccounted; 0 native-reported dead."))
                                    &&incomplete.contains("The full assigned squad is not gathered; do not assume evacuation is complete."),
                            "Missing native physical roster entry remains an unaccounted assignment");
                }finally{physicalRows.add(removed);}
                var carrierRuntime=carrier.getPersistentData();
                String initialized=com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_AI_INITIALIZED;
                String fatigue=com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE;
                carrierRuntime.putBoolean(initialized,true);
                carrierRuntime.putInt(fatigue,90);
                squadTick.invoke(null,viewer.player,rescueTick);
                helper.assertTrue(!patient.isPassenger()&&carrier.getPassengers().isEmpty()
                                &&!patient.getPersistentData().contains(com.huntersandgates.society.raid.NativeRaidRescue.KEY)
                                &&profiles.stream().allMatch(p->p.combatFatigue==0)
                                &&patient.getHealth()==woundedHealth,
                        "Initialized live native fatigue refuses an exhausted carrier even when the saved profiles still report readiness");
                carrierRuntime.putString(fatigue,"invalid");
                squadTick.invoke(null,viewer.player,rescueTick+5);
                helper.assertTrue(!patient.isPassenger()&&carrier.getPassengers().isEmpty()
                                &&"invalid".equals(carrierRuntime.getString(fatigue)),
                        "Malformed initialized fatigue refuses optional transport without rewriting the native runtime");
                carrierRuntime.putInt(fatigue,0);
                squadTick.invoke(null,viewer.player,rescueTick+10);
                helper.assertTrue(patient.getVehicle()==carrier&&carrier.getPassengers().size()==1
                                &&patient.getPersistentData().contains(com.huntersandgates.society.raid.NativeRaidRescue.KEY)
                                &&patient.getHealth()==woundedHealth
                                &&bodies.subList(0,2).stream().noneMatch(h->h.isPassenger()||!h.getPassengers().isEmpty()),
                        "Native quiet follow permits one actual living casualty to ride the eligible assault carrier, without healing or using the bodyguards");
                // Native follow stops inside seven blocks. A six-block arrival must
                // release rather than leave a casualty mounted waiting for movement
                // the native controller will not request.
                viewer.player.setPos(carrier.getX()-6,carrier.getY(),carrier.getZ());
                helper.assertTrue(carrier.distanceToSqr(viewer.player)>16&&carrier.distanceToSqr(viewer.player)<49,
                        "The arrival fixture is outside the obsolete four-block dismount radius but inside native follow range");
                squadTick.invoke(null,viewer.player,rescueTick+15);
                helper.assertTrue(!patient.isPassenger()&&carrier.getPassengers().isEmpty()
                                &&!patient.getPersistentData().contains(com.huntersandgates.society.raid.NativeRaidRescue.KEY)
                                &&patient.getHealth()==woundedHealth,
                        "A real carrier in native stopping range releases the living casualty without changing health");
                squadTick.invoke(null,viewer.player,rescueTick+20);
                helper.assertTrue(!patient.isPassenger()&&carrier.getPassengers().isEmpty()
                                &&!patient.getPersistentData().contains(com.huntersandgates.society.raid.NativeRaidRescue.KEY)
                                &&patient.getHealth()==woundedHealth,
                        "A stationary carrier inside native follow range cannot immediately remount the casualty");
            }finally{
                for(var hostile:monsters)hostile.discard();
                if(session.hasUUID("hs_active_gate"))finish(viewer.player,f.guilds);
                for(var body:bodies)if(!body.isRemoved())body.discard();
                f.data.allHunterProfiles().removeIf(p->profiles.stream().anyMatch(v->v.hunterId.equals(p.hunterId)));
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeHelperTransitionPreservesLivingHealthAndFatigueWithoutDoubleRestore(GameTestHelper helper){
        withReadyFixture(helper,f->{
            NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            var viewer=f.player(true);var guild=f.guild(viewer);var gate=f.gate();
            f.claim(viewer,guild,gate);
            gate.setPos(gate.getX(),250,gate.getZ());f.near(viewer.player,gate);
            var p=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),guild.id,"HG handoff Hunter","S","Fighter");
            p.level=65;p.power=10000;p.awakeningPower=10000;p.powerCeiling=20000;p.potential=50;
            p.status=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE;
            p.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.IDLE;
            f.data.putHunterProfile(p);
            var row=new net.solocraft.guild.GuildHunter(p.hunterId,p.name,p.rank,p.hunterClass);
            row.status="idle";guild.hunters.add(row);
            var tags=viewer.player.getPersistentData();
            var bodies=new ArrayList<net.solocraft.entity.HunterEntity>();
            try{
                var begin=GateEntryManager.class.getDeclaredMethod("beginRaid",ServerPlayer.class,Entity.class,
                        GuildData.class,List.class,String.class,GuildSavedData.class,long.class);
                begin.setAccessible(true);begin.invoke(null,viewer.player,gate,guild,List.of(row),"GUILD_PARTY",f.guilds,0L);
                helper.assertTrue(tags.hasUUID("hs_active_gate")&&!tags.getBoolean("hs_active_gate_entered"),
                        "Native paid/admitted party transaction is pending");
                viewer.player.setPos(gate.getX(),gate.getY()+40,gate.getZ());
                long now=helper.getLevel().getGameTime();
                confirm(viewer.player,gate,f.guilds,now);
                var spawn=GateEntryManager.class.getDeclaredMethod("spawnRaidHelpers",ServerPlayer.class,GuildSavedData.class);
                spawn.setAccessible(true);spawn.invoke(null,viewer.player,f.guilds);
                var roster=tags.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
                helper.assertTrue(roster.size()==1&&roster.getCompound(0).hasUUID("id"),
                        "The actual native spawn registers exactly one helper body");
                var old=(net.solocraft.entity.HunterEntity)helper.getLevel().getEntity(roster.getCompound(0).getUUID("id"));
                helper.assertTrue(old!=null&&old.isAlive(),"The original native helper is living and loaded");bodies.add(old);
                old.setHealth(old.getMaxHealth()*.2f);
                float hp=old.getHealth(),max=old.getMaxHealth();
                p.combatFatigue=7;
                old.getPersistentData().putInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE,73);
                long raids=p.raids,wins=p.wins,losses=p.losses;
                var init=GateEntryManager.class.getDeclaredMethod("initializeTransitionTracking",ServerPlayer.class,CompoundTag.class,long.class);
                init.setAccessible(true);init.invoke(null,viewer.player,tags,now);
                viewer.player.setPos(viewer.player.getX(),viewer.player.getY()-12,viewer.player.getZ());
                var transition=GateEntryManager.class.getDeclaredMethod("updateTransitionTracking",ServerPlayer.class,CompoundTag.class,long.class);
                transition.setAccessible(true);
                helper.assertTrue(Boolean.FALSE.equals(transition.invoke(null,viewer.player,tags,now+1))
                                &&old.isRemoved()&&!tags.contains("hs_active_gate_npcs")
                                &&tags.hasUUID("hs_active_gate")&&p.combatFatigue==73,
                        "Actual native transition cleanup removes the original body and preserves its real native fatigue");
                String key=com.huntersandgates.society.raid.NativeRaidHelperHandoff.KEY;
                var pending=com.huntersandgates.society.raid.RaidHelperHealthHandoff.load(tags.getByteArray(key));
                helper.assertTrue(pending.pending().size()==1&&pending.pending().getFirst().body().equals(old.getUUID())
                                &&pending.pending().getFirst().health()==hp,
                        "Pending health represents only the actually discarded living body");
                // Invoke the existing native spawn at the controlled post-transition boundary.
                spawn.invoke(null,viewer.player,f.guilds);
                var freshRows=tags.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
                helper.assertTrue(freshRows.size()==1&&freshRows.getCompound(0).hasUUID("id"),
                        "Native spawn recreates only the original assigned character");
                var replacement=(net.solocraft.entity.HunterEntity)helper.getLevel().getEntity(freshRows.getCompound(0).getUUID("id"));
                helper.assertTrue(replacement!=null&&replacement.isAlive()&&!replacement.getUUID().equals(old.getUUID()),
                        "The replacement is a distinct actual native living body");bodies.add(replacement);
                helper.assertTrue(replacement.getHealth()<=hp
                                &&replacement.getHealth()/replacement.getMaxHealth()<=hp/max+1e-6
                                &&!tags.contains(key)&&p.raids==raids&&p.wins==wins&&p.losses==losses,
                        "Physical replacement cannot heal the wound, duplicate the pending snapshot or award raid outcomes");
                replacement.setHealth(replacement.getMaxHealth());
                spawn.invoke(null,viewer.player,f.guilds);
                helper.assertTrue(replacement.getHealth()==replacement.getMaxHealth(),
                        "Replayed spawn does not reapply a consumed observation after actual health changes");
            }finally{
                if(tags.hasUUID("hs_active_gate"))finish(viewer.player,f.guilds);
                for(var body:bodies)if(!body.isRemoved())body.discard();
                f.data.allHunterProfiles().removeIf(v->v.hunterId.equals(p.hunterId));
                f.data.setDirty();
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void allowedPaidSoloRetainsNativePendingDebitAndAbortRefund(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(false);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            visitor.state().golds = 200_000;
            helper.assertTrue(GateAccessService.grant(owner.player, gate, visitor.player.getUUID(), Mode.SOLO, 3).ok(),
                    "The native owner grants entry without granting solo capability or free payment");
            var snapshot = GateEntryManager.buildSnapshot(visitor.player, gate, "");
            long cost = snapshot.getLong("soloPermitCost");
            helper.assertTrue(!snapshot.getBoolean("soloAllowed") && cost > 0,
                    "A gate-rights grant leaves the original native paid-solo requirement intact");
            GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), "solo_permit");
            var session = visitor.player.getPersistentData();
            helper.assertTrue(session.hasUUID("hs_active_gate") && session.getBoolean("hs_active_gate_permit_refund_pending")
                            && session.getLong("hs_active_gate_permit_cost") == cost
                            && PlayerGuildFunds.balance(visitor.player) == 200_000 - cost,
                    "The real native action debits exactly its original solo fee and retains its pending refund checkpoint");
            finish(visitor.player, f.guilds);
            helper.assertTrue(PlayerGuildFunds.balance(visitor.player) == 200_000
                            && !session.hasUUID("hs_active_gate") && !session.getBoolean("hs_active_gate_permit_refund_pending")
                            && GateOperationsManager.isOwnedBy(gate, guild),
                    "Native cleanup refunds the failed unconfirmed entry once and preserves the owner's rights");
            finish(visitor.player, f.guilds);
            helper.assertTrue(PlayerGuildFunds.balance(visitor.player) == 200_000,
                    "Native cleanup replay cannot duplicate the refund");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void revokedExpiredAndChangedNativeOwnershipCannotReuseAnOldGrant(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(false);
            var buyer = f.player(false);
            GuildData guild = f.guild(owner);
            GuildData nextGuild = f.guild(buyer);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            visitor.state().golds = 200_000;
            f.grant(owner, visitor, gate, Mode.BOTH, 2);
            helper.assertTrue(GateAccessService.revoke(owner.player, gate, visitor.player.getUUID()).ok()
                            && !GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Revocation immediately denies future entry without changing native ownership");
            f.grant(owner, visitor, gate, Mode.BOTH, 2);
            f.cycle(f.initialCycle + 2);
            GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), "solo_permit");
            f.assertNoEntry(visitor.player, gate, 200_000, "At the exact expiry cycle a stale native packet cannot start or pay");
            f.grant(owner, visitor, gate, Mode.BOTH, 3);
            var operation = f.operation(gate);
            long claimedAt = operation.claimedAtTick;
            operation.claimedAtTick++;
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "The same gate and guild cannot reuse a grant from another native claim generation");
            operation.claimedAtTick = claimedAt;
            UUID oldMaster = guild.ownerUUID;
            guild.ownerUUID = UUID.randomUUID();
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed()
                            && !GateAccessService.grant(owner.player, gate, visitor.player.getUUID(), Mode.BOTH, 3).ok(),
                    "A changed native master invalidates the old master's grant and issuing authority");
            guild.ownerUUID = oldMaster;
            helper.assertTrue("OK".equals(GateOperationsManager.transferRights(f.server, gate.getUUID(), guild, nextGuild))
                            && !GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "An actual native ownership transfer invalidates foreign entry before any new raid");
            helper.assertTrue("OK".equals(GateOperationsManager.transferRights(f.server, gate.getUUID(), nextGuild, guild))
                            && !GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Transferring the same gate back does not revive permissions invalidated by the transition hook");
            f.grant(owner, visitor, gate, Mode.BOTH, 3);
            GateOperationsManager.release(owner.player, guild, gate.getUUID().toString());
            helper.assertTrue(!GateOperationsManager.isOwnedGate(gate), "The native master releases the real mining operation");
            f.claim(owner, guild, gate);
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Release and reclaim in the same server tick cannot resurrect a previous permission");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativePartyReadinessDistanceAndEveryMembersGrantRemainRequired(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var leader = f.player(true);
            var member = f.player(true);
            f.online(leader.player);
            f.online(member.player);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            f.grant(owner, leader, gate, Mode.PARTY, 3);
            f.grant(owner, member, gate, Mode.PARTY, 3);
            GateRaidPartyManager.createLobby(leader.player, gate, f.guilds);
            GateRaidPartyManager.joinLobby(member.player, gate, f.guilds);
            helper.assertTrue(GateRaidPartyManager.lobbyPlayerCount(gate) == 2
                            && !GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "Lawful grants do not override the real native lobby's initial not-ready state");
            GateRaidPartyManager.toggleReady(leader.player, gate);
            GateRaidPartyManager.toggleReady(member.player, gate);
            helper.assertTrue(GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "Two online, nearby, ready, permitted independent players pass native start validation");
            GateAccessService.revoke(owner.player, gate, member.player.getUUID());
            helper.assertTrue(!GateRaidPartyManager.validateStart(leader.player, gate).allowed()
                            && GateRaidPartyManager.isReady(gate, member.player.getUUID())
                            && !GateAccessService.authorizeParty(leader.player, gate).allowed(),
                    "The transformed native successful-ready result is denied when any member loses entry permission");
            GateEntryManager.handleAction(leader.player, gate.getUUID().toString(), "start_player_party");
            f.assertNoEntry(leader.player, gate, PlayerGuildFunds.balance(leader.player),
                    "A stale ready-party action cannot start a raid using only the leader's permission");
            f.grant(owner, member, gate, Mode.PARTY, 3);
            member.player.setPos(gate.getX() + 65, gate.getY(), gate.getZ());
            helper.assertTrue(!GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "A valid grant does not weaken the native 64-block party distance limit");
            f.near(member.player, gate);
            GateRaidPartyManager.toggleReady(member.player, gate);
            helper.assertTrue(!GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "A valid grant still cannot convert a native not-ready failure into success");
            GateRaidPartyManager.toggleReady(member.player, gate);
            long wallet = PlayerGuildFunds.balance(leader.player);
            GateEntryManager.handleAction(leader.player, gate.getUUID().toString(), "start_player_party");
            var session = leader.player.getPersistentData();
            helper.assertTrue(session.hasUUID("hs_active_gate") && session.getUUID("hs_active_gate").equals(gate.getUUID())
                            && session.getString("hs_active_gate_party_type").equals("PLAYER_PARTY")
                            && gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                            && !session.getBoolean("hs_active_gate_permit_refund_pending")
                            && PlayerGuildFunds.balance(leader.player) == wallet,
                    "The actual native start action begins the unchanged player-party transaction for two ready permitted humans");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void oneMemberNativeLobbyRequiresSoloPermissionDespiteItsPartyActionName(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var leader = f.player(true);
            f.online(leader.player);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            f.grant(owner, leader, gate, Mode.PARTY, 3);
            GateRaidPartyManager.createLobby(leader.player, gate, f.guilds);
            GateRaidPartyManager.toggleReady(leader.player, gate);
            helper.assertTrue(GateRaidPartyManager.lobbyPlayerCount(gate) == 1
                            && GateRaidPartyManager.isReady(gate, leader.player.getUUID())
                            && GateEntryManager.buildSnapshot(leader.player, gate, "").getBoolean("soloAllowed"),
                    "The native fixture is a ready one-human lobby whose independent leader is capable of natural solo entry");
            long wallet = PlayerGuildFunds.balance(leader.player);
            helper.assertTrue(!GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "A PARTY-only grant cannot exploit the native single-member lobby exception");
            GateEntryManager.handleAction(leader.player, gate.getUUID().toString(), "start_player_party");
            f.assertNoEntry(leader.player, gate, wallet,
                    "Naming an actually solo transaction start_player_party cannot avoid its SOLO permission requirement");
            f.grant(owner, leader, gate, Mode.SOLO, 3);
            helper.assertTrue(GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "The same ready native single-member lobby is allowed after receiving its actual SOLO entry permission");
            GateEntryManager.handleAction(leader.player, gate.getUUID().toString(), "start_player_party");
            helper.assertTrue(leader.player.getPersistentData().hasUUID("hs_active_gate")
                            && gate.getUUID().equals(leader.player.getPersistentData().getUUID("hs_active_gate"))
                            && gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                            && PlayerGuildFunds.balance(leader.player) == wallet,
                    "Mode correction preserves the native singleton entry option for a naturally qualified, lawfully permitted leader");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void actualNativeSaveReloadRetainsGateIdentityModeAndOverlappingAuthority(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            f.grant(owner, visitor, gate, Mode.SOLO, 4);
            GateKey key = f.key(gate);
            var rule = f.state.gateRights().configure(key, 0, Restriction.ASSOCIATION, f.cycle());
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "An owner grant alone cannot override an overlapping Association restriction");
            helper.assertTrue(!GateAccessService.requestAssociationPermit(visitor.player, gate, Mode.SOLO).ok(),
                    "An unexpected overlapping restriction cannot be self-issued around native ownership");
            // Direct setup of a pre-existing overlapping mandate tests defensive loading;
            // the public configure control deliberately refuses to create this overlap.
            helper.assertTrue(f.state.gateRights().grant(new GateRightsState.Grant(key, visitor.player.getUUID(), Mode.SOLO,
                            Authority.ASSOCIATION, rule.mandate(), null, 0, rule.mandate(), f.cycle(), f.cycle() + 4), f.cycle())
                            && GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Both independently recorded permissions are required for a pre-existing overlap");
            Entity associationGate = f.gate();
            f.state.gateRights().configure(f.key(associationGate), 0, Restriction.ASSOCIATION, f.cycle());
            long beforeRequest = PlayerGuildFunds.balance(visitor.player);
            helper.assertTrue(GateAccessService.requestAssociationPermit(visitor.player, associationGate, Mode.SOLO).ok()
                            && GateAccessService.authorize(visitor.player, associationGate, Mode.SOLO).allowed()
                            && PlayerGuildFunds.balance(visitor.player) == beforeRequest,
                    "A registered independent Hunter obtains actual Association entry permission without money or guild membership changes");
            long wallet = PlayerGuildFunds.balance(visitor.player);
            CompoundTag serialized = f.data.save(new CompoundTag(), helper.getLevel().registryAccess());
            HunterSocietySavedData loaded = load(serialized, helper.getLevel().registryAccess());
            var loadedServices = ((SocietyServicesCarrier) (Object) loaded).hg$getServices();
            helper.assertTrue(loadedServices != null && ((SocietyServicesCarrier) (Object) loaded).hg$getQuarantinedServices() == null,
                    "The actual native save loader restores healthy gate-rights service state");
            f.carrier.hg$setServices(loadedServices);
            helper.assertTrue(GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed()
                            && !GateAccessService.authorize(visitor.player, gate, Mode.PARTY).allowed()
                            && loaded.getGateMiningOperation(gate.getUUID()).guildId.equals(guild.id),
                    "The native save retains both permissions and native ownership while preserving the SOLO mode restriction");
            var rights = loadedServices.civic().gateRights();
            helper.assertTrue(!rights.hasGuildGrant(new GateKey(gate.getUUID(), "minecraft:the_nether"), visitor.player.getUUID(),
                                    Mode.SOLO, f.ownership(gate), f.cycle())
                            && !rights.hasAuthorityGrant(new GateKey(gate.getUUID(), "minecraft:the_nether"), visitor.player.getUUID(),
                                    Mode.SOLO, rule, f.cycle()),
                    "A persisted gate UUID cannot be replayed as permission in a different dimension");
            Entity anotherGate = f.gate();
            f.claim(owner, guild, anotherGate);
            GateEntryManager.handleAction(visitor.player, anotherGate.getUUID().toString(), "solo_permit");
            f.assertNoEntry(visitor.player, anotherGate, wallet, "A different real native gate cannot reuse a nearby gate's saved grant");
            rights.configure(key, 0, Restriction.GOVERNMENT, f.cycle());
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed()
                            && !GateAccessService.requestAssociationPermit(visitor.player, gate, Mode.SOLO).ok(),
                    "Changing the civic mandate invalidates old Association permission and cannot be self-upgraded to government access");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeAutonomousSelectorsAndClaimsRespectCivicRestrictionsBeforeCost(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            long treasury = GuildTreasuryManager.balance(guild, f.data);
            helper.assertTrue(npcSelector("com.nexshey.huntersociety.gate.GateWorldRuntime", "isAvailableForNpcRaid", gate, f.guilds)
                            && npcSelector("com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", "canClaimForIndependentRaid", gate, f.guilds),
                    "Both actual native autonomous selectors retain their public, unused gate result");
            for (Restriction restriction : Restriction.values()) {
                f.state.gateRights().configure(f.key(gate), 0, restriction, f.cycle());
                helper.assertTrue(!npcSelector("com.nexshey.huntersociety.gate.GateWorldRuntime", "isAvailableForNpcRaid", gate, f.guilds)
                                && !npcSelector("com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", "canClaimForIndependentRaid", gate, f.guilds),
                        "The transformed native selectors omit a " + restriction + " gate before dispatch or raid budgets");
                GateOperationsManager.claim(owner.player, guild, gate.getUUID().toString(), f.guilds);
                helper.assertTrue(f.data.getGateMiningOperation(gate.getUUID()) == null
                                && GuildTreasuryManager.balance(guild, f.data) == treasury
                                && !GuildGateHelper.isGateReserved(gate) && !GateEntryManager.isOccupied(gate)
                                && guild.deployments.isEmpty(),
                        "A restricted native claim cannot debit treasury, reserve a gate or allocate a deployment");
            }
            f.state.gateRights().makePublic(f.key(gate));
            helper.assertTrue(npcSelector("com.nexshey.huntersociety.gate.GateWorldRuntime", "isAvailableForNpcRaid", gate, f.guilds)
                            && npcSelector("com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", "canClaimForIndependentRaid", gate, f.guilds),
                    "Removing the civic restriction restores the native public candidate without selecting a different team algorithm");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void publicPermissionDoesNotEraseNativeReservationOrGrantManagementAuthority(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            GuildGateHelper.reserveGate(gate, guild);
            helper.assertTrue(GuildGateHelper.prepareGateEntry(helper.getLevel(), gate, visitor.player)
                            && GuildGateHelper.isGateReserved(gate) && !GuildGateHelper.isGateInteracted(gate),
                    "An otherwise public gate still obeys the original SLR deployment reservation block");
            GuildGateHelper.clearReservation(gate);
            f.claim(owner, guild, gate);
            f.grant(owner, visitor, gate, Mode.BOTH, 3);
            CompoundTag operation = f.operation(gate).save();
            GateOperationsManager.release(visitor.player, guild, gate.getUUID().toString());
            GateOperationsManager.toggleMining(visitor.player, guild, gate.getUUID().toString(), "");
            GateOperationsManager.collectCrystals(visitor.player, guild, gate.getUUID().toString(), f.guilds);
            helper.assertTrue(operation.equals(f.operation(gate).save()) && GateOperationsManager.isOwnedBy(gate, guild),
                    "An entry permit cannot use native release, mining or collection management APIs as the guild master");
            helper.assertTrue(!GateAccessService.configure(visitor.player, gate, Restriction.GOVERNMENT).ok(),
                    "An ordinary permit holder cannot promote itself to civic configuration authority");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void otherDimensionCannotReserveAnOverworldRaidWhileCommittedReturnAndExitRemainOpen(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            f.grant(owner, visitor, gate, Mode.BOTH, 3);
            var nether = f.server.getLevel(Level.NETHER);
            helper.assertTrue(nether != null, "The real server has its native Nether level for a dimension-boundary fixture");
            visitor.player.setServerLevel(nether);
            try {
                var before = visitor.player.getPersistentData().copy();
                long wallet = PlayerGuildFunds.balance(visitor.player);
                String feedback = GateEntryManager.startRemoteMatchmaking(visitor.player, gate.getUUID().toString());
                helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.PARTY).allowed()
                                && before.equals(visitor.player.getPersistentData())
                                && PlayerGuildFunds.balance(visitor.player) == wallet
                                && !gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                                && !GateEntryManager.isOccupied(gate),
                        "The actual native remote-matchmaking API cannot create finder/reservation/raid state across dimensions: " + feedback);
                visitor.player.getPersistentData().putUUID("hs_active_gate", gate.getUUID());
                visitor.player.getPersistentData().putBoolean("hs_active_gate_entered", true);
                helper.assertTrue(GateAccessService.authorize(visitor.player, gate, Mode.PARTY).allowed(),
                        "A matching already confirmed native raid retains its return path across dimensions");
                visitor.player.getPersistentData().remove("hs_active_gate");
                visitor.player.getPersistentData().remove("hs_active_gate_entered");
                Entity exit = SololevelingModEntities.PORTAL_12.get().create(nether);
                helper.assertTrue(exit != null && !GuildGateHelper.isDeployableGate(exit)
                                && GateAccessService.authorize(visitor.player, exit, null).allowed(),
                        "The actual native dungeon-exit entity remains outside new Overworld raid authorization");
                exit.discard();
            } finally {
                visitor.player.getPersistentData().remove("hs_active_gate");
                visitor.player.getPersistentData().remove("hs_active_gate_entered");
                visitor.player.setServerLevel(helper.getLevel());
            }
        });
    }

    private static Map<?, ?> prompts() throws ReflectiveOperationException {
        Field field = GateEntryManager.class.getDeclaredField("PROMPTED_AT");
        field.setAccessible(true);
        return (Map<?, ?>) field.get(null);
    }

    private static void confirm(ServerPlayer player, Entity gate, GuildSavedData guilds, long tick) throws Exception {
        Method method = GateEntryManager.class.getDeclaredMethod("confirmActiveEntry", ServerPlayer.class, Entity.class,
                GuildSavedData.class, long.class);
        method.setAccessible(true);
        method.invoke(null, player, gate, guilds, tick);
    }

    private static void finish(ServerPlayer player, GuildSavedData guilds) throws Exception {
        Method method = GateEntryManager.class.getDeclaredMethod("finishRaid", ServerPlayer.class, GuildSavedData.class);
        method.setAccessible(true);
        method.invoke(null, player, guilds);
    }

    private static boolean npcSelector(String className, String name, Entity gate, GuildSavedData guilds) throws Exception {
        Method method = Class.forName(className).getDeclaredMethod(name, Entity.class, GuildSavedData.class);
        method.setAccessible(true);
        return (boolean) method.invoke(null, gate, guilds);
    }

    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        Method method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }

    /** Scoped real-native fixtures; private access only registers test identities or controls native completion boundaries. */
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final HunterSocietySavedData data;
        final GuildSavedData guilds;
        final SocietyServicesCarrier carrier;
        final SocietyServicesState previous;
        final Tag quarantine;
        final CivicState state;
        final CountryState countries;
        final Map<MinecraftServer, CountrySavedData> countryCache;
        final CountrySavedData previousCountries;
        final long initialCycle;
        final String previousCleared;
        final boolean previousSoloRequirement;
        final BlockPos fixtureOrigin;
        final List<TestHunters> players = new ArrayList<>();
        final List<ServerPlayer> online = new ArrayList<>();
        final List<GuildData> createdGuilds = new ArrayList<>();
        final List<Entity> gates = new ArrayList<>();

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            server = helper.getLevel().getServer();
            data = HunterSocietySavedData.get(server.overworld());
            guilds = GuildSavedData.get(server.overworld());
            initialCycle = Math.max(0, data.getSimulationCycle());
            carrier = (SocietyServicesCarrier) (Object) data;
            previous = carrier.hg$getServices();
            quarantine = carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState());
            carrier.hg$setQuarantinedServices(null);
            state = SocietyServices.state(server).civic();
            SocietyServices.state(server).life().settings(false, true);
            Field countriesField = CountryServer.class.getDeclaredField("ACTIVE");
            countriesField.setAccessible(true);
            countryCache = (Map<MinecraftServer, CountrySavedData>) countriesField.get(null);
            previousCountries = CountryServer.data(server);
            countries = new CountryState(56, new CountryConfig(1, 65_536, 0));
            countryCache.put(server, new CountrySavedData(countries));
            var capital = countries.country(0).cities().getFirst();
            // Keep every distinct-UUID gate in the same fully tracked capital chunk;
            // neighboring FULL chunks can still be awaiting their entity visibility update.
            fixtureOrigin = new ChunkPos(new BlockPos(capital.x(), 80, capital.z())).getMiddleBlockPosition(80);
            previousCleared = SololevelingModVariables.MapVariables.get(server.overworld()).GatesCleared;
            previousSoloRequirement = HunterSocietyGameRules.soloPowerRequirement(helper.getLevel());
            helper.getLevel().getGameRules().getRule(HunterSocietyGameRules.SOLO_POWER_REQUIREMENT).set(true, server);
        }

        TestHunters player(boolean qualified) {
            TestHunters result = TestHunters.awakened(helper);
            players.add(result);
            result.player.setPos(fixtureOrigin.getX() + 0.5, fixtureOrigin.getY(), fixtureOrigin.getZ() + 0.5);
            result.player.setNoGravity(true);
            result.state().HunterRank = qualified ? 4 : 1;
            result.state().ranking = qualified ? "B" : "E";
            result.state().Level = qualified ? 60 : 1;
            result.state().golds = 10_000;
            data.getOrCreatePlayerProfile(result.player.getUUID());
            countries.enroll(result.player.getUUID(), true, "", result.player.getX(), result.player.getZ(), true, null, cycle());
            CivicService.registerPlayer(result.player);
            helper.assertTrue(state.registration(result.player.getUUID()) != null
                            && state.registration(result.player.getUUID()).status() == CivicState.LicenseStatus.ACTIVE,
                    "The fixture uses an actually awakened, registered native player");
            return result;
        }

        GuildData guild(TestHunters owner) {
            GuildData guild = guilds.createGuild("Gate rights fixture " + UUID.randomUUID().toString().substring(0, 8),
                    owner.player.getUUID(), "Native fixture master");
            helper.assertTrue(guild != null, "Native guild creation succeeds");
            createdGuilds.add(guild);
            guild.level = 10;
            data.putProfile(new SocietyGuildProfile(guild.id, "hg_gate_test_" + guild.id, GuildStrategy.BALANCED, 1_000_000, 90));
            var account = data.getOrCreatePlayerProfile(owner.player.getUUID());
            account.guildId = guild.id;
            account.role = PlayerGuildRole.OWNER;
            account.guildReputation = 90;
            data.getOrCreateGuildEconomyAccount(guild.id).treasury = 1_000_000;
            countries.registerGuild(guild.id, 0);
            return guild;
        }

        Entity gate() {
            Entity gate = SololevelingModEntities.PORTAL_1.get().create(helper.getLevel());
            helper.assertTrue(gate != null, "The pinned native portal entity factory is available");
            BlockPos position = fixtureOrigin.offset(1 + gates.size() * 2, 0, 0);
            gate.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
            gate.setNoGravity(true);
            if (gate instanceof Mob mob) mob.setNoAi(true);
            helper.assertTrue(helper.getLevel().addFreshEntity(gate), "The native gate is inserted into the real server entity lookup");
            gates.add(gate);
            helper.assertTrue(countries.countryAt(gate.getX(), gate.getZ()) == 0,
                    "The fixture must be inside its actual capital's jurisdiction: " + gate.blockPosition());
            helper.assertTrue(GuildGateHelper.isDeployableGate(gate),
                    "The fixture must retain the native deployable gate tag; removed=" + gate.isRemoved());
            helper.assertTrue(GuildGateHelper.findGate(helper.getLevel(), gate.getUUID()) == gate,
                    "The native UUID lookup must see the capital gate after batch chunk preparation; ticking="
                            + helper.getLevel().isPositionEntityTicking(gate.blockPosition()));
            for (TestHunters player : players) near(player.player, gate);
            return gate;
        }

        void near(ServerPlayer player, Entity gate) {
            player.setPos(gate.getX() - 1, gate.getY(), gate.getZ());
        }

        void claim(TestHunters owner, GuildData guild, Entity gate) {
            near(owner.player, gate);
            String response = GateOperationsManager.claim(owner.player, guild, gate.getUUID().toString(), guilds);
            helper.assertTrue(GateOperationsManager.isOwnedBy(gate, guild) && data.getGateMiningOperation(gate.getUUID()) != null,
                    "The real funded native master claims the gate: " + response);
        }

        GateMiningOperation operation(Entity gate) {
            var operation = data.getGateMiningOperation(gate.getUUID());
            helper.assertTrue(operation != null, "The real native saved mining operation exists");
            return operation;
        }

        Ownership ownership(Entity gate) {
            GateMiningOperation operation = operation(gate);
            return new Ownership(operation.guildId, guilds.getGuild(operation.guildId).ownerUUID, operation.claimedAtTick);
        }

        GateKey key(Entity gate) {
            return new GateKey(gate.getUUID(), gate.level().dimension().location().toString());
        }

        long cycle() { return Math.max(0, data.getSimulationCycle()); }

        void cycle(long cycle) throws Exception {
            Field field = HunterSocietySavedData.class.getDeclaredField("simulationCycle");
            field.setAccessible(true);
            field.setLong(data, cycle);
        }

        void grant(TestHunters owner, TestHunters recipient, Entity gate, Mode mode, int cycles) {
            var result = GateAccessService.grant(owner.player, gate, recipient.player.getUUID(), mode, cycles);
            helper.assertTrue(result.ok(), "The actual native owner issues the scoped grant: " + result.message());
        }

        @SuppressWarnings("unchecked")
        void online(ServerPlayer player) throws Exception {
            Field field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            Map<UUID, ServerPlayer> byId = (Map<UUID, ServerPlayer>) field.get(server.getPlayerList());
            byId.put(player.getUUID(), player);
            nativePlayers().add(player);
            online.add(player);
            helper.assertTrue(server.getPlayerList().getPlayer(player.getUUID()) == player,
                    "Native readiness resolves the fixture through the actual online player registry");
        }

        @SuppressWarnings("unchecked")
        private List<ServerPlayer> nativePlayers() throws Exception {
            Field field = PlayerList.class.getDeclaredField("players");
            field.setAccessible(true);
            return (List<ServerPlayer>) field.get(server.getPlayerList());
        }

        void assertNoEntry(ServerPlayer player, Entity gate, long wallet, String reason) {
            var tag = player.getPersistentData();
            helper.assertTrue(PlayerGuildFunds.balance(player) == wallet && !tag.hasUUID("hs_active_gate")
                            && !tag.getBoolean("hs_active_gate_permit_refund_pending")
                            && tag.getList("hs_active_gate_helpers", Tag.TAG_COMPOUND).isEmpty()
                            && !gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                            && !GateEntryManager.isOccupied(gate), reason);
        }

        @Override
        @SuppressWarnings("unchecked")
        public void close() throws Exception {
            try {
                for (TestHunters player : players) {
                    if (player.player.getPersistentData().hasUUID("hs_active_gate")) finish(player.player, guilds);
                    for (Entity gate : gates) GateRaidPartyManager.leaveLobby(player.player, gate);
                    Method clear = GateEntryManager.class.getDeclaredMethod("removeTransientEntryState", UUID.class);
                    clear.setAccessible(true);
                    clear.invoke(null, player.player.getUUID());
                }
                Field field = PlayerList.class.getDeclaredField("playersByUUID");
                field.setAccessible(true);
                Map<UUID, ServerPlayer> byId = (Map<UUID, ServerPlayer>) field.get(server.getPlayerList());
                for (ServerPlayer player : online) {
                    byId.remove(player.getUUID(), player);
                    nativePlayers().remove(player);
                }
                for (Entity gate : gates) {
                    gate.discard();
                    data.removeGateMiningOperation(gate.getUUID());
                }
                for (GuildData guild : createdGuilds) {
                    data.removeGuildEconomyAccount(guild.id);
                    data.removeProfile(guild.id);
                    guilds.deleteGuild(guild.id);
                }
                for (TestHunters player : players) data.allPlayerProfiles().removeIf(profile -> profile.playerId.equals(player.player.getUUID()));
            } finally {
                for (TestHunters player : players) player.close();
                SololevelingModVariables.MapVariables.get(server.overworld()).GatesCleared = previousCleared;
                helper.getLevel().getGameRules().getRule(HunterSocietyGameRules.SOLO_POWER_REQUIREMENT).set(previousSoloRequirement, server);
                cycle(initialCycle);
                countryCache.put(server, previousCountries);
                carrier.hg$setServices(previous);
                carrier.hg$setQuarantinedServices(quarantine);
                data.setDirty();
                guilds.markDirty();
            }
        }
    }
}
