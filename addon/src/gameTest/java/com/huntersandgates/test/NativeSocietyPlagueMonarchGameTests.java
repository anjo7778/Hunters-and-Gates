package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchResearch;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native poison, actual source-attributed damage and physical counterplay; no carrier-map access. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPlagueMonarchGameTests {
    @GameTest(template = "empty", batch = "huntersgates_monarch_plague_chain", timeoutTicks = 220)
    public static void paidPlagueNeedsAnEligibleSeedAndSpreadsThroughLaterGenerations(GameTestHelper helper) {
        new Plague(helper, Counter.NONE).start();
    }
    @GameTest(template = "empty", batch = "huntersgates_monarch_plague_cleanse", timeoutTicks = 220)
    public static void nativeCleanseBreaksPlagueBeforeItsNextPulse(GameTestHelper helper) {
        new Plague(helper, Counter.CLEANSE).start();
    }
    @GameTest(template = "empty", batch = "huntersgates_monarch_plague_heat_exit", timeoutTicks = 220)
    public static void briefHeatAndExitBreakBothCarriersBeforeTheirNextPulse(GameTestHelper helper) {
        new Plague(helper, Counter.HEAT_AND_EXIT).start();
    }
    private enum Counter { NONE, CLEANSE, HEAT_AND_EXIT }

    private static final class Plague implements AutoCloseable {
        final GameTestHelper helper;
        final Counter counter;
        final PowerPolicy original;
        final List<LivingEntity> entities = new ArrayList<>();
        final Set<ChunkPos> forced = new HashSet<>();
        final Map<UUID, List<Long>> damage = new HashMap<>();
        final Consumer<LivingDamageEvent.Post> observer = this::hit;
        ManagedFamilyFixture fixture;
        LivingEntity first, second, third, ally;
        Vec3 secondInside;
        long deadline;
        boolean listening, seedObserved, counterStarted, closed;
        Plague(GameTestHelper helper, Counter counter) { this.helper = helper; this.counter = counter; original = PowerPolicyServer.policy(helper.getLevel().getServer()); }

        void start() {
            guard(() -> {
                var families = new LinkedHashMap<>(original.families());
                var family = families.get("poison");
                families.put("poison", new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, family.rarity(), family.playerWeight(), family.npcWeight(),
                        true, false, new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
                var policy = new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(), original.playerStart(),
                        new MonarchRules(MonarchRules.Mode.LEGACY, false, 0));
                update(policy);
                fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("poison").orElseThrow());
                var ability = PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_DOMAIN);
                helper.assertTrue(fixture.prepareForAbility(ability), "The real saved Hunter qualifies its genuine Plague identity and native claim");
                if (counter == Counter.NONE) {
                    update(PowerPolicyServer.policy(helper.getLevel().getServer())
                            .withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
                    helper.assertTrue(MonarchResearch.mayEarn(fixture.hunter, "plague"),
                            "The genuine native Plague identity can earn research through the active original world owner");
                }
                fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                fixture.hunter.setDeltaMovement(Vec3.ZERO);
                if (counter == Counter.NONE) {
                    int fatigue = fixture.fatigue();
                    helper.assertTrue(!PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() == fatigue
                                    && PowerRuntime.activeCount(fixture.hunter) == 0,
                            "An undead-only native encounter offers no eligible infection seed and cannot charge for an inert Plague field");
                    var foreign = spawn(EntityType.PILLAGER, fixture.hunter.position().add(0, 0, 2));
                    foreign.addEffect(new MobEffectInstance(MobEffects.POISON, 200), fixture.target);
                    fixture.hunter.setTarget(foreign);
                    helper.assertTrue(!PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() == fatigue && foreign.hasEffect(MobEffects.POISON),
                            "Another source's real poison cannot substitute for the paid sovereign field's own initial infection");
                    foreign.discard();
                }
                first = spawn(EntityType.PILLAGER, fixture.hunter.position().add(0, 0, 2));
                second = spawn(EntityType.PILLAGER, fixture.hunter.position().add(2.5, 0, 2));
                third = spawn(EntityType.PILLAGER, fixture.hunter.position().add(5, 0, 2));
                ally = spawn(EntityType.SHEEP, fixture.hunter.position().add(1, 0, 2));
                secondInside = second.position();
                if (counter == Counter.HEAT_AND_EXIT) third.addEffect(new MobEffectInstance(MobEffects.POISON, 200), fixture.target);
                var outside = fixture.hunter.position().add(0, 0, 12);
                force(outside);
                fixture.hunter.setTarget(first);
                NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, observer);
                listening = true;
                int fatigue = fixture.fatigue();
                helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > fatigue && fixture.cooldown(ability.id()),
                        "One real paid native Plague field begins around three eligible hostile chain positions");
                deadline = helper.getLevel().getGameTime() + 175;
                later(1, this::observe);
            });
        }

        <T extends LivingEntity> T spawn(EntityType<T> type, Vec3 at) {
            T entity = type.create(helper.getLevel());
            helper.assertTrue(entity != null, "A genuine native encounter entity can be created");
            entity.setPos(at);
            entity.setNoGravity(true);
            if (entity instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);
            entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            entity.getAttribute(Attributes.ARMOR).setBaseValue(0);
            entity.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            entity.setHealth(1024);
            force(at);
            helper.assertTrue(helper.getLevel().addFreshEntity(entity), "The actual encounter entity enters the loaded native level");
            entities.add(entity);
            return entity;
        }
        void force(Vec3 at) {
            var chunk = new ChunkPos(BlockPos.containing(at));
            if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) { helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
        }
        void hit(LivingDamageEvent.Post event) {
            if (closed || fixture == null || event.getSource().getEntity() != fixture.hunter || event.getNewDamage() <= 0) return;
            damage.computeIfAbsent(event.getEntity().getUUID(), ignored -> new ArrayList<>()).add(helper.getLevel().getGameTime());
        }
        int receipts(LivingEntity target) { return damage.getOrDefault(target.getUUID(), List.of()).size(); }
        long firstReceipt(LivingEntity target) { return damage.get(target.getUUID()).getFirst(); }

        void observe() {
            if (helper.getLevel().getGameTime() >= deadline) helper.fail("Paid Plague did not produce the expected bounded observed generations: " + counter);
            if (!seedObserved && receipts(first) > 0 && first.hasEffect(MobEffects.POISON)) {
                seedObserved = true;
                helper.assertTrue(receipts(second) == 0 && receipts(third) == 0,
                        "The first paid pulse creates only one real source infection, not an instant whole-area colony");
                if (counter == Counter.NONE) {
                    var progress = PowerProgression.get(fixture.hunter).orElseThrow().families().get("poison");
                    var evidence = progress.evidence().get(MonarchResearch.PLAGUE_SYMBIOSIS);
                    helper.assertTrue(evidence != null && evidence.outcomes() == 1
                                    && !progress.completed().contains(MonarchResearch.PLAGUE_SYMBIOSIS),
                            "The actual paid infection starts durable Symbiosis evidence without granting an unearned specialization");
                }
                if (counter == Counter.CLEANSE) cleanseAfterSeed();
            }
            if (counter == Counter.NONE && receipts(third) > 0 && third.hasEffect(MobEffects.POISON)) {
                helper.assertTrue(receipts(second) > 0 && firstReceipt(second) - firstReceipt(first) >= 20
                                && firstReceipt(third) - firstReceipt(second) >= 20,
                        "Actual second and third infections occur on later pulses through the three-block hostile chain");
                finish();
                return;
            }
            if (counter == Counter.HEAT_AND_EXIT && !counterStarted && receipts(second) > 0 && second.hasEffect(MobEffects.POISON)) heatAndExitAfterSecond();
            later(1, this::observe);
        }

        void cleanseAfterSeed() {
            counterStarted = true;
            later(5, () -> {
                helper.assertTrue(receipts(second) == 0 && PowerTargets.cleanse(first) && !first.hasEffect(MobEffects.POISON),
                        "A real native cleanse removes the first carrier between observed field pulses");
            });
            later(45, () -> {
                helper.assertTrue(receipts(second) == 0 && receipts(third) == 0 && !second.hasEffect(MobEffects.POISON) && !third.hasEffect(MobEffects.POISON),
                        "The cleansed carrier cannot seed either later generation while the original paid source is still live");
                finish();
            });
        }

        void heatAndExitAfterSecond() {
            counterStarted = true;
            helper.assertTrue(receipts(third) == 0 && third.hasEffect(MobEffects.POISON),
                    "A foreign poison contribution remains outside the sovereign's observed damage lineage");
            later(5, () -> {
                helper.assertTrue(PowerTargets.cleanse(third), "The third hostile's foreign poison is actually cleansed before the transmission challenge");
                var midpoint = fixture.hunter.position().add(1.25, 0, 2);
                third.teleportTo(midpoint.x, midpoint.y, midpoint.z);
                first.setRemainingFireTicks(6);
                var outside = fixture.hunter.position().add(0, 0, 12);
                second.teleportTo(outside.x, outside.y, outside.z);
            });
            later(8, () -> {
                helper.assertTrue(first.isOnFire() && second.distanceToSqr(fixture.hunter) > 49 && receipts(third) == 0,
                        "One carrier actually burns and the other spends real server ticks outside seven blocks, strictly between pulses");
                first.clearFire();
                second.teleportTo(secondInside.x, secondInside.y, secondInside.z);
            });
            later(45, () -> {
                helper.assertTrue(receipts(third) == 0 && !third.hasEffect(MobEffects.POISON)
                                && first.distanceToSqr(third) < 9 && second.distanceToSqr(third) < 9,
                        "Neither briefly heated nor briefly departed carrier can infect the now-clean hostile within reach of both");
                finish();
            });
        }

        void finish() {
            helper.assertTrue(ally.getHealth() == 1024 && !ally.hasEffect(MobEffects.POISON) && receipts(ally) == 0,
                    "Native protected-target rules keep a real passive bystander unharmed inside the colony");
            helper.assertTrue(fixture.cooldown(MonarchTechniques.PLAGUE_DOMAIN)
                            && PowerRuntime.activeTechniques(fixture.hunter, PowerCatalog.Operator.DOMAIN).contains(MonarchTechniques.PLAGUE_DOMAIN),
                    "All generations and counterplay use the same original paid source without cooldown resets or recasts");
            if (counter == Counter.NONE) {
                var profile = (SocietyHunterProfile) fixture.profile;
                var loaded = SocietyHunterProfile.load(profile.save());
                helper.assertTrue(((NativeGrowthCarrier) (Object) loaded).hg$getPowers().portfolio()
                                .equals(((NativeGrowthCarrier) fixture.profile).hg$getPowers().portfolio()),
                        "The native profile serializer retains the real infection's saved research evidence");
            }
            close();
            helper.succeed();
        }
        void later(int ticks, Runnable work) { helper.runAfterDelay(ticks, () -> { if (!closed) guard(work); }); }
        void guard(Runnable work) { try { work.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        void update(PowerPolicy policy) {
            var server = helper.getLevel().getServer();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), policy);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(policy), "Disposable Plague policy commits through the existing world owner");
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            if (listening) NeoForge.EVENT_BUS.unregister(observer);
            try { if (fixture != null) fixture.close(); entities.forEach(LivingEntity::discard); }
            finally { for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false); update(original); }
        }
    }
}
