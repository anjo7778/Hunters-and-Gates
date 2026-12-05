package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.monster.trial.AdaptiveTrialCarrier;
import com.huntersandgates.monster.trial.AdaptiveTrialProfile;
import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import com.mojang.serialization.JsonOps;
import fr.saruki.slrdungeons.config.SlrGameRules;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonLevelHelper;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.Portal12Entity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.UrgentQuestManager;
import net.solocraft.util.daily.DailyQuestLifecycleManager;
import net.solocraft.util.daily.DailyQuestObjectiveManager;

/** Genuine optional-provider absence, original entry/return, and paid ability outcome comparison. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeAdaptivePracticeWithoutSocietyGameTests {
    private static final ResourceKey<Level> DESTINATION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.parse("sololeveling:dungeon_dimension_d"));
    private static final ResourceLocation ORDINARY = ResourceLocation.parse("slrdungeons:kobold_fortress");

    @GameTest(template = "empty", batch = "huntersgates_adaptive_without_society", timeoutTicks = 20_000)
    public static void actualManualPracticeWithoutSocietyKeepsPaidCastCostsAndReturnsWithoutMastery(GameTestHelper helper) {
        helper.assertTrue(!ModList.get().isLoaded("hunter_society"), "This holder must execute with the actual optional Society provider absent");
        var fixture = new Fixture(helper);
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
        try { fixture.open(); }
        catch (Throwable failure) { fixture.close(); throw new IllegalStateException("Core-only Adaptive setup failed", failure); }
        helper.onEachTick(() -> {
            if (fixture.closed) return;
            try {
                helper.assertTrue(System.nanoTime() - fixture.wallStart < TimeUnit.SECONDS.toNanos(150),
                        "Bounded original no-Society journey: " + fixture.diagnostic());
                if (fixture.tick()) { fixture.close(); helper.succeed(); }
            } catch (Throwable failure) {
                try { fixture.close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Core-only Adaptive native phase failed: " + fixture.diagnostic(), failure);
            }
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel home;
        final MinecraftServer server;
        final BlockPos origin;
        final long wallStart = System.nanoTime();
        final List<Runnable> cleanup = new ArrayList<>();
        final Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        final Map<Long, Boolean> tickets = new LinkedHashMap<>();
        final List<DatapackGateEntity> gates = new ArrayList<>();
        final List<DungeonInstanceSavedData.Instance> owned = new ArrayList<>();
        final Set<UUID> bodies = new HashSet<>(), deaths = new HashSet<>();
        final Map<UUID, Float> damage = new HashMap<>(), boneDamage = new HashMap<>();
        final List<NativeCastCommits.Receipt> paid = new ArrayList<>();
        final Set<String> rawSkillEncodings = new HashSet<>();
        final Observation observer;
        TestHunters hunter;
        ServerLevel dungeon;
        DatapackGateEntity gate;
        DungeonInstanceSavedData.Instance instance;
        CompoundTag before;
        String beforeRawSkills;
        UUID castTarget, practice;
        Path proof;
        long began, stageAt, castAt, lastAttack = Long.MIN_VALUE / 2;
        int stage, practicePaid, ordinaryPaid;
        double entryWallet;
        boolean ordinary, castConfirmed, nativeReturnToken, closed, observing;

        Fixture(GameTestHelper helper) {
            this.helper = helper; home = helper.getLevel(); server = home.getServer();
            origin = helper.absolutePos(new BlockPos(3, 2, 3)); observer = new Observation(this);
        }
        void open() throws Exception {
            dungeon = nativeDungeon();
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = -1; y <= 3; y++) {
                BlockPos pos = origin.offset(x, y, z); floor.put(pos, home.getBlockState(pos));
                home.setBlock(pos, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            booleanRule(home, SololevelingModGameRules.SOLO_LEVELING_STORY_MODE, false);
            booleanRule(home, SololevelingModGameRules.SOLO_DUNGEON_PROGRESSION_ONLY, false);
            booleanRule(dungeon, SlrGameRules.DUNGEONS, true);
            booleanRule(dungeon, SlrGameRules.GOLDEN_GATES, false);
            booleanRule(dungeon, SlrGameRules.SURPRISE_RED_GATES, false);
            String previousCleared = SololevelingModVariables.MapVariables.get(home).GatesCleared;
            cleanup.add(() -> SololevelingModVariables.MapVariables.get(home).GatesCleared = previousCleared);
            hunter = TestHunters.opposing(helper); hunter.observeNativePresences(); hunter.player.setGameMode(GameType.SURVIVAL);
            hunter.player.connection.getConnection().setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(server.registryAccess(), hunter.player.connection.getConnectionType())), hunter.player.connection);
            hunter.observeNativePlayerTicks(); hunter.acknowledgeNativeTeleports();
            // Controlled existing character prerequisites, before any consent, costs, or measured combat.
            var state = hunter.state(); state.Player = true; state.HunterRank = 4; state.ranking = "B";
            state.Level = 6; state.prevLevel = 6; state.Strength = 1_000; state.Vitality = 1_000;
            state.Intelligence = 100; state.Speed = 20; state.perception = 20; state.golds = 1_000_000;
            hunter.player.getAbilities().invulnerable = true;
            hunter.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            PowerProfiles.assignForTest(hunter.player, PowerFamily.SANS);
            helper.assertTrue(PowerProgression.get(hunter.player).orElseThrow().families().get("sans").evidence().isEmpty(),
                    "The owned Beginner family starts without a fabricated mastery outcome");
            teleport(Vec3.atBottomCenterOf(origin));
            NeoForge.EVENT_BUS.register(observer); observing = true;
            proof = Path.of("adaptive-native-proof", "without-society-" + hunter.player.getUUID()); Files.createDirectories(proof);
            began = stageAt = home.getGameTime();
        }

        boolean tick() throws Exception {
            hunter.acknowledgeNativeTeleports();
            if (stage == 0) {
                if (elapsed() < 80) return false;
                hunter.player.setHealth(hunter.player.getMaxHealth()); hunter.state().MP = HunterMana.maximum(hunter.player);
                DailyQuestLifecycleManager.startQuestNow(hunter.player);
                helper.assertTrue(DailyQuestObjectiveManager.isQuestActive(hunter.player) && !UrgentQuestManager.hasActiveQuest(hunter.player),
                        "An actual daily assignment and no urgent obligation precede manual admission");
                gate = manualGate(AdaptiveTrialProfile.DUNGEON, 24_768);
                double wallet = hunter.state().golds;
                gate.mobInteract(hunter.player, InteractionHand.MAIN_HAND);
                helper.assertTrue(!hunter.state().dungeoning && hunter.state().golds == wallet
                                && !DatapackDungeonGateHandler.isGenerated(gate)
                                && !gate.getPersistentData().getBoolean("slr_datapack_gate_generating"),
                        "The actual core entry refuses missing individual consent before native payment or generation");
                server.getCommands().performPrefixedCommand(hunter.player.createCommandSourceStack(), "huntertrial consent");
                enter(); advance(1); return false;
            }
            if (stage == 1) return arrived();
            if (stage == 2) return fight();
            if (stage == 3) return returned();
            throw new AssertionError("Unknown native phase " + stage);
        }
        void enter() {
            entryWallet = hunter.state().golds;
            gate.mobInteract(hunter.player, InteractionHand.MAIN_HAND);
            helper.assertTrue(hunter.state().dungeoning && gate.getPersistentData().getBoolean("slr_datapack_gate_generating"),
                    "Original no-provider interaction schedules its genuine five-tick generation queue");
        }
        boolean arrived() throws java.io.IOException {
            String raw = hunter.player.getPersistentData().getString("slr_dungeon_instance");
            if (hunter.player.serverLevel() != dungeon || raw.isEmpty()) return false;
            instance = DungeonInstanceSavedData.get(dungeon).getInstance(UUID.fromString(raw)).orElseThrow(); owned.add(instance);
            helper.assertTrue(instance.dimension().equals(DESTINATION) && !instance.completed() && hunter.state().dungeoning
                            && hunter.state().golds <= entryWallet && instance.participants().equals(Set.of(hunter.player.getUUID()))
                            && raw.equals(gate.getPersistentData().getString("slr_datapack_gate_instance")),
                    "Actual core queue owns the generated Instance, original destination, cost and participant");
            var slot = ((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial();
            if (!ordinary) {
                practice = instance.id(); var admission = slot.admission();
                helper.assertTrue(admission != null && !slot.quarantined() && admission.gate().equals(gate.getUUID())
                                && admission.instance().equals(instance.id()) && admission.seed() == instance.seed()
                                && admission.effectiveLevel() == 6 && instance.effectiveLevel() == 6
                                && admission.profileSha256().equals(AdaptiveTrialProfile.SHA256)
                                && admission.admits(hunter.player.getUUID()) && AdaptiveTrialRewards.practicePlayer(hunter.player),
                        "The transformed core Instance freezes the actual consented identity and native scale without optional classes");
            } else helper.assertTrue(instance.dungeonId().equals(ORDINARY) && !slot.present() && !AdaptiveTrialRewards.practicePlayer(hunter.player),
                    "The same player's later ordinary native Instance retains an absent practice record");
            for (var encounter : instance.encounters()) {
                for (var marker : encounter.markers()) force(marker.position());
                encounter.triggerBounds().ifPresent(bounds -> force(center(bounds)));
            }
            instance.playerStart().ifPresent(this::force); instance.exit().ifPresent(this::force);
            before = progress(); beforeRawSkills = hunter.state().Plist;
            if (!ordinary) assertPracticeProgress("actual admission");
            bodies.clear(); deaths.clear(); castTarget = null; castConfirmed = false; advance(2); return false;
        }
        boolean fight() throws Exception {
            if (!ordinary) assertPracticeProgress("actual practice ticks and paid hits");
            if (castTarget != null && !castConfirmed) {
                if (boneDamage.getOrDefault(castTarget, 0F) > 0) {
                    // Native outcome dispatch follows damage. Observe it on the next native server phase.
                    if (home.getGameTime() - castAt < 12) return false;
                    castConfirmed = true;
                    if (ordinary) helper.assertTrue(!PowerProgression.get(hunter.player).orElseThrow().families().get("sans").evidence().isEmpty(),
                            "Original paid Bone Barrage against an ordinary native body creates real mastery evidence");
                    else assertPracticeProgress("actual paid practice Bone Barrage");
                } else {
                    helper.assertTrue(home.getGameTime() - castAt < 70, "Actual paid projectile must hit its original moving body: " + diagnostic());
                    return false;
                }
            }
            if (instance.completed()) {
                helper.assertTrue(castConfirmed && !deaths.isEmpty() && deaths.containsAll(bodies),
                        "A paid native projectile outcome and real deaths precede native completion");
                if (!ordinary) helper.assertTrue(bodies.size() == 3 && !hunter.state().BossKilled,
                        "Exactly the original two Vindicators and champion finish without campaign compatibility");
                else {
                    var row = new CompoundTag(); row.putUUID("instance", instance.id()); row.putString("dungeon", instance.dungeonId().toString());
                    row.put("baseline_progress", before.copy()); row.put("observed_progress", progress());
                    row.putString("raw_skills", hunter.state().Plist); row.putInt("observed_bodies", bodies.size());
                    row.putInt("observed_deaths", deaths.size());
                    NbtIo.writeCompressed(row, proof.resolve("ordinary-reward-control.nbt"));
                    helper.assertTrue(hunter.state().BossKilled, "Later ordinary native completion retains campaign compatibility");
                    helper.assertTrue(!PowerProgression.get(hunter.player).orElseThrow().families().get("sans").evidence().isEmpty(),
                            "Later ordinary paid projectile damage retains actual original mastery evidence");
                    helper.assertTrue(hunter.state().Xp > before.getDouble("xp") || hunter.state().Level > before.getDouble("level"),
                            "Later ordinary reward-bearing native kills must produce positive original player XP: " + row);
                }
                useReturn(); advance(3); return false;
            }
            var next = instance.encounters().stream().filter(value -> !value.completed())
                    .sorted(java.util.Comparator.comparing(DungeonInstanceSavedData.EncounterState::boss)
                            .thenComparingInt(DungeonInstanceSavedData.EncounterState::sequenceOrder)).findFirst().orElseThrow();
            if (next.trackedMobs().isEmpty()) {
                BlockPos trigger = next.triggerBounds().map(NativeAdaptivePracticeWithoutSocietyGameTests::center)
                        .orElseGet(() -> next.markers().getFirst().position());
                force(trigger); if (dungeon.isPositionEntityTicking(trigger)) teleport(Vec3.atBottomCenterOf(trigger)); return false;
            }
            // Capture the original whole activated wave before one paid projectile
            // can genuinely kill more than the first iterated body.
            for (UUID id : List.copyOf(next.trackedMobs())) if (dungeon.getEntity(id) instanceof Mob body && body.isAlive()) {
                if (bodies.add(id) && ordinary) {
                    helper.assertTrue(body.getPersistentData().contains("slr_dungeon_base_xp", Tag.TAG_ANY_NUMERIC)
                                    && body.getPersistentData().getInt("slr_dungeon_base_xp") > 0 && !AdaptiveTrialRewards.practiceTarget(body),
                            "The selected original ordinary pool must actually supply positive native XP before combat: " + body.getPersistentData());
                    var saved = new CompoundTag(); helper.assertTrue(body.save(saved), "Original ordinary reward target is serializable");
                    NbtIo.writeCompressed(saved, proof.resolve("ordinary-native-body-" + id + ".nbt"));
                }
            }
            for (UUID id : List.copyOf(next.trackedMobs())) {
                if (!(dungeon.getEntity(id) instanceof Mob body) || !body.isAlive()) continue;
                force(body.blockPosition()); bodies.add(id);
                if (!ordinary) helper.assertTrue(body.getType() == EntityType.VINDICATOR && !body.isNoAi()
                                && DungeonLevelHelper.levelOf(body) == 6 && AdaptiveTrialRewards.practiceTarget(body),
                        "Practice keeps original bodies, actual AI, original native level and strict reward exclusion");
                if (castTarget == null) { cast(body); return false; }
                if (home.getGameTime() - castAt < 75) return false; // Let only actual projectile ticks finish before melee.
                if (home.getGameTime() - lastAttack >= 25 && hunter.player.getAttackStrengthScale(.5F) >= .99F && approach(body, 1.6)) {
                    lastAttack = home.getGameTime(); hunter.player.attack(body); return false;
                }
            }
            return false;
        }
        void cast(Mob body) {
            if (AbilityCooldowns.isOnCooldown(hunter.player, "huntersgates", "bone_barrage") || !approach(body, 2.2)) return;
            hunter.player.lookAt(EntityAnchorArgument.Anchor.EYES, body.getEyePosition());
            double mana = HunterMana.current(hunter.player); int prior = paid.size();
            try (var watch = NativeCastCommits.observe(hunter.player, 20,
                    () -> !closed && hunter.player.serverLevel() == dungeon && body.level() == dungeon,
                    receipt -> { if (receipt.abilityId().equals("bone_barrage")) paid.add(receipt); }).orElseThrow()) {
                helper.assertTrue(HunterAbilityRegistry.cast(hunter.player, PowerAbilities.byId("bone_barrage").name()),
                        "The ordinary public native skill registry must accept this real paid cast");
            }
            helper.assertTrue(paid.size() == prior + 1, "Exactly one original commit receipt witnesses the cast");
            var receipt = paid.getLast();
            helper.assertTrue(receipt.actorId().equals(hunter.player.getUUID()) && receipt.level() == dungeon && !receipt.borrowed()
                            && receipt.paymentKind() == NativeCastCommits.PaymentKind.PLAYER_MANA && receipt.paidAmount() > 0
                            && Math.abs(mana - HunterMana.current(hunter.player) - receipt.paidAmount()) < .000001
                            && AbilityCooldowns.isOnCooldown(hunter.player, "huntersgates", "bone_barrage")
                            && dungeon.getEntitiesOfClass(PowerConstructEntity.class, hunter.player.getBoundingBox().inflate(5),
                                value -> value.ownedBy(hunter.player) && value.abilityId().equals("bone_barrage") && value.flying()).size() == 3,
                    "Original mana debit, cooldown and three leased projectiles remain real inside and outside practice");
            if (ordinary) ordinaryPaid += receipt.paidAmount(); else practicePaid += receipt.paidAmount();
            castTarget = body.getUUID(); castAt = home.getGameTime();
        }
        boolean approach(LivingEntity target, double distance) {
            for (Vec3 offset : List.of(new Vec3(-distance, 0, 0), new Vec3(distance, 0, 0), new Vec3(0, 0, -distance), new Vec3(0, 0, distance))) {
                Vec3 position = target.position().add(offset);
                if (!dungeon.noCollision(hunter.player, hunter.player.getBoundingBox().move(position.subtract(hunter.player.position())))) continue;
                teleport(position); if (hunter.player.hasLineOfSight(target) && hunter.player.distanceToSqr(target) <= 9) return true;
            }
            return false;
        }
        void useReturn() {
            var exits = dungeon.getEntitiesOfClass(Portal12Entity.class, new AABB(instance.playerStart().orElseThrow()).inflate(128),
                    value -> instance.id().toString().equals(value.getPersistentData().getString("slr_dungeon_instance")));
            helper.assertTrue(!exits.isEmpty(), "Original completion creates the scoped actual return portal");
            teleport(exits.getFirst().position()); exits.getFirst().mobInteract(hunter.player, InteractionHand.MAIN_HAND);
            hunter.acknowledgeNativeTeleports();
            nativeReturnToken = SololevelingModVariables.MapVariables.get(home).GatesCleared.contains(gate.getStringUUID());
            helper.assertTrue(nativeReturnToken && instance.id().toString().equals(gate.getPersistentData().getString("slr_datapack_gate_instance")),
                    "The real original return emits its entrance token and preserves entrance identity until close");
        }
        boolean returned() throws Exception {
            if (hunter.player.serverLevel() != home || !gate.isRemoved()) return false;
            helper.assertTrue(!hunter.state().dungeoning && hunter.player.getPersistentData().getString("slr_dungeon_instance").isEmpty()
                            && !AdaptiveTrialRewards.practicePlayer(hunter.player) && nativeReturnToken
                            && DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).isEmpty()
                            && !SololevelingModVariables.MapVariables.get(home).GatesCleared.contains(gate.getStringUUID())
                            && hunter.player.distanceToSqr(Vec3.atCenterOf(origin)) < 100,
                    "Real saved-anchor return, token consumption, entrance closure and native Instance pruning work without Society");
            if (!ordinary) {
                assertPracticeProgress("actual practice return");
                ordinary = true; gate = manualGate(ORDINARY, 25_024); enter(); advance(1); return false;
            }
            helper.assertTrue(practicePaid > 0 && ordinaryPaid > 0 && paid.size() == 2,
                    "Both measured ability casts paid their original resource owner");
            var result = new CompoundTag(); result.putUUID("practice", practice); result.putUUID("player", hunter.player.getUUID());
            result.putBoolean("society_present", ModList.get().isLoaded("hunter_society"));
            result.putInt("practice_mana_paid", practicePaid); result.putInt("ordinary_mana_paid", ordinaryPaid);
            result.putLong("native_ticks", home.getGameTime() - began); result.put("actual_final_progress", progress());
            result.putString("current_raw_skills", hunter.state().Plist);
            NbtIo.writeCompressed(result, proof.resolve("result.nbt"));
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_ADAPTIVE_WITHOUT_SOCIETY practice={} paidPractice={} paidOrdinary={} nativeTicks={} proof={}",
                    practice, practicePaid, ordinaryPaid, home.getGameTime() - began, proof);
            return true;
        }

        DatapackGateEntity manualGate(ResourceLocation definition, int coordinate) {
            var value = SololevelingModEntities.DATAPACK_GATE.get().create(home); helper.assertTrue(value != null, "Original gate factory exists");
            gates.add(value); value.setPos(Vec3.atBottomCenterOf(origin.offset(1, 0, 0))); value.setNoGravity(true); value.setNoAi(true);
            DatapackDungeonGateHandler.initializeSpawn(value, MobSpawnType.SPAWN_EGG);
            helper.assertTrue(home.addFreshEntity(value) && DatapackDungeonGateHandler.isManual(value)
                            && DatapackDungeonGateHandler.isAwaitingSelection(value), "Native explicit manual gate awaits real public selection");
            teleport(value.position().add(-1, 0, 0));
            var result = DatapackDungeonGateHandler.bindSelection(hunter.player, value, definition, ProceduralDungeonRank.D);
            helper.assertTrue(DatapackDungeonGateHandler.binding(value).filter(definition::equals).isPresent(), "Original public bindSelection: " + result);
            value.getPersistentData().putDouble("tpx", coordinate); value.getPersistentData().putDouble("tpy", 80);
            value.getPersistentData().putDouble("tpz", coordinate); // Disposable native generation site, not a generated-world substitute.
            return value;
        }
        CompoundTag progress() {
            var state = hunter.state(); var value = new CompoundTag();
            value.putDouble("xp", state.Xp); value.putDouble("level", state.Level); value.putDouble("skill_points", state.SkillPoints);
            var learned = new ListTag(); HunterSkills.learned(hunter.player).forEach(skill -> learned.add(StringTag.valueOf(skill)));
            value.put("skills", learned); value.putString("reward_1", state.reward_1); value.putString("reward_2", state.reward_2);
            value.putString("reward_3", state.reward_3); value.putString("reward_extra", state.reward_extra);
            value.putString("titles", state.unlockedTitles); value.putBoolean("boss_killed", state.BossKilled);
            value.putDouble("castle_clears", state.dkc_cleared); value.putInt("vanilla_xp", hunter.player.totalExperience);
            value.putString("daily", DailyQuestObjectiveManager.snapshot(hunter.player).toString());
            value.put("mastery", hunter.player.getData(PowerProfiles.PROGRESSION).copy()); return value;
        }
        void assertPracticeProgress(String phase) throws java.io.IOException {
            var actual = progress();
            if (rawSkillEncodings.add(hunter.state().Plist)) {
                helper.assertTrue(rawSkillEncodings.size() <= 32, "Bounded original skill-encoding evidence");
                var row = new CompoundTag(); row.putString("phase", phase); row.putLong("game_time", home.getGameTime());
                row.putString("raw_baseline", beforeRawSkills); row.putString("raw_observed", hunter.state().Plist);
                row.put("baseline_progress", before.copy()); row.put("observed_progress", actual.copy());
                NbtIo.writeCompressed(row, proof.resolve("native-skill-encoding-" + rawSkillEncodings.size() + ".nbt"));
            }
            helper.assertTrue(before.equals(actual), "No practice progression during " + phase + ": " + diagnostic()
                    + "; expected=" + before + "; actual=" + actual);
        }
        long elapsed() { return home.getGameTime() - stageAt; }
        void advance(int next) { stage = next; stageAt = home.getGameTime(); }
        void teleport(Vec3 position) { hunter.player.connection.teleport(position.x, position.y, position.z, hunter.player.getYRot(), hunter.player.getXRot()); hunter.acknowledgeNativeTeleports(); }
        String diagnostic() { return "stage=" + stage + ", ordinary=" + ordinary + ", elapsed=" + elapsed() + ", dimension="
                + (hunter == null ? "none" : hunter.player.level().dimension().location()) + ", bodies=" + bodies + ", deaths=" + deaths
                + ", actualBoneDamage=" + boneDamage + ", cast=" + castTarget; }
        void force(BlockPos position) {
            var chunk = new ChunkPos(position);
            if (!tickets.containsKey(chunk.toLong())) {
                helper.assertTrue(tickets.size() < 64, "Native fixture chunk loading stays bounded");
                tickets.put(chunk.toLong(), dungeon.getForcedChunks().contains(chunk.toLong()));
                dungeon.setChunkForced(chunk.x, chunk.z, true); dungeon.getChunk(chunk.x, chunk.z);
            }
        }
        void booleanRule(ServerLevel level, GameRules.Key<GameRules.BooleanValue> key, boolean value) {
            boolean old = level.getGameRules().getBoolean(key); level.getGameRules().getRule(key).set(value, server);
            cleanup.add(() -> level.getGameRules().getRule(key).set(old, server));
        }
        ServerLevel nativeDungeon() throws Exception {
            var existing = server.getLevel(DESTINATION); if (existing != null) return existing;
            // GameTest FLAT omits the mod LevelStem. Decode the exact shipped native dimension.
            LevelStem stem;
            try (var reader = server.getResourceManager().getResource(ResourceLocation.parse("sololeveling:dimension/dungeon_dimension_d.json")).orElseThrow().openAsReader()) {
                stem = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()), JsonParser.parseReader(reader)).getOrThrow();
            }
            var world = server.getWorldData();
            var created = new ServerLevel(server, (Executor) field(server, MinecraftServer.class, "executor"),
                    (LevelStorageSource.LevelStorageAccess) field(server, MinecraftServer.class, "storageSource"),
                    new DerivedLevelData(world, world.overworldData()), DESTINATION, stem, LoggerChunkProgressListener.createCompleted(),
                    world.isDebugWorld(), BiomeManager.obfuscateSeed(world.worldGenOptions().seed()), List.of(), false, home.getRandomSequences());
            @SuppressWarnings("unchecked") var levels = (Map<ResourceKey<Level>, ServerLevel>) field(server, MinecraftServer.class, "levels");
            cleanup.add(() -> {
                levels.remove(DESTINATION, created); server.markWorldsDirty();
                try { NeoForge.EVENT_BUS.post(new LevelEvent.Unload(created)); }
                finally { try { created.close(); } catch (java.io.IOException failure) { throw new IllegalStateException(failure); } }
            });
            levels.put(DESTINATION, created); server.markWorldsDirty(); NeoForge.EVENT_BUS.post(new LevelEvent.Load(created)); return created;
        }
        @Override public void close() {
            if (closed) return; closed = true; var failures = new ArrayList<Throwable>();
            if (observing) { NeoForge.EVENT_BUS.unregister(observer); observing = false; }
            clean(failures, () -> { if (hunter != null) { PowerCombat.clear(hunter.player); hunter.close(); } });
            clean(failures, () -> {
                if (dungeon == null) return;
                for (var value : owned) {
                    for (var encounter : value.encounters()) for (UUID id : List.copyOf(encounter.trackedMobs())) {
                        Entity body = dungeon.getEntity(id); if (body != null) body.discard();
                    }
                    for (var exit : dungeon.getEntitiesOfClass(Portal12Entity.class, new AABB(value.playerStart().orElseThrow()).inflate(128),
                            portal -> value.id().toString().equals(portal.getPersistentData().getString("slr_dungeon_instance")))) exit.discard();
                    DungeonInstanceSavedData.get(dungeon).remove(value.id());
                }
                for (var entry : tickets.entrySet()) if (!entry.getValue()) dungeon.setChunkForced(ChunkPos.getX(entry.getKey()), ChunkPos.getZ(entry.getKey()), false);
            });
            clean(failures, () -> gates.forEach(Entity::discard));
            clean(failures, () -> floor.forEach((position, state) -> home.setBlock(position, state, 3)));
            for (int i = cleanup.size() - 1; i >= 0; i--) clean(failures, cleanup.get(i));
            if (!failures.isEmpty()) {
                var problem = new IllegalStateException("No-Society native fixture cleanup failed", failures.getFirst());
                failures.stream().skip(1).forEach(problem::addSuppressed); throw problem;
            }
        }
    }
    public static final class Observation {
        final Fixture f;
        Observation(Fixture f) { this.f = f; }
        @SubscribeEvent public void damage(LivingDamageEvent.Post event) {
            if (event.getNewDamage() <= 0 || event.getSource().getEntity() != f.hunter.player) return;
            f.damage.merge(event.getEntity().getUUID(), event.getNewDamage(), Float::sum);
            if (StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> frames.limit(40)
                    .anyMatch(frame -> frame.getDeclaringClass() == PowerConstructEntity.class && frame.getMethodName().equals("tickProjectile"))))
                f.boneDamage.merge(event.getEntity().getUUID(), event.getNewDamage(), Float::sum);
        }
        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
        public void died(LivingDeathEvent event) {
            if (!event.isCanceled() && event.getSource().getEntity() == f.hunter.player
                    && f.instance != null && f.instance.id().toString().equals(event.getEntity().getPersistentData().getString("slr_dungeon_instance")))
                f.deaths.add(event.getEntity().getUUID());
        }
    }
    private static void clean(List<Throwable> failures, Runnable cleanup) { try { cleanup.run(); } catch (Throwable failure) { failures.add(failure); } }
    private static Object field(Object owner, Class<?> type, String name) throws ReflectiveOperationException { Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
    private static BlockPos center(DungeonInstanceSavedData.Bounds bounds) { return new BlockPos((bounds.min().getX() + bounds.max().getX()) / 2, bounds.min().getY() + 1, (bounds.min().getZ() + bounds.max().getZ()) / 2); }
    private NativeAdaptivePracticeWithoutSocietyGameTests() {}
}
