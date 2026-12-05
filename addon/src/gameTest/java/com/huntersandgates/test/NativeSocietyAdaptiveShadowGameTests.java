package com.huntersandgates.test;

import com.huntersandgates.monster.trial.AdaptiveTrialCarrier;
import com.huntersandgates.monster.trial.AdaptiveTrialProfile;
import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.huntersandgates.society.civic.CivicService;
import com.nexshey.huntersociety.gate.GateEntryManager;
import fr.saruki.slrdungeons.config.SlrGameRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.Portal12Entity;
import net.solocraft.entity.ShadowSoulEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.CooldownManager;
import net.solocraft.util.JobSkillManager;
import net.solocraft.util.ShadowMonarchManager;

/** Genuine soul acquisition, paid managed summon, native AI contribution and later ordinary XP. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAdaptiveShadowGameTests {
    private static final String BATCH = "huntersgates_adaptive_native_shadow";
    private static final String TYPE = "knight"; // The original soldier soul maps to the original knight roster type.
    private static final ResourceLocation ORDINARY = ResourceLocation.parse("huntersgates:ore_gallery_trial");

    @BeforeBatch(batch = BATCH) public static void prepare(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = BATCH) public static void restore(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 20_000)
    public static void earnedManagedShadowPaysItsNativeSummonAndCannotGainPracticeContributionXp(GameTestHelper helper) {
        Fixture[] current = {null}; boolean[] closed = {false}; long wallStart = System.nanoTime();
        Runnable close = () -> { if (!closed[0]) { closed[0] = true; if (current[0] != null) current[0].close(); } };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - wallStart < TimeUnit.SECONDS.toNanos(150),
                        "Bounded original shadow journey: " + (current[0] == null ? "capital" : current[0].diagnostic()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper); return;
                }
                if (current[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Original managed-shadow Adaptive journey failed", failure);
            }
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyGateLifecycleGameTests.Fixture nativeWorld;
        final NativeSocietyGateRightsGameTests.Fixture civic;
        final ServerLevel home, dungeon;
        final TestHunters owner;
        final Observation observer;
        final Set<UUID> createdBodies = new HashSet<>(), nativeDeaths = new HashSet<>();
        final Map<UUID, Float> nativeShadowDamage = new HashMap<>();
        final Map<UUID, Mob> damagedTargets = new HashMap<>();
        final List<DungeonInstanceSavedData.Instance> instances = new ArrayList<>();
        final Path proof;
        final CompoundTag receipt = new CompoundTag();
        Zombie acquisitionVictim;
        ShadowSoulEntity soul;
        Mob shadow;
        Mob contributedBody;
        DatapackGateEntity gate;
        DungeonInstanceSavedData.Instance instance;
        UUID practice, contributedTarget;
        String rosterId;
        CompoundTag baselineShadow, baselinePlayer;
        long started, stageAt, lastAttack = Long.MIN_VALUE / 2, ariseAt, summonAt;
        int stage, ariseAttempts;
        double ariseManaBefore, practiceSummonPaid, ordinarySummonPaid;
        boolean ordinary, contributionSettled, closed;

        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper; nativeWorld = new NativeSocietyGateLifecycleGameTests.Fixture(helper); civic = nativeWorld.civic;
            home = nativeWorld.overworld; dungeon = nativeWorld.nativeDungeonLevel(); nativeWorld.dungeon = dungeon;
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = -1; y <= 3; y++) {
                var pos = civic.fixtureOrigin.offset(x, y, z); nativeWorld.floor.put(pos, home.getBlockState(pos));
                boolean boundary = y == -1 || y == 3 || Math.abs(x) == 6 || Math.abs(z) == 6;
                home.setBlock(pos, boundary ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            nativeWorld.booleanRule(home, SololevelingModGameRules.SOLO_LEVELING_STORY_MODE, false);
            nativeWorld.booleanRule(home, SololevelingModGameRules.SOLO_DUNGEON_PROGRESSION_ONLY, false);
            nativeWorld.booleanRule(dungeon, SlrGameRules.DUNGEONS, true);
            nativeWorld.booleanRule(dungeon, SlrGameRules.GOLDEN_GATES, false);
            nativeWorld.booleanRule(dungeon, SlrGameRules.SURPRISE_RED_GATES, false);
            owner = TestHunters.opposing(helper); civic.players.add(owner); nativeWorld.hunter = owner;
            owner.observeNativePresences(); owner.player.setGameMode(GameType.SURVIVAL);
            owner.player.connection.getConnection().setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(home.getServer().registryAccess(), owner.player.connection.getConnectionType())), owner.player.connection);
            owner.observeNativePlayerTicks(); owner.acknowledgeNativeTeleports();
            // Existing class, rank, wealth and attributes are disclosed prerequisites, not earned in this test.
            var state = owner.state(); state.Player = true; state.JOB = 1; state.HunterRank = 4; state.ranking = "B";
            state.Level = 6; state.prevLevel = 6; state.Strength = 1_000; state.Vitality = 1_000;
            state.Intelligence = 100; state.Speed = 20; state.perception = 20; state.golds = 1_000_000;
            owner.player.getAbilities().invulnerable = true; owner.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            teleport(Vec3.atBottomCenterOf(civic.fixtureOrigin));
            civic.data.getOrCreatePlayerProfile(owner.player.getUUID());
            civic.countries.enroll(owner.player.getUUID(), true, "", civic.fixtureOrigin.getX(), civic.fixtureOrigin.getZ(), true, null, civic.cycle());
            CivicService.registerPlayer(owner.player);
            observer = new Observation(this); NeoForge.EVENT_BUS.register(observer);
            proof = Path.of("adaptive-native-proof", "shadow-" + owner.player.getUUID()); Files.createDirectories(proof);
            started = stageAt = home.getGameTime();
        }

        boolean tick() throws Exception {
            owner.acknowledgeNativeTeleports();
            if (stage == 0) {
                if (elapsed() < 80) return false;
                owner.player.setHealth(owner.player.getMaxHealth()); owner.state().MP = HunterMana.maximum(owner.player);
                helper.assertTrue(owner.state().shadowstorage > 0 && owner.state().shadowstorageusage == 0
                                && ShadowMonarchManager.ownedCountForDisplay(owner.player, TYPE) == 0
                                && HunterSkills.hasLearned(owner.player, "Arise") && HunterSkills.hasLearned(owner.player, "Dismiss Shadows"),
                        "Original live player ticks establish the existing job's storage and skills, with no fabricated shadow");
                acquisitionVictim = EntityType.ZOMBIE.spawn(home, civic.fixtureOrigin.offset(2, 0, 0), MobSpawnType.COMMAND);
                helper.assertTrue(acquisitionVictim != null && acquisitionVictim.getHealth() == acquisitionVictim.getMaxHealth()
                                && !acquisitionVictim.isNoAi(), "The ordinary original victim starts with real full health and AI");
                createdBodies.add(acquisitionVictim.getUUID()); advance(1); return false;
            }
            if (stage == 1) {
                if (acquisitionVictim.isAlive()) { attack(acquisitionVictim); return false; }
                helper.assertTrue(nativeDeaths.contains(acquisitionVictim.getUUID()), "Actual Player.attack must cause the original ordinary death");
                var souls = home.getEntitiesOfClass(ShadowSoulEntity.class, owner.player.getBoundingBox().inflate(16),
                        value -> value.getPersistentData().hasUUID("slr_arise_owner")
                                && owner.player.getUUID().equals(value.getPersistentData().getUUID("slr_arise_owner")));
                helper.assertTrue(souls.size() == 1, "Only the original real-death producer may create the one owned extractable soul");
                soul = souls.getFirst(); createdBodies.add(soul.getUUID());
                var saved = new CompoundTag(); helper.assertTrue(soul.save(saved), "The actual original soul has a native serialized identity");
                NbtIo.writeCompressed(saved, proof.resolve("original-earned-soul.nbt")); advance(2); return false;
            }
            if (stage == 2) return extract();
            if (stage == 3) {
                if (elapsed() < 80) return false; // Let real acquisition rewards and periodic original skill writers settle before admission.
                helper.assertTrue(ShadowMonarchManager.ownedCountForDisplay(owner.player, TYPE) == 1 && liveOwnedShadows(home).isEmpty(),
                        "Original dismissal retains the single genuinely acquired roster entry before practice");
                gate = gate(AdaptiveTrialProfile.DUNGEON, 25_792);
                home.getServer().getCommands().performPrefixedCommand(owner.player.createCommandSourceStack(), "huntertrial consent");
                enter(); advance(10); return false;
            }
            if (stage == 10) return arrived();
            if (stage == 11) return fight();
            if (stage == 12) return returned();
            throw new AssertionError("Unknown native shadow stage " + stage);
        }

        boolean extract() throws Exception {
            var live = liveOwnedShadows(home);
            if (!live.isEmpty()) {
                helper.assertTrue(live.size() == 1 && !soul.isAlive() && ariseAttempts > 0
                                && home.getGameTime() - ariseAt >= 12
                                && HunterMana.current(owner.player) < ariseManaBefore
                                && ShadowMonarchManager.ownedCountForDisplay(owner.player, TYPE) == 1,
                        "The original delayed Arise consumes mana and the actual soul to create one managed shadow");
                shadow = live.getFirst(); rosterId = ShadowMonarchManager.getShadowRosterId(shadow); createdBodies.add(shadow.getUUID());
                helper.assertTrue(!rosterId.isBlank() && owner.player.getUUID().equals(ShadowMonarchManager.getShadowOwnerUUID(shadow))
                                && roster().getString("type").equals(TYPE), "Actual extraction owns the exact native roster ID and body");
                receipt.putInt("actual_arise_attempts", ariseAttempts); receipt.putDouble("arise_mana_before_successful_attempt", ariseManaBefore);
                receipt.putDouble("arise_mana_observed_after", HunterMana.current(owner.player)); receipt.put("earned_roster", roster().copy());
                dismiss(); advance(3); return false;
            }
            helper.assertTrue(soul != null && soul.isAlive() && elapsed() < 300, "The genuine owned soul and bounded original retry window remain available");
            if (CooldownManager.isOnCooldown(owner.player, "arise")) return false;
            helper.assertTrue(ariseAttempts < 3, "At most three real extraction attempts; the original third-attempt guarantee owns success");
            teleport(soul.position().add(-1, 0, 0)); ariseManaBefore = HunterMana.current(owner.player); ariseAt = home.getGameTime();
            helper.assertTrue(JobSkillManager.cast(home, owner.player.getX(), owner.player.getY(), owner.player.getZ(), owner.player, "Arise"),
                    "Original public job dispatch accepts the owned manual Arise skill");
            ariseAttempts++;
            helper.assertTrue(CooldownManager.isOnCooldown(owner.player, "arise") && liveOwnedShadows(home).isEmpty(),
                    "Actual manual Arise starts its native cooldown and delayed queue; no fixture creates its result");
            return false;
        }

        DatapackGateEntity gate(ResourceLocation definition, int coordinate) {
            var value = SololevelingModEntities.DATAPACK_GATE.get().create(home); helper.assertTrue(value != null, "Original gate factory exists");
            civic.gates.add(value); value.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(1, 0, 0))); value.setNoGravity(true); value.setNoAi(true);
            DatapackDungeonGateHandler.initializeSpawn(value, MobSpawnType.SPAWN_EGG);
            helper.assertTrue(home.addFreshEntity(value) && DatapackDungeonGateHandler.isManual(value), "Original explicit manual spawn owns selection");
            teleport(value.position().add(-1, 0, 0));
            var selected = DatapackDungeonGateHandler.bindSelection(owner.player, value, definition, ProceduralDungeonRank.D);
            helper.assertTrue(DatapackDungeonGateHandler.binding(value).filter(definition::equals).isPresent(), "Original public manual binding: " + selected);
            value.getPersistentData().putDouble("tpx", coordinate); value.getPersistentData().putDouble("tpy", 80); value.getPersistentData().putDouble("tpz", coordinate);
            nativeWorld.gate = value; return value;
        }
        void enter() {
            gate.mobInteract(owner.player, InteractionHand.MAIN_HAND);
            var snapshot = GateEntryManager.buildSnapshot(owner.player, gate, "");
            GateEntryManager.handleAction(owner.player, gate.getStringUUID(), snapshot.getBoolean("soloAllowed") ? "solo" : "solo_permit");
            helper.assertTrue(owner.player.getPersistentData().hasUUID("hs_active_gate")
                            && gate.getUUID().equals(owner.player.getPersistentData().getUUID("hs_active_gate")),
                    "Original paid session admission reserves this exact entrance");
        }
        boolean arrived() throws Exception {
            if (owner.player.serverLevel() != dungeon || !owner.player.getPersistentData().getBoolean("hs_active_gate_entered")) return false;
            String raw = owner.player.getPersistentData().getString("slr_dungeon_instance"); if (raw.isEmpty()) return false;
            instance = DungeonInstanceSavedData.get(dungeon).getInstance(UUID.fromString(raw)).orElseThrow(); instances.add(instance);
            nativeWorld.instanceId = instance.id(); nativeWorld.observedInstance = instance;
            var slot = ((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial();
            helper.assertTrue(instance.participants().equals(Set.of(owner.player.getUUID())) && owner.state().dungeoning
                            && instance.dungeonId().equals(ordinary ? ORDINARY : AdaptiveTrialProfile.DUNGEON),
                    "Real native generation and teleport retain the exact solo participant and selected dungeon");
            if (!ordinary) {
                practice = instance.id(); helper.assertTrue(slot.admission() != null && !slot.quarantined()
                                && slot.admission().gate().equals(gate.getUUID()) && slot.admission().admits(owner.player.getUUID()),
                        "The actual manually consented practice owns its strict native admission");
            } else helper.assertTrue(!slot.present() && !AdaptiveTrialRewards.practicePlayer(owner.player),
                    "Later ordinary generation cannot inherit the practice exclusion");
            for (var e : instance.encounters()) {
                e.markers().forEach(marker -> nativeWorld.force(marker.position()));
                e.triggerBounds().ifPresent(bounds -> nativeWorld.force(center(bounds)));
            }
            instance.playerStart().ifPresent(nativeWorld::force); instance.exit().ifPresent(nativeWorld::force);
            baselineShadow = shadowProgress(); baselinePlayer = playerProgress(); shadow = null;
            contributedTarget = null; contributedBody = null; contributionSettled = false; advance(11); return false;
        }

        boolean fight() throws Exception {
            if (!ordinary) helper.assertTrue(baselineShadow.equals(shadowProgress()) && baselinePlayer.equals(playerProgress()),
                    "Practice keeps actual native shadow XP and player learned progression unchanged: " + diagnostic());
            if (shadow != null && contributedBody == null && !contributionSettled) {
                for (var target : damagedTargets.values()) {
                    if (!instance.id().toString().equals(target.getPersistentData().getString("slr_dungeon_instance"))) continue;
                    helper.assertTrue(nativeContributor(target), "The original damage ledger names the exact earned roster and owner");
                    contributedBody = target; contributedTarget = target.getUUID(); dismiss(); break;
                }
            }
            if (contributedTarget != null && !contributionSettled) {
                Mob target = contributedBody;
                helper.assertTrue(target != null && target.getUUID().equals(contributedTarget),
                        "The actual event's original body reference remains the exact contributed target even after native removal");
                if (target.isAlive()) { attack(target); return false; }
                helper.assertTrue(nativeDeaths.contains(target.getUUID()) && nativeShadowDamage.getOrDefault(target.getUUID(), 0F) > 0
                                && target.getPersistentData().getCompound("sl_shadow_xp_ledger").getBoolean("awarded"),
                        "The original positive AI contribution reaches its real native one-shot death settlement");
                if (ordinary) helper.assertTrue(roster().getInt("level") > baselineShadow.getInt("level")
                                || roster().getInt("xp") > baselineShadow.getInt("xp"),
                        "The same genuinely earned native roster entry receives positive ordinary contribution XP");
                else helper.assertTrue(baselineShadow.equals(shadowProgress()), "The actual practice death cannot pay the native shadow XP floor");
                var row = new CompoundTag(); row.put("ledger", target.getPersistentData().getCompound("sl_shadow_xp_ledger").copy());
                row.put("baseline_shadow", baselineShadow.copy()); row.put("after_shadow", shadowProgress());
                row.putDouble("actual_shadow_damage", nativeShadowDamage.get(target.getUUID())); row.putUUID("target", target.getUUID());
                NbtIo.writeCompressed(row, proof.resolve(ordinary ? "ordinary-real-contribution.nbt" : "practice-real-contribution.nbt"));
                contributionSettled = true;
            }
            if (instance.completed()) {
                helper.assertTrue(contributionSettled, "An actual managed-shadow AI contribution and original XP settlement precede completion");
                var exits = dungeon.getEntitiesOfClass(Portal12Entity.class, new AABB(instance.playerStart().orElseThrow()).inflate(128),
                        exit -> instance.id().toString().equals(exit.getPersistentData().getString("slr_dungeon_instance")));
                helper.assertTrue(!exits.isEmpty(), "Original completion creates the scoped real return portal");
                teleport(exits.getFirst().position()); exits.getFirst().mobInteract(owner.player, InteractionHand.MAIN_HAND);
                owner.acknowledgeNativeTeleports(); advance(12); return false;
            }
            var next = instance.encounters().stream().filter(e -> !e.completed())
                    .sorted(java.util.Comparator.comparing(DungeonInstanceSavedData.EncounterState::boss)
                            .thenComparingInt(DungeonInstanceSavedData.EncounterState::sequenceOrder)).findFirst().orElseThrow();
            if (next.trackedMobs().isEmpty()) {
                var point = next.triggerBounds().map(NativeSocietyAdaptiveShadowGameTests::center).orElseGet(() -> next.markers().getFirst().position());
                nativeWorld.force(point); if (dungeon.isPositionEntityTicking(point)) teleport(Vec3.atBottomCenterOf(point)); return false;
            }
            for (UUID id : List.copyOf(next.trackedMobs())) {
                if (!(dungeon.getEntity(id) instanceof Mob target) || !target.isAlive()) continue;
                nativeWorld.force(target.blockPosition());
                if (shadow == null && !contributionSettled) { summon(target); return false; }
                if (!contributionSettled) {
                    helper.assertTrue(home.getGameTime() - summonAt < 400, "Original managed-shadow AI must produce real positive damage: " + diagnostic());
                    continue;
                }
                attack(target); return false;
            }
            return false;
        }

        void summon(Mob target) {
            boolean placed = false;
            for (var offset : List.of(new Vec3(-2, 0, 0), new Vec3(2, 0, 0), new Vec3(0, 0, -2), new Vec3(0, 0, 2))) {
                Vec3 point = target.position().add(offset); var standing = BlockPos.containing(point); var support = standing.below();
                nativeWorld.force(standing);
                if (!dungeon.isPositionEntityTicking(standing)
                        || !dungeon.getBlockState(support).isFaceSturdy(dungeon, support, Direction.UP)
                        || !dungeon.noCollision(new AABB(point.x - .5, point.y, point.z - .5, point.x + .5, point.y + 3, point.z + .5))) continue;
                teleport(point);
                if (owner.player.hasLineOfSight(target) && owner.player.distanceToSqr(target) <= 9) { placed = true; break; }
            }
            if (!placed) {
                helper.assertTrue(elapsed() < 300, "A supported, loaded, collision-free original summon position with native LOS is required before spending: " + diagnostic());
                return;
            }
            double before = HunterMana.current(owner.player);
            helper.assertTrue(ShadowMonarchManager.summonType(dungeon, owner.player.getX(), owner.player.getY(), owner.player.getZ(), owner.player, TYPE),
                    "The original public summon consumes the acquired native roster availability");
            var live = liveOwnedShadows(dungeon); helper.assertTrue(live.size() == 1, "Exactly one actual owned managed shadow is present");
            shadow = live.getFirst(); createdBodies.add(shadow.getUUID()); double paid = before - HunterMana.current(owner.player);
            helper.assertTrue(paid > 0 && rosterId.equals(ShadowMonarchManager.getShadowRosterId(shadow))
                            && roster().hasUUID("summoned") && roster().getUUID("summoned").equals(shadow.getUUID())
                            && !shadow.isNoAi() && shadow.getHealth() > 0,
                    "Actual original mana payment, roster ID, summoned UUID and native AI own the body");
            if (ordinary) ordinarySummonPaid = paid; else practiceSummonPaid = paid;
            helper.assertTrue(ShadowMonarchManager.commandSummonedShadows(owner.player, "clear_dungeon"),
                    "The genuine public dungeon command admits native targeting; the fixture never drives shadow ticks or attacks");
            summonAt = home.getGameTime();
        }
        void dismiss() {
            var before = shadowProgress();
            helper.assertTrue(JobSkillManager.cast(owner.player.level(), owner.player.getX(), owner.player.getY(), owner.player.getZ(), owner.player, "Dismiss Shadows"),
                    "The public original job skill owns ordinary dismissal");
            helper.assertTrue(liveOwnedShadows(owner.player.serverLevel()).isEmpty() && before.equals(shadowProgress())
                            && ShadowMonarchManager.ownedCountForDisplay(owner.player, TYPE) == 1,
                    "Real dismissal retires only the physical body and preserves its earned native progression");
        }
        boolean returned() throws Exception {
            if (owner.player.serverLevel() != home || !gate.isRemoved() || owner.player.getPersistentData().hasUUID("hs_active_gate")) return false;
            helper.assertTrue(!owner.state().dungeoning && !AdaptiveTrialRewards.practicePlayer(owner.player)
                            && owner.player.getPersistentData().getString("slr_dungeon_instance").isEmpty()
                            && DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).isEmpty(),
                    "Actual saved-anchor return, native settlement and entrance pruning remain available to a shadow owner");
            if (!ordinary) {
                helper.assertTrue(baselineShadow.equals(shadowProgress()) && baselinePlayer.equals(playerProgress()),
                        "No deferred practice contribution or player reward appears on real return");
                ordinary = true; gate = gate(ORDINARY, 26_048); enter(); advance(10); return false;
            }
            helper.assertTrue(practiceSummonPaid > 0 && ordinarySummonPaid > 0 && ShadowMonarchManager.ownedCountForDisplay(owner.player, TYPE) == 1,
                    "Both real summons paid, and the exact acquired native roster survived both complete journeys");
            receipt.putUUID("practice", practice); receipt.putUUID("owner", owner.player.getUUID()); receipt.putString("roster_id", rosterId);
            receipt.putDouble("practice_summon_mana_paid", practiceSummonPaid); receipt.putDouble("ordinary_summon_mana_paid", ordinarySummonPaid);
            receipt.putLong("actual_native_ticks", home.getGameTime() - started); receipt.put("final_roster", roster().copy());
            NbtIo.writeCompressed(receipt, proof.resolve("result.nbt"));
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_ADAPTIVE_SHADOW owner={} roster={} ariseAttempts={} paidPractice={} paidOrdinary={} proof={}",
                    owner.player.getUUID(), rosterId, ariseAttempts, practiceSummonPaid, ordinarySummonPaid, proof);
            return true;
        }

        boolean nativeContributor(Mob target) {
            var contributors = target.getPersistentData().getCompound("sl_shadow_xp_ledger").getList("contributors", Tag.TAG_COMPOUND);
            for (int i = 0; i < contributors.size(); i++) {
                var row = contributors.getCompound(i);
                if (row.hasUUID("owner") && owner.player.getUUID().equals(row.getUUID("owner"))
                        && rosterId.equals(row.getString("shadow_id")) && row.getDouble("damage") > 0) return true;
            }
            return false;
        }
        List<Mob> liveOwnedShadows(ServerLevel level) {
            return level.getEntitiesOfClass(Mob.class, owner.player.getBoundingBox().inflate(48),
                    value -> value.isAlive() && ShadowMonarchManager.isTrackedShadowEntity(value)
                            && owner.player.getUUID().equals(ShadowMonarchManager.getShadowOwnerUUID(value)));
        }
        CompoundTag roster() {
            var rows = owner.player.getPersistentData().getCompound("sololeveling_shadow_monarch").getList("shadows", Tag.TAG_COMPOUND);
            for (int i = 0; i < rows.size(); i++) if (rows.getCompound(i).getString("id").equals(rosterId)) return rows.getCompound(i);
            throw new AssertionError("The actually extracted native roster entry is missing: " + rosterId);
        }
        CompoundTag shadowProgress() {
            var source = roster(); var value = new CompoundTag();
            for (String key : List.of("id", "type", "name", "level", "xp", "starting_rank", "rank", "boss")) {
                helper.assertTrue(source.contains(key), "Original acquired shadow progression field exists: " + key);
                value.put(key, source.get(key).copy());
            }
            return value;
        }
        CompoundTag playerProgress() {
            var state = owner.state(); var value = new CompoundTag(); value.putDouble("xp", state.Xp); value.putDouble("level", state.Level);
            value.putDouble("skill_points", state.SkillPoints); value.putInt("vanilla_xp", owner.player.totalExperience);
            var learned = new ListTag(); HunterSkills.learned(owner.player).forEach(skill -> learned.add(StringTag.valueOf(skill))); value.put("skills", learned);
            value.putBoolean("boss_killed", state.BossKilled); return value;
        }
        void attack(LivingEntity target) {
            if (home.getGameTime() - lastAttack < 25 || owner.player.getAttackStrengthScale(.5F) < .99F) return;
            for (var offset : List.of(new Vec3(-1.6, 0, 0), new Vec3(1.6, 0, 0), new Vec3(0, 0, -1.6), new Vec3(0, 0, 1.6))) {
                Vec3 position = target.position().add(offset);
                if (!owner.player.serverLevel().noCollision(owner.player, owner.player.getBoundingBox().move(position.subtract(owner.player.position())))) continue;
                teleport(position); if (!owner.player.hasLineOfSight(target)) continue;
                lastAttack = home.getGameTime(); owner.player.attack(target); return;
            }
        }
        void teleport(Vec3 point) { owner.player.connection.teleport(point.x, point.y, point.z, owner.player.getYRot(), owner.player.getXRot()); owner.acknowledgeNativeTeleports(); }
        long elapsed() { return home.getGameTime() - stageAt; }
        void advance(int next) { stage = next; stageAt = home.getGameTime(); }
        String diagnostic() { return "stage=" + stage + ", elapsed=" + elapsed() + ", ordinary=" + ordinary + ", ariseAttempts=" + ariseAttempts
                + ", roster=" + rosterId + ", actualShadowDamage=" + nativeShadowDamage + ", contributed=" + contributedTarget
                + ", player=" + owner.player.position() + ", shadow=" + (shadow == null ? "none" : shadow.position() + "/" + shadow.getHealth()); }
        @Override public void close() {
            if (closed) return; closed = true; NeoForge.EVENT_BUS.unregister(observer);
            try {
                for (var level : home.getServer().getAllLevels()) {
                    for (UUID id : createdBodies) { var body = level.getEntity(id); if (body != null) body.discard(); }
                    for (var value : instances) {
                        for (var encounter : value.encounters()) for (UUID id : List.copyOf(encounter.trackedMobs())) {
                            var body = level.getEntity(id); if (body != null) body.discard();
                        }
                    }
                }
                for (var value : instances) DungeonInstanceSavedData.get(dungeon).remove(value.id());
            } finally { nativeWorld.close(); }
        }
    }
    public static final class Observation {
        final Fixture fixture;
        Observation(Fixture fixture) { this.fixture = fixture; }
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void damage(LivingDamageEvent.Post event) {
            if (event.getNewDamage() <= 0 || !(event.getSource().getEntity() instanceof Mob source)) return;
            if (!ShadowMonarchManager.isTrackedShadowEntity(source)
                    || !fixture.owner.player.getUUID().equals(ShadowMonarchManager.getShadowOwnerUUID(source))) return;
            if (!(event.getEntity() instanceof Mob target) || fixture.instance == null
                    || !fixture.instance.id().toString().equals(target.getPersistentData().getString("slr_dungeon_instance"))) return;
            fixture.helper.assertTrue(fixture.damagedTargets.containsKey(target.getUUID()) || fixture.damagedTargets.size() < 64,
                    "Bounded original managed-shadow outcome observations");
            fixture.damagedTargets.put(target.getUUID(), target);
            fixture.nativeShadowDamage.merge(event.getEntity().getUUID(), event.getNewDamage(), Float::sum);
        }
        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
        public void died(LivingDeathEvent event) {
            if (!event.isCanceled() && (event.getEntity() == fixture.acquisitionVictim || fixture.instance != null
                    && fixture.instance.id().toString().equals(event.getEntity().getPersistentData().getString("slr_dungeon_instance"))))
                fixture.nativeDeaths.add(event.getEntity().getUUID());
        }
    }
    private static BlockPos center(DungeonInstanceSavedData.Bounds b) { return new BlockPos((b.min().getX() + b.max().getX()) / 2, b.min().getY() + 1, (b.min().getZ() + b.max().getZ()) / 2); }
    private NativeSocietyAdaptiveShadowGameTests() {}
}
