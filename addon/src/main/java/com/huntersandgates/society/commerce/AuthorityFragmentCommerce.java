package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.AuthorityFragmentItem;
import com.huntersandgates.equipment.EquipmentPriceRules;
import com.huntersandgates.immersion.NativeMiningWork;
import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.monarch.AuthorityFragmentReceipt;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.NativeSocietyMonarchAccess;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.guild.GuildData;
import static com.huntersandgates.policy.AuthorityLedger.*;
import static com.huntersandgates.monarch.AuthorityFragmentReceipt.Role;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Authenticated original Fragment lots in the existing native Commerce inventory and funded auction. */
public final class AuthorityFragmentCommerce {
    private AuthorityFragmentCommerce() {}
    /** Only the existing funded native lot can construct this settlement witness. */
    public static final class FundedAuction {
        private final CommerceState state;
        private final Lot lot;
        private final Owner seller, buyer;
        private final long bid;
        private FundedAuction(CommerceState state, Lot lot) {
            this.state = state; this.lot = lot; this.seller = lot.owner; this.buyer = lot.bidder; this.bid = lot.bid;
        }
        public boolean valid(MinecraftServer server, Fragment fragment, Custody destination) {
            return state == state(server) && state.lots.get(lot.id) == lot && lot.status == LotStatus.AUCTION
                    && buyer != null && buyer.equals(lot.bidder) && seller.equals(lot.owner) && !seller.equals(buyer)
                    && bid > 0 && bid == lot.bid && lot.bids > 0 && lot.reserve > 0 && bid >= lot.reserve
                    && fragment.id().equals(lot.authorityFragment) && fragment.custody().equals(custody(seller, lot.id))
                    && destination.equals(custody(buyer, lot.id)) && identity(server, buyer) && unencumbered(lot);
        }
    }
    private static CommerceState state(MinecraftServer server) {
        if (server == null || !server.isSameThread()) return null;
        var services = SocietyServices.state(server); return services == null ? null : services.commerce();
    }
    private static boolean original(MinecraftServer server, HunterSocietySavedData data, CommerceState state) {
        return state != null && state == state(server) && data == SocietyServices.nativeData(server);
    }
    public static Custody custody(Lot lot) { return custody(lot.owner, lot.id); }
    public static Custody custody(Owner owner, UUID lot) {
        var kind = switch (owner.kind()) {
            case PLAYER -> CustodyKind.PLAYER_LOT; case HUNTER -> CustodyKind.HUNTER_LOT; case GUILD -> CustodyKind.GUILD_LOT;
            default -> throw new IllegalArgumentException("Civilian fragment custody is unsupported");
        };
        return new Custody(kind, owner.id(), lot);
    }
    private static Owner owner(Custody custody) {
        return switch (custody.kind()) {
            case PLAYER_LOT -> Owner.player(custody.owner()); case HUNTER_LOT -> Owner.hunter(custody.owner());
            case GUILD_LOT -> Owner.guild(custody.owner()); default -> null;
        };
    }
    private static boolean identity(MinecraftServer server, Owner owner) {
        if (owner == null) return false;
        var data = SocietyServices.nativeData(server);
        return switch (owner.kind()) {
            case PLAYER -> data.getHunterProfile(owner.id()) == null;
            case HUNTER -> data.getHunterProfile(owner.id()) != null && data.getPlayerProfile(owner.id()) == null
                    && server.getPlayerList().getPlayer(owner.id()) == null;
            case GUILD -> GuildSavedData.get(server.overworld()).getGuild(owner.id()) != null;
            default -> false;
        };
    }
    private static ItemStack read(MinecraftServer server, Lot lot) {
        return lot == null || lot.stack.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(server.registryAccess(), lot.stack);
    }
    private static boolean unencumbered(Lot lot) {
        return lot != null && !lot.uniqueAegis && !lot.equipped && !lot.dutyArmament && lot.dungeonMaterialSource == null
                && lot.armorSlot.isEmpty() && lot.armorViewEntity == null && lot.accessorySlot.isEmpty() && lot.pressShop.isEmpty()
                && lot.refining == null && lot.refiningFor == null && lot.workshopFor == null;
    }
    public static boolean available(MinecraftServer server, Custody custody, boolean stored) {
        var state = state(server); if (state == null || custody == null) return false;
        var lot = state.lots.get(custody.container());
        clearIfCommitted(server, state, lot);
        return lot != null && owner(custody) != null && lot.owner.equals(owner(custody)) && identity(server, lot.owner)
                && lot.authorityFragment != null && lot.authorityReceipt == null && unencumbered(lot)
                && (stored ? lot.status == LotStatus.STORED && lot.bidder == null && lot.freight == null
                    : lot.status == LotStatus.STORED || lot.status == LotStatus.AUCTION)
                && (lot.stockCountry < 0 || lot.stockCountry == RegionalFreightService.residence(server, lot.owner));
    }
    public static ItemStack item(MinecraftServer server, Custody custody, UUID fragment) {
        var state = state(server); if (state == null || custody == null) return ItemStack.EMPTY;
        var lot = state.lots.get(custody.container());
        if (lot == null || !lot.owner.equals(owner(custody)) || !fragment.equals(lot.authorityFragment)) return ItemStack.EMPTY;
        return read(server, lot);
    }
    public static int copies(MinecraftServer server, UUID fragment) {
        var state = state(server); if (state == null) return -1;
        int count = 0;
        for (var lot : state.lots.values()) count += AuthorityFragmentCustody.stackCopies(read(server, lot), fragment);
        return count;
    }
    public static AuthorityFragmentReceipt receipt(MinecraftServer server, Custody custody, UUID transaction) {
        var state = state(server); if (state == null || custody == null) return null;
        var lot = state.lots.get(custody.container()); var marker = lot == null ? null : lot.authorityReceipt;
        return marker != null && transaction.equals(marker.transaction()) ? marker : null;
    }
    public static boolean sourceRemoved(MinecraftServer server, Transaction tx, AuthorityFragmentReceipt marker) {
        var state = state(server); if (state == null) return false;
        var lot = state.lots.get(tx.source().container());
        if (lot == null || !marker.equals(lot.authorityReceipt) || !tx.fragment().equals(lot.authorityFragment)) return false;
        if (tx.destination() != null && tx.source().container().equals(tx.destination().container()))
            return tx.kind() == TxKind.TRANSFER && lot.owner.equals(owner(tx.destination())) && !lot.owner.equals(owner(tx.source()))
                    && marker.role() == Role.RECEIVED;
        return lot.owner.equals(owner(tx.source())) && lot.status == LotStatus.CLAIMED && lot.stack.isEmpty()
                && marker.role() == (tx.kind() == TxKind.CONSUME ? Role.CONSUMED : Role.REMOVED);
    }
    public static boolean checkpoint(MinecraftServer server) {
        var state = state(server); return state != null && AuthorityNativeCheckpoint.commerce(server, state);
    }
    public static void clearCommittedReceipts(MinecraftServer server, Transaction tx) {
        var state = state(server); if (state == null || tx.state() != TxStatus.COMMITTED) return;
        for (var lot : state.lots.values()) if (lot.authorityReceipt != null && tx.id().equals(lot.authorityReceipt.transaction())
                && tx.nativeReceipt().equals(lot.authorityReceipt.receipt())) {
            lot.authorityReceipt = null; state.changed(); SocietyServices.changed(server);
        }
    }
    private static void clearIfCommitted(MinecraftServer server, CommerceState state, Lot lot) {
        if (lot == null || lot.authorityReceipt == null || !PowerPolicyServer.authorityHealthy(server)) return;
        var tx = PowerPolicyServer.authorityLedger(server).transactions().get(lot.authorityReceipt.transaction());
        if (tx != null && tx.state() == TxStatus.COMMITTED && tx.fragment().equals(lot.authorityFragment)
                && tx.nativeReceipt().equals(lot.authorityReceipt.receipt())) {
            lot.authorityReceipt = null; state.changed(); SocietyServices.changed(server);
        }
    }
    public static void reconcileCommittedReceipts(MinecraftServer server) {
        var state = state(server); if (state == null) return;
        for (var lot : state.lots.values()) clearIfCommitted(server, state, lot);
    }

    public static boolean consume(MinecraftServer server, Custody custody, ItemStack expected, AuthorityFragmentReceipt marker) {
        if (marker.role() != Role.CONSUMED || !available(server, custody, true)) return false;
        var tx = AuthorityFragmentCustody.prepared(server, marker.transaction()); var state = state(server);
        var lot = state == null ? null : state.lots.get(custody.container());
        if (tx == null || tx.kind() != TxKind.CONSUME || !custody.equals(tx.source()) || lot == null
                || !tx.fragment().equals(lot.authorityFragment) || !ItemStack.matches(read(server, lot), expected)) return false;
        lot.authorityReceipt = marker; lot.stack = new CompoundTag(); lot.status = LotStatus.CLAIMED;
        state.changed(); SocietyServices.changed(server); return true;
    }

    /** Capacity is real warehouse space, never an alternate fragment inventory. */
    public static Custody discoveryDestination(MinecraftServer server, UUID hunter) {
        var state = state(server); if (state == null || state.lots.size() >= MAX_LOTS || !identity(server, Owner.hunter(hunter))) return null;
        var profile = SocietyServices.nativeData(server).getHunterProfile(hunter);
        if (profile == null || profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested) return null;
        return custody(Owner.hunter(hunter), UUID.randomUUID());
    }
    public static boolean receiveDiscovery(MinecraftServer server, Custody destination, ItemStack item, AuthorityFragmentReceipt marker) {
        var state = state(server); var tx = AuthorityFragmentCustody.prepared(server, marker.transaction());
        if (state == null || tx == null || tx.kind() != TxKind.ISSUE || marker.role() != Role.ISSUED
                || !destination.equals(tx.destination()) || state.lots.size() >= MAX_LOTS || state.lots.containsKey(destination.container())
                || destination.kind() != CustodyKind.HUNTER_LOT || !identity(server, owner(destination)) || copies(server, marker.fragment()) != 0)
            return false;
        var mark = AuthorityFragmentItem.read(item).orElse(null);
        if (mark == null || !mark.fragment().equals(tx.fragment()) || !mark.transaction().equals(tx.id())
                || !mark.receipt().equals(marker.receipt()) || mark.revision() != 1) return false;
        var data = SocietyServices.nativeData(server); long cycle = data.getSimulationCycle(); if (cycle < 0) return false;
        var lot = new Lot(destination.container(), owner(destination), (CompoundTag) item.save(server.registryAccess()), item.getHoverName().getString(), cycle);
        lot.authorityFragment = tx.fragment(); lot.authorityReceipt = marker;
        lot.stockCountry = RegionalFreightService.residence(server, lot.owner);
        state.lots.put(lot.id, lot); state.changed(); data.setDirty(); return true;
    }

    public static CommerceService.Result openPlayerAuction(ServerPlayer player, HunterSocietySavedData data, CommerceState state,
                                                           long reserve, int days, boolean fixed) {
        if (!original(player.getServer(), data, state) || fixed || reserve < 1 || reserve > MAX_PRICE || days < 1 || days > 7
                || state.lots.size() >= MAX_LOTS || data.getSimulationCycle() < 0 || data.getSimulationCycle() > Long.MAX_VALUE - days)
            return fail("Authority Fragments require a valid ordinary auction and an available native warehouse slot.");
        var held = player.getMainHandItem().copy(); var mark = AuthorityFragmentItem.read(held).orElse(null);
        var ledger = PowerPolicyServer.authorityHealthy(player.getServer()) ? PowerPolicyServer.authorityLedger(player.getServer()) : null;
        var fragment = ledger == null || mark == null ? null : ledger.fragment(mark.fragment()).orElse(null);
        if (fragment == null || !AuthorityFragmentCustody.inventory(player.getUUID()).equals(fragment.custody())
                || !AuthorityFragmentCustody.authentic(player.getServer(), fragment, true)) return fail("Hold your single authentic original Fragment.");
        var destination = custody(Owner.player(player.getUUID()), UUID.randomUUID());
        var move = AuthorityFragmentCustody.prepareTransfer(player.getServer(), fragment, destination).orElse(null);
        if (move == null) return fail("The original Fragment is reserved or its custody cannot be checkpointed.");
        var lot = new Lot(destination.container(), Owner.player(player.getUUID()), (CompoundTag) move.moved().save(player.registryAccess()),
                move.moved().getHoverName().getString(), data.getSimulationCycle());
        lot.authorityFragment = fragment.id(); lot.authorityReceipt = move.receipt();
        lot.stockCountry = RegionalFreightService.residence(player.getServer(), lot.owner);
        start(lot, reserve, days, data.getSimulationCycle());
        state.lots.put(lot.id, lot); state.changed(); data.setDirty();
        var removed = new AuthorityFragmentReceipt(move.receipt().transaction(), fragment.id(), move.receipt().receipt(), move.receipt().revision(), Role.REMOVED);
        if (!AuthorityFragmentCustody.removePlayerOriginal(player, held, removed)
                || !AuthorityFragmentCustody.commitObserved(player.getServer(), move.transaction().id()))
            return fail("The original Fragment's prepared transfer requires custody recovery; no new trade is admitted.");
        return new CommerceService.Result(true, "The original Authority Fragment entered the funded Hunter auction. Possession grants no Authority.", lot.id);
    }

    public static CommerceService.Result claimPlayerLot(ServerPlayer player, HunterSocietySavedData data, CommerceState state, Lot lot) {
        if (!original(player.getServer(), data, state) || lot == null || !lot.owner.equals(Owner.player(player.getUUID()))
                || !available(player.getServer(), custody(lot), true) || AuthorityFragmentCustody.emptySlot(player) < 0)
            return fail("The authentic stored Fragment and an empty native inventory slot are required.");
        var fragment = PowerPolicyServer.authorityLedger(player.getServer()).fragment(lot.authorityFragment).orElse(null);
        var move = AuthorityFragmentCustody.prepareTransfer(player.getServer(), fragment, AuthorityFragmentCustody.inventory(player.getUUID())).orElse(null);
        if (move == null) return fail("The Fragment's original custody cannot be reserved.");
        if (!AuthorityFragmentCustody.receivePlayerOriginal(player, move.moved(), move.receipt()))
            return fail("The prepared claim remains reserved for custody recovery.");
        lot.authorityReceipt = new AuthorityFragmentReceipt(move.receipt().transaction(), move.receipt().fragment(), move.receipt().receipt(), move.receipt().revision(), Role.REMOVED);
        lot.stack = new CompoundTag(); lot.status = LotStatus.CLAIMED; state.changed(); data.setDirty();
        if (!AuthorityFragmentCustody.commitObserved(player.getServer(), move.transaction().id()))
            return fail("The original claimed Fragment remains reserved until its native save receipts agree.");
        return new CommerceService.Result(true, "Original Authority Fragment claimed with its custody and components preserved.", lot.id);
    }

    public static boolean validBid(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot, Owner bidder) {
        if (!original(server, data, state) || lot == null || lot.authorityFragment == null || !identity(server, bidder)
                || !available(server, custody(lot), false) || !PowerPolicyServer.authorityHealthy(server)) return false;
        var ledger = PowerPolicyServer.authorityLedger(server); var fragment = ledger.fragment(lot.authorityFragment).orElse(null);
        return fragment != null && AuthorityFragmentCustody.authentic(server, fragment, false)
                && AuthorityFragmentCustody.tradingAllowed(ledger, fragment.monarch(), custody(lot), custody(bidder, lot.id));
    }

    /** Prepare before any native owner or payment mutation; the existing settle method remains the payment owner. */
    public static AuthorityFragmentCustody.Prepared prepareSettlement(MinecraftServer server, HunterSocietySavedData data,
                                                                      CommerceState state, Lot lot, Owner recipient) {
        if (!original(server, data, state) || !canSettle(server, data, state, lot) || !identity(server, recipient)) return null;
        var fragment = PowerPolicyServer.authorityLedger(server).fragment(lot.authorityFragment).orElse(null);
        if (lot.status == LotStatus.AUCTION && lot.bidder != null && lot.bidder.equals(recipient))
            return AuthorityFragmentCustody.prepareFundedTransfer(server, fragment, custody(recipient, lot.id), new FundedAuction(state, lot)).orElse(null);
        if (!validBid(server, data, state, lot, recipient)) return null;
        return AuthorityFragmentCustody.prepareTransfer(server, fragment, custody(recipient, lot.id)).orElse(null);
    }
    public static boolean canSettle(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot) {
        if (!original(server, data, state) || lot == null || lot.authorityFragment == null
                || !available(server, custody(lot), false) || !PowerPolicyServer.authorityHealthy(server)) return false;
        var fragment = PowerPolicyServer.authorityLedger(server).fragment(lot.authorityFragment).orElse(null);
        return fragment != null && AuthorityFragmentCustody.authentic(server, fragment, false)
                && (lot.bidder == null || identity(server, lot.bidder));
    }
    public static void movedLot(MinecraftServer server, Lot lot, AuthorityFragmentCustody.Prepared move) {
        lot.stack = (CompoundTag) move.moved().save(server.registryAccess()); lot.authorityReceipt = move.receipt();
    }

    /** A provisional asking price uses the existing native S-crystal equipment curve; only funded sales realize it. */
    static long asking(MinecraftServer server, HunterSocietySavedData data, Lot lot) {
        if (lot.reserve > 0) return lot.reserve;
        var anchor = BuiltInRegistries.ITEM.get(ResourceLocation.parse("sololeveling:mana_crystal_s"));
        if (anchor == Items.AIR) return 0;
        long value = CommerceService.marketValue(new ItemStack(anchor), data);
        return EquipmentPriceRules.value(new EquipmentPriceRules.Profile(EquipmentPriceRules.Grade.OMEGA,
                EquipmentPriceRules.Rarity.MYTHICAL, EquipmentPriceRules.Kind.ARTIFACT), value, 1, 0, 0, false, 10_000, false);
    }
    static boolean wantsPurchase(MinecraftServer server, HunterSocietySavedData data, CommerceState state, SocietyHunterProfile hunter, Lot lot) {
        if (hunter == null || !CommerceService.canWork(server, hunter) || !validBid(server, data, state, lot, Owner.hunter(hunter.hunterId))) return false;
        var fragment = PowerPolicyServer.authorityLedger(server).fragment(lot.authorityFragment).orElse(null);
        return fragment != null && NativeSocietyMonarchAccess.identity(server, hunter).filter(fragment.monarch()::equals).isPresent()
                && state.lots.values().stream().noneMatch(owned -> owned.owner.equals(Owner.hunter(hunter.hunterId)) && owned.authorityFragment != null)
                && PowerPolicyServer.authorityLedger(server).progress(com.huntersandgates.policy.PowerHolder.nativeHunter(hunter.hunterId), fragment.monarch()).isEmpty();
    }
    static void maintain(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot, long cycle) {
        if (!original(server, data, state) || lot == null || lot.authorityFragment == null || !PowerPolicyServer.authorityHealthy(server)) return;
        clearIfCommitted(server, state, lot);
        if (lot.authorityReceipt != null) { AuthorityFragmentCustody.commitObserved(server, lot.authorityReceipt.transaction()); return; }
        if (cycle < 0 || cycle != data.getSimulationCycle() || cycle > Long.MAX_VALUE - 3) return;
        if (lot.lastActionCycle < cycle) { lot.lastActionCycle = cycle; state.changed(); data.setDirty(); }
        if (!available(server, custody(lot), true) || cycle - Math.max(lot.ownedSinceCycle, lot.endsCycle) < 7) return;
        var ledger = PowerPolicyServer.authorityLedger(server); var fragment = ledger.fragment(lot.authorityFragment).orElse(null);
        if (fragment == null || !AuthorityFragmentCustody.authentic(server, fragment, true)) return;
        var settings = ledger.settings(); var rule = settings.npcAccess().get(fragment.monarch());
        if (!settings.npcFragmentOwnership() || !settings.npcTrading() || rule == null || !rule.fragments() || !rule.trading()) return;
        if (lot.owner.kind() == Kind.HUNTER) {
            var profile = data.getHunterProfile(lot.owner.id());
            if (!CommerceService.canWork(server, profile)
                    || NativeSocietyMonarchAccess.identity(server, profile).filter(fragment.monarch()::equals).isPresent()) return;
            if (donateUnused(server, data, state, lot, profile, fragment, cycle)) return;
        } else if (lot.owner.kind() != Kind.GUILD
                || !NativeMiningWork.autonomousGuild(server, data, GuildSavedData.get(server.overworld()).getGuild(lot.owner.id()))) return;
        long reserve = asking(server, data, lot); if (reserve < 1) return;
        start(lot, reserve, 3, cycle); state.changed(); data.setDirty();
    }

    private static GuildData donationGuild(MinecraftServer server, HunterSocietySavedData data, SocietyHunterProfile profile) {
        if (!CommerceService.canWork(server, profile) || profile.canonical || !profile.isGuildMember()
                || profile.slrGuildId == null || profile.loyalty < 70 || profile.greed >= 50
                || profile.resignationPending || profile.operatorAffiliationOverride || profile.careerAffiliationOverride
                || profile.hasIndependentWorldActivity() || profile.hasActivePublicContractReservation(server.overworld().getGameTime())) return null;
        var guild = GuildSavedData.get(server.overworld()).getGuild(profile.slrGuildId);
        if (!NativeMiningWork.autonomousGuild(server, data, guild) || guild.getHunter(profile.hunterId) == null) return null;
        int country = RegionalFreightService.residence(server, Owner.hunter(profile.hunterId));
        return country >= 0 && country == RegionalFreightService.residence(server, Owner.guild(guild.id)) ? guild : null;
    }

    /** The native lot's original ownership date and exact transfer receipt bound this decision to one gift per Hunter/cycle. */
    private static boolean donatedThisCycle(MinecraftServer server, CommerceState state, UUID hunter, long cycle) {
        var ledger = PowerPolicyServer.authorityLedger(server);
        for (var held : state.lots.values()) {
            if (held.owner.kind() != Kind.GUILD || held.authorityFragment == null || held.ownedSinceCycle != cycle) continue;
            var mark = AuthorityFragmentItem.read(read(server, held)).orElse(null);
            var tx = mark == null ? null : ledger.transactions().get(mark.transaction());
            if (tx != null && tx.kind() == TxKind.TRANSFER && tx.state() != TxStatus.CANCELLED
                    && tx.source().kind() == CustodyKind.HUNTER_LOT && hunter.equals(tx.source().owner())
                    && custody(held).equals(tx.destination()) && held.authorityFragment.equals(tx.fragment())) return true;
        }
        return false;
    }

    /** Personal attunement was checked first. A willing native member gives one existing local lot, never money or new stock. */
    private static boolean donateUnused(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot,
                                        SocietyHunterProfile profile, Fragment fragment, long cycle) {
        var guild = donationGuild(server, data, profile); if (guild == null) return false;
        if (donatedThisCycle(server, state, profile.hunterId, cycle)) return true;
        var source = lot.owner; var originalItem = read(server, lot);
        var destination = custody(Owner.guild(guild.id), lot.id);
        var move = AuthorityFragmentCustody.prepareTransfer(server, fragment, destination).orElse(null);
        if (move == null) return true;
        if (!original(server, data, state) || state.lots.get(lot.id) != lot || !source.equals(lot.owner)
                || donationGuild(server, data, profile) != guild || !available(server, custody(lot), true)
                || !ItemStack.matches(originalItem, read(server, lot))) {
            AuthorityFragmentCustody.cancelUnmovedTransfer(server, move.transaction().id()); return true;
        }
        lot.owner = Owner.guild(guild.id); lot.ownedSinceCycle = cycle; lot.endsCycle = cycle; lot.lastActionCycle = cycle;
        movedLot(server, lot, move); state.changed(); data.setDirty();
        if (AuthorityFragmentCustody.commitObserved(server, move.transaction().id())) {
            profile.addCareerEvent("Donated an unused original Authority Fragment to the native guild warehouse."); data.setDirty();
        }
        return true;
    }
    static void reconcileLot(MinecraftServer server, CommerceState state, Lot lot, long cycle) {
        if (lot.authorityReceipt == null || cycle < 0 || lot.lastActionCycle >= cycle) return;
        lot.lastActionCycle = cycle; state.changed(); SocietyServices.changed(server);
        AuthorityFragmentCustody.commitObserved(server, lot.authorityReceipt.transaction());
    }

    /** Explicit native guild authorization, moving the player's original held Fragment into the same Commerce warehouse. */
    public static CommerceService.Result donatePlayerToGuild(ServerPlayer player) {
        var server = player.getServer(); var state = state(server); var data = SocietyServices.nativeData(server);
        var guild = GuildSavedData.get(server.overworld()).getGuildForPlayer(player.getUUID());
        if (state == null || guild == null || !guild.canOperate(player.getUUID()) || state.lots.size() >= MAX_LOTS)
            return fail("An authorized native guild and available warehouse slot are required.");
        var held = player.getMainHandItem().copy(); var mark = AuthorityFragmentItem.read(held).orElse(null);
        var ledger = PowerPolicyServer.authorityHealthy(server) ? PowerPolicyServer.authorityLedger(server) : null;
        var fragment = ledger == null || mark == null ? null : ledger.fragment(mark.fragment()).orElse(null);
        if (fragment == null || !fragment.custody().equals(AuthorityFragmentCustody.inventory(player.getUUID()))
                || !AuthorityFragmentCustody.authentic(server, fragment, true)) return fail("Hold your single authentic original Fragment.");
        var destination = custody(Owner.guild(guild.id), UUID.randomUUID());
        var move = AuthorityFragmentCustody.prepareTransfer(server, fragment, destination).orElse(null);
        if (move == null) return fail("The original Fragment is unavailable for guild transfer.");
        var lot = new Lot(destination.container(), Owner.guild(guild.id), (CompoundTag) move.moved().save(server.registryAccess()),
                move.moved().getHoverName().getString(), data.getSimulationCycle());
        lot.authorityFragment = fragment.id(); lot.authorityReceipt = move.receipt();
        lot.stockCountry = RegionalFreightService.residence(server, lot.owner);
        state.lots.put(lot.id, lot); state.changed(); data.setDirty();
        var removed = new AuthorityFragmentReceipt(move.receipt().transaction(), fragment.id(), move.receipt().receipt(), move.receipt().revision(), Role.REMOVED);
        if (!AuthorityFragmentCustody.removePlayerOriginal(player, held, removed) || !AuthorityFragmentCustody.commitObserved(server, move.transaction().id()))
            return fail("The original donation remains reserved until native custody recovery completes.");
        return new CommerceService.Result(true, "The original Authority Fragment entered your guild's native warehouse.", lot.id);
    }
    private static void start(Lot lot, long reserve, int days, long cycle) {
        lot.status = LotStatus.AUCTION; lot.reserve = reserve; lot.openedCycle = cycle; lot.endsCycle = cycle + days;
        lot.bid = 0; lot.bidder = null; lot.bids = 0; lot.equipped = false; lot.regionalBid = false; lot.freight = null;
    }
    private static CommerceService.Result fail(String reason) { return new CommerceService.Result(false, reason, null); }
}
