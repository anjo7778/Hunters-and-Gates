package com.huntersandgates.test;

import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.HunterMarketManager;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Opt-in component diagnostic, deliberately outside the ordinary GameTest
 * source set. Run only this test in an independent, disposable fresh process:
 * the unchanged donor daily handler updates every native hunter and market.
 *
 * This proves receipt conservation across an explicitly invoked native daily
 * handler. It does not claim an autonomous clock crossing, native combat, or
 * replacement acceptance for the original paid-weapon melee matrix. No native
 * clocks or wallets are changed after the normal funded fixture purchase.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWeaponIncomeGameTests {
    private static final String ITEM = "primordium_heavens_edge";
    private static final String ROLE = "Tanker";

    @GameTest(template = "empty", batch = "native_weapon_income_component", timeoutTicks = 80)
    public static void paidWornHighKatanaEscrowSurvivesActualNativeDailyIncome(GameTestHelper helper) {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        try (var fixture = new NativeSocietyCommerceGameTests.Fixture(helper);
             var seller = TestHunters.unawakened(helper)) {
            var id = UUID.nameUUIDFromBytes("native_weapon_income:primordium_heavens_edge:Tanker"
                    .getBytes(StandardCharsets.UTF_8));
            var buyer = fixture.hunter(id, "Native weapon income Tanker", 1000, ROLE, fixture.cycle);

            // Use the original melee fixture's actual native training path.
            buyer.rank = "S";
            buyer.awakeningPower = 0;
            buyer.powerCeiling = 0;
            buyer.power = 0;
            HunterProgressionRules.ensureAwakeningPowerModel(buyer);
            HunterProgressionRules.enforceNaturalRankFloor(buyer);
            for (int training = 0; training < 100 && buyer.level < HunterProgressionRules.MAX_HUNTER_LEVEL; training++)
                HunterProgressionRules.awardXp(buyer, HunterProgressionRules.xpForNextLevel(buyer.level));
            HunterEquipmentManager.ensureLoadout(buyer);
            helper.assertTrue(buyer.level == HunterProgressionRules.MAX_HUNTER_LEVEL
                            && buyer.rank.equals("S") && buyer.status == HunterLifeStatus.ACTIVE
                            && buyer.isIndependent() && buyer.slrGuildId == null
                            && buyer.dailySalary > 0 && buyer.weaponStyle.equals("HEAVY")
                            && buyer.offWeaponId.isBlank(),
                    "An ordinary active independent Tanker earns its native level-100 economics before the purchase");
            helper.assertTrue(seller.state().golds == 0 && buyer.marketGold == 1000,
                    "The original fixture begins with 1,000 buyer gold and an empty native seller wallet");

            var original = new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("huntersgates", ITEM)));
            helper.assertTrue(!original.isEmpty() && original.isDamageableItem(),
                    "The real registered high katana exists with native durability");
            original.setDamageValue(137);
            original.set(DataComponents.CUSTOM_NAME, Component.literal("Paid worn native-income katana"));
            CustomData.update(DataComponents.CUSTOM_DATA, original,
                    tag -> tag.putString("serial", "native_weapon_income:" + ITEM + ":" + ROLE));

            var lot = fixture.sellToNpc(seller, buyer, original);
            var owner = CommerceState.Owner.player(seller.player.getUUID());
            var beforePayments = ownedPayments(fixture.state, owner);
            helper.assertTrue(beforePayments.size() == 1 && beforePayments.getFirst().amount == 20,
                    "The actual settled auction retains one seller payment of exactly 20 gold");
            var payment = beforePayments.getFirst();
            helper.assertTrue(buyer.marketGold == 980 && seller.state().golds == 0
                            && buyer.marketGold + seller.state().golds + payment.amount == 1000
                            && seller.player.getMainHandItem().isEmpty()
                            && lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                            && lot.status == CommerceState.LotStatus.STORED && lot.equipped
                            && ItemStack.matches(original, ItemStack.parseOptional(fixture.server.registryAccess(), lot.stack)),
                    "The original purchase conserves buyer, seller and escrow money and owns exactly the worn katana");

            long cycle = fixture.data.getSimulationCycle();
            long tick = fixture.server.overworld().getGameTime();
            long lastSimulationTick = fixture.data.getLastSimulationTick();
            long buyerBeforeDaily = buyer.marketGold;
            long salaryBeforeDaily = buyer.dailySalary;
            long purchasesBeforeDaily = buyer.marketPurchases;
            double sellerBeforeDaily = seller.state().golds;

            // Exercise the complete pinned donor handler. Its income, stock,
            // NPC purchases and sales remain enabled, with the current cycle.
            HunterMarketManager.runDaily(fixture.server, cycle);

            long buyerAfterDaily = buyer.marketGold;
            var afterPayments = ownedPayments(fixture.state, owner);
            var observation = new LinkedHashMap<String, Object>();
            observation.put("scope", "explicit_native_daily_handler_component");
            observation.put("item", ITEM);
            observation.put("role", ROLE);
            observation.put("buyer", buyer.hunterId.toString());
            observation.put("lot", lot.id.toString());
            observation.put("payment", payment.id.toString());
            observation.put("server_tick", tick);
            observation.put("native_cycle", cycle);
            observation.put("last_simulation_tick", lastSimulationTick);
            observation.put("native_salary", salaryBeforeDaily);
            observation.put("buyer_before_daily", buyerBeforeDaily);
            observation.put("buyer_after_daily", buyerAfterDaily);
            observation.put("native_purchases_before", purchasesBeforeDaily);
            observation.put("native_purchases_after", buyer.marketPurchases);
            observation.put("seller_before_daily", sellerBeforeDaily);
            observation.put("seller_after_daily", seller.state().golds);
            observation.put("seller_escrow_after_daily", afterPayments.stream().mapToLong(value -> value.amount).sum());
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_WEAPON_INCOME_DAILY {}",
                    new com.google.gson.Gson().toJson(observation));

            helper.assertTrue(fixture.data.getSimulationCycle() == cycle
                            && fixture.data.getLastSimulationTick() == lastSimulationTick
                            && fixture.server.overworld().getGameTime() == tick,
                    "Calling the real daily market handler does not advance or replace any native clock");
            helper.assertTrue(buyerAfterDaily > buyerBeforeDaily && buyer.status == HunterLifeStatus.ACTIVE
                            && buyer.isIndependent() && fixture.data.getHunterProfile(buyer.hunterId) == buyer,
                    "The original live independent buyer receives native market income; observed before="
                            + buyerBeforeDaily + " after=" + buyerAfterDaily + " salary=" + salaryBeforeDaily
                            + " nativePurchases=" + (buyer.marketPurchases - purchasesBeforeDaily));
            helper.assertTrue(seller.state().golds == sellerBeforeDaily
                            && afterPayments.size() == 1 && samePayment(payment, afterPayments.getFirst())
                            && fixture.state.lot(lot.id) == lot
                            && lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                            && lot.status == CommerceState.LotStatus.STORED
                            && ItemStack.matches(original, ItemStack.parseOptional(fixture.server.registryAccess(), lot.stack)),
                    "Native market income preserves the exact funded seller receipt and original worn buyer custody");

            var saved = fixture.state.toTag();
            var restored = CommerceState.fromTag(saved);
            helper.assertTrue(restored.toTag().equals(saved),
                    "The actual commerce codec preserves every original field after the native income pass");
            var restoredPayments = ownedPayments(restored, owner);
            var restoredLot = restored.lot(lot.id);
            helper.assertTrue(restoredPayments.size() == 1 && samePayment(payment, restoredPayments.getFirst())
                            && restoredLot != null && restoredLot.owner.equals(lot.owner)
                            && restoredLot.status == lot.status && restoredLot.equipped == lot.equipped
                            && restoredLot.stack.equals(lot.stack),
                    "Native saved commerce retains the same payment identity, amount, owner and complete worn item");
            var services = fixture.carrier.hg$getServices();
            fixture.carrier.hg$setServices(new SocietyServicesState(services.life(), restored, services.civic(),
                    services.policyRevision(), services.cityLife(), services.transport()));

            long buyerBeforeClaim = buyer.marketGold;
            double sellerBeforeClaim = seller.state().golds;
            int paymentsBeforeClaim = restored.payments().size();
            var claim = CommerceService.claimProceeds(seller.player, fixture.data, restored);
            helper.assertTrue(claim.ok() && seller.state().golds == sellerBeforeClaim + 20
                            && buyer.marketGold == buyerBeforeClaim
                            && ownedPayments(restored, owner).isEmpty()
                            && restored.payments().size() == paymentsBeforeClaim - 1,
                    "Claiming the restored original receipt moves exactly its 20 gold to the seller without changing the buyer");
            helper.assertTrue(seller.state().golds + buyer.marketGold
                            == sellerBeforeClaim + buyerBeforeClaim + payment.amount,
                    "The original claim conserves buyer, seller and the exact 20-gold escrow at its actual transaction boundary");
            double sellerAfterClaim = seller.state().golds;
            var replay = CommerceService.claimProceeds(seller.player, fixture.data, restored);
            helper.assertTrue(!replay.ok() && seller.state().golds == sellerAfterClaim
                            && buyer.marketGold == buyerBeforeClaim && ownedPayments(restored, owner).isEmpty()
                            && restored.lot(lot.id) == restoredLot
                            && ItemStack.matches(original, ItemStack.parseOptional(fixture.server.registryAccess(), restoredLot.stack)),
                    "The original payment cannot be replayed or duplicate the buyer's original worn weapon");
            helper.assertTrue(seller.state().golds + buyer.marketGold > 1000,
                    "Legitimate intervening native income makes the old across-time fixed-wallet sum inapplicable");

            observation.put("seller_after_claim", sellerAfterClaim);
            observation.put("buyer_after_claim", buyer.marketGold);
            observation.put("seller_escrow_after_claim", 0);
            observation.put("native_claim_delta", sellerAfterClaim - sellerBeforeClaim);
            observation.put("original_lot_survived", true);
            observation.put("exact_saved_payment_survived", true);
            observation.put("replay_rejected", !replay.ok());
            observation.put("native_clocks_unchanged", true);
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_WEAPON_INCOME_RECEIPT {}",
                    new com.google.gson.Gson().toJson(observation));
        }
        helper.succeed();
    }

    private static List<CommerceState.Payment> ownedPayments(CommerceState state, CommerceState.Owner owner) {
        return state.payments().stream().filter(payment -> payment.owner.equals(owner)).toList();
    }

    private static boolean samePayment(CommerceState.Payment first, CommerceState.Payment second) {
        return first.id.equals(second.id) && first.owner.equals(second.owner)
                && first.amount == second.amount && first.reason.equals(second.reason);
    }

    private NativeSocietyWeaponIncomeGameTests() {}
}
