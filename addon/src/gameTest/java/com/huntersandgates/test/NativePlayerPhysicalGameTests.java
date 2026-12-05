package com.huntersandgates.test;

import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyData;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.progression.NativeAttributeProjection;
import com.huntersandgates.progression.NativePlayerPhysicalRuntime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.procedures.StrengthUpdateProcedure;
import net.solocraft.util.PlayerVitalSync;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Controlled original stats, real connected player ticks, original attack/hurt, and observed native events. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativePlayerPhysicalGameTests {
    private enum Kind { BASIC, CRITICAL_SWEEP, SCOPE, DURABILITY, CUSTOM_SOURCE, SESSION, ENTRY_SESSION }

    @GameTest(template = "empty", batch = "huntersgates_player_physical_basic", timeoutTicks = 240)
    public static void nativePhysicalOptionKeepsLegacyDamageAndRestoresObservedModifiers(GameTestHelper helper) { run(helper, Kind.BASIC); }
    @GameTest(template = "empty", batch = "huntersgates_player_physical_critical_sweep", timeoutTicks = 240)
    public static void nativeCriticalAndSweepKeepTheirOriginalExtrasAndHealthOwner(GameTestHelper helper) { run(helper, Kind.CRITICAL_SWEEP); }
    @GameTest(template = "empty", batch = "huntersgates_player_physical_scope", timeoutTicks = 240)
    public static void nativeNestedCanceledAndReusedHitsCannotBorrowPhysicalContinuation(GameTestHelper helper) { run(helper, Kind.SCOPE); }
    @GameTest(template = "empty", batch = "huntersgates_player_physical_durability", timeoutTicks = 240)
    public static void nativeVitalityProjectsOnlyRealCombatAndKeepsUnsupportedStats(GameTestHelper helper) { run(helper, Kind.DURABILITY); }
    @GameTest(template = "empty", batch = "huntersgates_player_physical_custom_source", timeoutTicks = 240)
    public static void originalEpicFightAttackRetainsItsCustomSourceAndDamageCalculator(GameTestHelper helper) { run(helper, Kind.CUSTOM_SOURCE); }
    @GameTest(template = "empty", batch = "huntersgates_player_physical_session", timeoutTicks = 240)
    public static void nativePrimarySessionInvalidationCannotReviveInTheLaterSweep(GameTestHelper helper) { run(helper, Kind.SESSION); }
    @GameTest(template = "empty", batch = "huntersgates_player_physical_entry_session", timeoutTicks = 240)
    public static void rejectedNativeNestedAttackRetiresItsObservedInvalidSession(GameTestHelper helper) { run(helper, Kind.ENTRY_SESSION); }

    private static void run(GameTestHelper helper, Kind kind) {
        var fixture = new Fixture(helper, kind);
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
        try { fixture.open(); }
        catch (Throwable failure) { fixture.close(); throw new IllegalStateException("Native physical setup failed", failure); }
        helper.onEachTick(() -> {
            if (fixture.closed) return;
            try {
                for (var actor : fixture.actors) fixture.acknowledgeTeleports(actor);
                if (fixture.actors.stream().anyMatch(actor -> actor.nativeTicks < 70)) return;
                if (!fixture.nativeDamageReady()) return;
                if (kind == Kind.CRITICAL_SWEEP && !fixture.falling()) return;
                fixture.verify(); fixture.save(); fixture.close(); helper.succeed();
            } catch (Throwable failure) {
                try { fixture.save(); } catch (Throwable saveFailure) { failure.addSuppressed(saveFailure); }
                try { fixture.close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native physical verification failed: " + kind, failure);
            }
        });
    }

    private static final class Actor {
        final TestHunters hunter;
        int nativeTicks;
        int teleportAcks;
        Vec3 motionStart;
        NativeMotion observedMotion;
        Actor(TestHunters hunter) { this.hunter = hunter; }
        ServerPlayer player() { return hunter.player; }
    }

    /** Read only at the original player tick boundaries, before the connection rewinds its position. */
    private record NativeMotion(int tick, int teleportAcks, ServerLevel level, Vec3 start, Vec3 end,
                                Vec3 nextVelocity, boolean onGround) {}

    private static final class Hit {
        final LivingEntity target;
        final DamageSource source;
        final DamageContainer container;
        final float original, before;
        float after = Float.NaN, settled = Float.NaN;
        Hit(LivingDamageEvent.Pre event) {
            target = event.getEntity(); source = event.getSource(); container = event.getContainer();
            original = event.getOriginalDamage(); before = event.getNewDamage();
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final Kind kind;
        final ServerLevel level;
        final List<Actor> actors = new ArrayList<>();
        final List<Mob> targets = new ArrayList<>();
        final List<Hit> hits = new ArrayList<>();
        final Map<DamageContainer, Hit> byContainer = new IdentityHashMap<>();
        final Map<ServerPlayer, CriticalHitEvent> critical = new IdentityHashMap<>();
        final Map<ServerPlayer, SweepAttackEvent> sweeping = new IdentityHashMap<>();
        final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final Map<Long, Boolean> forcedChunks = new LinkedHashMap<>();
        final List<Runnable> restorations = new ArrayList<>();
        final CompoundTag evidence = new CompoundTag();
        final ListTag nativeMotion = new ListTag();
        final ListTag teleportAcks = new ListTag();
        final Observation observation = new Observation(this);
        PolicyScope policy;
        Path proof;
        int jumpTick = -1;
        int acceptedMotionTick = -1;
        double durabilityVitality;
        float durabilityHit;
        boolean registered, closed;

        Fixture(GameTestHelper helper, Kind kind) { this.helper = helper; this.kind = kind; level = helper.getLevel(); }
        void open() throws Exception {
            policy = new PolicyScope(level.getServer());
            booleanRule(GameRules.RULE_DOMOBSPAWNING, false); booleanRule(GameRules.RULE_NATURAL_REGENERATION, false);
            NeoForge.EVENT_BUS.register(observation); registered = true;
            if (kind == Kind.DURABILITY) configureDurabilityPrerequisite();
            int count = kind == Kind.DURABILITY ? 3 : kind == Kind.CRITICAL_SWEEP ? 2 : 1;
            for (int i = 0; i < count; i++) addActor(i);
            proof = Path.of("native-player-physical-proof", kind.name().toLowerCase(java.util.Locale.ROOT)
                    + "-" + actors.getFirst().player().getUUID() + ".nbt");
            Files.createDirectories(proof.getParent());
            evidence.putString("scope", "Actual original Player.attack and native damage; no Epic Fight attack-path claim");
        }
        void addActor(int index) {
            var hunter = TestHunters.opposing(helper); var actor = new Actor(hunter); actors.add(actor);
            hunter.observeNativePresences(); hunter.player.setGameMode(GameType.SURVIVAL);
            hunter.player.connection.getConnection().setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(level.registryAccess(), hunter.player.connection.getConnectionType())), hunter.player.connection);
            var point = helper.absolutePos(new BlockPos(5 + index * 8, 2, 5));
            var chunk = new ChunkPos(point);
            if (!forcedChunks.containsKey(chunk.toLong())) {
                boolean alreadyForced = level.getForcedChunks().contains(chunk.toLong());
                forcedChunks.put(chunk.toLong(), alreadyForced);
                if (!alreadyForced) level.setChunkForced(chunk.x, chunk.z, true);
                level.getChunk(chunk.x, chunk.z);
            }
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -1; y <= 4; y++) {
                var pos = point.offset(x, y, z); blocks.putIfAbsent(pos, level.getBlockState(pos));
                level.setBlock(pos, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            hunter.player.connection.teleport(point.getX() + .5, point.getY(), point.getZ() + .5, 0, 0);
            var state = hunter.state(); state.Player = false; state.systemReleased = false; state.Level = 6; state.prevLevel = 6; state.Xp = 0;
            state.Strength = (2000 - 1) / .075; state.Vitality = kind == Kind.DURABILITY ? durabilityVitality : 4056; state.Intelligence = 20;
            state.MP = 123; state.SkillPoints = 7; state.HunterRank = 3; state.ranking = "B";
            PlayerVitalSync.applyDerivedAttributes(hunter.player); StrengthUpdateProcedure.execute(level, hunter.player);
            hunter.player.setHealth(hunter.player.getMaxHealth());
            if (kind == Kind.CRITICAL_SWEEP || kind == Kind.CUSTOM_SOURCE || kind == Kind.SESSION || kind == Kind.ENTRY_SESSION) {
                var sword = new ItemStack(Items.IRON_SWORD);
                sword.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS), 5);
                hunter.player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                if (index == 1 || kind == Kind.SESSION || kind == Kind.ENTRY_SESSION)
                    hunter.player.getAttribute(Attributes.SWEEPING_DAMAGE_RATIO).setBaseValue(.125);
            }
            if (kind != Kind.DURABILITY) modifiers(hunter.player);
            hunter.acknowledgeNativeTeleports(); hunter.observeNativePlayerTicks();
        }
        boolean nativeDamageReady() throws ReflectiveOperationException {
            var spawn = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); spawn.setAccessible(true);
            var rows = new ListTag(); boolean ready = true;
            for (var actor : actors) {
                var player = actor.player(); int protection = spawn.getInt(player);
                boolean ticking = level.isPositionEntityTicking(player.blockPosition());
                var row = new CompoundTag(); row.putUUID("player", player.getUUID());
                row.putInt("connection_player_ticks", actor.nativeTicks); row.putInt("native_entity_ticks", player.tickCount);
                row.putInt("spawn_invulnerable_time", protection); row.putBoolean("position_entity_ticking", ticking);
                rows.add(row); ready &= ticking && player.tickCount > 0 && protection <= 0;
            }
            evidence.put("native_entity_readiness", rows);
            return ready;
        }
        void modifiers(ServerPlayer player) {
            var attribute = player.getAttribute(Attributes.ATTACK_DAMAGE);
            attribute.addTransientModifier(new AttributeModifier(key("physical_fixture_add"), 64, AttributeModifier.Operation.ADD_VALUE));
            attribute.addTransientModifier(new AttributeModifier(key("physical_fixture_base"), .125, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            attribute.addTransientModifier(new AttributeModifier(key("physical_fixture_total"), .125, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        void configureDurabilityPrerequisite() {
            helper.assertTrue(Attributes.MAX_HEALTH.value() instanceof RangedAttribute,
                    "The installed native health owner exposes its actual finite representation range");
            double maximum = ((RangedAttribute) Attributes.MAX_HEALTH.value()).getMaxValue();
            double desiredRaw = maximum * 2;
            durabilityVitality = (desiredRaw - 20) / .5;
            float healthCarrier = (float) maximum;
            durabilityHit = healthCarrier * .01F;
            helper.assertTrue(Double.isFinite(maximum) && maximum > 0 && Double.isFinite(desiredRaw) && desiredRaw > maximum
                            && Double.isFinite(durabilityVitality) && durabilityVitality > 0
                            && Float.isFinite(healthCarrier) && healthCarrier > 0 && Float.isFinite((float) desiredRaw)
                            && Float.isFinite(durabilityHit) && durabilityHit > 16 * Math.ulp(healthCarrier)
                            && durabilityHit < healthCarrier,
                    "Installed native range must admit a finite disclosed Vitality prerequisite and an observable nonlethal input: max="
                            + maximum + " raw=" + desiredRaw + " vitality=" + durabilityVitality + " hit=" + durabilityHit);
            evidence.putDouble("installed_health_range_max", maximum); evidence.putDouble("fixture_requested_raw_health", desiredRaw);
            evidence.putDouble("fixture_vitality", durabilityVitality); evidence.putFloat("controlled_attributed_damage", durabilityHit);
        }
        void acknowledgeTeleports(Actor actor) {
            if (kind != Kind.CRITICAL_SWEEP) { actor.hunter.acknowledgeNativeTeleports(); return; }
            for (var packet : actor.hunter.drainOutboundPackets()) if (packet instanceof ClientboundPlayerPositionPacket move) {
                actor.player().connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(move.getId()));
                actor.teleportAcks++;
                var row = new CompoundTag(); row.putUUID("player", actor.player().getUUID()); row.putInt("native_tick", actor.nativeTicks);
                row.putInt("native_teleport_id", move.getId()); row.putInt("observed_ack_count", actor.teleportAcks); teleportAcks.add(row);
            }
        }
        boolean falling() {
            var actor = actors.getFirst(); var player = actor.player();
            if (jumpTick < 0) {
                helper.assertTrue(player.onGround(), "Actual native collision supports the player before its original jump");
                jumpTick = actor.nativeTicks; evidence.put("jump_origin", vector(player.position()));
                player.jumpFromGround(); evidence.put("original_jump_velocity", vector(player.getDeltaMovement())); return false;
            }
            helper.assertTrue(actor.nativeTicks - jumpTick < 50, "Original jump must reach a native falling critical window: ticks="
                    + actor.nativeTicks + " onGround=" + player.onGround() + " fall=" + player.fallDistance + " position=" + player.position());
            var motion = actor.observedMotion;
            if (motion == null || motion.tick() <= acceptedMotionTick) return false;
            var row = new CompoundTag(); row.putInt("actual_player_tick", motion.tick());
            row.putInt("observed_ack_count", motion.teleportAcks()); row.putInt("current_ack_count", actor.teleportAcks);
            row.putString("observed_dimension", motion.level().dimension().location().toString());
            row.put("physics_start", vector(motion.start())); row.put("physics_result", vector(motion.end()));
            row.put("native_next_velocity", vector(motion.nextVelocity())); row.putBoolean("physics_on_ground", motion.onGround());
            row.put("rewound_position_before_packet", vector(player.position())); row.putFloat("fall_before_packet", player.fallDistance);
            row.put("packet_position", vector(motion.end())); row.putBoolean("packet_on_ground", motion.onGround());
            row.putBoolean("handler_called", false); row.putBoolean("handler_returned", false); row.putBoolean("accepted_exactly", false);
            nativeMotion.add(row); // Preserve the observation even if a prerequisite or the original handler refuses it.
            helper.assertTrue(motion.tick() > jumpTick && motion.tick() == actor.nativeTicks && motion.start().equals(player.position())
                            && motion.teleportAcks() == actor.teleportAcks && motion.level() == level && player.serverLevel() == level
                            && level.getServer().getPlayerList().getPlayer(player.getUUID()) == player,
                    "One actual completed player physics tick supplies this missing client movement input: observed=" + motion
                            + " current=" + player.position());
            var displacement = motion.end().subtract(motion.start());
            helper.assertTrue(displacement.lengthSqr() > 0 && displacement.lengthSqr() <= 1
                            && level.isPositionEntityTicking(BlockPos.containing(motion.end()))
                            && level.noCollision(player, player.getBoundingBox().move(displacement)),
                    "The actual native jump result is bounded, loaded and collision-free before the original movement handler: " + motion);
            // The headless connection has no LocalPlayer packet producer. Its
            // original tick runs physics, then rewinds to firstGoodX/Y/Z.
            // Supply exactly that observed result as controlled client input;
            // the original handler owns collision validation, accepted position,
            // grounded state and doCheckFallDamage. No extra physics tick runs.
            row.putBoolean("handler_called", true);
            player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(
                    motion.end().x, motion.end().y, motion.end().z, motion.onGround()));
            row.putBoolean("handler_returned", true);
            acceptedMotionTick = motion.tick();
            row.put("accepted_position", vector(player.position())); row.putBoolean("accepted_on_ground", player.onGround());
            row.putFloat("fall_after_packet", player.fallDistance);
            boolean acceptedExactly = player.position().equals(motion.end()) && player.onGround() == motion.onGround();
            row.putBoolean("accepted_exactly", acceptedExactly);
            helper.assertTrue(acceptedExactly,
                    "The original movement handler accepts the exact native physics result without a corrective teleport: " + row);
            return player.fallDistance > 0 && !player.onGround();
        }
        void verify() throws Exception {
            for (var actor : actors) helper.assertTrue(level.getServer().getPlayerList().getPlayer(actor.player().getUUID()) == actor.player()
                    && !actor.player().isCreative() && actor.nativeTicks >= 70, "Canonical survival players reached real original connection ticks");
            switch (kind) {
                case BASIC -> basic(); case CRITICAL_SWEEP -> criticalSweep(); case SCOPE -> scopes(); case DURABILITY -> durability();
                case CUSTOM_SOURCE -> customSource();
                case SESSION -> sessionInvalidation(false);
                case ENTRY_SESSION -> sessionInvalidation(true);
            }
        }
        void basic() throws Exception {
            var player = actors.getFirst().player();
            var stats = stats(actors.getFirst()); var attribute = sample(player, Attributes.ATTACK_DAMAGE);
            double expected = (player.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() + 64) * 1.125 * 1.125;
            near(attribute.unsanitized(), expected, "All three actual native modifier operations contribute before the observed range check");
            helper.assertTrue(attribute.unsanitized() > attribute.sanitized(), "This actual native fixture crosses its current attack range");
            var disabled = target(player.position().add(0, 0, 2)); coldAttack(player, disabled);
            var legacy = only(disabled); near(legacy.after, legacy.before, "Unadopted physical policy preserves the original real hit");
            var hpBefore = player.getHealth(); policy.enabled(true);
            helper.assertTrue(player.getHealth() == hpBefore && stats.equals(stats(actors.getFirst())), "Adoption grants no native health, stat, mana, XP or skill-point balance");
            policy.reopen(proof.resolveSibling(proof.getFileName() + ".policy"), level);
            helper.assertTrue(EvolutionPolicyServer.snapshot(level.getServer()).policy().playerPhysical(), "The actual saved policy codec reopens the explicit independent choice");
            var enabled = target(player.position().add(0, 0, 2)); var continuedAttribute = coldAttack(player, enabled);
            var continued = only(enabled);
            near(continued.after, continued.before * continuedAttribute.unsanitized() / continuedAttribute.sanitized(), "Original basic strike carries the actual observed attribute excess once");
            helper.assertTrue(continued.after > continued.before && enabled.isAlive() && enabled.getHealth() < enabled.getMaxHealth(), "A real surviving native body, not just an event object, takes continued damage");
            near(enabled.getMaxHealth() - enabled.getHealth(), continued.settled, "Original native health applies the settled damage");
            helper.assertTrue(stats.equals(stats(actors.getFirst())), "Nonlethal physical projection does not manufacture progression or a replacement resource owner");
            evidence.put("before_stats", stats); evidence.put("after_stats", stats(actors.getFirst()));
            evidence.putDouble("attribute_raw", attribute.unsanitized()); evidence.putDouble("attribute_native", attribute.sanitized());
            evidence.putDouble("continued_attribute_raw", continuedAttribute.unsanitized());
            evidence.putDouble("continued_attribute_native", continuedAttribute.sanitized());
            // These listeners modify real native events. They do not post a
            // manufactured hit or claim to be an earned ability producer.
            var armored = target(player.position().add(0, 0, 2));
            armored.getAttribute(Attributes.ARMOR).setBaseValue(10); armored.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(4);
            int[] additions = {0, 0};
            Consumer<LivingDamageEvent.Pre> early = event -> { if (event.getEntity() == armored) { additions[0]++; event.setNewDamage(event.getNewDamage() + 18); } };
            Consumer<LivingDamageEvent.Pre> late = event -> { if (event.getEntity() == armored) { additions[1]++; event.setNewDamage(event.getNewDamage() + 11); } };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDamageEvent.Pre.class, early);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOW, false, LivingDamageEvent.Pre.class, late);
            NativeAttributeProjection.Sample armorAttribute;
            try { armorAttribute = coldAttack(player, armored); }
            finally { NeoForge.EVENT_BUS.unregister(early); NeoForge.EVENT_BUS.unregister(late); }
            var ordered = only(armored);
            helper.assertTrue(additions[0] == 1 && additions[1] == 1 && ordered.before < ordered.original,
                    "Actual original armor reduces the native hit before the observed Pre-stage listener additions");
            near(ordered.after, (ordered.before + 18) * armorAttribute.unsanitized() / armorAttribute.sanitized(),
                    "The existing relative normalization scales its current native Pre damage, including earlier additions");
            near(ordered.settled, ordered.after + 11, "An addition after the shared normalizer stays owned by its later native listener");
            near(armored.getMaxHealth() - armored.getHealth(), ordered.settled, "The original health field settles that actual ordered pipeline");
            evidence.putInt("pre_normalizer_addition", 18); evidence.putInt("later_listener_addition", 11);
        }
        void criticalSweep() {
            policy.enabled(true);
            var criticalPlayer = actors.getFirst().player(); var primary = target(criticalPlayer.position().add(0, 0, 2));
            double multiplier = ratio(criticalPlayer, Attributes.ATTACK_DAMAGE);
            float cooldown = criticalPlayer.getAttackStrengthScale(.5F);
            float base = (float) criticalPlayer.getAttributeValue(Attributes.ATTACK_DAMAGE) * (.2F + cooldown * cooldown * .8F);
            criticalPlayer.attack(primary);
            var event = critical.get(criticalPlayer);
            helper.assertTrue(event != null && event.isCriticalHit() && event.getDamageMultiplier() > 1, "Real falling original attack admits its actual native critical branch");
            var first = only(primary); double attributePart = base * event.getDamageMultiplier();
            helper.assertTrue(first.original > attributePart, "The equipped original Sharpness sword supplies a separate native damage remainder");
            near(first.after, first.before * ((first.original - attributePart) + attributePart * multiplier) / first.original,
                    "Only the native attribute component, including its real critical factor, continues; enchantment extras stay original");
            var sweeper = actors.get(1).player();
            var center = target(sweeper.position().add(0, 0, 2)); var side = target(sweeper.position().add(.75, 0, 2));
            float strength = sweeper.getAttackStrengthScale(.5F);
            float cooled = (float) sweeper.getAttributeValue(Attributes.ATTACK_DAMAGE) * (.2F + strength * strength * .8F);
            float sweepRatio = (float) sweeper.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO);
            double sweepMultiplier = ratio(sweeper, Attributes.ATTACK_DAMAGE);
            sweeper.attack(center);
            helper.assertTrue(sweeping.containsKey(sweeper) && sweeping.get(sweeper).isSweeping(), "The original grounded sword attack admits its native sweep");
            var sweep = only(side); double sweepPart = (cooled * sweepRatio) * strength;
            helper.assertTrue(sweep.original > sweepPart && sweepPart > 0, "Native sweep contains its flat one and original enchantment extras");
            near(sweep.after, sweep.before * ((sweep.original - sweepPart) + sweepPart * sweepMultiplier) / sweep.original,
                    "Sweep continues its exact attribute share without multiplying the native flat one or enchantment remainder");
            helper.assertTrue(side.isAlive() && side.getHealth() < side.getMaxHealth(), "The real native sweeping branch changes original health");
            evidence.putFloat("critical_multiplier", event.getDamageMultiplier()); evidence.putFloat("sweeping_ratio", sweepRatio);
        }
        void scopes() {
            var player = actors.getFirst().player(); policy.enabled(true); double multiplier = ratio(player, Attributes.ATTACK_DAMAGE);
            var nested = target(player.position().add(0, 0, 2)); DamageSource[] originalSource = {null}; boolean[] entered = {false};
            Consumer<LivingIncomingDamageEvent> extra = event -> {
                if (event.getEntity() == nested && !entered[0]) {
                    entered[0] = true; originalSource[0] = event.getSource();
                    helper.assertTrue(nested.hurt(event.getSource(), 7), "A listener's real extra hit is admitted by the original damage owner");
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, extra);
            try { coldAttack(player, nested); } finally { NeoForge.EVENT_BUS.unregister(extra); }
            var actual = hits.stream().filter(hit -> hit.target == nested).toList();
            helper.assertTrue(actual.size() == 2 && actual.getFirst().container != actual.getLast().container,
                    "Nested and original strikes have two actual distinct native containers");
            near(actual.getFirst().after, actual.getFirst().before, "The nested same-source same-target extra cannot steal its caller's physical witness");
            near(actual.getLast().after, actual.getLast().before * multiplier, "The original later container keeps its one legitimate continuation");
            var reused = target(player.position().add(0, 0, 2)); reused.hurt(originalSource[0], 7);
            near(only(reused).after, only(reused).before, "The exact source object after Player.attack returns carries no reusable authority");
            var unscoped = target(player.position().add(0, 0, 2)); unscoped.hurt(player.damageSources().indirectMagic(player, player), 9);
            near(only(unscoped).after, only(unscoped).before, "Original unscoped magic damage does not receive a global player output multiplier");
            var canceled = target(player.position().add(0, 0, 2)); DamageSource[] canceledSource = {null};
            Consumer<LivingIncomingDamageEvent> veto = event -> { if (event.getEntity() == canceled) { canceledSource[0] = event.getSource(); event.setCanceled(true); } };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, veto);
            try { coldAttack(player, canceled); } finally { NeoForge.EVENT_BUS.unregister(veto); }
            helper.assertTrue(hits.stream().noneMatch(hit -> hit.target == canceled) && canceled.getHealth() == canceled.getMaxHealth(), "Canceled original damage never reaches the final projection or health owner");
            var later = target(player.position().add(0, 0, 2)); later.hurt(canceledSource[0], 7);
            near(only(later).after, only(later).before, "Canceled call cleanup cannot authorize a later damage call");
            var changed = target(player.position().add(0, 0, 2));
            Consumer<LivingIncomingDamageEvent> revision = event -> { if (event.getEntity() == changed) { policy.enabled(false); policy.enabled(true); } };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, revision);
            try { coldAttack(player, changed); } finally { NeoForge.EVENT_BUS.unregister(revision); }
            near(only(changed).after, only(changed).before, "Observed disable/re-enable cannot revive an older attack's policy revision");
            evidence.putBoolean("distinct_native_containers", true); evidence.putBoolean("source_reuse_denied", true);
        }
        void durability() throws ReflectiveOperationException {
            var legacy = actors.get(0); var adopted = actors.get(1); var environmental = actors.get(2);
            var attacker = target(legacy.player().position().add(0, 0, 2));
            legacy.player().hurt(legacy.player().damageSources().mobAttack(attacker), durabilityHit);
            near(only(legacy.player()).after, only(legacy.player()).before, "Disabled vitality retains original native damage");
            var stats = stats(adopted); float nativeHealth = adopted.player().getHealth(); policy.enabled(true);
            helper.assertTrue(stats.equals(stats(adopted)) && adopted.player().getHealth() == nativeHealth, "Enabling durability neither heals nor changes its native raw Vitality or mana");
            var health = sample(adopted.player(), Attributes.MAX_HEALTH);
            double factor = health.unsanitized() / health.sanitized();
            evidence.putDouble("health_attribute_raw", health.unsanitized()); evidence.putDouble("health_attribute_native", health.sanitized());
            evidence.putDouble("native_health_ratio", factor);
            helper.assertTrue(factor > 1, "Original native Vitality actually exceeds the currently installed health representation: vitality="
                    + adopted.hunter.state().Vitality + " raw=" + health.unsanitized() + " native=" + health.sanitized());
            adopted.player().hurt(adopted.player().damageSources().mobAttack(attacker), durabilityHit);
            var hit = only(adopted.player()); near(hit.after, hit.before / factor, "One shared calculation restores only native health representation lost above its actual range");
            float expectedNativeHealth = Math.max(0F, nativeHealth - hit.settled);
            helper.assertTrue(adopted.player().getHealth() < nativeHealth && expectedNativeHealth > 0
                            && Float.floatToRawIntBits(adopted.player().getHealth()) == Float.floatToRawIntBits(expectedNativeHealth),
                    "The original native float subtraction owns a positive nonlethal health loss: before=" + nativeHealth
                            + " damage=" + hit.settled + " expected=" + expectedNativeHealth + " actual=" + adopted.player().getHealth());
            evidence.putFloat("native_health_before_hit", nativeHealth); evidence.putFloat("native_health_after_hit", adopted.player().getHealth());
            evidence.putFloat("expected_native_health_after_hit", expectedNativeHealth);
            observeEnvironmentDamage(environmental.player());
            near(only(environmental.player()).after, only(environmental.player()).before, "Environment damage does not acquire a fictional attacking identity or physical defense");
            var unsupported = adopted.hunter.state(); unsupported.Strength = Double.POSITIVE_INFINITY;
            StrengthUpdateProcedure.execute(level, adopted.player());
            var invalidTarget = target(adopted.player().position().add(0, 0, 2)); coldAttack(adopted.player(), invalidTarget);
            near(only(invalidTarget).after, only(invalidTarget).before, "Unsupported original raw strength preserves native combat instead of inventing an arbitrary continuation");
            helper.assertTrue(unsupported.Strength == Double.POSITIVE_INFINITY
                    && NativePlayerPhysicalRuntime.status(adopted.player()).startsWith("Physical continuation is unavailable"),
                    "Invalid original stats stay unchanged with truthful bounded read-only status");
            evidence.putDouble("native_health_ratio", factor); evidence.putBoolean("unsupported_original_preserved", true);
        }
        void observeEnvironmentDamage(ServerPlayer player) throws ReflectiveOperationException {
            var source = player.damageSources().generic();
            var trace = new AdmissionObservation(player, source);
            var row = new CompoundTag(); row.putUUID("player", player.getUUID()); row.putFloat("requested_damage", 8);
            row.putString("source_class", source.getClass().getName()); row.putString("source_type", source.typeHolder().unwrapKey().orElseThrow().location().toString());
            row.putString("source_scaling", source.type().scaling().name());
            row.putBoolean("has_attacker", source.getEntity() != null); row.putBoolean("has_direct_entity", source.getDirectEntity() != null);
            var tags = new ListTag(); source.typeHolder().tags().limit(64).forEach(tag -> tags.add(StringTag.valueOf(tag.location().toString())));
            row.put("actual_source_tags", tags); row.put("before", originalDamageState(player));
            evidence.put("environmental_admission", row);
            NeoForge.EVENT_BUS.register(trace);
            try {
                row.putBoolean("native_hurt_called", true);
                boolean accepted = player.hurt(source, 8);
                row.putBoolean("native_hurt_returned", true); row.putBoolean("native_hurt_accepted", accepted);
            } finally {
                NeoForge.EVENT_BUS.unregister(trace);
                row.put("actual_invulnerability_checks", trace.invulnerabilityResults());
                row.put("actual_incoming_events", trace.incomingResults());
                row.putBoolean("observation_limit_exceeded", trace.overflow);
                row.put("after", originalDamageState(player));
                row.putInt("actual_pre_rows", (int) hits.stream().filter(hit -> hit.target == player && hit.source == source).count());
            }
        }
        CompoundTag originalDamageState(ServerPlayer player) throws ReflectiveOperationException {
            var state = new CompoundTag(); state.putFloat("health", player.getHealth()); state.putFloat("absorption", player.getAbsorptionAmount());
            state.putInt("native_tick", player.tickCount); state.putLong("game_time", player.level().getGameTime());
            state.putString("dimension", player.level().dimension().location().toString()); state.putString("difficulty", player.level().getDifficulty().name());
            state.putBoolean("canonical_session", player.server.getPlayerList().getPlayer(player.getUUID()) == player);
            state.putBoolean("dead_or_dying", player.isDeadOrDying()); state.putBoolean("removed", player.isRemoved());
            state.putBoolean("changing_dimension", player.isChangingDimension()); state.putBoolean("invulnerable_ability", player.getAbilities().invulnerable);
            state.putBoolean("native_invulnerable_flag", player.isInvulnerable()); state.putInt("invulnerable_time", player.invulnerableTime);
            state.putInt("hurt_time", player.hurtTime);
            var spawn = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); spawn.setAccessible(true);
            state.putInt("spawn_invulnerable_time", spawn.getInt(player));
            var previous = LivingEntity.class.getDeclaredField("lastHurt"); previous.setAccessible(true);
            state.putFloat("last_hurt", previous.getFloat(player));
            var containers = LivingEntity.class.getDeclaredField("damageContainers"); containers.setAccessible(true);
            state.putInt("damage_container_depth", ((java.util.Stack<?>) containers.get(player)).size());
            return state;
        }
        void customSource() {
            var player = actors.getFirst().player(); policy.enabled(true);
            helper.assertTrue(ratio(player, Attributes.ATTACK_DAMAGE) > 1, "This negative control has real physical excess available");
            var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            helper.assertTrue(patch != null && patch.getEpicFightDamageSource() == null, "Actual original Epic Fight player owner has no preexisting attack source");
            var source = patch.getDamageSource(Animations.SWORD_AUTO1, InteractionHand.MAIN_HAND);
            helper.assertTrue(!DamageSource.class.equals(source.getClass()) && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                    && source.getEntity() == player && source.getDirectEntity() == player,
                    "The original provider creates a specialized source that would pass only type-and-actor checks");
            var victim = target(player.position().add(0, 0, 2));
            patch.attack(source, victim, InteractionHand.MAIN_HAND);
            var hit = only(victim);
            helper.assertTrue(hit.source == source && victim.getHealth() < victim.getMaxHealth() && patch.getEpicFightDamageSource() == null,
                    "The actual original provider delegates a real hit through Player.attack and cleans up its exact source afterward");
            near(hit.after, hit.before, "The first physical slice leaves this specialized native output calculator unextended");
            var ordinary = target(player.position().add(0, 0, 2)); coldAttack(player, ordinary);
            helper.assertTrue(only(ordinary).after > only(ordinary).before && only(ordinary).source.getClass() == DamageSource.class,
                    "A later ordinary native attack still receives its own freshly admitted physical continuation");
            evidence.putString("excluded_native_source", source.getClass().getName());
            evidence.putString("native_entry", "PlayerPatch.attack -> Player.attack; exclusion only, not general Epic Fight continuation acceptance");
        }
        @SuppressWarnings("unchecked") void sessionInvalidation(boolean atEntry) throws Exception {
            var player = actors.getFirst().player(); policy.enabled(true);
            helper.assertTrue(ratio(player, Attributes.ATTACK_DAMAGE) > 1, "This real sweep has physical excess before its session observation");
            var primary = target(player.position().add(0, 0, 2)); var side = target(player.position().add(.75, 0, 2));
            var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID"); field.setAccessible(true);
            var index = (Map<java.util.UUID, ServerPlayer>) field.get(player.server.getPlayerList());
            helper.assertTrue(index.get(player.getUUID()) == player, "The negative control begins with the original canonical session index");
            var rejected = atEntry ? target(player.position().add(0, 0, -2)) : null;
            if (rejected != null) rejected.setInvulnerable(true);
            int[] observed = {0, 0, 0, 0}; boolean[] originalSweep = {false};
            Consumer<LivingDamageEvent.Pre> restore = event -> {
                if (event.getEntity() == primary && event.getSource().getEntity() == player) {
                    helper.assertTrue(player.server.getPlayerList().getPlayer(player.getUUID()) == null,
                            "The controlled native observation interval retains the missing original mapping");
                    helper.assertTrue(index.putIfAbsent(player.getUUID(), player) == null, "Restore only the same fixture session after its invalid observation");
                    observed[1]++;
                }
            };
            Consumer<AttackEntityEvent> nestedEntry = event -> {
                if (event.getEntity() == player && event.getTarget() == rejected) {
                    helper.assertTrue(index.get(player.getUUID()) == null && !event.isCanceled(),
                            "The original nested attack reaches its real native attack event while the canonical mapping is absent");
                    observed[2]++;
                }
            };
            Consumer<LivingIncomingDamageEvent> nestedIncoming = event -> {
                if (event.getEntity() == rejected) observed[3]++;
            };
            Consumer<LivingDamageEvent.Pre> invalidate = event -> {
                if (event.getEntity() == primary && event.getSource().getEntity() == player) {
                    originalSweep[0] = sweeping.get(player) != null && sweeping.get(player).isSweeping();
                    helper.assertTrue(index.remove(player.getUUID(), player), "Remove only this exact current canonical mapping during its original primary event");
                    observed[0]++;
                    if (atEntry) {
                        try { player.attack(rejected); }
                        finally { restore.accept(event); }
                    }
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDamageEvent.Pre.class, invalidate);
            if (atEntry) {
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, AttackEntityEvent.class, nestedEntry);
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, nestedIncoming);
            } else NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingDamageEvent.Pre.class, restore);
            try { player.attack(primary); }
            finally {
                NeoForge.EVENT_BUS.unregister(invalidate); NeoForge.EVENT_BUS.unregister(restore);
                NeoForge.EVENT_BUS.unregister(nestedEntry); NeoForge.EVENT_BUS.unregister(nestedIncoming);
                var present = index.putIfAbsent(player.getUUID(), player);
                helper.assertTrue(present == null || present == player, "Cleanup cannot overwrite another current session");
            }
            helper.assertTrue(observed[0] == 1 && observed[1] == 1 && index.get(player.getUUID()) == player,
                    "One actual primary event observes A to missing to A without replacing a native damage event");
            var first = only(primary); var later = only(side);
            helper.assertTrue(first.source == later.source && originalSweep[0],
                    "The same original Player.attack later executes its real sweeping branch after the mapping is restored");
            if (atEntry) {
                helper.assertTrue(observed[2] == 1 && observed[3] == 0 && hits.stream().noneMatch(hit -> hit.target == rejected)
                                && rejected.getHealth() == rejected.getMaxHealth(),
                        "The actual nested invulnerable attack returns before Incoming or Pre damage and causes no native health loss");
                evidence.putInt("rejected_nested_native_attacks", observed[2]);
                evidence.putInt("rejected_nested_incoming_events", observed[3]);
                evidence.putBoolean("entry_mapping_restored_before_outer_resolver", true);
            }
            near(first.after, first.before, "Invalid primary eligibility declines its physical output");
            near(later.after, later.before, "The observed invalid session permanently retires this invocation before its later sweep");
            helper.assertTrue(side.getHealth() < side.getMaxHealth(), "The later real native sweep still owns ordinary health loss");
            var freshTarget = target(player.position().add(0, 0, 2)); coldAttack(player, freshTarget);
            var fresh = only(freshTarget);
            helper.assertTrue(fresh.after > fresh.before && freshTarget.getHealth() < freshTarget.getMaxHealth()
                            && index.get(player.getUUID()) == player,
                    "A fresh ordinary attack admits its own continuation after the retired invocation has returned");
            evidence.putBoolean("primary_session_invalidated", true); evidence.putBoolean("same_session_restored", true);
            evidence.putBoolean("old_sweep_projection_not_revived", true);
            evidence.putBoolean("fresh_invocation_projection_admitted", true);
        }
        NativeAttributeProjection.Sample coldAttack(ServerPlayer player, Mob target) {
            var warmup = target(player.position().add(0, 0, -2)); warmup.setInvulnerable(true);
            player.attack(warmup); // Real rejected attack resets only the original native cooldown.
            helper.assertTrue(player.getAttackStrengthScale(.5F) < .9F, "Actual prior attack leaves the original cooldown partially ready");
            // The original Fighter hit listener can earn a Strength potion in
            // the preceding attack. Capture the current source attribute for
            // THIS call, without removing or resetting that native modifier.
            var attribute = sample(player, Attributes.ATTACK_DAMAGE);
            player.attack(target);
            return attribute;
        }
        Mob target(Vec3 position) {
            var mob = EntityType.ZOMBIE.create(level); helper.assertTrue(mob != null, "Native target factory succeeds");
            mob.setNoAi(true); mob.setNoGravity(true); mob.setPos(position);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(mob.getMaxHealth());
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0); mob.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            helper.assertTrue(level.addFreshEntity(mob), "Real native target joins the original server level"); targets.add(mob); return mob;
        }
        Hit only(LivingEntity target) {
            var result = hits.stream().filter(hit -> hit.target == target).toList();
            helper.assertTrue(result.size() == 1, "Exactly one actual native hit for " + target.getUUID() + ", got " + result.size());
            var hit = result.getFirst(); helper.assertTrue(Float.isFinite(hit.after) && Float.isFinite(hit.settled) && hit.settled > 0,
                    "Actual pre/post native damage and settlement exist for " + target.getUUID()); return hit;
        }
        NativeAttributeProjection.Sample sample(ServerPlayer player, Holder<Attribute> type) {
            var attribute = player.getAttribute(type); double nativeValue = attribute.getValue();
            helper.assertTrue((Object) attribute instanceof NativeAttributeProjection, "The actual native attribute calculation is transformed");
            var sample = ((NativeAttributeProjection) (Object) attribute).hg$physicalProjection();
            helper.assertTrue(sample != null && sample.sanitized() == nativeValue, "The observed calculation belongs to this actual attribute instance"); return sample;
        }
        double ratio(ServerPlayer player, Holder<Attribute> type) { var value = sample(player, type); return value.unsanitized() / value.sanitized(); }
        void near(double actual, double expected, String reason) {
            helper.assertTrue(Double.isFinite(actual) && Double.isFinite(expected) && Math.abs(actual - expected) <= Math.max(.0002, Math.abs(expected) * .00001),
                    reason + ": actual=" + actual + " expected=" + expected);
        }
        void booleanRule(GameRules.Key<GameRules.BooleanValue> key, boolean value) {
            var rule = level.getGameRules().getRule(key); boolean before = rule.get();
            restorations.add(() -> rule.set(before, level.getServer())); rule.set(value, level.getServer());
        }
        void save() throws Exception {
            if (proof == null) return;
            var root = evidence.copy(); root.putInt("schema", 1); root.putString("case", kind.name());
            var tickets = new ListTag(); forcedChunks.forEach((key, original) -> {
                var row = new CompoundTag(); row.putInt("chunk_x", ChunkPos.getX(key)); row.putInt("chunk_z", ChunkPos.getZ(key));
                row.putBoolean("previously_forced", original); row.putBoolean("currently_forced", level.getForcedChunks().contains(key)); tickets.add(row);
            }); root.put("original_chunk_tickets", tickets);
            if (kind == Kind.CRITICAL_SWEEP) {
                root.putInt("jump_started_at_native_tick", jumpTick); root.put("native_motion_packets", nativeMotion.copy());
                root.put("native_teleport_acknowledgements", teleportAcks.copy());
            }
            var players = new ListTag(); for (var actor : actors) {
                var player = stats(actor); player.putUUID("player", actor.player().getUUID()); player.putInt("actual_player_ticks", actor.nativeTicks);
                player.putFloat("native_health", actor.player().getHealth()); players.add(player);
            } root.put("players", players);
            var damage = new ListTag(); for (var hit : hits) {
                var tag = new CompoundTag(); tag.putUUID("target", hit.target.getUUID()); tag.putString("source", hit.source.getMsgId());
                tag.putFloat("original_damage", hit.original); tag.putFloat("before_normalizer", hit.before);
                tag.putFloat("after_normalizer", hit.after); tag.putFloat("native_post_damage", hit.settled); damage.add(tag);
            } root.put("actual_damage", damage); NbtIo.writeCompressed(root, proof);
        }
        public void close() {
            if (closed) return; closed = true;
            var cleanups = new ArrayList<Runnable>();
            if (registered) cleanups.add(() -> NeoForge.EVENT_BUS.unregister(observation));
            for (var target : targets) cleanups.add(target::discard);
            for (var actor : actors) cleanups.add(actor.hunter::close);
            for (int i = restorations.size() - 1; i >= 0; i--) cleanups.add(restorations.get(i));
            blocks.forEach((pos, state) -> cleanups.add(() -> level.setBlock(pos, state, 3)));
            forcedChunks.forEach((key, original) -> {
                if (!original) cleanups.add(() -> level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false));
            });
            if (policy != null) cleanups.add(policy::close);
            PvpBatchFixture.cleanupAll(cleanups.toArray(Runnable[]::new));
        }
    }

    /** Read-only, bounded observation of the one unchanged native generic-damage call. */
    private static final class AdmissionObservation {
        final ServerPlayer player;
        final DamageSource source;
        final List<EntityInvulnerabilityCheckEvent> invulnerability = new ArrayList<>();
        final List<LivingIncomingDamageEvent> incoming = new ArrayList<>();
        boolean overflow;
        AdmissionObservation(ServerPlayer player, DamageSource source) { this.player = player; this.source = source; }
        @SubscribeEvent(priority = EventPriority.HIGHEST) public void invulnerability(EntityInvulnerabilityCheckEvent event) {
            if (event.getEntity() == player && event.getSource() == source) {
                if (invulnerability.size() < 8) invulnerability.add(event); else overflow = true;
            }
        }
        @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true) public void incoming(LivingIncomingDamageEvent event) {
            if (event.getEntity() == player && event.getSource() == source) {
                if (incoming.size() < 8) incoming.add(event); else overflow = true;
            }
        }
        ListTag invulnerabilityResults() {
            var rows = new ListTag();
            for (var event : invulnerability) {
                var row = new CompoundTag(); row.putBoolean("original", event.getOriginalInvulnerability());
                row.putBoolean("after_original_dispatch", event.isInvulnerable()); rows.add(row);
            }
            return rows;
        }
        ListTag incomingResults() {
            var rows = new ListTag();
            for (var event : incoming) {
                var row = new CompoundTag(); row.putFloat("original_amount", event.getOriginalAmount());
                row.putFloat("amount_after_native_hurt", event.getAmount()); row.putBoolean("canceled_after_original_dispatch", event.isCanceled()); rows.add(row);
            }
            return rows;
        }
    }

    private static final class Observation {
        final Fixture fixture;
        Observation(Fixture fixture) { this.fixture = fixture; }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void beforeTick(PlayerTickEvent.Pre event) {
            if (fixture.kind == Kind.CRITICAL_SWEEP && fixture.jumpTick >= 0
                    && event.getEntity() == fixture.actors.getFirst().player())
                fixture.actors.getFirst().motionStart = event.getEntity().position();
        }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void tick(PlayerTickEvent.Post event) {
            for (var actor : fixture.actors) if (event.getEntity() == actor.player()) {
                actor.nativeTicks++;
                if (actor.motionStart != null && fixture.kind == Kind.CRITICAL_SWEEP && fixture.jumpTick >= 0) {
                    actor.observedMotion = new NativeMotion(actor.nativeTicks, actor.teleportAcks, actor.player().serverLevel(), actor.motionStart, actor.player().position(),
                            actor.player().getDeltaMovement(), actor.player().onGround());
                    actor.motionStart = null;
                }
            }
        }
        @SubscribeEvent(priority = EventPriority.HIGHEST) public void before(LivingDamageEvent.Pre event) {
            if (fixture.targets.contains(event.getEntity()) || fixture.actors.stream().anyMatch(actor -> actor.player() == event.getEntity())) {
                var hit = new Hit(event); fixture.hits.add(hit); fixture.byContainer.put(event.getContainer(), hit);
            }
        }
        @SubscribeEvent(priority = EventPriority.NORMAL) public void after(LivingDamageEvent.Pre event) {
            var hit = fixture.byContainer.get(event.getContainer()); if (hit != null) hit.after = event.getNewDamage();
        }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void settled(LivingDamageEvent.Post event) {
            for (int i = fixture.hits.size() - 1; i >= 0; i--) {
                var hit = fixture.hits.get(i);
                if (Float.isNaN(hit.settled) && hit.target == event.getEntity() && hit.source == event.getSource()
                        && hit.original == event.getOriginalDamage()) { hit.settled = event.getNewDamage(); break; }
            }
        }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void critical(CriticalHitEvent event) {
            if (event.getEntity() instanceof ServerPlayer player && fixture.actors.stream().anyMatch(actor -> actor.player() == player))
                fixture.critical.put(player, event);
        }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void sweeping(SweepAttackEvent event) {
            if (event.getEntity() instanceof ServerPlayer player && fixture.actors.stream().anyMatch(actor -> actor.player() == player))
                fixture.sweeping.put(player, event);
        }
    }

    /** Same isolated saved-owner scope as other native component fixtures; no production setter. */
    private static final class PolicyScope implements AutoCloseable {
        final MinecraftServer server;
        final Map<MinecraftServer, EvolutionPolicyData> cache;
        final EvolutionPolicyData prior;
        final boolean present;
        EvolutionPolicyData saved = new EvolutionPolicyData();
        @SuppressWarnings("unchecked") PolicyScope(MinecraftServer server) throws Exception {
            this.server = server; var field = EvolutionPolicyServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            cache = (Map<MinecraftServer, EvolutionPolicyData>) field.get(null); present = cache.containsKey(server); prior = cache.get(server); cache.put(server, saved);
        }
        void enabled(boolean value) {
            EvolutionPolicyServer.edit(server.createCommandSourceStack(), saved.policy().revision(), EvolutionPolicy.Feature.PLAYER_PHYSICAL, value);
        }
        void reopen(Path path, ServerLevel level) throws Exception {
            var original = saved.save(new CompoundTag(), level.registryAccess()); NbtIo.writeCompressed(original, path);
            var read = NbtIo.readCompressed(path, NbtAccounter.create(64 * 1024));
            var restored = EvolutionPolicyData.load(read, level.registryAccess());
            if (!restored.healthy() || !original.equals(restored.save(new CompoundTag(), level.registryAccess())))
                throw new IllegalStateException("Native saved policy did not reopen exactly");
            saved = restored; cache.put(server, restored);
        }
        public void close() { if (present) cache.put(server, prior); else cache.remove(server); }
    }

    private static CompoundTag stats(Actor actor) {
        var state = actor.hunter.state(); var result = new CompoundTag();
        result.putDouble("strength", state.Strength); result.putDouble("vitality", state.Vitality);
        result.putDouble("intelligence", state.Intelligence); result.putDouble("mana", state.MP);
        result.putDouble("level", state.Level); result.putDouble("xp", state.Xp); result.putDouble("skill_points", state.SkillPoints);
        result.putBoolean("system_player", state.Player); result.putBoolean("released", state.systemReleased); return result;
    }
    private static CompoundTag vector(Vec3 value) {
        var tag = new CompoundTag(); tag.putDouble("x", value.x); tag.putDouble("y", value.y); tag.putDouble("z", value.z); return tag;
    }
    private static ResourceLocation key(String id) { return ResourceLocation.fromNamespaceAndPath("huntersgates", id); }
    private NativePlayerPhysicalGameTests() {}
}
