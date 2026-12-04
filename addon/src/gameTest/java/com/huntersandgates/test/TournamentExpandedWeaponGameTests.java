package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.tournament.TournamentSuppression;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Normal admission of exact reviewed ordinary melee items after the completed
 * native mechanical probe. Every lease begins with the original weapon already
 * equipped and must preserve the native division caps and spent resources. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class TournamentExpandedWeaponGameTests {
    @GameTest(template = "empty", batch = "tournament_expanded_axe", timeoutTicks = 800)
    public static void expandedBattleaxesKeepNativeDivisionCapsAndResources(GameTestHelper helper) {
        run(helper, axes(), false);
    }
    @GameTest(template = "empty", batch = "tournament_expanded_polearm", timeoutTicks = 800)
    public static void expandedPolearmsKeepNativeDivisionCapsAndResources(GameTestHelper helper) {
        run(helper, polearms(), false);
    }
    @GameTest(template = "empty", batch = "tournament_expanded_katana", timeoutTicks = 800)
    public static void expandedKatanasKeepNativeDivisionCapsAndResources(GameTestHelper helper) {
        run(helper, katanas(), false);
    }
    @GameTest(template = "empty", batch = "tournament_expanded_blunt", timeoutTicks = 800)
    public static void expandedBluntWeaponsKeepNativeDivisionCapsAndResources(GameTestHelper helper) {
        run(helper, blunt(), false);
    }
    @GameTest(template = "empty", batch = "tournament_expanded_paid", timeoutTicks = 400)
    public static void paidExpandedMeleeReinforcementRetainsCapsAndExactCosts(GameTestHelper helper) {
        run(helper, List.of(axes().getFirst(), polearms().getFirst(), katanas().getFirst(), blunt().getFirst()), true);
    }

    @GameTest(template = "empty", batch = "tournament_expanded_denial", timeoutTicks = 80)
    public static void expandedMeleeRejectsUnreviewedEnhancementsAndSpecialFamilies(GameTestHelper helper) {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.player.giveExperienceLevels(500);
            for (var definition : all()) {
                ItemStack original = stack(definition);
                var malformed = original.copy();
                CustomData.update(DataComponents.CUSTOM_DATA, malformed,
                        tag -> tag.putInt(EquipmentReinforcement.LEVEL_KEY, 999));
                denied(helper, malformed, "Malformed reinforcement");
                var evolved = original.copy();
                CustomData.update(DataComponents.CUSTOM_DATA, evolved, tag -> {
                    tag.putInt(EquipmentReinforcement.LEVEL_KEY, 3);
                    tag.putInt(EquipmentReinforcement.EVOLUTION_KEY, 1);
                });
                helper.assertTrue(EquipmentReinforcement.evolution(evolved) == 1, "This is valid evolved gear, not a corrupt-state substitute");
                denied(helper, evolved, "Valid evolution remains outside ordinary melee review");
                var unknownRune = original.copy();
                CustomData.update(DataComponents.CUSTOM_DATA, unknownRune,
                        tag -> tag.putString(EquipmentRunestones.SOCKET_KEY, "unknown"));
                denied(helper, unknownRune, "Unknown saved socket");
                for (double amount : new double[]{9000, Double.NaN}) {
                    var forged = original.copy();
                    forged.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder().add(Attributes.ATTACK_DAMAGE,
                            new AttributeModifier(ResourceLocation.parse("huntersgates_test:forged_expanded_damage"), amount,
                                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
                    denied(helper, forged, "Excessive or nonfinite native component modifier");
                }
                for (var attribute : List.of(Attributes.ENTITY_INTERACTION_RANGE, Attributes.ATTACK_KNOCKBACK)) {
                    var forged = original.copy();
                    forged.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder().add(attribute,
                            new AttributeModifier(ResourceLocation.parse("huntersgates_test:forged_expanded_control"), 3,
                                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
                    denied(helper, forged, "Unreviewed reach or knockback amplification");
                }
                var enchantment = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SHARPNESS);
                var enchanted = original.copy();
                enchanted.enchant(enchantment, 6);
                denied(helper, enchanted, "Enhancement above native enchantment maximum");
                if (definition.grade == Rank.D) {
                    var ordinary = original.copy(); ordinary.enchant(enchantment, 1);
                    helper.assertTrue(TournamentSuppression.itemIssue(ordinary, EquipmentSlot.MAINHAND, Rank.D).isEmpty(),
                            "A native in-division enchantment remains usable on the reviewed ordinary item");
                    ordinary.enchant(enchantment, 2);
                    helper.assertTrue(!TournamentSuppression.itemIssue(ordinary, EquipmentSlot.MAINHAND, Rank.D).isEmpty(),
                            "The D division still rejects an otherwise native enchantment above its level ceiling");
                }
            }
            for (var definition : List.of(axes().getFirst(), polearms().getFirst(), katanas().getFirst(), blunt().getFirst())) {
                var original = stack(definition);
                var menu = EquipmentReinforcementGameTests.menu(helper, fixture.player, original,
                        new ItemStack(EquipmentRunestones.Rune.PRECISION.item()));
                int xp = fixture.player.experienceLevel, cost = menu.getCost();
                helper.assertTrue(!menu.getSlot(2).getItem().isEmpty() && cost == EquipmentRunestones.BASE_XP,
                        "A real compatible runestone produces its native paid preview");
                menu.clicked(2, 0, ClickType.PICKUP, fixture.player);
                var socketed = menu.getCarried().copy();
                menu.setCarried(ItemStack.EMPTY);
                helper.assertTrue(EquipmentRunestones.socket(socketed).valid()
                                && EquipmentRunestones.socket(socketed).rune() == EquipmentRunestones.Rune.PRECISION
                                && menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().isEmpty()
                                && fixture.player.experienceLevel == xp - cost && socketed.getDamageValue() == original.getDamageValue(),
                        "Actual anvil pickup spends one rune and native experience without repairing the original");
                denied(helper, socketed, "Legitimately paid sockets remain unreviewed for tournaments");
            }
            for (var profile : GearProfiles.all()) {
                var actual = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(profile.id())));
                if (!profile.reinforceable() || ExceptionalGearContent.isExceptional(actual) || RangedWeaponContent.isRangedWeapon(actual))
                    denied(helper, actual, "Active artifacts, exceptional relics and unsupported ranged mechanics remain restricted");
            }
        }
        helper.succeed();
    }

    private static void run(GameTestHelper helper, List<Weapon> definitions, boolean reinforce) {
        var probe = new Probe(helper, definitions, reinforce);
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { probe.close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { probe.close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { probe.close(); }
        });
        helper.onEachTick(probe::tick);
    }

    private static final class Probe implements AutoCloseable {
        final GameTestHelper helper;
        final List<Weapon> definitions;
        final boolean reinforce;
        final TestHunters fixture;
        final Connection connection;
        final Consumer<PlayerTickEvent.Post> playerTick;
        final Consumer<LivingDamageEvent.Post> damage;
        int playerTicks, selectedAt, index;
        boolean closed;
        Husk target;
        Weapon current;
        ItemStack original;
        float observedDamage;
        boolean originalPlayerAttack;

        Probe(GameTestHelper helper, List<Weapon> definitions, boolean reinforce) {
            this.helper = helper; this.definitions = definitions; this.reinforce = reinforce;
            fixture = TestHunters.unawakened(helper);
            var actor = fixture.player;
            actor.setNoGravity(true);
            helper.getLevel().addNewPlayer(actor);
            connection = actor.connection.getConnection();
            connection.setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(actor.server.registryAccess(), actor.connection.getConnectionType())), actor.connection);
            actor.server.getConnection().getConnections().add(connection);
            playerTick = event -> { if (event.getEntity() == actor) playerTicks++; };
            damage = event -> {
                if (event.getEntity() != target || event.getSource().getEntity() != actor || event.getNewDamage() <= 0) return;
                observedDamage += event.getNewDamage();
                originalPlayerAttack |= StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals("net.minecraft.world.entity.player.Player") && frame.getMethodName().equals("attack")));
            };
            NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, playerTick);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, damage);
            actor.giveExperienceLevels(500);
            select();
        }

        void select() {
            current = definitions.get(index);
            original = stack(current);
            if (reinforce) original = reinforce(helper, fixture, original);
            var actor = fixture.player;
            actor.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
            actor.setItemSlot(EquipmentSlot.MAINHAND, original.copy());
            target = EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(target != null, "Native hostile target exists");
            target.setPos(actor.position().add(0, 0, 2)); target.setNoAi(true); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); target.setHealth(1000);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            helper.assertTrue(helper.getLevel().addFreshEntity(target), "Native hostile joins the actual ticking level");
            observedDamage = 0; originalPlayerAttack = false; selectedAt = playerTicks;
        }

        void tick() {
            if (closed) return;
            try {
                var actor = fixture.player;
                helper.assertTrue(playerTicks - selectedAt < 90, "The original equipment and attack cooldown settle under regular player ticks");
                if (playerTicks - selectedAt < 2 || actor.getAttackStrengthScale(.5F) < .999F) return;
                var held = actor.getMainHandItem();
                helper.assertTrue(ItemStack.matches(original, held), "The real player still holds the original worn component-bearing item");
                var nativeDamage = actor.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(Item.BASE_ATTACK_DAMAGE_ID);
                var nativeSpeed = actor.getAttribute(Attributes.ATTACK_SPEED).getModifier(Item.BASE_ATTACK_SPEED_ID);
                helper.assertTrue(nativeDamage != null && Math.abs(nativeDamage.amount() - (current.damage - 1)) < .0001
                                && nativeSpeed != null && Math.abs(nativeSpeed.amount() - (current.speed - 4)) < .0001,
                        "Regular native equipment ticks install the actual weapon's damage and attack-speed modifiers: " + current.id);
                if (current.reach > 0) helper.assertTrue(actor.getAttribute(Attributes.ENTITY_INTERACTION_RANGE)
                                .getModifier(PolearmContent.REACH_ID).amount() == current.reach,
                        "The actual polearm's native player reach modifier is installed");
                if (current.impact > 0) helper.assertTrue(actor.getAttribute(Attributes.ATTACK_KNOCKBACK)
                                .getModifier(BluntWeaponContent.IMPACT_ID).amount() == current.impact,
                        "The actual blunt item's native knockback modifier is installed");
                if (reinforce) helper.assertTrue(actor.getAttribute(Attributes.ATTACK_DAMAGE)
                                .getModifier(EquipmentReinforcement.modifierId(GearProfiles.find(held).orElseThrow())).amount()
                                == ReinforcementRules.weaponBonus(3),
                        "The paid reinforcement installs one real native modifier in addition to the original base item");
                var state = fixture.state();
                state.Level = 777; state.Strength = 20_000; state.Intelligence = 20_000; state.Vitality = 20_000;
                state.MP = 123;
                String nativeRank = NativeHunterAccess.rank(actor);
                var nativeClass = NativeHunterAccess.hunterClass(actor);
                boolean systemPlayer = state.Player;
                actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                actor.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1000);
                actor.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(10);
                actor.setHealth(7); actor.setAbsorptionAmount(1);
                int experience = actor.experienceLevel;
                UUID match = UUID.randomUUID();
                var lower = Rank.values()[current.grade.ordinal() - 1];
                helper.assertTrue(!TournamentSuppression.begin(actor, lower, UUID.randomUUID())
                                && !TournamentSuppression.limited(actor), "The real weapon cannot enter a division below its fixed equipment grade");
                helper.assertTrue(TournamentSuppression.begin(actor, current.grade, match),
                        "The exact existing division limiter must begin through its authoritative entry point");
                TournamentSuppression.maintain(actor);
                helper.assertTrue(actor.getAttributeValue(Attributes.ATTACK_DAMAGE) <= TournamentSuppression.limits(current.grade).damage() + .0001
                                && actor.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) <= 3 + current.grade.ordinal() * .1 + .0001
                                && actor.getHealth() == 7 && actor.getAbsorptionAmount() == 1 && state.MP == 123,
                        "Actual native item attributes obey division damage/reach caps without healing, absorption or mana refill");
                attack();
                helper.assertTrue(observedDamage <= TournamentSuppression.limits(current.grade).damage() + .001,
                        "Actual native Player.attack damage, including native item behavior, stays within the admitted division");
                helper.assertTrue(TournamentSuppression.begin(actor, current.grade, match), "Legitimate repeated admission remains idempotent");
                var spent = actor.getMainHandItem().copy();
                TournamentSuppression.maintain(actor);
                TournamentSuppression.end(actor);
                helper.assertTrue(actor.getHealth() == 7 && actor.getAbsorptionAmount() == 1 && state.MP == 123
                                && actor.experienceLevel == experience && state.Level == 777 && state.Strength == 20_000
                                && state.Intelligence == 20_000 && state.Vitality == 20_000
                                && state.Player == systemPlayer && NativeHunterAccess.rank(actor).equals(nativeRank)
                                && NativeHunterAccess.hunterClass(actor).equals(nativeClass)
                                && actor.getAttributeValue(Attributes.ATTACK_DAMAGE) > TournamentSuppression.limits(current.grade).damage()
                                && ItemStack.matches(spent, actor.getMainHandItem()),
                        "Ending suppression restores native maxima, retains spent resources and wear, and never rewrites permanent progression");
                var restored = ItemStack.parse(actor.registryAccess(), spent.save(actor.registryAccess())).orElseThrow();
                helper.assertTrue(ItemStack.matches(spent, restored), "Original item identity and native wear round-trip through real item serialization");
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_TOURNAMENT_MELEE item={} grade={} reinforcement={} admitted=true nativeDamage={} nativeWear={} playerTicks={}",
                        current.id, current.grade, reinforce, observedDamage,
                        spent.getDamageValue() - original.getDamageValue(), playerTicks - selectedAt);
                target.discard(); target = null;
                index++;
                if (index == definitions.size()) { close(); helper.succeed(); }
                else select();
            } catch (Throwable failure) {
                close();
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native expanded tournament equipment", failure);
            }
        }

        void attack() {
            var actor = fixture.player;
            helper.assertTrue(actor.distanceTo(target) < 2.5 && actor.getAttackStrengthScale(.5F) >= .999F,
                    "The real target is in native reach and the original player cooldown is charged");
            actor.attack(target);
            helper.assertTrue(originalPlayerAttack && observedDamage > 0 && target.getHealth() < 1000
                            && target.getLastHurtByMob() == actor
                            && actor.getMainHandItem().getDamageValue() == original.getDamageValue() + current.wear,
                    "Actual native Player.attack deals attributed health damage and spends the native SwordItem/AxeItem durability cost");
        }

        public void close() {
            if (closed) return; closed = true;
            NeoForge.EVENT_BUS.unregister(playerTick); NeoForge.EVENT_BUS.unregister(damage);
            TournamentSuppression.end(fixture.player);
            fixture.player.server.getConnection().getConnections().remove(connection);
            if (target != null) target.discard();
            helper.getLevel().removePlayerImmediately(fixture.player, Entity.RemovalReason.DISCARDED);
            fixture.close();
        }
    }

    private static ItemStack reinforce(GameTestHelper helper, TestHunters fixture, ItemStack original) {
        var current = original.copy();
        for (int stage = 1; stage <= 3; stage++) {
            var menu = EquipmentReinforcementGameTests.menu(helper, fixture.player, current,
                    new ItemStack(EquipmentContent.RESONANCE_CRYSTAL.get(), 4));
            int xp = fixture.player.experienceLevel, cost = menu.getCost();
            helper.assertTrue(EquipmentReinforcement.level(menu.getSlot(2).getItem()) == stage && cost == 6 * stage,
                    "The original native anvil prepares the next bounded reinforcement stage");
            menu.clicked(2, 0, ClickType.PICKUP, fixture.player);
            current = menu.getCarried().copy(); menu.setCarried(ItemStack.EMPTY);
            helper.assertTrue(!current.isEmpty() && EquipmentReinforcement.level(current) == stage
                            && menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().getCount() == 4 - stage
                            && fixture.player.experienceLevel == xp - cost && current.getDamageValue() == original.getDamageValue(),
                    "Actual paid reinforcement consumes exact native XP and finite crystals without repairing wear");
        }
        return current;
    }

    private static ItemStack stack(Weapon definition) {
        var result = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:" + definition.id)));
        if (result.isEmpty() || !(result.getItem() instanceof SwordItem || result.getItem() instanceof AxeItem)
                || !GearProfiles.find(result).filter(profile -> profile.weapon() && profile.reinforceable()
                && profile.grade().equals(definition.grade.name())).isPresent()) throw new AssertionError("Missing exact ordinary native weapon " + definition.id);
        result.setDamageValue(37);
        result.set(DataComponents.CUSTOM_NAME, Component.literal("Original " + definition.id));
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putString("serial", "native-tournament:" + definition.id));
        return result;
    }
    private static void denied(GameTestHelper helper, ItemStack stack, String reason) {
        helper.assertTrue(!TournamentSuppression.itemIssue(stack, EquipmentSlot.MAINHAND, Rank.GOD).isEmpty(), reason + ": " + stack);
    }
    private record Weapon(String id, Rank grade, int damage, float speed, double reach, double impact, int wear) {}
    private static List<Weapon> axes() { return ranks(BattleAxeContent.all().stream().map(d -> new Weapon(d.id(), Rank.valueOf(d.grade()), d.damage(), d.speed(), 0, 0, 2)).toList()); }
    private static List<Weapon> polearms() { return ranks(PolearmContent.all().stream().map(d -> new Weapon(d.id(), Rank.valueOf(d.grade()), d.damage(), d.speed(), PolearmContent.REACH_BONUS, 0, 1)).toList()); }
    private static List<Weapon> katanas() { return ranks(KatanaContent.all().stream().map(d -> new Weapon(d.id(), Rank.valueOf(d.grade()), d.damage(), d.speed(), 0, 0, 1)).toList()); }
    private static List<Weapon> blunt() { return ranks(BluntWeaponContent.all().stream().map(d -> new Weapon(d.id(), Rank.valueOf(d.grade()), d.damage(), d.speed(), 0, d.knockback(), 1)).toList()); }
    private static List<Weapon> ranks(List<Weapon> definitions) {
        if (definitions.size() != 9) throw new AssertionError("Explicitly review every new melee item before expanding tournament admission");
        for (int index = 0; index < definitions.size(); index++) if (definitions.get(index).grade != Rank.values()[index + 1])
            throw new AssertionError("The exact registered item must retain its D-through-X equipment grade");
        return definitions;
    }
    private static List<Weapon> all() { var result = new ArrayList<Weapon>(); result.addAll(axes()); result.addAll(polearms()); result.addAll(katanas()); result.addAll(blunt()); return result; }
    private TournamentExpandedWeaponGameTests() {}
}
