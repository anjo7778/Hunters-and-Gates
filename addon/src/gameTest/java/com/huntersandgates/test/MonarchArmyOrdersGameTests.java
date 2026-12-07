package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchArmyOrderState;
import com.huntersandgates.monarch.MonarchArmyOrders;
import com.huntersandgates.monarch.MonarchFormationRules;
import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.monarch.MonarchRetainers;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Native selection and actual paid deployments after explicitly supplied mastery/lineage prerequisites. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchArmyOrdersGameTests {
    @GameTest(template = "formation_arena", batch = "monarch_dragon_orders", timeoutTicks = 480)
    public static void earnedDragonOrdersChooseActualReservesOnTheNextPaidCast(GameTestHelper helper) {
        deployment(helper, "destruction", MonarchTechniques.DESTRUCTION_MANIFESTATION);
    }

    @GameTest(template = "formation_arena", batch = "monarch_beast_orders", timeoutTicks = 480)
    public static void earnedBeastOrdersChooseActualReservesOnTheNextPaidCast(GameTestHelper helper) {
        deployment(helper, "adaptation", MonarchTechniques.EVOLUTION_PACK);
    }

    private static void deployment(GameTestHelper helper, String family, String ability) {
        var scene = new Scene(helper, family, ability);
        scene.guard(() -> {
            scene.setup();
            var player = scene.fixture.player;
            double mana = HunterMana.current(player);
            helper.assertTrue(MonarchArmyOrders.select(player, MonarchArmyOrderState.Formation.GUARD).isPresent()
                            && !player.hasData(PowerProfiles.MONARCH_ARMY_ORDERS)
                            && HunterMana.current(player) == mana && PowerRuntime.liveOwnedSummons(player).isEmpty(),
                    "Master and a genuine native Monarch identity cannot manufacture an unearned command or deployment");
            scene.supplyCommand();
            helper.assertTrue(MonarchArmyOrders.select(player, MonarchArmyOrderState.Formation.GUARD).isEmpty(),
                    "The explicitly supplied earned Command certificate permits a formation preference");
            var saved = player.getData(PowerProfiles.MONARCH_ARMY_ORDERS).copy();
            player.setData(PowerProfiles.MONARCH_ARMY_ORDERS, MonarchArmyOrderState.decode(saved).encode());
            player.setShiftKeyDown(false);
            helper.assertTrue(MonarchArmyOrders.defensive(player).orElseThrow() && HunterMana.current(player) == mana
                            && PowerRuntime.liveOwnedSummons(player).isEmpty(),
                    "Actual metadata serialization preserves guard without crouching, spending resources or creating a body");
            scene.paid();
            var deployed = List.copyOf(PowerRuntime.liveOwnedSummons(player));
            helper.assertTrue(deployed.size() == 3
                            && deployed.stream().filter(body -> MonarchRetainers.role(body) == MonarchFormationRules.Role.GUARD).count() == 1
                            && deployed.stream().noneMatch(body -> MonarchRetainers.role(body) == MonarchFormationRules.Role.ASSAULT),
                    "The real paid cast deploys one earned guard and two standard members within the original three-body cap");
            double after = HunterMana.current(player);
            int cooldown = AbilityCooldowns.remainingTicks(player, "huntersgates", ability);
            helper.assertTrue(MonarchArmyOrders.select(player, MonarchArmyOrderState.Formation.ASSAULT).isEmpty()
                            && PowerRuntime.liveOwnedSummons(player).equals(deployed)
                            && deployed.stream().filter(body -> MonarchRetainers.role(body) == MonarchFormationRules.Role.GUARD).count() == 1
                            && HunterMana.current(player) == after
                            && AbilityCooldowns.remainingTicks(player, "huntersgates", ability) == cooldown,
                    "New orders never replace existing paid bodies, refund mana or alter their cooldown");
            scene.later(220, () -> helper.assertTrue(PowerRuntime.liveOwnedSummons(player).isEmpty()
                            && AbilityCooldowns.isOnCooldown(player, "huntersgates", ability)
                            && MonarchArmyOrderState.decode(player.getData(PowerProfiles.MONARCH_ARMY_ORDERS)).formation()
                                == MonarchArmyOrderState.Formation.ASSAULT,
                    "The original bodies expire normally while the saved preference and original cooldown persist"));
            scene.later(420, () -> {
                helper.assertTrue(!AbilityCooldowns.isOnCooldown(player, "huntersgates", ability),
                        "A later deployment waits for the original native cooldown, without resetting it");
                player.setShiftKeyDown(true);
                scene.paid();
                var next = PowerRuntime.liveOwnedSummons(player);
                helper.assertTrue(next.size() == 3
                                && next.stream().filter(body -> MonarchRetainers.role(body) == MonarchFormationRules.Role.ASSAULT).count() == 1
                                && next.stream().noneMatch(body -> MonarchRetainers.role(body) == MonarchFormationRules.Role.GUARD),
                        "The next separately paid cast uses the saved assault order even when crouched");
                scene.finish();
            });
        });
    }

    @GameTest(template = "formation_arena", batch = "monarch_owned_order_refusal", timeoutTicks = 100)
    public static void foreignFutureAndExhaustedArmyOrdersRemainUnchanged(GameTestHelper helper) {
        var scene = new Scene(helper, "adaptation", MonarchTechniques.EVOLUTION_PACK);
        scene.guard(() -> {
            scene.setup(); scene.supplyCommand();
            var player = scene.fixture.player;
            var valid = MonarchArmyOrderState.initial(player.getUUID(), "evolution").encode();
            var future = valid.copy(); future.putInt("schema", 2);
            var foreign = valid.copy(); foreign.putUUID("owner", UUID.randomUUID());
            var wrongLineage = valid.copy(); wrongLineage.putString("monarch", "destruction");
            for (var invalid : List.of(future, foreign, wrongLineage)) {
                player.setData(PowerProfiles.MONARCH_ARMY_ORDERS, invalid.copy());
                double mana = HunterMana.current(player);
                int cooldown = AbilityCooldowns.remainingTicks(player, "huntersgates", scene.ability);
                var receipts = new ArrayList<NativeCastCommits.Receipt>();
                helper.assertTrue(MonarchArmyOrders.select(player, MonarchArmyOrderState.Formation.GUARD).isPresent()
                                && MonarchArmyOrders.defensive(player).isEmpty(),
                        "Unreadable or foreign orders refuse both edits and deployment plans");
                try (var observation = NativeCastCommits.observe(player, 1, receipts::add).orElseThrow()) {
                    HunterAbilityRegistry.cast(player, PowerAbilities.byId(scene.ability).name());
                }
                helper.assertTrue(invalid.equals(player.getData(PowerProfiles.MONARCH_ARMY_ORDERS))
                                && PowerRuntime.liveOwnedSummons(player).isEmpty() && receipts.isEmpty()
                                && HunterMana.current(player) == mana
                                && AbilityCooldowns.remainingTicks(player, "huntersgates", scene.ability) == cooldown,
                        "A refused native summon preserves the exact saved record, resources and native cooldown");
            }
            var exhausted = new MonarchArmyOrderState(player.getUUID(), "evolution",
                    MonarchArmyOrderState.Formation.GUARD, Long.MAX_VALUE).encode();
            player.setData(PowerProfiles.MONARCH_ARMY_ORDERS, exhausted.copy());
            helper.assertTrue(MonarchArmyOrders.select(player, MonarchArmyOrderState.Formation.ASSAULT).isPresent()
                            && exhausted.equals(player.getData(PowerProfiles.MONARCH_ARMY_ORDERS))
                            && MonarchArmyOrders.defensive(player).orElseThrow(),
                    "Revision exhaustion preserves the last valid usable order without wrapping or rewriting it");
            scene.finish();
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper;
        final String family, ability;
        TestHunters fixture;
        MonarchQualificationFixture.Scope qualification;
        PvpBatchFixture.Registration registration;
        boolean closed;
        Scene(GameTestHelper helper, String family, String ability) {
            this.helper = helper; this.family = family; this.ability = ability;
        }
        void setup() {
            registration = PvpBatchFixture.observe(helper, false, this::close);
            fixture = TestHunters.awakened(helper);
            var player = fixture.player;
            helper.getLevel().addNewPlayer(player);
            for (int tick = 0; tick < 61; tick++) player.tick();
            fixture.state().Intelligence = 100;
            PowerProfiles.assignForTest(player, PowerFamily.fromId(family).orElseThrow());
            var portfolio = PowerProgression.get(player).orElseThrow();
            var progress = portfolio.families().get(family);
            helper.assertTrue(PowerProgression.updatePlayer(player, portfolio.revision(),
                    portfolio.progress(family, progress.preserveLegacy(PowerMastery.MASTER, progress.legacyAbilities()))),
                    "The fixture explicitly supplies earned Master; this is not a natural progression playthrough");
            qualification = MonarchQualificationFixture.prepare(player, ability);
            PowerProfiles.ensureAwakening(player);
            for (int x = 1; x <= 14; x++) for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            var at = helper.absolutePos(new BlockPos(7, 2, 4));
            player.setPos(at.getX() + .5, at.getY(), at.getZ() + .5);
            fixture.state().Mana = HunterMana.maximum(player); fixture.state().MP = fixture.state().Mana;
        }
        void supplyCommand() {
            var portfolio = PowerProgression.get(fixture.player).orElseThrow();
            var progress = portfolio.families().get(family);
            var completed = new HashSet<>(progress.completed());
            completed.addAll(family.equals("destruction")
                    ? List.of(MonarchLineages.DRAGON_HEART, MonarchLineages.DRAGON_VANGUARD, MonarchLineages.DRAGON_LEGION, MonarchLineages.DRAGON_COMMAND)
                    : List.of(MonarchLineages.PREDATOR, MonarchLineages.CARAPACE, MonarchLineages.PACK, MonarchLineages.PACK_COMMAND));
            helper.assertTrue(PowerProgression.updatePlayer(fixture.player, portfolio.revision(), portfolio.progress(family,
                    new FamilyProgress(progress.earned(), completed, progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick()))),
                    "Synthetic completed lineage setup isolates real paid formation selection, not the earning journey");
        }
        void paid() {
            var player = fixture.player;
            double mana = HunterMana.current(player);
            var receipts = new ArrayList<NativeCastCommits.Receipt>();
            try (var observation = NativeCastCommits.observe(player, 1, receipts::add).orElseThrow()) {
                HunterAbilityRegistry.cast(player, PowerAbilities.byId(ability).name());
            }
            helper.assertTrue(receipts.size() == 1 && receipts.getFirst().abilityId().equals(ability)
                            && receipts.getFirst().paidAmount() > 0 && !receipts.getFirst().borrowed()
                            && HunterMana.current(player) < mana && AbilityCooldowns.isOnCooldown(player, "huntersgates", ability),
                    "Each deployment requires one actual unborrowed native mana payment and its original cooldown");
        }
        void later(int delay, Runnable action) { helper.runAfterDelay(delay, () -> { if (!closed) guard(action); }); }
        void guard(Runnable action) { try { action.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return;
            closed = true;
            try {
                PvpBatchFixture.cleanupAll(() -> { if (qualification != null) qualification.close(); },
                        () -> { if (fixture != null) { PowerCombat.clear(fixture.player); fixture.close(); } });
            } finally { if (registration != null) registration.close(); }
        }
    }
}
