package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeMonarchState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativeSocietyMonarchAccess;
import com.huntersandgates.society.NativeSocietyPresentationBridge;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.util.VesselClaimSavedData;

/**
 * Real managed classes, native claims and paid effects. The two ascension scenes
 * explicitly supply an earlier level80 native XP checkpoint four points below
 * level81. Four confirmed paid damage outcomes award those four fixture XP through
 * the ORIGINAL native award owner; ordinary classes cannot gain family research.
 * This is a controlled earlier-character combat fixture, not a natural progression
 * playthrough or a replacement for native career/claim/world-cap requirements.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchCombatGameTests {
    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_frost_native", timeoutTicks = 340)
    public static void earnedFrostAscensionFundsWinterAndRetainsPowerAcrossWorldModes(GameTestHelper helper) {
        new Encounter(helper, "frost", "ice").start();
    }

    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_iron_native", timeoutTicks = 340)
    public static void earnedIronAscensionFundsFiniteRebukeAndCleansItsManifestation(GameTestHelper helper) {
        new Encounter(helper, "iron_body", "super_strength").start();
    }

    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_winter_interruptions", timeoutTicks = 200)
    public static void briefHeatAndExitBetweenWinterPulsesResetShatterBuildup(GameTestHelper helper) {
        new WinterInterruption(helper).start();
    }

    /** Physical target conditions and actual damage receipts only; no access to winter's exposure map. */
    private static final class WinterInterruption implements AutoCloseable {
        private static final ResourceKey<DamageType> NATIVE_MAGIC = ResourceKey.create(Registries.DAMAGE_TYPE,
                ResourceLocation.fromNamespaceAndPath("sololeveling", "mage"));
        final GameTestHelper helper;
        final List<Float> damage = new ArrayList<>();
        final List<Long> ticks = new ArrayList<>();
        final List<String> transitions = new ArrayList<>();
        final Set<ChunkPos> forcedChunks = new java.util.HashSet<>();
        final Map<BlockPos, BlockState> casterCellOriginal = new LinkedHashMap<>();
        final Consumer<LivingDamageEvent.Post> observe = this::hit;
        private record PulseObservation(long tick, Map<String, Object> before, Map<String, Object> after) {}
        private static final java.lang.reflect.Field LAST_HURT = lastHurtField();
        final List<PulseObservation> pulseObservations = new ArrayList<>();
        final Consumer<ServerTickEvent.Post> beforePulse = event -> observePulse(event, true);
        final Consumer<ServerTickEvent.Post> afterPulse = event -> observePulse(event, false);
        final Consumer<LivingIncomingDamageEvent> incomingObservation = this::observeIncoming;
        final Consumer<LivingDamageEvent.Post> damageObservation = this::observeDamage;
        String firstIncoming = "", latestIncoming = "", firstDamage = "", latestDamage = "", observationError = "";
        long observationOrder;
        int incomingCount, allDamageCount, pulseOverflow;
        boolean observationListening;
        ManagedFamilyFixture fixture;
        long nativeSkillsBefore;
        boolean listening;
        boolean closed;

        WinterInterruption(GameTestHelper helper) { this.helper = helper; }

        void start() {
            guard(() -> {
                fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("ice").orElseThrow());
                fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
                fixture.target.getAttribute(Attributes.ARMOR).setBaseValue(0);
                fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                fixture.target.setHealth(1024);
                var ability = PowerCatalog.get().abilities().get(MonarchTechniques.FROST_DOMAIN);
                helper.assertTrue(fixture.prepareForAbility(ability)
                                && NativeSocietyMonarchAccess.identity(fixture.hunter).filter("frost"::equals).isPresent(),
                        "The focused winter fixture has earned its real native Frost claim");
                // Native presence reconciliation can restore movement attributes after qualification,
                // and native evasions can use direct impulses. No later transition assumes this pose.
                for (var position : List.of(fixture.hunter.position(), fixture.hunter.position().add(0, 0, 6),
                        fixture.hunter.position().add(0, 0, 16))) {
                    var chunk = new ChunkPos(net.minecraft.core.BlockPos.containing(position));
                    if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) {
                        helper.getLevel().setChunkForced(chunk.x, chunk.z, true);
                        forcedChunks.add(chunk);
                    }
                }
                moveTarget(fixture.hunter.position().add(0, 0, 6), "initial inside");
                prepareCasterCell();
                NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, observe);
                listening = true;
                observationListening = true;
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Post.class, beforePulse);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, afterPulse);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, incomingObservation);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, damageObservation);
                int before = fixture.fatigue();
                nativeSkillsBefore = ((SocietyHunterProfile) fixture.profile).combatSkillsUsed;
                helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > before
                                && ((SocietyHunterProfile) fixture.profile).combatSkillsUsed == nativeSkillsBefore + 1,
                        "The interrupted winter source starts through a paid native cast");
                later(180, () -> helper.fail("The paid winter source did not finish six observed pulses: " + diagnostic()));
            });
        }

        void hit(LivingDamageEvent.Post event) {
            if (closed || event.getEntity() != fixture.target || event.getSource().getEntity() != fixture.hunter
                    || !event.getSource().is(NATIVE_MAGIC) || event.getNewDamage() <= 0) return;
            guard(() -> {
                damage.add(event.getNewDamage());
                ticks.add(helper.getLevel().getGameTime());
                if (damage.size() == 1) {
                    later(5, () -> {
                        helper.assertTrue(damage.size() == 1, "Brief heat begins strictly between the first and second winter pulses: " + diagnostic());
                        fixture.target.setRemainingFireTicks(6);
                    });
                    later(8, () -> {
                        helper.assertTrue(damage.size() == 1,
                                "No extra native magic hit changes the first interruption phase: " + diagnostic());
                        helper.assertTrue(fixture.target.isOnFire(),
                                "The hostile actually burns for several server ticks before the next pulse: " + diagnostic());
                        fixture.target.clearFire();
                    });
                } else if (damage.size() == 3) {
                    later(5, () -> {
                        helper.assertTrue(damage.size() == 3, "The hostile leaves strictly between the third and fourth winter pulses: " + diagnostic());
                        moveTarget(fixture.hunter.position().add(0, 0, 16), "leave live winter");
                        helper.assertTrue(fixture.target.distanceToSqr(fixture.hunter) > 49,
                                "The actual teleport places the hostile beyond the live seven-block field: " + diagnostic());
                    });
                    for (int delay : new int[]{6, 7, 8}) later(delay, () -> {
                        helper.assertTrue(damage.size() == 3,
                                "The brief physical exit occurs between the same third and fourth magic pulses: " + diagnostic());
                        helper.assertTrue(fixture.target.distanceToSqr(fixture.hunter) > 49,
                                "The hostile remains outside the live seven-block radius on each observed server tick: " + diagnostic());
                        if (delay == 8) {
                            moveTarget(fixture.hunter.position().add(0, 0, 6), "return live winter");
                            helper.assertTrue(fixture.target.distanceToSqr(fixture.hunter) <= 49
                                            && PowerCombat.hasLoadedLineOfSight(fixture.hunter, fixture.target),
                                    "The actual return restores visible exposure before the fourth pulse: " + diagnostic());
                        }
                    });
                } else if (damage.size() == 6) later(1, this::finish);
            });
        }

        void finish() {
            float ordinary = damage.getFirst();
            helper.assertTrue(damage.size() == 6 && damage.subList(0, 5).stream().allMatch(value -> Math.abs(value - ordinary) < .05)
                            && damage.get(5) > ordinary + 4,
                    "Brief heat resets the first stack; brief exit resets the next two; only three subsequent uninterrupted pulses shatter: " + diagnostic());
            for (int i = 1; i < ticks.size(); i++) helper.assertTrue(ticks.get(i) - ticks.get(i - 1) == 20,
                    "Every real winter pulse still lands: interruption cannot pass merely by making an expected hit miss: " + diagnostic());
            helper.assertTrue(fixture.cooldown(MonarchTechniques.FROST_DOMAIN)
                            && ((SocietyHunterProfile) fixture.profile).combatSkillsUsed == nativeSkillsBefore + 1
                            && PowerRuntime.activeTechniques(fixture.hunter, PowerCatalog.Operator.DOMAIN).contains(MonarchTechniques.FROST_DOMAIN),
                    "The same paid source remains active without recasting or clearing its cooldown");
            close();
            helper.succeed();
        }

        void moveTarget(Vec3 point, String phase) {
            helper.assertTrue(helper.getBounds().contains(point) && helper.getBounds().contains(point.add(0, 2, 0)),
                    "Every physical winter transition stays inside its reserved arena: " + phase + " " + point);
            var chunk = new ChunkPos(net.minecraft.core.BlockPos.containing(point));
            if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) {
                helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forcedChunks.add(chunk);
            }
            fixture.target.setDeltaMovement(Vec3.ZERO);
            fixture.target.teleportTo(point.x, point.y, point.z);
            if (transitions.size() < 8) transitions.add(phase + "@" + helper.getLevel().getGameTime()
                    + " caster=" + fixture.hunter.position() + " target=" + fixture.target.position());
        }

        void prepareCasterCell() {
            var level = helper.getLevel();
            var caster = fixture.hunter;
            var feet = caster.blockPosition();
            var body = caster.getBoundingBox();
            helper.assertTrue("Mage".equals(caster.getEntityData().get(net.solocraft.entity.HunterEntity.DATA_HunterClass))
                            && "Mage".equals(((SocietyHunterProfile) fixture.profile).hunterClass),
                    "The actual native Mage role is retained for the isolated earned Winter source");
            helper.assertTrue(body.minX >= feet.getX() && body.maxX <= feet.getX() + 1
                            && body.minZ >= feet.getZ() && body.maxZ <= feet.getZ() + 1
                            && body.minY >= feet.getY() && body.maxY <= feet.getY() + 2,
                    "The existing caster body fits the actual one-cell interior without repositioning");
            // Native melee can suppress a later small magic hit through ordinary damage immunity.
            // Real collision separates that unrelated attack while native AI and physics keep running.
            var blocks = new ArrayList<BlockPos>();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) blocks.add(feet.offset(x, 0, z));
                blocks.add(feet.offset(x, 2, z));
            }
            var floor = feet.below(); blocks.add(floor);
            var originals = new LinkedHashMap<BlockPos, BlockState>();
            for (var position : blocks) {
                var lower = Vec3.atLowerCornerOf(position);
                helper.assertTrue(helper.getBounds().contains(lower)
                                && helper.getBounds().contains(lower.add(.999999, .999999, .999999)),
                        "Every isolation block remains inside this test's reserved arena");
                var chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
                helper.assertTrue(chunk != null, "Caster isolation uses only already loaded native terrain");
                var original = chunk.getBlockState(position);
                if (position.equals(floor) && original.getFluidState().isEmpty()
                        && original.isCollisionShapeFullBlock(chunk, position)) continue;
                helper.assertTrue(chunk.getBlockEntity(position) == null && !original.hasBlockEntity(),
                        "Caster isolation never replaces a block entity");
                originals.put(position, original);
            }
            for (var entry : originals.entrySet()) {
                var position = entry.getKey(); casterCellOriginal.put(position, entry.getValue());
                level.setBlock(position, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                helper.assertTrue(level.getBlockState(position).is(Blocks.STONE), "The isolation collision is actual native stone");
            }
            double distance2 = caster.distanceToSqr(fixture.target);
            double meleeReach = 1.25 + (caster.getBbWidth() + fixture.target.getBbWidth()) * .5;
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(level, caster, body)
                            && PowerCombat.hasLoadedBlockSupport(level, caster)
                            && level.getBlockState(floor).isCollisionShapeFullBlock(level, floor)
                            && Math.abs(distance2 - 36) < 1.0e-6 && distance2 > meleeReach * meleeReach && distance2 < 49
                            && PowerCombat.hasLoadedLineOfSight(caster, fixture.target),
                    "Actual floor, body clearance and eye ray preserve the six-block Winter target beyond native melee reach");
        }

        String diagnostic() {
            return "time=" + helper.getLevel().getGameTime() + " damage=" + damage + " ticks=" + ticks
                    + " caster=" + fixture.hunter.position() + " target=" + fixture.target.position()
                    + " distance2=" + fixture.target.distanceToSqr(fixture.hunter)
                    + " caster_speed=" + fixture.hunter.getAttributeValue(Attributes.MOVEMENT_SPEED)
                    + " caster_motion=" + fixture.hunter.getDeltaMovement() + " transitions=" + transitions;
        }

        /** At most ten actual pulse opportunities, bracketing PowerRuntime's normal-priority Post owner. */
        void observePulse(ServerTickEvent.Post event, boolean before) {
            if (closed || fixture == null || event.getServer() != helper.getLevel().getServer()) return;
            try {
                long now = helper.getLevel().getGameTime();
                if (now % 20 != 0) return;
                if (before) {
                    if (!pulseObservations.isEmpty() && pulseObservations.getLast().tick() == now) return;
                    if (pulseObservations.size() >= 10) { pulseOverflow++; return; }
                    pulseObservations.add(new PulseObservation(now, pulseFacts("post_highest_before_normal_owner"), Map.of()));
                } else if (!pulseObservations.isEmpty() && pulseObservations.getLast().tick() == now) {
                    var row = pulseObservations.getLast();
                    pulseObservations.set(pulseObservations.size() - 1,
                            new PulseObservation(now, row.before(), pulseFacts("post_lowest_after_normal_owner")));
                }
            } catch (RuntimeException failure) { observationError = "pulse:" + failure.getClass().getSimpleName(); }
        }

        Map<String, Object> pulseFacts(String phase) {
            var caster = fixture.hunter;
            var target = fixture.target;
            var level = helper.getLevel();
            var facts = new LinkedHashMap<String, Object>();
            facts.put("phase", phase); facts.put("order", ++observationOrder);
            facts.put("native_tick", level.getGameTime()); facts.put("confirmed_winter_hits", damage.size());
            facts.put("caster", bounded("id=" + caster.getUUID() + " pos=" + caster.position()
                    + " motion=" + caster.getDeltaMovement() + " speed=" + caster.getAttributeValue(Attributes.MOVEMENT_SPEED)
                    + " loaded=" + level.areEntitiesLoaded(new ChunkPos(caster.blockPosition()).toLong())
                    + " ticking=" + level.isPositionEntityTicking(caster.blockPosition())
                    + " noAi=" + caster.isNoAi() + " aggressive=" + caster.isAggressive()
                    + " swing=" + caster.getAttackAnim(.5f) + " using=" + caster.isUsingItem()
                    + " target=" + (caster.getTarget() == null ? "none" : caster.getTarget().getUUID())));
            facts.put("target", bounded("id=" + target.getUUID() + " pos=" + target.position()
                    + " motion=" + target.getDeltaMovement() + " health=" + target.getHealth() + " absorption=" + target.getAbsorptionAmount()
                    + " iFrames=" + target.invulnerableTime + " lastHurt=" + lastHurt(target)
                    + " fire=" + target.getRemainingFireTicks() + " burning=" + target.isOnFire()
                    + " alive=" + target.isAlive() + " removed=" + target.isRemoved()
                    + " loaded=" + level.areEntitiesLoaded(new ChunkPos(target.blockPosition()).toLong())
                    + " ticking=" + level.isPositionEntityTicking(target.blockPosition())));
            boolean concealed = target.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
            facts.put("contact", "distance2=" + caster.distanceToSqr(target)
                    + " loaded_los=" + PowerCombat.hasLoadedLineOfSight(caster, target)
                    + " concealed=" + concealed
                    + " native_valid_target=" + (concealed ? "not_queried_concealed_target"
                            : String.valueOf(NativeHunterAccess.isValidTarget(caster, target))));
            facts.put("latest_incoming", latestIncoming); facts.put("latest_damage", latestDamage);
            return Map.copyOf(facts);
        }

        void observeIncoming(LivingIncomingDamageEvent event) {
            if (closed || fixture == null || event.getEntity() != fixture.target) return;
            try {
                String value = damageFacts("incoming_lowest", event.getSource(), event.getAmount(), event.isCanceled());
                if (incomingCount++ == 0) firstIncoming = value;
                latestIncoming = value;
            } catch (RuntimeException failure) { observationError = "incoming:" + failure.getClass().getSimpleName(); }
        }

        void observeDamage(LivingDamageEvent.Post event) {
            if (closed || fixture == null || event.getEntity() != fixture.target) return;
            try {
                String value = damageFacts("damage_post_lowest", event.getSource(), event.getNewDamage(), false);
                if (allDamageCount++ == 0) firstDamage = value;
                latestDamage = value;
            } catch (RuntimeException failure) { observationError = "damage:" + failure.getClass().getSimpleName(); }
        }

        String damageFacts(String phase, net.minecraft.world.damagesource.DamageSource source, float amount, boolean canceled) {
            return bounded("phase=" + phase + " order=" + (++observationOrder) + " tick=" + helper.getLevel().getGameTime()
                    + " kind=" + source.getMsgId() + " amount=" + amount + " canceled=" + canceled
                    + " native_magic=" + source.is(NATIVE_MAGIC)
                    + " bypasses_cooldown=" + source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_COOLDOWN)
                    + " actor=" + (source.getEntity() == null ? "none" : source.getEntity().getUUID())
                    + " direct=" + (source.getDirectEntity() == null ? "none" : source.getDirectEntity().getUUID())
                    + " iFrames=" + fixture.target.invulnerableTime + " lastHurt=" + lastHurt(fixture.target)
                    + " health=" + fixture.target.getHealth());
        }

        static java.lang.reflect.Field lastHurtField() {
            try { var field = net.minecraft.world.entity.LivingEntity.class.getDeclaredField("lastHurt"); field.setAccessible(true); return field; }
            catch (ReflectiveOperationException | RuntimeException unavailable) { return null; }
        }
        static Object lastHurt(net.minecraft.world.entity.LivingEntity target) {
            if (LAST_HURT == null) return "unavailable";
            try { return LAST_HURT.getFloat(target); }
            catch (IllegalAccessException | RuntimeException unavailable) { return "unavailable:" + unavailable.getClass().getSimpleName(); }
        }
        static String bounded(String value) { return value.substring(0, Math.min(432, value.length())); }
        void removeObservation(Object listener) {
            try { NeoForge.EVENT_BUS.unregister(listener); }
            catch (RuntimeException failure) { observationError = "unregister:" + failure.getClass().getSimpleName(); }
        }
        void emitPulseObservations() {
            new NativeFailureObservation("winter_interruption/summary",
                    line -> org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(() -> Map.of(
                    "pulse_rows", pulseObservations.size(), "pulse_limit", 10, "pulse_overflow", pulseOverflow,
                    "incoming_count", incomingCount, "all_damage_count", allDamageCount,
                    "first_incoming", firstIncoming, "latest_incoming", latestIncoming,
                    "first_damage", firstDamage, "latest_damage", latestDamage, "read_error", observationError));
            for (int i = 0; i < pulseObservations.size(); i++) {
                var row = pulseObservations.get(i);
                new NativeFailureObservation("winter_interruption/pulse/" + i + "/before",
                        line -> org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(row::before);
                new NativeFailureObservation("winter_interruption/pulse/" + i + "/after",
                        line -> org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(row::after);
            }
        }

        void later(int delay, Runnable action) { helper.runAfterDelay(delay, () -> { if (!closed) guard(action); }); }
        void guard(Runnable action) { try { action.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        @Override public void close() {
            if (closed) return;
            closed = true;
            if (observationListening) {
                removeObservation(beforePulse); removeObservation(afterPulse);
                removeObservation(incomingObservation); removeObservation(damageObservation);
                observationListening = false;
            }
            try { emitPulseObservations(); }
            catch (RuntimeException failure) { observationError = "emit:" + failure.getClass().getSimpleName(); }
            try { if (listening) NeoForge.EVENT_BUS.unregister(observe); }
            finally {
                try { if (fixture != null) fixture.close(); }
                finally {
                    try {
                        for (var entry : casterCellOriginal.entrySet())
                            helper.getLevel().setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
                        casterCellOriginal.clear();
                    } finally { for (var chunk : forcedChunks) helper.getLevel().setChunkForced(chunk.x, chunk.z, false); }
                }
            }
        }
    }

    private static final class Encounter implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final String monarch;
        final String family;
        final String ordinary;
        final String sovereign;
        final String manifestation;
        final PowerPolicy original;
        final List<NativeSocietyCombatGameTests.Fixture> fixtures = new ArrayList<>();
        final List<Float> sovereignDamage = new ArrayList<>();
        final List<String> masteryTrace = new ArrayList<>();
        final Map<UUID,Integer> confirmedClassOutcomes=new LinkedHashMap<>();
        final Set<ChunkPos> forcedChunks = new java.util.HashSet<>();
        final Map<BlockPos, BlockState> casterCellOriginal = new LinkedHashMap<>();
        final Consumer<LivingDamageEvent.Post> outcomes = this::outcome;
        final Consumer<MobEffectEvent.Added> bystanderEffects = this::bystanderEffect;
        final List<String> bystanderTrace = new ArrayList<>();
        final List<MasteryChallenge> milestones;
        NativeSocietyCombatGameTests.Fixture main;
        NativeSocietyCombatGameTests.Fixture rival;
        Sheep bystander;
        boolean listening;
        boolean recordingSovereign;
        boolean closed;
        int nativeLevelBeforeProgress;
        int neutralWinterPulses;
        int bystanderHits;
        float bystanderInitialHealth;
        boolean bystanderSlowed;
        float reflectedHealth;
        long identityLevel;

        Encounter(GameTestHelper helper, String monarch, String family) {
            this.helper = helper;
            this.server = helper.getLevel().getServer();
            this.monarch = monarch;
            this.family = family;
            ordinary = family + "_2";
            sovereign = frost() ? MonarchTechniques.FROST_DOMAIN : MonarchTechniques.IRON_REBUKE;
            manifestation = frost() ? MonarchTechniques.FROST_MANIFESTATION : MonarchTechniques.IRON_MANIFESTATION;
            original = PowerPolicyServer.policy(server);
            var kind = frost() ? MasteryEvidence.Kind.DOMAIN : MasteryEvidence.Kind.HIT;
            milestones = List.of(PowerMastery.INTERMEDIATE, PowerMastery.ADVANCED, PowerMastery.EXPERT, PowerMastery.MASTER)
                    .stream().map(stage -> new MasteryChallenge("monarch_fixture_" + stage.name().toLowerCase(java.util.Locale.ROOT),
                            stage, Set.of(kind), Set.of(ordinary), 1, 1, 1, 20, .5, false)).toList();
        }

        boolean frost() { return monarch.equals("frost"); }

        void start() {
            guard(() -> {
                policy(MonarchRules.Mode.LIVING_WORLD, PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.MASTER);
                helper.assertTrue(MonarchTechniques.npcReady(monarch), "The tested Monarch has its actual registered NPC combat kit");
                main = fixture(0);
                rival = fixture(24);
                helper.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(main.hunter()).isPresent()
                                &&PowerPolicyServer.ownedFamilies(server,PowerHolder.nativeHunter(main.profile().hunterId)).isEmpty()
                                &&NativePowerStorage.state(main.hunter()).orElseThrow().portfolio().families().isEmpty(),
                        "The actual native class owns ordinary skills without an independent family acquisition or research portfolio");
                completeCareer(main);
                helper.assertTrue(carrier(main).hg$getMonarch().stage() == NativeMonarchState.Stage.TRIAL_COMPLETE
                                && NativeSocietyMonarchAccess.identity(server, main.profile()).isEmpty(),
                        "A completed native career trial alone cannot promote an ordinary family holder");
                rejectedSovereign(main);

                // Explicit earlier native character history, before any paid
                // combat in this scene. The saved native level projection owns
                // this checkpoint; an ordinary class has no family portfolio.
                // No independent family stage is seeded or read as permission.
                for(var fixture:fixtures){
                    fixture.profile().level=80;
                    fixture.profile().xp=HunterProgressionRules.xpForNextLevel(80)-4;
                    com.huntersandgates.society.NativeSocietyPowerBridge.observeMastery(fixture.profile());
                    helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow().earnedMastery()==PowerMastery.EXPERT
                                    &&PowerProgression.get(fixture.hunter()).isEmpty()
                                    &&NativePowerStorage.state(fixture.hunter()).orElseThrow().portfolio().families().isEmpty()
                                    &&NativeSocietyMonarchAccess.identity(fixture.hunter()).isEmpty(),
                            "The declared earlier native checkpoint is below Master and grants no rare job");
                }
                if (frost()) for (var fixture : fixtures) prepareFrozenCasterCell(fixture);
                // Pause future NPC job acquisition while the real paid sources
                // supply the four native fixture-XP observations below.
                policy(MonarchRules.Mode.PLAYER_EXCLUSIVE, PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.MASTER);
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, LivingDamageEvent.Post.class, outcomes);
                NeoForge.EVENT_BUS.addListener(MobEffectEvent.Added.class, bystanderEffects);
                listening = true;
                long firstPaidCast = server.overworld().getGameTime();
                for (var fixture : fixtures) {
                    helper.assertTrue(PowerEngine.castNpc(fixture.hunter(), ability(ordinary)),
                            "The ordinary training source is a real accepted native cast");
                    helper.assertTrue(fixture.profile().combatFatigue > 0 && fixture.profile().combatSkillsUsed == 1,
                            "The source pays native fatigue once before any earned mastery outcome");
                }
                if (!frost()) {
                    for (int delay : new int[]{10, 31, 52, 73}) later(delay, () -> {
                        for (var fixture : fixtures) {
                            fixture.target().invulnerableTime = 0;
                            helper.assertTrue(fixture.hunter().doHurtTarget(fixture.target()),
                                    "A real native melee hit lands while the paid Overpower technique is active");
                        }
                    });
                }
                for (int delay : new int[]{20, 40, 60, 80}) later(delay, () -> {
                    for (var fixture : fixtures) masteryTrace.add(diagnostic(fixture, ordinary));
                });
                // Domain pulses follow the world's clock, not this GameTest's start phase.
                // Advance only after both real sources have produced their fourth accepted outcome.
                later(1, () -> awaitConfirmedMastery(firstPaidCast));
            });
        }

        void awaitConfirmedMastery(long firstPaidCast) {
            boolean confirmed=fixtures.stream().allMatch(fixture->confirmedClassOutcomes.getOrDefault(fixture.profile().hunterId,0)==4
                    &&fixture.profile().level==81&&NativePowerStorage.state(fixture.hunter()).orElseThrow().earnedMastery()==PowerMastery.MASTER);
            long now = server.overworld().getGameTime();
            if (!confirmed) {
                if (now - firstPaidCast >= 120) {
                    com.mojang.logging.LogUtils.getLogger().error("Monarch fixture mastery diagnostics: {}", masteryTrace);
                    helper.fail("The paid ordinary sources did not earn four confirmed mastery outcomes within 120 server ticks");
                }
                later(1, () -> awaitConfirmedMastery(firstPaidCast));
                return;
            }
            qualify();
            // Preserve the E-rank Hunter's original global action delay and its paid cooldowns.
            // Subsequent checks follow the actual sovereign cast instead of a fixed test phase.
            int untilNativeReady = (int) Math.max(1, firstPaidCast + 120 - now);
            later(untilNativeReady, () -> {
                castSovereign();
                if (!frost()) {
                    later(5, this::exhaustIronReserve);
                    later(8, () -> helper.assertTrue(!PowerRuntime.activeTechniques(main.hunter(), PowerCatalog.Operator.BARRIER).contains(sovereign),
                            "The finite Iron reserve retires after it is spent"));
                }
                later(120, this::manifest);
                later(135, this::changeModes);
                later(160, this::finish);
            });
        }

        NativeSocietyCombatGameTests.Fixture fixture(int offset) {
            var fixture = NativeSocietyCombatGameTests.fixture(helper, PowerFamily.fromId(family).orElseThrow());
            fixtures.add(fixture);
            var actor = fixture.hunter();
            actor.setPos(actor.position().add(offset, 0, 0));
            fixture.target().setPos(fixture.target().position().add(offset, 0, 0));
            helper.assertTrue(insideArena(actor.getBoundingBox()) && insideArena(fixture.target().getBoundingBox()),
                    "Both actual native encounters fit their reserved arena, including the rival twenty-four blocks away");
            for (var entity : List.of(actor, fixture.target())) {
                var chunk = new ChunkPos(entity.blockPosition());
                if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) {
                    helper.getLevel().setChunkForced(chunk.x, chunk.z, true);
                    forcedChunks.add(chunk);
                }
            }
            // Preserve actual native casting eligibility while keeping this scripted encounter still.
            actor.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            actor.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION, helper.getLevel().getGameTime() + 10_000);
            actor.getNavigation().stop();
            fixture.target().getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            fixture.target().getAttribute(Attributes.ARMOR).setBaseValue(0);
            fixture.target().getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            fixture.target().setHealth(1024);
            fixture.observer().player.connection.teleport(actor.getX(), actor.getY(), actor.getZ() - 3, 0, 0);
            fixture.profile().presenceX = actor.getX();
            NativeSocietyGrowthBridge.onNativeAward(fixture.profile(), 1);
            helper.assertTrue(carrier(fixture).hg$getMonarch() != null
                            && carrier(fixture).hg$getMonarch().stage() == NativeMonarchState.Stage.CANDIDATE
                            && PowerProgression.earned(actor, family) == PowerMastery.BEGINNER,
                    "A fresh native family holder begins with candidacy and unearned family mastery");
            return fixture;
        }

        void prepareFrozenCasterCell(NativeSocietyCombatGameTests.Fixture fixture) {
            var level = helper.getLevel();
            var caster = fixture.hunter();
            var feet = caster.blockPosition();
            var body = caster.getBoundingBox();
            helper.assertTrue(frost() && fixture.profile().combatSkillsUsed == 0
                            && PowerRuntime.activeCount(caster) == 0
                            && "Mage".equals(caster.getEntityData().get(net.solocraft.entity.HunterEntity.DATA_HunterClass))
                            && "Mage".equals(fixture.profile().hunterClass),
                    "Physical Frost isolation precedes every paid source and retains the original native Mage");
            helper.assertTrue(body.minX >= feet.getX() && body.maxX <= feet.getX() + 1
                            && body.minZ >= feet.getZ() && body.maxZ <= feet.getZ() + 1
                            && body.minY >= feet.getY() && body.maxY <= feet.getY() + 2 && body.getYsize() > 1,
                    "The original caster body fits its physical cell without repositioning");
            // A zero movement attribute and a future skill-decision timestamp do not
            // stop the native movement owner's retreat/impulses. Real collision keeps
            // this stationary paid-domain fixture in range while AI and physics run.
            // The one-block wall leaves the original eye ray clear; the roof prevents
            // jumping over that wall. No source, target or outcome is supplied by it.
            var blocks = new ArrayList<BlockPos>();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) blocks.add(feet.offset(x, 0, z));
                blocks.add(feet.offset(x, 2, z));
            }
            var floor = feet.below(); blocks.add(floor);
            var originals = new LinkedHashMap<BlockPos, BlockState>();
            for (var position : blocks) {
                var lower = Vec3.atLowerCornerOf(position);
                helper.assertTrue(helper.getBounds().contains(lower)
                                && helper.getBounds().contains(lower.add(.999999, .999999, .999999)),
                        "Each Frost isolation block stays inside this test's reserved arena");
                var chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
                helper.assertTrue(chunk != null, "Frost isolation uses already loaded native terrain");
                var original = chunk.getBlockState(position);
                if (position.equals(floor) && original.getFluidState().isEmpty()
                        && original.isCollisionShapeFullBlock(chunk, position)) continue;
                helper.assertTrue(chunk.getBlockEntity(position) == null && !original.hasBlockEntity(),
                        "Frost isolation never replaces a block entity");
                originals.put(position, original);
            }
            for (var entry : originals.entrySet()) {
                casterCellOriginal.put(entry.getKey(), entry.getValue());
                level.setBlock(entry.getKey(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                helper.assertTrue(level.getBlockState(entry.getKey()).is(Blocks.STONE),
                        "Frost isolation is actual native stone collision");
            }
            double distance2 = caster.distanceToSqr(fixture.target());
            double meleeReach = 1.25 + (caster.getBbWidth() + fixture.target().getBbWidth()) * .5;
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(level, caster, body)
                            && PowerCombat.hasLoadedBlockSupport(level, caster)
                            && Math.abs(distance2 - 16) < 1.0e-6 && distance2 > meleeReach * meleeReach && distance2 < 25
                            && PowerCombat.hasLoadedLineOfSight(caster, fixture.target()),
                    "Physical support and a clear eye ray preserve the original four-block hostile inside Frozen Ground's five-block radius");
        }

        void outcome(LivingDamageEvent.Post event) {
            if (event.getNewDamage() <= 0) return;
            if (event.getEntity() == bystander) {
                bystanderHits++;
                var source = event.getSource();
                traceBystander("damage=" + event.getNewDamage() + " type="
                        + source.typeHolder().unwrapKey().map(key -> key.location().toString()).orElse("unregistered")
                        + " attacker=" + source.getEntity() + " direct=" + source.getDirectEntity());
                return;
            }
            for (var fixture : fixtures) {
                if (event.getEntity() != fixture.target() || event.getSource().getEntity() != fixture.hunter()) continue;
                if (recordingSovereign && fixture == main) {
                    sovereignDamage.add(event.getNewDamage());
                    // Read one real attributed magic pulse while the passive
                    // control occupies its visible radius. Mere survival outside
                    // the field is not evidence of native target protection.
                    if (frost() && bystander != null && bystander.isAlive()
                            && event.getSource().typeHolder().unwrapKey().map(key -> key.location().toString()).orElse("").equals("sololeveling:mage")
                            && server.overworld().getGameTime() % 20 == 0
                            && PowerRuntime.activeTechniques(main.hunter(), PowerCatalog.Operator.DOMAIN).contains(sovereign)
                            && main.hunter().distanceToSqr(bystander) <= 49
                            && PowerCombat.hasLoadedLineOfSight(main.hunter(), bystander)
                            && !NativeHunterAccess.isValidTarget(main.hunter(), bystander)) {
                        neutralWinterPulses++;
                        traceBystander("neutral during actual winter pulse=" + neutralWinterPulses);
                    }
                }
                if(confirmedClassOutcomes.getOrDefault(fixture.profile().hunterId,0)>=4
                        ||!PowerRuntime.activeTechniques(fixture.hunter(),frost()?PowerCatalog.Operator.DOMAIN:PowerCatalog.Operator.BUFF).contains(ordinary))return;
                var kind=frost()?MasteryEvidence.Kind.DOMAIN:MasteryEvidence.Kind.HIT;
                helper.assertTrue(!PowerProgression.observe(fixture.hunter(),family,milestones,
                        new MasteryEvidence(UUID.randomUUID(),fixture.hunter().getUUID(),fixture.target().getUUID(),ordinary,
                                kind,server.overworld().getGameTime(),event.getNewDamage(),true,false,false)),
                        "Even real paid ordinary-class damage cannot revive independent family research");
                confirmedClassOutcomes.merge(fixture.profile().hunterId,1,Integer::sum);
                HunterProgressionRules.awardXp(fixture.profile(),1);
                helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow().portfolio().families().isEmpty(),
                        "The original native XP owner advances the declared class checkpoint without manufacturing family mastery");
                return;
            }
        }

        void bystanderEffect(MobEffectEvent.Added event) {
            if (event.getEntity() != bystander) return;
            if (event.getEffectInstance().getEffect().equals(MobEffects.MOVEMENT_SLOWDOWN)) bystanderSlowed = true;
            traceBystander("effect=" + event.getEffectInstance() + " source=" + event.getEffectSource());
        }

        boolean insideArena(AABB box) {
            var bounds = helper.getBounds();
            return bounds.contains(box.minX + .001, box.minY + .001, box.minZ + .001)
                    && bounds.contains(box.maxX - .001, box.maxY - .001, box.maxZ - .001);
        }

        void traceBystander(String event) {
            if (bystanderTrace.size() < 16) bystanderTrace.add(event + bystanderDiagnostic());
        }

        String bystanderDiagnostic() {
            if (bystander == null) return " [no passive control]";
            return String.format(java.util.Locale.ROOT,
                    " [tick=%d hp=%.2f/%.2f initial=%.2f alive=%s removed=%s slow=%s hits=%d exposed=%d hostile=%s distance=%.2f los=%s clear=%s bounded=%s caster=(%.2f,%.2f,%.2f) sheep=(%.2f,%.2f,%.2f)]",
                    server.overworld().getGameTime(), bystander.getHealth(), bystander.getMaxHealth(), bystanderInitialHealth,
                    bystander.isAlive(), bystander.isRemoved(), bystander.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), bystanderHits, neutralWinterPulses,
                    NativeHunterAccess.isValidTarget(main.hunter(), bystander), main.hunter().distanceTo(bystander),
                    PowerCombat.hasLoadedLineOfSight(main.hunter(), bystander),
                    PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), bystander, bystander.getBoundingBox()), insideArena(bystander.getBoundingBox()),
                    main.hunter().getX(), main.hunter().getY(), main.hunter().getZ(), bystander.getX(), bystander.getY(), bystander.getZ());
        }

        void completeCareer(NativeSocietyCombatGameTests.Fixture fixture) {
            for (int i = 0; i < NativeMonarchState.REQUIRED_TRAINING; i++) train(fixture);
            for (int i = 0; i < NativeMonarchState.REQUIRED_RAIDS; i++) {
                fixture.profile().raids++;
                if (i < NativeMonarchState.REQUIRED_WINS) fixture.profile().wins++;
                fixture.profile().lastGateRank = 0;
                HunterProgressionRules.awardXp(fixture.profile(), 20);
            }
        }

        void train(NativeSocietyCombatGameTests.Fixture fixture) {
            fixture.profile().trainingSessions++;
            HunterProgressionRules.awardXp(fixture.profile(), 20);
        }

        void qualify() {
            for (var fixture : fixtures) {
                helper.assertTrue(confirmedClassOutcomes.getOrDefault(fixture.profile().hunterId,0)==4
                                &&fixture.profile().level==81&&fixture.profile().xp==0
                                &&NativePowerStorage.state(fixture.hunter()).orElseThrow().earnedMastery()==PowerMastery.MASTER
                                &&NativePowerStorage.state(fixture.hunter()).orElseThrow().portfolio().families().isEmpty()
                                &&!PowerCombat.canUseAbility(fixture.hunter(),sovereign)
                                &&!PowerCombat.canUseAbility(fixture.hunter(),manifestation),
                        "Four real paid outcomes complete the explicit earlier native XP checkpoint; Master alone still grants neither family research nor sovereign skills: "+diagnostic(fixture,ordinary));
                PowerRuntime.clear(fixture.hunter());
            }
            // Earning a stage is not permission to ignore a lower effective world cap.
            policy(MonarchRules.Mode.LIVING_WORLD, PowerPolicy.MasteryMode.RESTRICTED, PowerMastery.EXPERT);
            NativeSocietyGrowthBridge.onNativeAward(main.profile(), 1);
            helper.assertTrue(NativeSocietyMonarchAccess.identity(server, main.profile()).isEmpty()
                            && carrier(main).hg$getMonarch().stage() == NativeMonarchState.Stage.TRIAL_COMPLETE,
                    "An earned Master cannot ascend while its effective NPC mastery is capped below Master");
            policy(MonarchRules.Mode.LIVING_WORLD, PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.MASTER);
            NativeSocietyGrowthBridge.onNativeAward(main.profile(), 1);
            helper.assertTrue(NativeSocietyMonarchAccess.identity(main.hunter()).filter(monarch::equals).isPresent()
                            && carrier(main).hg$getMonarch().stage() == NativeMonarchState.Stage.SOVEREIGN
                            && MonarchNativeAccess.holdsClaim(server, main.profile().hunterId, claim()),
                    "The qualifying saved character acquires the actual native world claim before sovereign identity is exposed");
            var activated = carrier(main).hg$getGrowth().boundedProgress().monarch();
            helper.assertTrue(activated.level() == 1 && activated.progress() == 0,
                    "Ascension checkpoints all prior human career activity instead of awarding retroactive Monarch levels");
            nativeLevelBeforeProgress = main.profile().level;
            long awakening = main.profile().awakeningPower;
            for (int i = 0; i < 25; i++) train(main);
            var earned = carrier(main).hg$getGrowth().boundedProgress().monarch();
            identityLevel = earned.level();
            helper.assertTrue(identityLevel == 2 && earned.progress() == 0 && main.profile().awakeningPower > awakening
                            && main.profile().level >= nativeLevelBeforeProgress,
                    "New independent activity earns one Monarch level and projects power without replacing native mastery");
            var loaded = SocietyHunterProfile.load(main.profile().save());
            helper.assertTrue(((NativeGrowthCarrier) (Object) loaded).hg$getMonarch().equals(carrier(main).hg$getMonarch())
                            && ((NativeGrowthCarrier) (Object) loaded).hg$getGrowth().equals(carrier(main).hg$getGrowth()),
                    "The real native profile serializer retains sovereign ownership evidence and numeric progression together");
            helper.assertTrue(NativeSocietyPresentationBridge.publicProgressionLabel(server, main.profile().hunterId).equals("Monarch Lv. 2"),
                    "Public numeric progression appears only after a genuine claimed sovereign identity");

            completeCareer(rival);
            helper.assertTrue(carrier(rival).hg$getMonarch().stage() == NativeMonarchState.Stage.TRIAL_COMPLETE
                            && NativeSocietyMonarchAccess.identity(server, rival.profile()).isEmpty()
                            && VesselClaimSavedData.get(server.overworld()).count(claim()) == 1,
                    "A second fully qualified native Hunter cannot duplicate the occupied unique Monarch slot");
            rejectedSovereign(rival);
        }

        void castSovereign() {
            int fatigue = main.profile().combatFatigue;
            long used = main.profile().combatSkillsUsed;
            recordingSovereign = true;
            reacquireTarget(main);
            helper.assertTrue(PowerEngine.castNpc(main.hunter(), ability(sovereign)),
                    "The earned sovereign technique executes through the native cast transaction: " + diagnostic(main, sovereign));
            helper.assertTrue(main.profile().combatFatigue > fatigue && main.profile().combatSkillsUsed == used + 1
                            && !NativePowerStorage.state(main.hunter()).orElseThrow().ready(sovereign, server.overworld().getGameTime()),
                    "The accepted Monarch technique pays native fatigue once and records its real cooldown");
            int paid = main.profile().combatFatigue;
            helper.assertTrue(!PowerEngine.castNpc(main.hunter(), ability(sovereign)) && main.profile().combatFatigue == paid,
                    "A duplicate request neither repeats the technique nor spends again");
            if (frost()) {
                bystander = EntityType.SHEEP.create(helper.getLevel());
                helper.assertTrue(bystander != null, "A passive bystander can be created");
                bystander.setNoAi(true);
                bystander.setNoGravity(true);
                bystanderInitialHealth = bystander.getHealth();
                boolean placed = false;
                var origin = main.hunter().position();
                // Keep the eight original offsets first. A caster near a wall
                // can have every one blocked or outside the arena (16639043254).
                // Examine at most the surrounding 11x11 cell centers, nearest
                // first. This is initial placement only, before the sheep joins.
                var candidates = new ArrayList<Vec3>();
                for (var offset : List.of(new Vec3(2, 0, 0), new Vec3(-2, 0, 0), new Vec3(0, 0, 2), new Vec3(0, 0, -2),
                        new Vec3(2, 0, 2), new Vec3(-2, 0, 2), new Vec3(2, 0, -2), new Vec3(-2, 0, -2)))
                    candidates.add(origin.add(offset));
                for (int x=-5;x<=5;x++) for (int z=-5;z<=5;z++) {
                    var at = new Vec3(Math.floor(origin.x)+x+.5,origin.y,Math.floor(origin.z)+z+.5);
                    double distance = at.distanceToSqr(origin);
                    if (distance>=4 && distance<=36) candidates.add(at);
                }
                candidates.subList(8,candidates.size()).sort(java.util.Comparator.comparingDouble(at -> at.distanceToSqr(origin)));
                for (var candidate : candidates) {
                    bystander.setPos(candidate);
                    if (insideArena(bystander.getBoundingBox()) && main.hunter().distanceToSqr(bystander) <= 49
                            && PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), bystander, bystander.getBoundingBox())
                            && PowerCombat.hasLoadedLineOfSight(main.hunter(), bystander)) {
                        placed = true;
                        break;
                    }
                }
                helper.assertTrue(placed && bystanderInitialHealth == bystander.getMaxHealth()
                                && !NativeHunterAccess.isValidTarget(main.hunter(), bystander),
                        "The healthy neutral sheep starts in a clear visible cell inside the paid winter radius and reserved arena" + bystanderDiagnostic());
                helper.assertTrue(helper.getLevel().addFreshEntity(bystander), "The passive bystander enters the real domain area");
                traceBystander("spawned neutral control");
            }
        }

        void rejectedSovereign(NativeSocietyCombatGameTests.Fixture fixture) {
            var saved = NativePowerStorage.state(fixture.hunter()).orElseThrow();
            int fatigue = fixture.profile().combatFatigue;
            int effects = PowerRuntime.activeCount(fixture.hunter());
            helper.assertTrue(!PowerEngine.castNpc(fixture.hunter(), ability(sovereign))
                            && !PowerEngine.execute(fixture.hunter(), ability(sovereign))
                            && !PowerEngine.castNpc(fixture.hunter(), ability(manifestation))
                            && saved.equals(NativePowerStorage.state(fixture.hunter()).orElseThrow())
                            && fatigue == fixture.profile().combatFatigue && effects == PowerRuntime.activeCount(fixture.hunter()),
                    "An ordinary candidate cannot bypass exact sovereign ownership through native or direct execution");
        }

        void exhaustIronReserve() {
            var actor = main.hunter();
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            actor.setHealth(1024);
            reflectedHealth = main.target().getHealth();
            var incoming = hostileHit(80);
            helper.assertTrue(incoming != null && !incoming.isCanceled() && incoming.getAmount() > 0,
                    "A real hostile native attack reaches the paid Iron defense: "
                            + (incoming == null ? "no event" : "canceled=" + incoming.isCanceled() + ", amount=" + incoming.getAmount()));
            helper.assertTrue(actor.getHealth() < 1024 && main.target().getHealth() < reflectedHealth,
                    "Finite mitigation leaves incoming damage and creates an actual permitted close-range counterhit");
        }

        void manifest() {
            int fatigue = main.profile().combatFatigue;
            reacquireTarget(main);
            helper.assertTrue(PowerEngine.castNpc(main.hunter(), ability(manifestation)) && main.profile().combatFatigue > fatigue,
                    "Manifestation is separately paid through the existing native resource owner");
            var key = ResourceLocation.fromNamespaceAndPath("huntersgates", manifestation);
            helper.assertTrue(main.hunter().getAttribute(Attributes.ARMOR).getModifier(key) != null
                            && main.hunter().getAttribute(Attributes.ATTACK_DAMAGE).getModifier(key) != null,
                    "The live manifested form owns real native armor and attack attribute modifiers");
            if (!frost()) {
                float before = main.target().getHealth();
                hostileHit(10);
                helper.assertTrue(main.target().getHealth() == before,
                        "Spending the finite reserve cannot manufacture a new counterhit from a later incoming attack");
            }
        }

        void changeModes() {
            long awakening = main.profile().awakeningPower;
            long ceiling = main.profile().powerCeiling;
            var numeric = carrier(main).hg$getGrowth().boundedProgress().monarch();
            policy(MonarchRules.Mode.PLAYER_EXCLUSIVE, PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.MASTER);
            for (int i = 0; i < 6; i++) train(main);
            helper.assertTrue(NativeSocietyMonarchAccess.identity(main.hunter()).filter(monarch::equals).isPresent()
                            && carrier(main).hg$getGrowth().boundedProgress().monarch().equals(numeric),
                    "Player-exclusive acquisition preserves existing ownership but checkpoints future NPC Monarch activity without awards");
            policy(MonarchRules.Mode.LEGACY, PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.MASTER);
            for (int i = 0; i < 6; i++) train(main);
            HunterProgressionRules.recalculatePower(main.profile());
            helper.assertTrue(NativeSocietyMonarchAccess.identity(main.hunter()).filter(monarch::equals).isPresent()
                            && main.profile().awakeningPower == awakening && main.profile().powerCeiling == ceiling
                            && carrier(main).hg$getGrowth().boundedProgress().monarch().equals(numeric)
                            && PowerRuntime.activeTechniques(main.hunter(), PowerCatalog.Operator.TRANSFORMATION).contains(manifestation),
                    "Pausing future progression retains earned identity, projected power and the existing paid form");
            restoreUnchangedProfile(numeric, awakening, ceiling);
            policy(MonarchRules.Mode.LIVING_WORLD, PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.MASTER);
            NativeSocietyGrowthBridge.onNativeAward(main.profile(), 1);
            helper.assertTrue(carrier(main).hg$getGrowth().boundedProgress().monarch().equals(numeric),
                    "Re-enabling the world cannot replay activity from either paused NPC progression mode");
            train(main);
            var next = carrier(main).hg$getGrowth().boundedProgress().monarch();
            helper.assertTrue(next.level() == identityLevel && next.progress() == 4,
                    "Only one new post-resume native training outcome advances the saved independent Monarch progress");
        }

        void restoreUnchangedProfile(com.huntersandgates.society.NpcMonarchProgress numeric, long awakening, long ceiling) {
            var originalProfile = main.profile();
            var loaded = SocietyHunterProfile.load(originalProfile.save());
            helper.assertTrue(NativeSocietyMonarchAccess.identity(server, loaded).isEmpty()
                            && loaded.awakeningPower < awakening,
                    "An unpublished decoded profile cannot authenticate itself or recursively reopen its native owner");
            try {
                main.data().putHunterProfile(loaded);
                NativeSocietyGrowthBridge.start(server);
                int pages = (main.data().allHunterProfiles().size() + 31) / 32 + 1;
                for (int page = 0; page < pages; page++) NativeSocietyGrowthBridge.tick(server);
                helper.assertTrue(loaded.awakeningPower == awakening && loaded.powerCeiling == ceiling
                                && ((NativeGrowthCarrier) (Object) loaded).hg$getGrowth().boundedProgress().monarch().equals(numeric)
                                && loaded.trainingSessions == originalProfile.trainingSessions && loaded.raids == originalProfile.raids,
                        "Bounded reconciliation restores earned projection after real profile reload while progression is paused and counters are unchanged");
            } finally {
                main.data().putHunterProfile(originalProfile);
            }
        }

        void finish() {
            if (frost()) {
                helper.assertTrue(sovereignDamage.size() >= 3
                                && sovereignDamage.get(2) > sovereignDamage.get(0) * 2
                                && main.target().hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "The actual winter pulses build exposure into a stronger third hit and apply owned slowing: " + sovereignDamage);
                helper.assertTrue(neutralWinterPulses > 0,
                        "At least one actual winter damage pulse occurs while the visible neutral sheep is inside its radius" + bystanderDiagnostic());
                helper.assertTrue(bystanderHits == 0 && bystander.isAlive() && !bystander.isRemoved()
                                && bystander.getHealth() == bystanderInitialHealth && bystander.getHealth() == bystander.getMaxHealth(),
                        "Native hostility preserves the passive bystander's original full health without any hidden damage event" + bystanderDiagnostic());
                helper.assertTrue(!bystanderSlowed && !bystander.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "No winter slowing is applied to the real protected passive bystander" + bystanderDiagnostic());
            }
            int fatigue = main.profile().combatFatigue;
            PowerCombat.clear(main.hunter());
            PowerRuntime.clear(main.hunter());
            var key = ResourceLocation.fromNamespaceAndPath("huntersgates", manifestation);
            helper.assertTrue(PowerRuntime.activeCount(main.hunter()) == 0
                            && main.hunter().getAttribute(Attributes.ARMOR).getModifier(key) == null
                            && main.hunter().getAttribute(Attributes.ATTACK_DAMAGE).getModifier(key) == null
                            && main.profile().combatFatigue == fatigue
                            && NativeSocietyMonarchAccess.identity(main.hunter()).filter(monarch::equals).isPresent(),
                    "Session cleanup retires temporary native modifiers without refunding payment or erasing earned ownership");
            if (frost()) helper.assertTrue(!main.target().hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "Winter cleanup removes its own remaining target slowing");
            UUID mainId = main.profile().hunterId;
            UUID rivalId = rival.profile().hunterId;
            String claim = claim();
            close();
            helper.assertTrue(!MonarchNativeAccess.holdsClaim(server, mainId, claim)
                            && !MonarchNativeAccess.holdsClaim(server, rivalId, claim)
                            && PowerPolicyServer.policy(server).equals(original),
                    "Fixture cleanup releases only its native claims and restores the prior world policy");
            helper.succeed();
        }

        void policy(MonarchRules.Mode mode, PowerPolicy.MasteryMode mastery, PowerMastery cap) {
            var before = PowerPolicyServer.policy(server);
            var families = new LinkedHashMap<>(before.families());
            var existing = families.get(family);
            families.put(family, new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, existing.rarity(),
                    existing.playerWeight(), existing.npcWeight(), true, false, new PowerPolicy.MasteryRule(mastery, cap)));
            var next=com.huntersandgates.test.monarch.NativeSocietyMonarchQualificationFixture.restrictOtherAdvancements(
                    new PowerPolicy(families,before.playerPools(),before.npcPools(),before.npcMastery(),before.playerStart(),
                            new MonarchRules(mode,false,1_000_000)),monarch);
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), next);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(next), "The isolated test world policy commits through its existing owner");
        }

        String claim() { return MonarchNativeAccess.claimKey(MonarchRoster.byId(monarch).orElseThrow()).orElseThrow(); }
        LivingIncomingDamageEvent hostileHit(float amount) {
            LivingIncomingDamageEvent[] observed = {null};
            Consumer<LivingIncomingDamageEvent> seedReaction = event -> {
                if (event.getEntity() != main.hunter() || event.getSource().getEntity() != main.target()) return;
                observed[0] = event;
                // The same native miss roll used by NativeSocietyKineticGameTests keeps
                // an unrelated random Fighter dodge from replacing the defense under test.
                // The original reaction still executes; no event or guard is bypassed.
                main.hunter().level().random.setSeed(2048L);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, seedReaction);
            try {
                main.hunter().invulnerableTime = 0;
                main.hunter().hurt(main.hunter().damageSources().mobAttack(main.target()), amount);
                return observed[0];
            } finally {
                NeoForge.EVENT_BUS.unregister(seedReaction);
            }
        }
        void reacquireTarget(NativeSocietyCombatGameTests.Fixture fixture) {
            helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.validTarget(fixture.hunter(), fixture.target()),
                    "The encounter target remains genuinely eligible before the next scripted native cast: " + diagnostic(fixture, sovereign));
            fixture.hunter().setTarget(fixture.target());
        }
        String diagnostic(NativeSocietyCombatGameTests.Fixture fixture, String abilityId) {
            var hunter = fixture.hunter();
            return "time=" + server.overworld().getGameTime() + " actor=" + hunter.position()
                    + " target=" + fixture.target().position() + " hp=" + fixture.target().getHealth()
                    + " removed=" + hunter.isRemoved() + " currentTarget=" + hunter.getTarget()
                    + " admitted=" + PowerCombat.canUseAbility(hunter, abilityId)
                    + " targetValid=" + com.huntersandgates.society.NativeSocietyPowerBridge.validTarget(hunter, fixture.target())
                    + " active=" + PowerRuntime.activeTechniques(hunter, PowerCatalog.Operator.DOMAIN, PowerCatalog.Operator.BUFF)
                    + " fatigue=" + fixture.profile().combatFatigue + " ready=" + NativePowerStorage.state(hunter).orElseThrow().ready(abilityId, server.overworld().getGameTime());
        }
        PowerCatalog.Ability ability(String id) { return PowerCatalog.get().abilities().get(id); }
        NativeGrowthCarrier carrier(NativeSocietyCombatGameTests.Fixture fixture) { return (NativeGrowthCarrier) (Object) fixture.profile(); }
        void later(int ticks, Runnable work) { helper.runAfterDelay(ticks, () -> { if (!closed) guard(work); }); }
        void guard(Runnable work) { try { work.run(); } catch (RuntimeException | Error failure) {
            if (!bystanderTrace.isEmpty()) com.mojang.logging.LogUtils.getLogger().error("HG_FROST_BYSTANDER_TRACE {}", bystanderTrace);
            close(); throw failure;
        } }

        @Override public void close() {
            if (closed) return;
            closed = true;
            if (listening) {
                NeoForge.EVENT_BUS.unregister(outcomes);
                NeoForge.EVENT_BUS.unregister(bystanderEffects);
            }
            if (bystander != null) bystander.discard();
            try {
                for (var fixture : fixtures) {
                    VesselClaimSavedData.get(server.overworld()).release(fixture.profile().hunterId);
                    fixture.hunter().setDeltaMovement(Vec3.ZERO);
                    fixture.close();
                }
            } finally {
                try {
                    for (var entry : casterCellOriginal.entrySet())
                        helper.getLevel().setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
                    casterCellOriginal.clear();
                } finally {
                    try { for (var chunk : forcedChunks) helper.getLevel().setChunkForced(chunk.x, chunk.z, false); }
                    finally { PowerPolicyServer.update(server, PowerPolicyServer.revision(server), original); }
                }
            }
        }
    }
}
