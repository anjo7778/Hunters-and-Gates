package com.huntersandgates.test;

import com.huntersandgates.equipment.BattleAxeContent;
import com.huntersandgates.equipment.BluntWeaponContent;
import com.huntersandgates.equipment.KatanaContent;
import com.huntersandgates.equipment.PolearmContent;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Admission evidence for the reviewed ordinary native melee loadouts.
 * Production ownership must automatically select the actual paid lot. The
 * server ticks the unchanged native combat manager; no test damage is dealt.
 * Native SLHS skills do not consume weapon durability, so these cases prove
 * preservation of pre-existing wear, not invented per-hit durability costs. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyExpandedWeaponGameTests {
    @GameTest(template = "empty", batch = "native_axe_fighter_d", timeoutTicks = 800)
    public static void nativeFighterUsesPaidWornBattleaxeWithoutReplacingItsCustody(GameTestHelper helper) {
        run(helper, "argentite_battleaxe", "Fighter");
    }

    @GameTest(template = "empty", batch = "native_axe_fighter_x", timeoutTicks = 800)
    public static void nativeFighterUsesPaidWornXGradeBattleaxeWithoutRankGrant(GameTestHelper helper) {
        run(helper, "primordium_worldsplitter", "Fighter");
    }

    @GameTest(template = "empty", batch = "native_axe_tanker_d", timeoutTicks = 800)
    public static void nativeTankerUsesPaidWornBattleaxeWithoutReplacingItsCustody(GameTestHelper helper) {
        run(helper, "argentite_battleaxe", "Tanker");
    }

    @GameTest(template = "empty", batch = "native_axe_tanker_x", timeoutTicks = 800)
    public static void nativeTankerUsesPaidWornXGradeBattleaxeWithoutRankGrant(GameTestHelper helper) {
        run(helper, "primordium_worldsplitter", "Tanker");
    }

    @GameTest(template = "empty", batch = "native_axe_roles", timeoutTicks = 80)
    public static void paidExpandedMeleeOwnershipPreservesUnsupportedNativeLoadouts(GameTestHelper helper) {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        try (var f = new NativeSocietyCommerceGameTests.Fixture(helper);
             var seller = TestHunters.unawakened(helper)) {
            for (String itemId : List.of("primordium_worldsplitter", "primordium_skyspike", "primordium_heavens_edge", "primordium_earthshaker")) {
              for (String kind : List.of("Mage", "Healer", "Ranger", "Assassin", "canonical", "offhand", "wrong_style", "unassigned")) {
                var profile = f.hunter("Restricted melee " + kind, 1000,
                        List.of("Mage", "Healer", "Ranger", "Assassin").contains(kind) ? kind : "Fighter");
                HunterEquipmentManager.ensureLoadout(profile);
                if (kind.equals("canonical")) profile.canonical = true;
                if (kind.equals("offhand")) profile.offWeaponId = "minecraft:iron_sword";
                if (kind.equals("wrong_style")) profile.weaponStyle = "UNARMED";
                if (kind.equals("unassigned")) profile.weaponLoadoutAssigned = false;
                String main = profile.mainWeaponId, off = profile.offWeaponId, style = profile.weaponStyle;
                int originalLevel = profile.level;
                String originalRank = profile.rank;
                var original = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:" + itemId)));
                original.setDamageValue(137);
                CustomData.update(DataComponents.CUSTOM_DATA, original, tag -> tag.putString("serial", "restricted:" + itemId + ":" + kind));
                var lot = f.sellToNpc(seller, profile, original);
                helper.assertTrue(!lot.equipped && lot.status == CommerceState.LotStatus.STORED
                                && ItemStack.matches(original, ItemStack.parseOptional(f.server.registryAccess(), lot.stack))
                                && profile.mainWeaponId.equals(main) && profile.offWeaponId.equals(off) && profile.weaponStyle.equals(style)
                                && profile.level == originalLevel && profile.rank.equals(originalRank) && profile.marketGold == 980,
                        "Paid ownership preserves the original item and unsupported native loadout without granting rank: " + itemId + ":" + kind);
              }
            }
        }
        helper.succeed();
    }

    static void run(GameTestHelper helper, String itemId, String role) {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        var level = helper.getLevel();
        var f = new NativeSocietyCommerceGameTests.Fixture(helper);
        var seller = TestHunters.unawakened(helper);
        var observer = TestHunters.unawakened(helper);
        var target = EntityType.HUSK.create(level);
        boolean[] closed = {false};
        NativeWeaponFundsObservation[] fundsScope = {null};
        @SuppressWarnings("unchecked")
        Consumer<LivingDamageEvent.Post>[] damageListener = new Consumer[]{null};
        Runnable close = () -> {
            if (closed[0]) return;
            closed[0] = true;
            if (fundsScope[0] != null) fundsScope[0].close();
            if (damageListener[0] != null) NeoForge.EVENT_BUS.unregister(damageListener[0]);
            f.entities.forEach(NativeWeaponRollObservation::untrack);
            try {
                if (target != null) target.discard();
                f.close();
            } finally {
                level.removePlayerImmediately(observer.player, Entity.RemovalReason.DISCARDED);
                observer.close();
                seller.close();
            }
        };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                if (fundsScope[0] != null) fundsScope[0].failed(info.getError());
                close.run();
            }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        try {
            helper.assertTrue(target != null, "The real native hostile target exists");
            var original = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("huntersgates", itemId)));
            int nativeDamage = nativeMeleeDamage(itemId);
            helper.assertTrue(BattleAxeContent.isBattleAxe(original) || PolearmContent.isPolearm(original)
                            || KatanaContent.isKatana(original) || BluntWeaponContent.isBluntWeapon(original),
                    "The registered first-party item belongs to the exact ordinary native melee family under review");
            original.setDamageValue(137);
            original.set(DataComponents.CUSTOM_NAME, Component.literal("Paid worn " + itemId));
            CustomData.update(DataComponents.CUSTOM_DATA, original, tag -> tag.putString("serial", itemId + ":" + role));
            var id = UUID.nameUUIDFromBytes(("native_axe_compat:" + itemId + ":" + role).getBytes(StandardCharsets.UTF_8));
            var profile = f.hunter(id, "Native axe compatibility", 1000, role, f.cycle);
            // A newly awakened level-one Tanker has only one or two native
            // skills, roughly 54% native accuracy, and long cooldowns. A few
            // intentional native misses are not a weapon compatibility result.
            // Configure an ordinary S-rank awakening, then actually train it
            // through the donor's XP API before purchasing any weapon. Keep
            // native accuracy, skill selection and the same observation bound.
            profile.rank = "S";
            profile.awakeningPower = 0;
            profile.powerCeiling = 0;
            profile.power = 0;
            HunterProgressionRules.ensureAwakeningPowerModel(profile);
            HunterProgressionRules.enforceNaturalRankFloor(profile);
            for (int training = 0; training < 100 && profile.level < HunterProgressionRules.MAX_HUNTER_LEVEL; training++)
                HunterProgressionRules.awardXp(profile, HunterProgressionRules.xpForNextLevel(profile.level));
            helper.assertTrue(profile.level == HunterProgressionRules.MAX_HUNTER_LEVEL
                            && profile.rank.equals("S") && profile.awakeningPower > 0
                            && profile.powerCeiling >= profile.awakeningPower
                            && HunterSkillLibrary.skillsFor(profile).size() >= 5,
                    "The fixture trains through native XP and receives the donor's real advanced class loadout before ownership");
            // Preserve the native class's own single-hand style. No special
            // moveset, alternate class, attack implementation or mana is added.
            HunterEquipmentManager.ensureLoadout(profile);
            helper.assertTrue(profile.weaponStyle.equals(role.equals("Tanker") ? "HEAVY" : "MELEE")
                            && profile.offWeaponId.isBlank(),
                    "The donor assigns this role its normal single-hand melee style");
            int originalLevel = profile.level;
            String originalRank = profile.rank;
            long originalXp = profile.xp;
            long originalCeiling = profile.powerCeiling;
            var funds = new NativeWeaponFundsObservation(f, seller, profile, itemId, role);
            fundsScope[0] = funds;
            funds.observe("before_purchase", f.state);
            var lot = f.sellToNpc(seller, profile, original);
            funds.lot(lot.id);
            funds.observe("after_purchase", f.state);
            helper.assertTrue(profile.marketGold == 980 && seller.player.getMainHandItem().isEmpty(),
                    "The native transaction pays for one original weapon before any compatibility evidence");
            var sellerOwner = CommerceState.Owner.player(seller.player.getUUID());
            var fundedPayments = f.state.payments().stream().filter(payment -> payment.owner.equals(sellerOwner)).toList();
            helper.assertTrue(fundedPayments.size() == 1,
                    "The actual purchase leaves exactly one original seller payable: count=" + fundedPayments.size());
            var originalPayment = fundedPayments.getFirst();
            helper.assertTrue(originalPayment.amount == 20 && seller.state().golds == 0
                            && f.data.getHunterProfile(profile.hunterId) == profile
                            && seller.state().golds + profile.marketGold + originalPayment.amount == 1000,
                    "The funded purchase conserves the exact original gold including its seller escrow: item=" + itemId
                            + " role=" + role + " sellerGold=" + seller.state().golds + " profileGold=" + profile.marketGold
                            + " escrow=" + originalPayment.amount + " payment=" + originalPayment.id);
            helper.assertTrue(lot.equipped && profile.mainWeaponId.equals(BuiltInRegistries.ITEM.getKey(original.getItem()).toString()),
                    "Ordinary paid ownership automatically selects the reviewed original through production role admission");
            if (itemId.equals("argentite_spear") && role.equals("Tanker")) {
                // A real, finite resale changes this Hunter's wallet between
                // the original purchase and claim. This deterministic control
                // does not attribute the historical daily-cycle wallet delta.
                // Finish the control in fixture setup, before native combat:
                // no open listing or newly funded actor waits across ticks.
                long nativeCycle = f.data.getSimulationCycle();
                long levelTime = level.getGameTime(), overworldTime = f.server.overworld().getGameTime();
                long hunterBeforeIncome = profile.marketGold;
                double supplierBeforeIncome = observer.state().golds;
                funds.beginIndependentResale(observer);
                var incomeStock = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:argentite_battleaxe")));
                incomeStock.setDamageValue(137);
                CustomData.update(DataComponents.CUSTOM_DATA, incomeStock,
                        tag -> tag.putString("serial", "native_income_control:argentite_spear:Tanker"));
                observer.player.setItemSlot(EquipmentSlot.MAINHAND, incomeStock.copy());
                var supplied = CommerceService.openFixedPrice(observer.player, f.data, f.state, 1, 3);
                helper.assertTrue(supplied.ok()
                                && CommerceService.buyFixedPriceHunter(f.server, f.data, f.state, profile.hunterId, supplied.id(), 1).ok(),
                        "The income control first acquires one original stock item through an actual funded public purchase");
                var incomeLot = f.state.lot(supplied.id());
                helper.assertTrue(profile.marketGold == hunterBeforeIncome - 1 && observer.player.getMainHandItem().isEmpty()
                                && incomeLot.owner.equals(CommerceState.Owner.hunter(profile.hunterId))
                                && !incomeLot.equipped && ItemStack.matches(incomeStock, ItemStack.parseOptional(f.server.registryAccess(), incomeLot.stack))
                                && CommerceService.openHunterFixedPrice(f.server, f.data, f.state, profile.hunterId, incomeLot.id).ok(),
                        "The actual Hunter lists the same unused original stock without changing the selected paid spear");
                long incomeQuote = incomeLot.reserve;
                helper.assertTrue(incomeQuote > 1, "The native resale quote provides a positive independent income control: quote=" + incomeQuote);
                long buyerInitialFunds = Math.multiplyExact(incomeQuote, 4);
                var incomeBuyer = f.hunter("Finite native income counterparty", buyerInitialFunds, "Tanker");
                HunterEquipmentManager.ensureLoadout(incomeBuyer);
                funds.quoteIndependentResale(incomeBuyer, incomeLot);
                helper.assertTrue(CommerceService.buyFixedPriceHunter(f.server, f.data, f.state, incomeBuyer.hunterId, incomeLot.id, incomeQuote).ok()
                                && incomeBuyer.marketGold == buyerInitialFunds - incomeQuote
                                && profile.marketGold == hunterBeforeIncome - 1
                                && f.state.payments().stream().filter(payment -> payment.owner.equals(CommerceState.Owner.hunter(profile.hunterId)))
                                    .mapToLong(payment -> payment.amount).sum() == incomeQuote,
                        "A finite original native counterparty funds the exact resale quote in escrow: quote=" + incomeQuote
                                + " buyerBefore=" + buyerInitialFunds + " buyerAfter=" + incomeBuyer.marketGold);
                for (int attempt = 0; attempt < 64 && f.state.payments().stream()
                        .anyMatch(payment -> payment.owner.equals(CommerceState.Owner.hunter(profile.hunterId))); attempt++)
                    CommerceService.advance(f.server, f.data, f.state, nativeCycle, 8);
                helper.assertTrue(CommerceService.claimProceeds(observer.player, f.data, f.state).ok()
                                && observer.state().golds == supplierBeforeIncome + 1
                                && profile.marketGold == hunterBeforeIncome - 1 + incomeQuote
                                && incomeBuyer.marketGold == buyerInitialFunds - incomeQuote
                                && observer.state().golds + profile.marketGold + incomeBuyer.marketGold
                                    == supplierBeforeIncome + hunterBeforeIncome + buyerInitialFunds
                                && f.state.payments().size() == 1 && f.state.payments().getFirst() == originalPayment,
                        "The independent resale conserves every finite wallet and leaves only the untouched original20 payable: quote=" + incomeQuote
                                + " hunterBefore=" + hunterBeforeIncome + " hunterAfter=" + profile.marketGold
                                + " buyerBefore=" + buyerInitialFunds + " buyerAfter=" + incomeBuyer.marketGold
                                + " supplierBefore=" + supplierBeforeIncome + " supplierAfter=" + observer.state().golds);
                helper.assertTrue(!CommerceService.buyFixedPriceHunter(f.server, f.data, f.state, incomeBuyer.hunterId, incomeLot.id, incomeQuote).ok()
                                && profile.marketGold == hunterBeforeIncome - 1 + incomeQuote
                                && incomeBuyer.marketGold == buyerInitialFunds - incomeQuote
                                && incomeLot.owner.equals(CommerceState.Owner.hunter(incomeBuyer.hunterId))
                                && ItemStack.matches(incomeStock, ItemStack.parseOptional(f.server.registryAccess(), incomeLot.stack))
                                && f.state.lots().size() == 2 && f.data.getHunterProfile(profile.hunterId) == profile
                                && f.data.getHunterProfile(incomeBuyer.hunterId) == incomeBuyer
                                && f.data.getSimulationCycle() == nativeCycle && level.getGameTime() == levelTime
                                && f.server.overworld().getGameTime() == overworldTime
                                && profile.rank.equals(originalRank) && profile.level == originalLevel && profile.xp == originalXp
                                && profile.powerCeiling == originalCeiling && lot.equipped
                                && ItemStack.matches(original, ItemStack.parseOptional(f.server.registryAccess(), lot.stack))
                                && profile.mainWeaponId.equals(BuiltInRegistries.ITEM.getKey(original.getItem()).toString()),
                        "The once-only income transaction preserves original stock, canonical owners, clocks, rank and selected spear custody");
                funds.finishIndependentResale();
            }
            var hunter = f.materialize(profile);
            funds.body(hunter);
            funds.observe("before_initial_native_draw", f.state);
            HunterEquipmentManager.setRaidReady(hunter, profile);
            funds.observe("after_initial_native_draw", f.state);
            helper.assertTrue(ItemStack.matches(original, hunter.getMainHandItem()),
                    "The actual native drawer uses the sole paid item with its full wear and component identity");

            observer.player.setNoGravity(true);
            observer.player.setPos(hunter.position().add(4, 0, 0));
            level.addNewPlayer(observer.player);
            profile.presenceAnchored = true;
            profile.presenceAmbient = false;
            profile.presenceGroupId = UUID.randomUUID();
            profile.presenceExpiresTick = 0;
            profile.presenceX = hunter.getX();
            profile.presenceY = hunter.getY();
            profile.presenceZ = hunter.getZ();
            profile.presenceLastSeenTick = level.getGameTime();
            HunterPresenceManager.reconcile(f.server, false);
            helper.assertTrue(hunter.isAlive() && !hunter.isRemoved()
                            && level.getEntity(hunter.getUUID()) == hunter && hunter.getUUID().equals(profile.presenceEntityId),
                    "Native reconciliation retains the same anchored equipment owner");

            target.setPos(hunter.position().add(0, 0, 2));
            target.setNoGravity(true);
            target.setNoAi(true);
            target.setTarget(hunter);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            target.setHealth(1000);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            helper.assertTrue(level.addFreshEntity(target), "The real hostile enters the entity-ticking level");
            hunter.setTarget(target);
            hunter.setYRot(0);
            hunter.setYHeadRot(0);
            long skillsBefore = profile.combatSkillsUsed;
            long started = level.getGameTime();
            funds.beginNativeTicks(started);
            int[] nativeHits = {0};
            float[] damage = {0};
            double[] attackAttribute = {0};
            var nativeRolls = NativeWeaponRollObservation.track(hunter, target);
            damageListener[0] = event -> {
                if (event.getEntity() != target || event.getSource().getEntity() != hunter || event.getNewDamage() <= 0
                        || !ItemStack.isSameItemSameComponents(original, hunter.getMainHandItem())) return;
                // Read-only provenance: a vanilla goal or custom power cannot
                // stand in for the pinned native skill's actual dealDamage.
                boolean donorHit = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(HunterCombatAIManager.class.getName())
                                && frame.getMethodName().equals("dealDamage")));
                var modifier = hunter.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(Item.BASE_ATTACK_DAMAGE_ID);
                if (!donorHit || modifier == null || Math.abs(modifier.amount() - (nativeDamage - 1)) > .0001) return;
                nativeHits[0]++;
                damage[0] += event.getNewDamage();
                attackAttribute[0] = hunter.getAttributeValue(Attributes.ATTACK_DAMAGE);
            };
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, damageListener[0]);
            helper.onEachTick(() -> {
                if (closed[0]) return;
                try {
                    funds.tick();
                    helper.assertTrue(hunter.isAlive() && !hunter.isRemoved() && target.isAlive(),
                            "The exact anchored owner and hostile remain alive throughout actual native decision ticks");
                    helper.assertTrue(level.getGameTime() - started < 700,
                            "The native manager must land a weapon-backed hit within its bounded observation window"
                                    + " ticks=" + hunter.tickCount + " skills=" + profile.combatSkillsUsed
                                    + " last=" + hunter.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL)
                                    + " nativeRolls=" + nativeRolls.attempts + " nativeHits=" + nativeRolls.hits
                                    + " nativeAccuracy=" + nativeRolls.accuracy
                                    + " target=" + hunter.getTarget() + " hand=" + hunter.getMainHandItem()
                                    + " damageAttribute=" + hunter.getAttributeValue(Attributes.ATTACK_DAMAGE));
                    if (nativeHits[0] == 0) return;
                    String skill = hunter.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL);
                    helper.assertTrue(profile.combatSkillsUsed > skillsBefore && HunterSkillLibrary.skillsFor(profile).stream()
                                    .anyMatch(value -> value.name().equals(skill)) && target.getLastHurtByMob() == hunter
                                    && target.getHealth() < 1000 && damage[0] > 0
                                    && hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) > level.getGameTime(),
                            "The actual native selected skill attributes paid-weapon damage and retains native pacing");
                    helper.assertTrue(ItemStack.matches(original, hunter.getMainHandItem())
                                    && profile.rank.equals(originalRank) && profile.level == originalLevel && profile.xp == originalXp
                                    && profile.powerCeiling == originalCeiling,
                            "Using the native weapon preserves its existing wear and cannot grant rank, level or potential");
                    hunter.setTarget(null);
                    funds.observe("before_native_sheath", f.state);
                    HunterEquipmentManager.clearHands(hunter);
                    funds.observe("after_native_sheath", f.state);
                    helper.assertTrue(hunter.getMainHandItem().isEmpty() && lot.equipped
                                    && ItemStack.matches(original, ItemStack.parseOptional(f.server.registryAccess(), lot.stack)),
                            "Native sheath captures the same pre-worn paid item and removes its physical view");
                    funds.observe("before_deserialization", f.state);
                    var restored = CommerceState.fromTag(f.state.toTag());
                    funds.observe("after_deserialization_before_install", restored);
                    helper.assertTrue(restored.lot(lot.id).owner.equals(lot.owner) && restored.lot(lot.id).equipped
                                    && restored.lot(lot.id).stack.equals(lot.stack),
                            "One original owner, selected slot, wear and components survive native saved-data serialization");
                    // Install the deserialized commerce owner before redraw,
                    // so the following lifecycle actually consumes restored
                    // custody rather than merely inspecting an unused copy.
                    var services = f.carrier.hg$getServices();
                    f.carrier.hg$setServices(new SocietyServicesState(services.life(), restored, services.civic(),
                            services.policyRevision(), services.cityLife(), services.transport()));
                    funds.observe("after_restored_state_install", restored);
                    var restoredLot = restored.lot(lot.id);
                    funds.observe("before_restored_native_draw", restored);
                    HunterEquipmentManager.setRaidReady(hunter, profile);
                    funds.observe("after_restored_native_draw", restored);
                    helper.assertTrue(ItemStack.matches(original, hunter.getMainHandItem()),
                            "The next unchanged native draw uses deserialized worn custody rather than an item-ID default");
                    // A real broken item is consumed through vanilla's existing
                    // durability operation, separate from the observed AI hit.
                    funds.observe("before_native_break", restored);
                    hunter.getMainHandItem().hurtAndBreak(hunter.getMainHandItem().getMaxDamage(), hunter, EquipmentSlot.MAINHAND);
                    funds.observe("after_native_break", restored);
                    helper.assertTrue(hunter.getMainHandItem().isEmpty(), "Vanilla durability consumes the physical original");
                    funds.observe("before_broken_native_sheath", restored);
                    HunterEquipmentManager.clearHands(hunter);
                    funds.observe("after_broken_native_sheath", restored);
                    funds.observe("before_broken_native_redraw", restored);
                    HunterEquipmentManager.setRaidReady(hunter, profile);
                    funds.observe("after_broken_native_redraw", restored);
                    helper.assertTrue(restoredLot.status == CommerceState.LotStatus.CLAIMED && restoredLot.stack.isEmpty() && !restoredLot.equipped
                                    && hunter.getMainHandItem().isEmpty() && profile.mainWeaponId.isBlank(),
                            "Later native redraw cannot recreate the consumed original from a remembered item ID");
                    // Native daily income and market activity may run during
                    // combat. The original funded escrow must stay identical;
                    // its later claim conserves the actual balances at claim.
                    var claimPayments = restored.payments().stream().filter(payment -> payment.owner.equals(sellerOwner)).toList();
                    helper.assertTrue(claimPayments.size() == 1
                                    && claimPayments.getFirst().id.equals(originalPayment.id)
                                    && claimPayments.getFirst().owner.equals(originalPayment.owner)
                                    && claimPayments.getFirst().amount == 20
                                    && claimPayments.getFirst().reason.equals(originalPayment.reason)
                                    && f.data.getHunterProfile(profile.hunterId) == profile,
                            "Native combat and restored custody retain the same original funded seller payable: item=" + itemId
                                    + " role=" + role + " payment=" + originalPayment.id + " count=" + claimPayments.size());
                    double sellerBeforeClaim = seller.state().golds;
                    long hunterBeforeClaim = profile.marketGold;
                    funds.observe("before_native_claim", restored);
                    helper.assertTrue(funds.readyForOriginalClaim(restored),
                            "The original exact sale escrow and buyer principal survive the witnessed finite setup resale and native salaries before claim");
                    var claim = CommerceService.claimProceeds(seller.player, f.data, restored);
                    funds.observe("after_native_claim", restored, java.util.Map.of("claim_ok", claim.ok(), "claim_message", claim.message()));
                    helper.assertTrue(claim.ok(), "The original funded sale has payable proceeds in the restored native escrow");
                    helper.assertTrue(funds.conservesOriginalSale(restored),
                            "The original funded transaction conserves actual native gold: seller="+seller.state().golds
                                    +" buyer="+profile.marketGold+" setup stock cost="+funds.observedStockCost()
                                    +" funded resale proceeds="+funds.observedResaleProceeds()
                                    +" independently observed native salary="+funds.observedSalaryCredits());
                    helper.assertTrue(seller.state().golds == sellerBeforeClaim + 20
                                    && profile.marketGold == hunterBeforeClaim
                                    && f.data.getHunterProfile(profile.hunterId) == profile
                                    && restored.payments().stream().noneMatch(payment -> payment.owner.equals(sellerOwner))
                                    && seller.state().golds + profile.marketGold == sellerBeforeClaim + hunterBeforeClaim + 20,
                            "The actual claim credits the original escrow exactly once and conserves current native funds: item=" + itemId
                                    + " role=" + role + " sellerBefore=" + sellerBeforeClaim + " sellerAfter=" + seller.state().golds
                                    + " hunterBefore=" + hunterBeforeClaim + " hunterAfter=" + profile.marketGold
                                    + " payment=" + originalPayment.id + " nativeCycle=" + f.data.getSimulationCycle()
                                    + " fixtureCycle=" + f.cycle);
                    var paymentsAfterClaim = restored.payments();
                    var repeatedClaim = CommerceService.claimProceeds(seller.player, f.data, restored);
                    helper.assertTrue(!repeatedClaim.ok() && seller.state().golds == sellerBeforeClaim + 20
                                    && profile.marketGold == hunterBeforeClaim
                                    && f.data.getHunterProfile(profile.hunterId) == profile
                                    && restored.payments().equals(paymentsAfterClaim),
                            "Repeating the original claim changes neither native wallet nor escrow: item=" + itemId
                                    + " role=" + role + " repeatOk=" + repeatedClaim.ok()
                                    + " sellerBefore=" + sellerBeforeClaim + " sellerAfter=" + seller.state().golds
                                    + " hunterBefore=" + hunterBeforeClaim + " hunterAfter=" + profile.marketGold);
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_NATIVE_MELEE_COMPAT item={} role={} automaticSelection=true nativeHits={} healthDamage={} nativeAttackAttribute={} nativeSkill={} originalWear={} redrawExact=true brokenRegrowth=false",
                            itemId, role, nativeHits[0], damage[0], attackAttribute[0], skill, original.getDamageValue());
                    close.run();
                    helper.succeed();
                } catch (Throwable failure) {
                    funds.failed(failure);
                    try { close.run(); } catch (Throwable cleanupFailure) { failure.addSuppressed(cleanupFailure); }
                    if (failure instanceof RuntimeException runtime) throw runtime;
                    throw new IllegalStateException("Native melee compatibility", failure);
                }
            });
        } catch (Throwable failure) {
            if (fundsScope[0] != null) fundsScope[0].failed(failure);
            try { close.run(); } catch (Throwable cleanupFailure) { failure.addSuppressed(cleanupFailure); }
            if (failure instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("Native melee fixture setup", failure);
        }
    }

    private static int nativeMeleeDamage(String id) {
        for (var definition : BattleAxeContent.all()) if (definition.id().equals(id)) return definition.damage();
        for (var definition : PolearmContent.all()) if (definition.id().equals(id)) return definition.damage();
        for (var definition : KatanaContent.all()) if (definition.id().equals(id)) return definition.damage();
        for (var definition : BluntWeaponContent.all()) if (definition.id().equals(id)) return definition.damage();
        throw new IllegalArgumentException("Unreviewed native melee definition: " + id);
    }

    private NativeSocietyExpandedWeaponGameTests() {}
}
