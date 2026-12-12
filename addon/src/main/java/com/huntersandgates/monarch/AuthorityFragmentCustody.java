package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.equipment.AuthorityFragmentItem;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.society.commerce.AuthorityFragmentCommerce;
import com.huntersandgates.society.commerce.AuthorityNativeCheckpoint;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.policy.AuthorityLedger.*;
import static com.huntersandgates.monarch.AuthorityFragmentReceipt.Role;

/** Exact native custody completes a durably prepared operation. This class never awards Authority. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class AuthorityFragmentCustody {
    public static final String PLAYER_RECEIPTS = "huntersgates:authority_custody";
    private static final int MAX_PLAYER_RECEIPTS = 32;
    public record Prepared(Transaction transaction, AuthorityFragmentReceipt receipt, ItemStack moved) {}
    private AuthorityFragmentCustody() {}

    public static Custody inventory(UUID player) { return new Custody(CustodyKind.PLAYER_INVENTORY, player, player); }

    public static PowerHolder holder(LivingEntity actor) {
        if (actor == null || actor.getServer() == null || !actor.getServer().isSameThread()
                || !actor.isAlive() || actor.isRemoved()) return null;
        if (actor instanceof ServerPlayer player)
            return player.getServer().getPlayerList().getPlayer(player.getUUID()) == player && !player.isCreative() && !player.isSpectator()
                    ? PowerHolder.player(player.getUUID()) : null;
        if (actor instanceof HunterEntity hunter && ModList.get().isLoaded("hunter_society") && SocietyPowerAccess.eligible(hunter)) {
            var holder = SocietyPowerAccess.holder(hunter);
            return holder != null && holder.kind() == PowerHolder.Kind.NATIVE_HUNTER ? holder : null;
        }
        return null;
    }

    public static Optional<Fragment> ownedFragment(LivingEntity actor, String monarch) {
        var owner = holder(actor); var server = actor == null ? null : actor.getServer();
        if (owner == null || !PowerPolicyServer.authorityHealthy(server)) return Optional.empty();
        var ledger = PowerPolicyServer.authorityLedger(server);
        return ledger.fragments().values().stream().filter(fragment -> fragment.available() && fragment.monarch().equals(monarch)
                        && fragment.custody().holder().filter(owner::equals).isPresent()
                        && (fragment.custody().kind() == CustodyKind.PLAYER_INVENTORY
                            || fragment.custody().kind() == CustodyKind.HUNTER_LOT))
                .sorted(Comparator.comparing(Fragment::id)).filter(fragment -> authentic(server, fragment, true)).findFirst();
    }

    /** Inspect only real original slots/lots. Unknown or malformed copies cannot authorize a debit. */
    public static boolean authentic(MinecraftServer server, Fragment fragment, boolean stored) {
        if (!PowerPolicyServer.authorityHealthy(server) || fragment == null || !fragment.available()) return false;
        var ledger = PowerPolicyServer.authorityLedger(server);
        if (!fragment.equals(ledger.fragment(fragment.id()).orElse(null)) || !available(server, fragment.custody(), stored)) return false;
        return matchesCurrent(ledger, fragment, item(server, fragment.custody(), fragment.id()))
                && physicalCopies(server, fragment.id(), fragment.custody(), null) == 1;
    }

    public static boolean matchesCurrent(AuthorityLedger ledger, Fragment fragment, ItemStack stack) {
        var mark = AuthorityFragmentItem.read(stack).orElse(null);
        if (mark == null || !mark.fragment().equals(fragment.id()) || !mark.event().equals(fragment.provenance().event())
                || !mark.monarch().equals(fragment.monarch()) || mark.revision() != fragment.revision()) return false;
        var source = ledger.transactions().get(mark.transaction());
        return source != null && source.state() == TxStatus.COMMITTED && source.kind() != TxKind.CONSUME
                && source.fragment().equals(fragment.id()) && mark.receipt().equals(source.nativeReceipt())
                && source.expectedFragmentRevision() + 1 == mark.revision() && fragment.custody().equals(source.destination());
    }

    public static Optional<Prepared> prepareTransfer(MinecraftServer server, Fragment fragment, Custody destination) {
        return prepareTransfer(server, fragment, destination, null);
    }
    /** An already funded native auction may settle after a prospective trading policy change. */
    public static Optional<Prepared> prepareFundedTransfer(MinecraftServer server, Fragment fragment, Custody destination,
                                                          AuthorityFragmentCommerce.FundedAuction funded) {
        if (funded == null) return Optional.empty();
        return prepareTransfer(server, fragment, destination, funded);
    }
    private static Optional<Prepared> prepareTransfer(MinecraftServer server, Fragment fragment, Custody destination,
                                                      AuthorityFragmentCommerce.FundedAuction funded) {
        if (fragment == null || destination == null || !authentic(server, fragment, false)) return Optional.empty();
        long revision = PowerPolicyServer.revision(server); var ledger = PowerPolicyServer.authorityLedger(server);
        if (funded != null && !funded.valid(server, fragment, destination)) return Optional.empty();
        if (!tradingAllowed(ledger, fragment.monarch(), fragment.custody(), destination)
                && funded == null) return Optional.empty();
        var original = item(server, fragment.custody(), fragment.id());
        var transaction = UUID.randomUUID(); var receipt = UUID.randomUUID(); long now = server.overworld().getGameTime();
        try {
            var next = ledger.prepareTransfer(transaction, fragment.id(), fragment.revision(), fragment.custody(), destination, now);
            if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, next)) return Optional.empty();
            var marker = new AuthorityFragmentReceipt(transaction, fragment.id(), receipt, fragment.revision() + 1, Role.RECEIVED);
            var moved = AuthorityFragmentItem.withMark(original, new AuthorityFragmentItem.Mark(fragment.id(),
                    fragment.provenance().event(), fragment.monarch(), marker.revision(), transaction, receipt));
            return Optional.of(new Prepared(next.transactions().get(transaction), marker, moved));
        } catch (IllegalArgumentException | IllegalStateException rejected) { return Optional.empty(); }
    }

    public static boolean tradingAllowed(AuthorityLedger ledger, String monarch, Custody source, Custody destination) {
        var settings = ledger.settings(); var rule = settings.npcAccess().get(monarch);
        if (rule == null) return false;
        boolean nativeParticipant = source.kind() == CustodyKind.HUNTER_LOT || destination.kind() == CustodyKind.HUNTER_LOT
                || source.kind() == CustodyKind.GUILD_LOT || destination.kind() == CustodyKind.GUILD_LOT;
        return !nativeParticipant || settings.npcFragmentOwnership() && settings.npcTrading() && rule.fragments() && rule.trading();
    }

    /** Safe denial before native mutation: both receipts are absent and the unchanged sole source still exists. */
    public static boolean cancelUnmovedTransfer(MinecraftServer server, UUID transaction) {
        if (!PowerPolicyServer.authorityHealthy(server)) return false;
        long revision = PowerPolicyServer.revision(server); var ledger = PowerPolicyServer.authorityLedger(server);
        var tx = ledger.transactions().get(transaction);
        if (tx == null || tx.state() != TxStatus.PREPARED || tx.kind() != TxKind.TRANSFER
                || receipt(server, tx.source(), transaction) != null || receipt(server, tx.destination(), transaction) != null
                || physicalCopies(server, tx.fragment(), tx.source(), tx.destination()) != 1
                || !item(server, tx.destination(), tx.fragment()).isEmpty()) return false;
        var fragment = ledger.fragment(tx.fragment()).orElse(null);
        if (fragment == null || !transaction.equals(fragment.reservation())
                || !matchesCurrent(ledger, fragment, item(server, tx.source(), tx.fragment()))) return false;
        try { return PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.cancel(transaction, server.overworld().getGameTime())); }
        catch (IllegalArgumentException | IllegalStateException rejected) { return false; }
    }

    /** The native auction owns pricing/payment; this only removes its exact, previously prepared held original. */
    public static boolean removePlayerOriginal(ServerPlayer player, ItemStack expected, AuthorityFragmentReceipt marker) {
        if (!validPlayer(player) || marker.role() != Role.REMOVED && marker.role() != Role.CONSUMED) return false;
        var tx = prepared(player.getServer(), marker.transaction());
        if (tx == null || !inventory(player.getUUID()).equals(tx.source()) || !markerMatches(tx, marker)) return false;
        int slot = matchingSlot(player, marker.fragment());
        if (slot < 0 || !ItemStack.matches(player.getInventory().getItem(slot), expected) || !recordPlayer(player, marker)) return false;
        player.getInventory().setItem(slot, ItemStack.EMPTY); player.getInventory().setChanged();
        return playerCopies(player, marker.fragment()) == 0;
    }

    /** A PREPARED receipt is mandatory before a discovered or claimed original enters an empty native slot. */
    public static boolean receivePlayerOriginal(ServerPlayer player, ItemStack incoming, AuthorityFragmentReceipt marker) {
        if (!validPlayer(player) || marker.role() != Role.ISSUED && marker.role() != Role.RECEIVED) return false;
        var tx = prepared(player.getServer(), marker.transaction());
        if (tx == null || !inventory(player.getUUID()).equals(tx.destination()) || !markerMatches(tx, marker)
                || playerCopies(player, marker.fragment()) != 0) return false;
        var fragment = PowerPolicyServer.authorityLedger(player.getServer()).fragment(marker.fragment()).orElse(null);
        if (fragment == null || !matchesDestination(fragment, tx, marker, incoming)) return false;
        int slot = emptySlot(player);
        if (slot < 0 || !recordPlayer(player, marker)) return false;
        player.getInventory().setItem(slot, incoming.copy()); player.getInventory().setChanged();
        return ItemStack.matches(player.getInventory().getItem(slot), incoming);
    }

    /** The trial owner prepares consumption only after its real attunement evidence. No item-use flag can do that. */
    public static boolean finishPreparedConsumption(LivingEntity actor, UUID transaction) {
        var holder = holder(actor); var server = actor == null ? null : actor.getServer();
        if (holder == null || !PowerPolicyServer.authorityHealthy(server)) return false;
        var tx = PowerPolicyServer.authorityLedger(server).transactions().get(transaction);
        if (tx == null || tx.kind() != TxKind.CONSUME || tx.source().holder().filter(holder::equals).isEmpty()) return false;
        if (tx.state() == TxStatus.COMMITTED) return true;
        if (tx.state() != TxStatus.PREPARED) return false;
        var prior = receipt(server, tx.source(), transaction);
        if (prior != null) return commitObserved(server, transaction);
        var ledger = PowerPolicyServer.authorityLedger(server); var fragment = ledger.fragment(tx.fragment()).orElse(null);
        var original = item(server, tx.source(), tx.fragment());
        if (fragment == null || !transaction.equals(fragment.reservation()) || !available(server, tx.source(), true)
                || !matchesCurrent(ledger, fragment, original) || physicalCopies(server, tx.fragment(), tx.source(), null) != 1) return false;
        var marker = new AuthorityFragmentReceipt(transaction, tx.fragment(), UUID.randomUUID(), tx.expectedFragmentRevision() + 1, Role.CONSUMED);
        boolean removed = actor instanceof ServerPlayer player
                ? removePlayerOriginal(player, original, marker)
                : ModList.get().isLoaded("hunter_society") && AuthorityFragmentCommerce.consume(server, tx.source(), original, marker);
        return removed && commitObserved(server, transaction);
    }

    /** Replay reconciliation observes native effects; it never recreates a missing item or repeats a payment. */
    public static boolean commitObserved(MinecraftServer server, UUID transaction) {
        if (!PowerPolicyServer.authorityHealthy(server)) return false;
        long revision = PowerPolicyServer.revision(server); var ledger = PowerPolicyServer.authorityLedger(server);
        var tx = ledger.transactions().get(transaction);
        if (tx == null || tx.state() == TxStatus.CANCELLED) return false;
        if (tx.state() == TxStatus.COMMITTED) { clearNativeLotReceipts(server, tx); return true; }
        var fragment = ledger.fragment(tx.fragment()).orElse(null);
        if (fragment == null || !transaction.equals(fragment.reservation())) return false;
        var marker = receipt(server, tx.kind() == TxKind.CONSUME ? tx.source() : tx.destination(), transaction);
        if (marker == null || !markerMatches(tx, marker)) return false;
        if (tx.kind() == TxKind.CONSUME) {
            if (marker.role() != Role.CONSUMED || !sourceRemoved(server, tx, marker)
                    || physicalCopies(server, tx.fragment(), tx.source(), null) != 0) return false;
        } else {
            if (marker.role() != (tx.kind() == TxKind.ISSUE ? Role.ISSUED : Role.RECEIVED)
                    || !matchesDestination(fragment, tx, marker, item(server, tx.destination(), tx.fragment()))
                    || physicalCopies(server, tx.fragment(), tx.source(), tx.destination()) != 1
                    || tx.kind() == TxKind.TRANSFER && !sourceRemoved(server, tx, marker)) return false;
        }
        // Independent native saves can fail between owners. Keep the PREPARED reservation on any uncertainty.
        if (tx.source() != null && !checkpoint(server, tx.source())
                || tx.destination() != null && !checkpoint(server, tx.destination())) return false;
        if (revision != PowerPolicyServer.revision(server) || ledger != PowerPolicyServer.authorityLedger(server)) return false;
        try {
            var next = ledger.commit(transaction, marker.receipt(), server.overworld().getGameTime());
            if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, next)) return false;
            clearNativeLotReceipts(server, next.transactions().get(transaction)); return true;
        } catch (IllegalArgumentException | IllegalStateException rejected) { return false; }
    }

    private static boolean sourceRemoved(MinecraftServer server, Transaction tx, AuthorityFragmentReceipt destination) {
        var source = tx.source();
        if (source == null) return tx.kind() == TxKind.ISSUE;
        var marker = receipt(server, source, tx.id());
        if (marker == null || !markerMatches(tx, marker) || !marker.receipt().equals(destination.receipt())) return false;
        if (source.kind() == CustodyKind.PLAYER_INVENTORY) {
            var player = player(server, source);
            return player != null && playerCopies(player, tx.fragment()) == 0
                    && marker.role() == (tx.kind() == TxKind.CONSUME ? Role.CONSUMED : Role.REMOVED);
        }
        return ModList.get().isLoaded("hunter_society") && AuthorityFragmentCommerce.sourceRemoved(server, tx, marker);
    }

    private static boolean matchesDestination(Fragment fragment, Transaction tx, AuthorityFragmentReceipt marker, ItemStack stack) {
        var mark = AuthorityFragmentItem.read(stack).orElse(null);
        return mark != null && mark.fragment().equals(fragment.id()) && mark.event().equals(fragment.provenance().event())
                && mark.monarch().equals(fragment.monarch()) && mark.transaction().equals(tx.id())
                && mark.receipt().equals(marker.receipt()) && mark.revision() == tx.expectedFragmentRevision() + 1;
    }

    private static boolean markerMatches(Transaction tx, AuthorityFragmentReceipt marker) {
        return tx.id().equals(marker.transaction()) && tx.fragment().equals(marker.fragment())
                && tx.expectedFragmentRevision() != Long.MAX_VALUE && marker.revision() == tx.expectedFragmentRevision() + 1;
    }

    public static Transaction prepared(MinecraftServer server, UUID id) {
        if (!PowerPolicyServer.authorityHealthy(server)) return null;
        var tx = PowerPolicyServer.authorityLedger(server).transactions().get(id);
        return tx != null && tx.state() == TxStatus.PREPARED ? tx : null;
    }

    public static ItemStack item(MinecraftServer server, Custody custody, UUID fragment) {
        if (custody == null) return ItemStack.EMPTY;
        if (custody.kind() != CustodyKind.PLAYER_INVENTORY)
            return ModList.get().isLoaded("hunter_society") ? AuthorityFragmentCommerce.item(server, custody, fragment) : ItemStack.EMPTY;
        var player = player(server, custody); int slot = player == null ? -1 : matchingSlot(player, fragment);
        return slot < 0 ? ItemStack.EMPTY : player.getInventory().getItem(slot).copy();
    }

    public static int physicalCopies(MinecraftServer server, UUID fragment, Custody first, Custody second) {
        int count = ModList.get().isLoaded("hunter_society") ? AuthorityFragmentCommerce.copies(server, fragment) : 0;
        if (count < 0) return -1;
        var owners = new HashSet<UUID>();
        for (var custody : new Custody[]{first, second}) if (custody != null && custody.kind() == CustodyKind.PLAYER_INVENTORY && owners.add(custody.owner())) {
            var player = player(server, custody); if (player == null) return -1;
            count += playerCopies(player, fragment);
        }
        return count;
    }

    public static int stackCopies(ItemStack stack, UUID fragment) {
        if (stack == null || stack.isEmpty()) return 0;
        var mark = AuthorityFragmentItem.read(stack.copyWithCount(1)).orElse(null);
        return mark != null && mark.fragment().equals(fragment) ? stack.getCount() : 0;
    }

    private static int playerCopies(ServerPlayer player, UUID fragment) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) count += stackCopies(player.getInventory().getItem(slot), fragment);
        count += stackCopies(player.containerMenu.getCarried(), fragment);
        return count;
    }
    private static int matchingSlot(ServerPlayer player, UUID fragment) {
        if (playerCopies(player, fragment) != 1) return -1;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            if (stackCopies(player.getInventory().getItem(slot), fragment) == 1) return slot;
        return -1;
    }
    public static int emptySlot(ServerPlayer player) {
        if (!validPlayer(player)) return -1;
        for (int slot = 0; slot < 36; slot++) if (player.getInventory().getItem(slot).isEmpty()) return slot;
        return -1;
    }
    private static boolean validPlayer(ServerPlayer player) {
        return player != null && holder(player) != null && player.containerMenu.getCarried().isEmpty();
    }
    private static ServerPlayer player(MinecraftServer server, Custody custody) {
        return custody != null && custody.kind() == CustodyKind.PLAYER_INVENTORY && custody.owner().equals(custody.container())
                ? server.getPlayerList().getPlayer(custody.owner()) : null;
    }
    private static boolean available(MinecraftServer server, Custody custody, boolean stored) {
        return custody.kind() == CustodyKind.PLAYER_INVENTORY ? validPlayer(player(server, custody))
                : ModList.get().isLoaded("hunter_society") && AuthorityFragmentCommerce.available(server, custody, stored);
    }
    private static boolean checkpoint(MinecraftServer server, Custody custody) {
        return custody.kind() == CustodyKind.PLAYER_INVENTORY ? AuthorityNativeCheckpoint.player(player(server, custody))
                : ModList.get().isLoaded("hunter_society") && AuthorityFragmentCommerce.checkpoint(server);
    }

    public static AuthorityFragmentReceipt receipt(MinecraftServer server, Custody custody, UUID transaction) {
        if (custody == null) return null;
        if (custody.kind() != CustodyKind.PLAYER_INVENTORY)
            return ModList.get().isLoaded("hunter_society") ? AuthorityFragmentCommerce.receipt(server, custody, transaction) : null;
        var player = player(server, custody); if (player == null) return null;
        var root = receipts(player); if (root == null || !root.contains(transaction.toString(), Tag.TAG_COMPOUND)) return null;
        try { return AuthorityFragmentReceiptNbt.read(root.getCompound(transaction.toString())); }
        catch (IllegalArgumentException malformed) { return null; }
    }

    private static CompoundTag receipts(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(PLAYER_RECEIPTS)) return new CompoundTag();
        if (!data.contains(PLAYER_RECEIPTS, Tag.TAG_COMPOUND)) return null;
        var root = data.getCompound(PLAYER_RECEIPTS);
        if (root.getAllKeys().size() > MAX_PLAYER_RECEIPTS) return null;
        try {
            for (var key : root.getAllKeys()) if (!root.contains(key, Tag.TAG_COMPOUND)
                    || !UUID.fromString(key).equals(AuthorityFragmentReceiptNbt.read(root.getCompound(key)).transaction())) return null;
            return root.copy();
        } catch (IllegalArgumentException malformed) { return null; }
    }
    private static boolean recordPlayer(ServerPlayer player, AuthorityFragmentReceipt receipt) {
        var root = receipts(player); if (root == null) return false;
        var key = receipt.transaction().toString(); var encoded = AuthorityFragmentReceiptNbt.write(receipt);
        if (root.contains(key)) return root.get(key).equals(encoded);
        var ledger = PowerPolicyServer.authorityLedger(player.getServer());
        for (var old : List.copyOf(root.getAllKeys())) {
            var tx = ledger.transactions().get(UUID.fromString(old));
            if (tx != null && tx.state() != TxStatus.PREPARED) root.remove(old);
        }
        if (root.getAllKeys().size() >= MAX_PLAYER_RECEIPTS) return false;
        root.put(key, encoded); player.getPersistentData().put(PLAYER_RECEIPTS, root); return true;
    }
    private static void clearNativeLotReceipts(MinecraftServer server, Transaction tx) {
        if (ModList.get().isLoaded("hunter_society")) AuthorityFragmentCommerce.clearCommittedReceipts(server, tx);
    }

    @SubscribeEvent public static void playerReturned(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reconcileAvailable(player.getServer(), player.getUUID());
    }
    @SubscribeEvent public static void serverStarted(ServerStartedEvent event) { reconcileAvailable(event.getServer(), null); }
    private static void reconcileAvailable(MinecraftServer server, UUID player) {
        if (!PowerPolicyServer.authorityHealthy(server)) return;
        if (ModList.get().isLoaded("hunter_society")) AuthorityFragmentCommerce.reconcileCommittedReceipts(server);
        var pending = new ArrayList<>(PowerPolicyServer.authorityLedger(server).transactions().values().stream()
                .filter(tx -> tx.state() == TxStatus.PREPARED).sorted(Comparator.comparing(Transaction::id)).toList());
        for (var tx : pending) {
            if (player != null && !(tx.source() != null && tx.source().owner().equals(player))
                    && !(tx.destination() != null && tx.destination().owner().equals(player))) continue;
            commitObserved(server, tx.id());
        }
    }
}
