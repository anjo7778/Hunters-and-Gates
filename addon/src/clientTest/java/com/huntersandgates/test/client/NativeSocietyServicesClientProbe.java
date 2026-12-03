package com.huntersandgates.test.client;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Test-only funding and held-item fixture; all purchases/registration use real client widgets. */
public final class NativeSocietyServicesClientProbe {
    private static final Map<String, Object> evidence = new LinkedHashMap<>();
    private static UUID auction, contract;
    private static ItemStack original;
    private static long wallet, policyRevision;
    private static boolean originalCareers, savedCareers;
    private NativeSocietyServicesClientProbe() {}
    public static UUID auctionId() { return auction; }
    public static String originalRarity(){return original.getRarity().name();}
    public static UUID contractId() { return contract; }
    public static Map<String, Object> evidence() { return Map.copyOf(evidence); }

    public static void prepare(ServerPlayer player) {
        var services = SocietyServices.state(player.server);
        require(services != null, "Native society services must be readable before the UI test");
        originalCareers = services.life().autonomousCareers();
        PlayerGuildFunds.add(player, 10_000); wallet = PlayerGuildFunds.balance(player);
        original = new ItemStack(Items.DIAMOND_SWORD); original.setDamageValue(87);
        original.enchant(player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS),3);
        original.set(DataComponents.CUSTOM_NAME, Component.literal("Society escrow verification"));
        CompoundTag serial = new CompoundTag(); serial.putString("fixture_serial", "one-service-original");
        original.set(DataComponents.CUSTOM_DATA, CustomData.of(serial));
        player.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
        evidence.put("fixture", "Test-only 10000 gold funding and one marked damaged sword; all actions use authenticated UI packets.");
        evidence.put("wallet_before", wallet);
    }
    public static void registered(ServerPlayer player) {
        var own = SocietyServices.state(player.server).civic().registration(player.getUUID());
        require(own != null && own.player() && own.status() == CivicState.LicenseStatus.ACTIVE,
                "The real registration request did not activate the awakened player's license");
        evidence.put("registration_packet", true);
    }
    public static void auctionOpened(ServerPlayer player) {
        var state = SocietyServices.state(player.server).commerce();
        var lots = state.lots().stream().filter(l -> l.owner.equals(CommerceState.Owner.player(player.getUUID()))
                && l.status == CommerceState.LotStatus.AUCTION && l.title.contains("Society escrow verification")).toList();
        require(lots.size() == 1 && player.getMainHandItem().isEmpty() && PlayerGuildFunds.balance(player) == wallet,
                "The native auction packet must escrow the original item once without charging the seller");
        var lot = lots.getFirst(); auction = lot.id;
        require(ItemStack.matches(original, ItemStack.parseOptional(player.registryAccess(), lot.stack)),
                "Escrow must retain exact damage, custom name and item components");
        evidence.put("auction_uuid", auction.toString()); evidence.put("auction_packet", true);
    }
    public static void quoteReviewed(ServerPlayer player) {
        require(PlayerGuildFunds.balance(player) == wallet, "Reviewing an insurance quote charged the native wallet");
        evidence.put("quote_before_payment", true);
    }
    public static void insurancePaid(ServerPlayer player) {
        var state = SocietyServices.state(player.server).commerce();
        var matches = state.contracts().stream().filter(c -> c.customer.equals(CommerceState.Owner.player(player.getUUID()))
                && c.kind == CommerceState.ContractKind.INSURANCE && c.status == CommerceState.ContractStatus.ACTIVE).toList();
        require(matches.size() == 1 && PlayerGuildFunds.balance(player) == wallet - 350,
                "Accepting the displayed quote must pay exactly 350 native gold for one policy");
        contract = matches.getFirst().id; evidence.put("contract_uuid", contract.toString());
        evidence.put("premium", 350); evidence.put("wallet_after", PlayerGuildFunds.balance(player));
        evidence.put("service_packet", true);
    }
    public static void careersChanged(ServerPlayer player) {
        var state = SocietyServices.state(player.server);
        require(state.life().autonomousCareers() != originalCareers, "The owner policy packet did not apply the displayed career choice");
        savedCareers = state.life().autonomousCareers(); policyRevision = state.policyRevision();
        evidence.put("owner_packet", true);
    }
    public static void concurrentPolicyChange(ServerPlayer player) {
        var state = SocietyServices.state(player.server); state.advancePolicyRevision(); SocietyServices.changed(player.server);
    }
    public static void staleRejected(ServerPlayer player) {
        var state = SocietyServices.state(player.server);
        require(state.life().autonomousCareers() == savedCareers && state.policyRevision() == policyRevision + 1,
                "A stale UI choice overwrote newer society policy");
        evidence.put("stale_rejected", true);
    }
    public static void beforeSave(ServerPlayer player) {
        require(auction != null && contract != null, "Service fixture has not completed its UI actions");
        policyRevision = SocietyServices.state(player.server).policyRevision();
        evidence.put("saved_policy_revision", policyRevision);
        SocietyServices.changed(player.server);
    }
    public static void afterReconnect(ServerPlayer player) {
        var state = SocietyServices.state(player.server);
        require(state != null && state.policyRevision() == policyRevision && state.life().autonomousCareers() == savedCareers,
                "Society settings did not survive actual world closure and rejoin");
        var lot = state.commerce().lot(auction);
        require(lot != null && lot.status == CommerceState.LotStatus.AUCTION && lot.bidder == null
                && lot.owner.equals(CommerceState.Owner.player(player.getUUID()))
                && ItemStack.matches(original, ItemStack.parseOptional(player.registryAccess(), lot.stack)),
                "Real world save/rejoin lost or duplicated the escrowed item");
        require(state.commerce().contracts().stream().anyMatch(c -> c.id.equals(contract))
                && PlayerGuildFunds.balance(player) == wallet - 350, "Contract and paid native balance did not survive rejoin");
        registered(player);
        evidence.put("save_rejoin_verified", true); evidence.put("reconnected_policy_revision", state.policyRevision());
    }
    public static void auctionReturned(ServerPlayer player) {
        var lot = SocietyServices.state(player.server).commerce().lot(auction);
        long copies = player.getInventory().items.stream().filter(s -> ItemStack.matches(s, original)).count();
        require(lot != null && lot.status == CommerceState.LotStatus.CLAIMED && lot.stack.isEmpty() && copies == 1,
                "Cancel and claim after reconnect must return exactly one original item and consume its warehouse entitlement");
        evidence.put("claim_after_rejoin", true); evidence.put("returned_item_count", copies);
    }
    private static void require(boolean value, String reason) { if (!value) throw new IllegalStateException(reason); }
}
