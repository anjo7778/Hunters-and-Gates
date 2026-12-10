package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.gate.GateAssessmentService;
import com.huntersandgates.society.gate.HiddenDungeonService;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.gate.GateEntryManager;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;

/** Real native gate snapshots, death/progression events, fire blocks and civic employees. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorldEventGameTests {
    @GameTest(template = "empty", timeoutTicks = 100, batch = "huntersgates_native_ecology_assessment")
    public static void publicMistakenAssessmentPersistsWhileNativeRankFeesAndEntryRemainAuthoritative(GameTestHelper helper) throws Exception {
        try (var fixture = new NativeSocietyCityLifeGameTests.Fixture(helper, false); var hunter = TestHunters.awakened(helper)) {
            var active = modern(); Boolean previous = active.put(fixture.level, true);
            DatapackGateEntity gate = SololevelingModEntities.DATAPACK_GATE.get().create(fixture.level);
            helper.assertTrue(gate != null, "Native datapack gate factory is loaded");
            try {
                UUID mistaken = null;
                for (int candidate = 0; candidate < 10_000; candidate++) {
                    UUID id = new UUID(0x504841534534L, candidate);
                    if (GateAssessmentService.initialAssessment(id, fixture.level.getSeed(), 2) == 1) { mistaken = id; break; }
                }
                helper.assertTrue(mistaken != null, "The deterministic uncommon assessment has an eligible native gate identity");
                gate.setUUID(mistaken); gate.setPos(hunter.player.position());
                DatapackDungeonGateHandler.initializeSpawn(gate, MobSpawnType.SPAWN_EGG);
                helper.assertTrue(DatapackDungeonGateHandler.bind(gate, HiddenDungeonService.DUNGEON, ProceduralDungeonRank.D),
                        "The ordinary definition is validated and bound by the native gate owner");
                int trueRank = DungeonExpansionCompatibility.gateRank(gate);
                var projected = GateEntryManager.buildSnapshot(hunter.player, gate, "");
                helper.assertTrue(trueRank == 2 && projected.getInt("gateRank") == 1 && projected.getString("assessmentState").equals("PROVISIONAL"),
                        "The transformed native public snapshot underestimates this actual D-rank gate once");
                long fee = projected.getLong("soloPermitCost"), power = projected.getLong("targetPower");
                CompoundTag original = GateAssessmentService.read(gate).copy();
                for (int n = 0; n < 8; n++) GateEntryManager.buildSnapshot(hunter.player, gate, "");
                helper.assertTrue(original.equals(GateAssessmentService.read(gate)) && DungeonExpansionCompatibility.gateRank(gate) == trueRank,
                        "Repeated inspection neither rerolls the public record nor changes actual rank");
                CompoundTag entitySave = gate.saveWithoutId(new CompoundTag());
                DatapackGateEntity restored = SololevelingModEntities.DATAPACK_GATE.get().create(fixture.level);
                helper.assertTrue(restored != null, "Native entity restore factory exists"); restored.load(entitySave);
                helper.assertTrue(original.equals(GateAssessmentService.read(restored)), "The assessment survives the native gate entity save/load");
                GateAssessmentService.confirmedEntry(hunter.player, gate);
                helper.assertTrue(!GateAssessmentService.read(gate).getBoolean("verified"), "An unconfirmed visit cannot verify an assessment");
                hunter.player.getPersistentData().putUUID("hs_active_gate", gate.getUUID());
                hunter.player.getPersistentData().putString("hs_active_gate_party_type", "SOLO");
                var confirm = GateEntryManager.class.getDeclaredMethod("confirmActiveEntry", net.minecraft.server.level.ServerPlayer.class,
                        Entity.class, GuildSavedData.class, long.class); confirm.setAccessible(true);
                confirm.invoke(null, hunter.player, gate, GuildSavedData.get(fixture.level), fixture.level.getGameTime());
                var verified = GateEntryManager.buildSnapshot(hunter.player, gate, "");
                helper.assertTrue(verified.getInt("gateRank") == trueRank && verified.getString("assessmentState").equals("FIELD_VERIFIED")
                                && verified.getLong("soloPermitCost") == fee && verified.getLong("targetPower") == power,
                        "Native committed entry corrects the public record without altering the actual-rank fee or power requirement");
                CompoundTag corrected = GateAssessmentService.read(gate).copy();
                confirm.invoke(null, hunter.player, gate, GuildSavedData.get(fixture.level), fixture.level.getGameTime() + 100);
                helper.assertTrue(corrected.equals(GateAssessmentService.read(gate)), "A replayed confirmation cannot rewrite discovery history");
                CompoundTag future = new CompoundTag(); future.putInt("schema", 91); future.putString("unknown", "preserve-me");
                restored.getPersistentData().put(GateAssessmentService.KEY, future.copy());
                GateEntryManager.buildSnapshot(hunter.player, restored, "");
                helper.assertTrue(future.equals(restored.getPersistentData().getCompound(GateAssessmentService.KEY)),
                        "Future/malformed public observations remain intact and do not authorize rewritten ranks");
                restored.discard(); helper.succeed();
            } finally { gate.discard(); if (previous == null) active.remove(fixture.level); else active.put(fixture.level, previous); }
        }
    }

    @GameTest(template = "empty", timeoutTicks = 350, batch = "huntersgates_native_ecology_fire")
    public static void actualFireDispatchRequiresPresentFundedFirefighterAndPreservesPrivateProperty(GameTestHelper helper) throws Exception {
        var fixture = new NativeSocietyCityLifeGameTests.Fixture(helper, true, FacilityKind.FIRE_STATION);
        var owner = TestHunters.unawakened(helper); var level = fixture.level;
        boolean oldFire = level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, level.getServer());
        var station = InfrastructureServer.planFor(level).orElseThrow().facilities().stream().filter(f -> f.kind() == FacilityKind.FIRE_STATION).findFirst().orElseThrow();
        BlockPos fire = fixture.shop.entrance().offset(0, 0, 4), privateFire = fixture.home.entrance().offset(0, 0, 4);
        Set<Long> chunks = new HashSet<>();
        Map<Long, Boolean> previouslyForced = new HashMap<>();
        long readinessStarted = System.nanoTime(), readinessGameTick = level.getGameTime();
        for (int x = (fire.getX() - 6) >> 4; x <= (fire.getX() + 6) >> 4; x++) for (int z = (fire.getZ() - 6) >> 4; z <= (fire.getZ() + 6) >> 4; z++) {
            long key = ChunkPos.asLong(x, z); chunks.add(key);
            previouslyForced.put(key, level.getForcedChunks().contains(key)); level.setChunkForced(x, z, true);
        }
        fixture.registerPlayer(owner.player); owner.player.setPos(Vec3.atBottomCenterOf(fixture.home.entrance())); owner.state().golds = 100_000;
        helper.assertTrue(CityLifeService.purchase(owner.player, fixture.home.id(), fixture.state.property(fixture.home.id()).version()).ok(),
                "A private property is acquired through the actual native wallet and deed service");
        var worker = fixture.state.civilians().stream().filter(c -> c.job() != Job.STUDENT).findFirst().orElseThrow();
        helper.assertTrue(fixture.state.employ(worker.id(), station.id()), "An existing resident becomes a funded fire-station employee");
        for (var civilian : fixture.state.civilians()) set(civilian, "routine", Routine.SHELTERED);
        set(worker, "location", station.id()); set(worker, "routine", Routine.RESPONDING);
        // Fixture starts the assigned employee at the station; physical attendance
        // is tested separately below, never inferred from a routine label.
        set(worker, "routine", Routine.WORKING);
        owner.player.setPos(Vec3.atCenterOf(fire).add(0, 0, -3)); level.addNewPlayer(owner.player);
        boolean[] done = {false}; int[] ticks = {0};
        Runnable close = () -> {
            if (done[0]) return; done[0] = true;
            level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(oldFire, level.getServer());
            for (long key : chunks) level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false);
            owner.close(); fixture.close();
        };
        try {
            prepareOriginalFireFutures(helper, fixture, owner, fire, privateFire, chunks, previouslyForced);
        } catch (RuntimeException | Error failure) {
            String reason = String.valueOf(failure.getMessage());
            var preserved = new IllegalStateException("Native fire preparation failed: "
                    + reason.substring(0, Math.min(512, reason.length())) + "; "
                    + observeFireReadiness(helper, level, owner.player, fire, chunks, previouslyForced,
                            0, readinessGameTick, readinessStarted, "native_preparation_failed_before_cleanup"), failure);
            try { close.run(); } catch (RuntimeException | Error cleanupFailure) { preserved.addSuppressed(cleanupFailure); }
            throw preserved;
        }
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                if (++ticks[0] > 300) helper.fail("Native fire fixture did not obtain ticking entity sections: "
                        + observeFireReadiness(helper, level, owner.player, fire, chunks, previouslyForced,
                                ticks[0], readinessGameTick, readinessStarted, "failed_before_cleanup"));
                if (ticks[0] == 1) observeFireReadiness(helper, level, owner.player, fire, chunks, previouslyForced,
                        ticks[0], readinessGameTick, readinessStarted, "first_poll");
                if (chunks.stream().anyMatch(key -> !level.areEntitiesLoaded(key)) || !level.isPositionEntityTicking(fire)) return;
                observeFireReadiness(helper, level, owner.player, fire, chunks, previouslyForced,
                        ticks[0], readinessGameTick, readinessStarted, "native_ready_before_fire");
                level.setBlock(fire.below(), Blocks.OAK_PLANKS.defaultBlockState(), 3); level.setBlock(fire, Blocks.FIRE.defaultBlockState(), 3);
                level.setBlock(privateFire.below(), Blocks.OAK_PLANKS.defaultBlockState(), 3); level.setBlock(privateFire, Blocks.FIRE.defaultBlockState(), 3);
                BlockPos chest = privateFire.offset(2, 0, 0); level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
                ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 4));
                level.getBlockState(fire).tick(level, fire, level.random); level.getBlockState(privateFire).tick(level, privateFire, level.random);
                level.getBlockState(fire).tick(level, fire, level.random);
                helper.assertTrue(fixture.state.incidents().size() == 1, "Real native fire ticks report one deduplicated public incident and exclude player property");
                var incident = fixture.state.incidents().iterator().next();
                var process = CityLifeService.class.getDeclaredMethod("processIncidents", net.minecraft.server.MinecraftServer.class,
                        CityLifeState.class, long.class, InfrastructurePlan.class, int.class); process.setAccessible(true);
                var plan = InfrastructureServer.planFor(level).orElseThrow(); long cycle = CityLifeService.cycle(level.getServer());
                process.invoke(null, level.getServer(), fixture.state, cycle, plan, 1);
                helper.assertTrue(incident.workers().contains(worker.id()) && incident.responder().equals(station.id()),
                        "Existing dispatch selects the real firefighter and their commissioned station");
                for (int n = 0; n < 5; n++) process.invoke(null, level.getServer(), fixture.state, cycle + n + 1, plan, 1);
                helper.assertTrue(!incident.nativeResolved() && level.getBlockState(fire).is(Blocks.FIRE),
                        "Elapsed incident cycles and an assigned but absent employee cannot extinguish visible fire");
                Villager body = EntityType.VILLAGER.create(level); helper.assertTrue(body != null, "Native civilian entity factory exists");
                body.setUUID(worker.id()); body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
                body.setPos(Vec3.atBottomCenterOf(fire.offset(2, 0, 0))); body.setNoAi(true); body.setNoGravity(true);
                helper.assertTrue(level.addFreshEntity(body) && level.getEntity(worker.id()) == body, "The same employee identity physically attends the incident");
                long total = fixture.state.totalGold(), funds = fixture.state.publicBalance(incident.country()), cash = fixture.state.business(station.id()).cash();
                CityDisasterService.advance(level, fixture.state, incident);
                helper.assertTrue(level.getBlockState(fire).isAir() && fixture.state.publicBalance(incident.country()) == funds - 1
                                && fixture.state.business(station.id()).cash() == cash + 1 && fixture.state.totalGold() == total,
                        "One actual fire block is extinguished by the attending employee for one conserved public-to-station payment");
                CityDisasterService.advance(level, fixture.state, incident);
                helper.assertTrue(incident.nativeResolved() && level.getBlockState(privateFire).is(Blocks.FIRE)
                                && ((ChestBlockEntity) level.getBlockEntity(chest)).getItem(0).getCount() == 4,
                        "Only an observed clear fire area resolves; protected private flame and native chest inventory survive");
                var restored = (SocietyServicesCarrier) (Object) NativeSocietyCityLifeGameTests.load(
                        fixture.data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                helper.assertTrue(restored.hg$getServices().cityLife().incident(incident.id()).nativeResolved(),
                        "Native Society save/load preserves the real incident outcome");
                close.run(); helper.succeed();
            } catch (Exception | Error failure) { close.run(); rethrow(failure); }
        });
    }

    /** Finish only the native work behind the already-issued original tickets.
     * GameTest runs without ordinary 50ms pacing. This finite setup neither
     * ticks the level nor drains entity IO; the original 300 polls still require
     * actual IO and entity ticking before any fire or response is exercised. */
    private static void prepareOriginalFireFutures(GameTestHelper helper,
            NativeSocietyCityLifeGameTests.Fixture fixture, TestHunters owner, BlockPos fire,
            BlockPos privateFire, Set<Long> chunks, Map<Long, Boolean> previouslyForced) {
        var level = fixture.level; var body = owner.player; var identity = body.getUUID();
        long gameTick = level.getGameTime(), testTick = helper.getTick(), began = System.nanoTime();
        long bound = java.util.concurrent.TimeUnit.SECONDS.toNanos(8);
        int bodyTick = body.tickCount; var position = body.position(); var wallet = owner.state();
        double gold = wallet.golds; long cycle = fixture.data.getSimulationCycle(), changes = fixture.state.changes();
        var services = fixture.carrier.hg$getServices();
        var deed = fixture.state.property(fixture.home.id());
        String originalCity = CityLifeCodec.encode(fixture.state);
        helper.assertTrue(level.getEntity(identity) == body && body.serverLevel() == level && body.isAlive()
                        && !body.isRemoved() && deed != null && deed.owner().id().equals(identity)
                        && services != null && services.cityLife() == fixture.state,
                "Native fire preparation starts with the original registered owner, paid deed and installed city state");
        var originalChunks = new LinkedHashMap<Long, net.minecraft.world.level.chunk.LevelChunk>();
        for (long key : chunks) {
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            helper.assertTrue(chunk != null && level.getForcedChunks().contains(key),
                    "Native fire preparation requires only the original already-loaded, already-forced chunks");
            originalChunks.put(key, chunk);
        }
        var originalBlocks = new LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var at : List.of(fire.below(), fire, fire.above(), privateFire.below(), privateFire, privateFire.above(), privateFire.offset(2, 0, 0))) {
            var chunk = level.getChunkSource().getChunkNow(Math.floorDiv(at.getX(), 16), Math.floorDiv(at.getZ(), 16));
            helper.assertTrue(chunk != null, "Original public/private fire and chest cells are already loaded before native preparation");
            originalBlocks.put(at, chunk.getBlockState(at));
        }
        observeFireReadiness(helper, level, body, fire, chunks, previouslyForced, 0, gameTick, began, "native_preparation_started");
        while (true) {
            boolean complete = true;
            for (long key : chunks) {
                var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(key);
                var future = holder == null ? null : holder.getEntityTickingChunkFuture();
                var result = future == null || !future.isDone() || future.isCompletedExceptionally() ? null : future.getNow(null);
                if (result == null || !result.isSuccess()) { complete = false; break; }
            }
            if (complete) break;
            helper.assertTrue(System.nanoTime() - began < bound,
                    "Original fire chunk futures must finish within the eight-second native preparation bound");
            if (!level.getChunkSource().pollTask()) java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
        }
        // A final native task that completes late cannot escape the same bound.
        helper.assertTrue(System.nanoTime() - began < bound,
                "Original fire chunk futures completed outside the same eight-second preparation bound");
        boolean sameClocks = level.getGameTime() == gameTick && helper.getTick() == testTick
                && body.tickCount == bodyTick && fixture.data.getSimulationCycle() == cycle;
        boolean sameBody = owner.player == body && level.getEntity(identity) == body && body.getUUID().equals(identity)
                && body.serverLevel() == level && !body.isRemoved() && body.isAlive() && body.position().equals(position);
        boolean sameChunks = originalChunks.entrySet().stream().allMatch(entry -> level.getForcedChunks().contains(entry.getKey())
                && level.getChunkSource().getChunkNow(ChunkPos.getX(entry.getKey()), ChunkPos.getZ(entry.getKey())) == entry.getValue());
        boolean sameBlocks = originalBlocks.entrySet().stream().allMatch(entry -> {
            var at = entry.getKey();
            var chunk = level.getChunkSource().getChunkNow(Math.floorDiv(at.getX(), 16), Math.floorDiv(at.getZ(), 16));
            return chunk != null && entry.getValue().equals(chunk.getBlockState(at));
        });
        boolean sameWallet = owner.state() == wallet && Double.doubleToLongBits(wallet.golds) == Double.doubleToLongBits(gold);
        boolean sameCity = fixture.carrier.hg$getServices() == services && services.cityLife() == fixture.state
                && fixture.state.changes() == changes && originalCity.equals(CityLifeCodec.encode(fixture.state));
        boolean sameDeed = fixture.state.property(fixture.home.id()) == deed;
        helper.assertTrue(sameClocks && sameBody && sameChunks && sameBlocks && sameWallet && sameCity && sameDeed,
                "Native fire preparation must preserve the original fixture: clocks=" + sameClocks + "/body=" + sameBody
                        + "/chunks=" + sameChunks + "/blocks=" + sameBlocks + "/wallet=" + sameWallet
                        + "/city_funds_and_deeds=" + sameCity + "/deed_identity=" + sameDeed);
        helper.assertTrue(System.nanoTime() - began < bound,
                "Original fire preparation and invariant checks must finish within the same eight-second bound");
        observeFireReadiness(helper, level, body, fire, chunks, previouslyForced, 0, gameTick, began, "native_futures_prepared_originals_unchanged");
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_NATIVE_FIRE_PREPARATION chunks={} wall_ms={} unchanged_game_tick={} unchanged_test_tick={} unchanged_owner_tick={} unchanged_owner_gold={} unchanged_original_blocks={} exact_city_checkpoint=true original_deed=true",
                chunks.size(), (System.nanoTime() - began) / 1_000_000, gameTick, testTick, bodyTick, gold, originalBlocks.size());
        helper.assertTrue(System.nanoTime() - began < bound,
                "Original fire preparation including its receipt must finish within the same eight-second bound");
    }

    /** Existing original tickets and native futures only. In particular, no
     * chunk task, entity-IO drain or extra world tick is performed by this read.
     * The bounded failure text survives in the native XML already retained by CI. */
    private static String observeFireReadiness(GameTestHelper helper, ServerLevel level,
            net.minecraft.server.level.ServerPlayer owner, BlockPos fire, Set<Long> chunks,
            Map<Long, Boolean> previouslyForced, int waited, long firstGameTick, long began, String phase) {
        String json;
        try {
            var row = new LinkedHashMap<String, Object>();
            row.put("phase", phase); row.put("readiness_ticks", waited); row.put("readiness_tick_limit", 300);
            row.put("test_tick", helper.getTick()); row.put("test_tick_limit", 350);
            row.put("game_tick", level.getGameTime()); row.put("first_game_tick", firstGameTick);
            row.put("wall_ms", (System.nanoTime() - began) / 1_000_000);
            row.put("fire", List.of(fire.getX(), fire.getY(), fire.getZ()));
            row.put("fire_entity_ticking", level.isPositionEntityTicking(fire));
            row.put("owner", Map.of("uuid", owner.getUUID(), "registered", level.getEntity(owner.getUUID()) == owner,
                    "same_level", owner.serverLevel() == level, "alive", owner.isAlive(), "native_ticks", owner.tickCount,
                    "position", List.of(owner.getX(), owner.getY(), owner.getZ())));
            row.put("chunk_count", chunks.size()); row.put("chunk_limit", 4); row.put("all_chunks_recorded", chunks.size() <= 4);
            var observations = new ArrayList<Map<String, Object>>();
            for (long key : chunks.stream().sorted().limit(4).toList()) {
                var position = new ChunkPos(key); var value = new LinkedHashMap<String, Object>(); observations.add(value);
                var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(key);
                var future = holder == null ? null : holder.getEntityTickingChunkFuture();
                var result = future == null || !future.isDone() || future.isCompletedExceptionally() ? null : future.getNow(null);
                value.put("chunk", List.of(position.x, position.z)); value.put("previously_forced", previouslyForced.get(key));
                value.put("forced", level.getForcedChunks().contains(key));
                value.put("full_loaded", level.getChunkSource().getChunkNow(position.x, position.z) != null);
                value.put("holder_present", holder != null); value.put("entity_future_done", future != null && future.isDone());
                value.put("entity_future_exceptional", future != null && future.isCompletedExceptionally());
                value.put("entity_future_success", result != null && result.isSuccess());
                value.put("entity_distance", level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(key));
                value.put("entities_loaded", level.areEntitiesLoaded(key));
                value.put("entity_ticking", level.isPositionEntityTicking(position.getMiddleBlockPosition(fire.getY())));
            }
            row.put("chunks", observations);
            json = new com.google.gson.Gson().toJson(row);
            int bytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if (bytes > 8192) json = "{\"omitted\":\"oversized\",\"bytes\":" + bytes + ",\"limit\":8192}";
        } catch (RuntimeException failure) {
            json = "{\"observation_error\":\"" + failure.getClass().getName() + "\"}";
        }
        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FIRE_READINESS {}", json);
        return json;
    }

    @GameTest(template = "empty", timeoutTicks = NativeFixtureReadiness.SETUP_TICK_BACKSTOP + 800, batch = "huntersgates_native_ecology_annex")
    public static void nativeTwoBossDungeonRevealsOrdinaryHiddenRoomWithoutEarlyClearOrDuplicateInstance(GameTestHelper helper) throws Exception {
        var fixture = new NativeSocietyCityLifeGameTests.Fixture(helper, false); var hunter = TestHunters.awakened(helper); var level = fixture.level;
        BlockPos origin = new BlockPos(900_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 400) * 96, 100, 950_000);
        Set<Long> chunks = new HashSet<>();
        for (int x = (origin.getX() - 1) >> 4; x <= (origin.getX() + 30) >> 4; x++) for (int z = (origin.getZ() - 1) >> 4; z <= (origin.getZ() + 48) >> 4; z++) {
            chunks.add(ChunkPos.asLong(x, z)); level.setChunkForced(x, z, true); level.getChunk(x, z);
        }
        UUID[] id = {null}; int[] ticks = {0}, stage = {0}; boolean[] done = {false};
        long readinessStarted = System.nanoTime();
        Runnable close = () -> {
            if (done[0]) return; done[0] = true;
            if (id[0] != null) {
                var registry = DungeonInstanceSavedData.get(level); var instance = registry.getInstance(id[0]).orElse(null);
                if (instance != null) for (var encounter : instance.encounters()) for (UUID mob : encounter.trackedMobs()) {
                    Entity body = level.getEntity(mob); if (body != null) body.discard();
                }
                registry.remove(id[0]);
            }
            hunter.close(); fixture.close();
            for (long key : chunks) level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false);
        };
        NativeFixtureReadiness.run(helper, "native_hidden_annex", () -> NativeFixtureReadiness.ready(level, chunks, origin.getY()), 750, () -> {
            if (done[0]) return;
            try {
                if (++ticks[0] > 750) helper.fail("Native hidden combat annex did not finish; stage=" + stage[0] + "/instance=" + id[0] + "/player_ticks=" + hunter.player.tickCount + "/" + NativeFixtureReadiness.describe(level, chunks, origin.getY(), readinessStarted));
                if (chunks.stream().anyMatch(key -> !level.areEntitiesLoaded(key)) || !level.isPositionEntityTicking(origin)) return;
                if (id[0] == null) {
                    helper.assertTrue(DungeonDataManager.snapshot().dungeon(HiddenDungeonService.DUNGEON).isPresent(),
                            "SLR's real reload listener validates the original dungeon definition, pools and structure");
                    var generated = DungeonRuntimeGenerator.generate(level, HiddenDungeonService.DUNGEON, origin, 41L, List.of(hunter.player), null);
                    helper.assertTrue(generated.success(), "Native planner/generator places the original complete dungeon: " + generated.message());
                    id[0] = generated.instanceId(); fixture.registerPlayer(hunter.player);
                    hunter.player.setPos(Vec3.atBottomCenterOf(generated.playerStart())); hunter.player.setNoGravity(true); hunter.player.getAbilities().invulnerable = true;
                    hunter.player.getPersistentData().putString("slr_dungeon_instance", id[0].toString()); level.addNewPlayer(hunter.player);
                    var active = modern(); Boolean previous = active.put(level, true);
                    try {
                        ResourceLocation ordinary = ResourceLocation.fromNamespaceAndPath("slrdungeons", "blood_catacombs"); int variations = 0;
                        for (int n = 0; n < 1200; n++) {
                            BlockPos spot = origin.offset(n, 0, 0); var selected = HiddenDungeonService.select(level, spot, ordinary, "D");
                            if (selected.equals(HiddenDungeonService.DUNGEON)) variations++;
                            helper.assertTrue(selected.equals(HiddenDungeonService.select(level, spot, ordinary, "D"))
                                            && HiddenDungeonService.select(level, spot, ordinary, "E").equals(ordinary),
                                    "Native ordinary D-rank variation is stable per admitted location and never substitutes another rank");
                        }
                        helper.assertTrue(variations > 20 && variations < 90, "The native-admission selection supplies a bounded uncommon variation");
                    } finally { if (previous == null) active.remove(level); else active.put(level, previous); }
                    return;
                }
                var instance = DungeonInstanceSavedData.get(level).getInstance(id[0]).orElseThrow();
                var outerGuards = instance.encounter("r0:outer:guards").orElseThrow();
                var outerBoss = instance.encounter(HiddenDungeonService.FIRST_BOSS).orElseThrow();
                var innerGuards = instance.encounter("r0:inner:guards").orElseThrow();
                var innerBoss = instance.encounter(HiddenDungeonService.SECOND_BOSS).orElseThrow();
                if (stage[0] == 0 && !outerGuards.trackedMobs().isEmpty()) {
                    helper.assertTrue(!innerGuards.activated() && level.getBlockState(origin.offset(14, 2, 19)).is(Blocks.POLISHED_DEEPSLATE),
                            "The initial ordinary room has actual native guards while the concealed chamber remains sealed and unspawned");
                    kill(helper, level, outerGuards); stage[0] = 1;
                } else if (stage[0] == 1 && !outerBoss.trackedMobs().isEmpty()) {
                    kill(helper, level, outerBoss);
                    helper.assertTrue(outerBoss.completed() && !instance.completed() && !innerGuards.activated()
                                    && level.getBlockState(origin.offset(14, 2, 19)).isAir(),
                            "Actual first-boss death opens the seal through the observer but native all-boss rules prevent an early clear");
                    var load = DungeonInstanceSavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class); load.setAccessible(true);
                    var saved = (DungeonInstanceSavedData) load.invoke(null, DungeonInstanceSavedData.get(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                    var recovered = saved.getInstance(id[0]).orElseThrow();
                    helper.assertTrue(recovered.encounter(HiddenDungeonService.FIRST_BOSS).orElseThrow().completed() && !recovered.completed(),
                            "The native checkpoint remembers the first boss while keeping the hidden-room clear outstanding");
                    level.setBlock(origin.offset(13, 1, 19), Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
                    hunter.player.setPos(Vec3.atBottomCenterOf(origin.offset(14, 1, 27))); stage[0] = 2;
                } else if (stage[0] == 2 && !innerGuards.trackedMobs().isEmpty()) {
                    helper.assertTrue(!innerBoss.activated() && !instance.completed(), "Entering the actual second chamber activates only its native first wave");
                    kill(helper, level, innerGuards); stage[0] = 3;
                } else if (stage[0] == 3 && !innerBoss.trackedMobs().isEmpty()) {
                    kill(helper, level, innerBoss);
                    helper.assertTrue(instance.completed() && instance.encounters().stream().allMatch(DungeonInstanceSavedData.EncounterState::completed)
                                    && level.getBlockState(origin.offset(13, 1, 19)).is(Blocks.DIAMOND_BLOCK)
                                    && DungeonInstanceSavedData.get(level).listInstances().stream().filter(i -> i.id().equals(id[0])).count() == 1,
                            "The real second boss completes exactly one native instance and preserves replacement blocks; no addon reward or extra completion owner exists");
                    close.run(); helper.succeed();
                }
            } catch (Exception | Error failure) { close.run(); rethrow(failure); }
        }, close, () -> NativeFixtureReadiness.describe(level, chunks, origin.getY(), readinessStarted));
    }

    private static void kill(GameTestHelper helper, ServerLevel level, DungeonInstanceSavedData.EncounterState encounter) {
        for (UUID mobId : List.copyOf(encounter.trackedMobs())) {
            Entity entity = level.getEntity(mobId);
            helper.assertTrue(entity instanceof LivingEntity && entity.isAlive(), "Native runtime publishes each tracked living combatant before a real death");
            if (entity instanceof Mob mob) mob.setNoAi(true);
            ((LivingEntity) entity).hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        }
        helper.assertTrue(encounter.completed(), "Actual living-death events commit the native encounter's complete state");
    }

    @SuppressWarnings("unchecked") private static Map<ServerLevel, Boolean> modern() throws ReflectiveOperationException {
        Field field = ModernWorldServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true); return (Map<ServerLevel, Boolean>) field.get(null);
    }
    private static void set(Object owner, String name, Object value) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); field.set(owner, value);
    }
    private static void rethrow(Throwable failure) {
        if (failure instanceof RuntimeException runtime) throw runtime;
        if (failure instanceof Error error) throw error;
        throw new AssertionError(failure);
    }
}
