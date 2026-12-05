package com.huntersandgates.currency;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.currency.compat.LightmanCredits;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One persisted public-money authority. Legacy mode delegates unchanged; Credits never fall back to Gold. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class WorldCredits {
    public static final long MAX_BALANCE = CreditsLedger.MAX_BALANCE;
    public static final String UNIT = WorldCreditsSavedData.UNIT;
    public static final String PERMIT_UNIT_TAG = "huntersgates:permit_currency";
    private WorldCredits() {}
    private static WorldCreditsSavedData present(MinecraftServer server) {
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<WorldCreditsSavedData>(WorldCreditsSavedData::unreadableFile, WorldCreditsSavedData::load, null);
        var saved = storage.get(factory, WorldCreditsSavedData.NAME);
        if (saved != null) return saved;
        var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
        if (Files.exists(directory.resolve(WorldCreditsSavedData.NAME + ".dat"))
                || Files.exists(directory.resolve(WorldCreditsSavedData.NAME + ".dat_old"))) {
            saved = WorldCreditsSavedData.unreadableFile();
            storage.set(WorldCreditsSavedData.NAME, saved);
        }
        return saved;
    }
    public static WorldCreditsSavedData data(MinecraftServer server) {
        requireThread(server);
        var saved = present(server);
        if (saved == null) {
            saved = new WorldCreditsSavedData(WorldCurrencyConfig.selected());
            server.overworld().getDataStorage().set(WorldCreditsSavedData.NAME, saved);
        }
        return saved;
    }
    /**
     * Apply an explicit native new-world creation choice before the first public payment.
     * The caller must establish that the choice belongs to this newly created world. This is
     * deliberately not a migration API: a different, corrupt or unreadable marker is never replaced.
     */
    public static boolean initializeFreshWorld(MinecraftServer server, CreditsLedger.Backend requested) {
        requireThread(server);
        if (!CurrencySelection.acceptsFreshSelection(WorldCurrencyConfig.BACKEND.get(), requested)) return false;
        var existing = present(server);
        if (existing != null) return compatible(existing) && existing.ledger().backend() == requested;
        server.overworld().getDataStorage().set(WorldCreditsSavedData.NAME, new WorldCreditsSavedData(requested));
        return true;
    }
    private static boolean compatible(WorldCreditsSavedData saved) {
        return saved.healthy() && saved.usable(WorldCurrencyConfig.configuredFor(saved.ledger().backend()));
    }
    /** Only this healthy, matching mode may reach the unchanged native public wallet. */
    public static boolean legacyActive(MinecraftServer server) {
        if (server == null || !server.isSameThread()) return false;
        var saved = data(server);
        return compatible(saved) && saved.ledger().backend() == CreditsLedger.Backend.LEGACY;
    }
    /** Invalid/mismatched states also intercept native calls, so corruption cannot expose System Gold. */
    public static boolean usesCredits(MinecraftServer server) { return !legacyActive(server); }
    public static boolean usesCredits(ServerPlayer player) { return !onThread(player) || usesCredits(player.getServer()); }
    /** Presentation follows the saved authority even when mismatched configuration pauses payments. */
    public static boolean displaysCredits(MinecraftServer server) {
        if (server == null || !server.isSameThread()) return true;
        var saved = data(server);
        return !saved.healthy() || saved.ledger().backend() != CreditsLedger.Backend.LEGACY;
    }
    public static boolean displaysCredits(ServerPlayer player) { return !onThread(player) || displaysCredits(player.getServer()); }
    public static String unitLabel(MinecraftServer server) { return displaysCredits(server) ? "Credits" : "Gold"; }
    public static String unitLabel(ServerPlayer player) { return displaysCredits(player) ? "Credits" : "Gold"; }
    public static String unitShort(ServerPlayer player) { return displaysCredits(player) ? "Cr" : "Gold"; }
    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Credits require the owning server thread");
    }
    private static boolean onThread(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread();
    }
    public static boolean available(ServerPlayer player) {
        if (!onThread(player)) return false;
        var saved = data(player.getServer());
        if (!compatible(saved)) return false;
        if (saved.ledger().backend() == CreditsLedger.Backend.LEGACY) return Legacy.available(player);
        return saved.ledger().backend() == CreditsLedger.Backend.BUILTIN
                || ModList.get().isLoaded("lightmanscurrency") && LightmanCredits.available(player);
    }
    public static String status(ServerPlayer player) {
        if (!onThread(player)) return "Credits require the owning server thread.";
        var saved = data(player.getServer());
        if (!saved.healthy()) return "Credits data is unreadable and preserved; payments are paused.";
        if (!compatible(saved)) return "Currency selection differs from this world's saved authority; payments are paused.";
        if (saved.ledger().backend() == CreditsLedger.Backend.LEGACY)
            return available(player) ? "This world preserves its existing native Gold wallet and pending payments."
                    : "This world's native public wallet is unavailable; payments are paused.";
        if (!available(player)) return "The selected Credits backend is unavailable; payments are paused.";
        return "Credits are separate from private System Gold. Legacy Gold-funded payments are not automatically migrated.";
    }
    public static long balance(ServerPlayer player) {
        if (!available(player)) return 0;
        var saved = data(player.getServer());
        if (saved.ledger().backend() == CreditsLedger.Backend.LEGACY) return Legacy.balance(player);
        long value = saved.ledger().backend() == CreditsLedger.Backend.BUILTIN
                ? saved.ledger().balance(player.getUUID()) : LightmanCredits.balance(player);
        return CreditsLedger.validAmount(value) ? value : 0;
    }
    public static boolean canAdd(ServerPlayer player, long amount) {
        if (!CreditsLedger.validAmount(amount) || !available(player)) return false;
        var saved = data(player.getServer());
        if (saved.ledger().backend() == CreditsLedger.Backend.LEGACY) return true;
        return saved.ledger().backend() == CreditsLedger.Backend.BUILTIN
                ? saved.ledger().canAdd(player.getUUID(), amount) : LightmanCredits.canAdd(player, amount);
    }
    public static boolean canSpend(ServerPlayer player, long amount) {
        if (!CreditsLedger.validAmount(amount) || !available(player)) return false;
        var saved = data(player.getServer());
        if (saved.ledger().backend() == CreditsLedger.Backend.LEGACY) return Legacy.canSpend(player, amount);
        return saved.ledger().backend() == CreditsLedger.Backend.BUILTIN
                ? saved.ledger().canSpend(player.getUUID(), amount) : LightmanCredits.canSpend(player, amount);
    }
    public static boolean add(ServerPlayer player, long amount) {
        if (!canAdd(player, amount)) return false;
        var saved = data(player.getServer());
        if (saved.ledger().backend() == CreditsLedger.Backend.LEGACY) return Legacy.add(player, amount);
        if (saved.ledger().backend() != CreditsLedger.Backend.BUILTIN) return LightmanCredits.add(player, amount);
        boolean applied = saved.ledger().add(player.getUUID(), amount);
        if (applied && amount > 0) saved.setDirty(); return applied;
    }
    public static boolean spend(ServerPlayer player, long amount) {
        if (!canSpend(player, amount)) return false;
        var saved = data(player.getServer());
        if (saved.ledger().backend() == CreditsLedger.Backend.LEGACY) return Legacy.spend(player, amount);
        if (saved.ledger().backend() != CreditsLedger.Backend.BUILTIN) return LightmanCredits.spend(player, amount);
        boolean applied = saved.ledger().spend(player.getUUID(), amount);
        if (applied && amount > 0) saved.setDirty(); return applied;
    }
    /** Reserves no funds. The native action must retain its source/claim if this preflight fails. */
    public static boolean canReceiveNativePayout(ServerPlayer player, CreditsLedger.Receipt receipt) {
        return usesCredits(player) && receipt.owner().equals(player.getUUID()) && !receipt.paid() && canAdd(player, receipt.amount())
                && data(player.getServer()).ledger().canSettleReceipt()
                && data(player.getServer()).ledger().canRecord(receipt);
    }
    /** Native caller has committed ownership. Unexpected backend rejection becomes a durable Credits claim. */
    public static boolean receiveNativePayout(ServerPlayer player, CreditsLedger.Receipt receipt) {
        requireThread(player.getServer());
        if (!usesCredits(player)) throw new IllegalStateException("Legacy native payouts cannot create Credits receipts");
        if (!receipt.owner().equals(player.getUUID()) || receipt.paid()) throw new IllegalArgumentException("Invalid native payout owner");
        var saved = data(player.getServer()); var ledger = saved.ledger();
        var existing = ledger.receipt(receipt.id());
        if (existing != null) {
            if (!existing.owner().equals(receipt.owner()) || existing.amount() != receipt.amount())
                throw new IllegalStateException("Native Credits receipt changed identity");
            return existing.paid();
        }
        if (!ledger.canRecord(receipt)) throw new IllegalStateException("Native Credits receipt capacity was not preflighted");
        boolean paid = ledger.canSettleReceipt() && add(player, receipt.amount());
        if (!ledger.record(new CreditsLedger.Receipt(receipt.id(), receipt.owner(), receipt.amount(), receipt.reason(), paid)))
            throw new IllegalStateException("Native Credits receipt changed during settlement");
        saved.setDirty();
        if (!paid) LogUtils.getLogger().warn("Retained native Credits payout {} for retry", receipt.id());
        return paid;
    }
    public static int claimPending(ServerPlayer player) {
        if (!usesCredits(player) || !available(player)) return 0;
        var saved = data(player.getServer()); int paid = 0;
        for (var receipt : saved.ledger().pending(player.getUUID()).stream().limit(16).toList()) {
            if (!saved.ledger().canSettleReceipt()) break;
            if (!canAdd(player, receipt.amount()) || !add(player, receipt.amount())) continue;
            if (!saved.ledger().markPaid(receipt.id())) throw new IllegalStateException("Paid Credits receipt lost its owner");
            saved.setDirty(); paid++;
        }
        return paid;
    }
    /** Optional Society types are linked only in LEGACY worlds that actually have the provider. */
    private static final class Legacy {
        private static boolean available(ServerPlayer player) {
            return ModList.get().isLoaded("hunter_society") && Native.available(player);
        }
        private static long balance(ServerPlayer player) { return Native.balance(player); }
        private static boolean canSpend(ServerPlayer player, long amount) { return Native.canSpend(player, amount); }
        private static boolean add(ServerPlayer player, long amount) { return Native.add(player, amount); }
        private static boolean spend(ServerPlayer player, long amount) { return Native.spend(player, amount); }
        private static final class Native {
            private static java.util.Optional<net.solocraft.network.SololevelingModVariables.PlayerVariables> variables(ServerPlayer player) {
                var result = player.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
                return result == null ? java.util.Optional.empty() : result;
            }
            private static boolean available(ServerPlayer player) { return variables(player).isPresent(); }
            private static long balance(ServerPlayer player) { return com.nexshey.huntersociety.market.PlayerGuildFunds.balance(player); }
            private static boolean canSpend(ServerPlayer player, long amount) {
                return variables(player).filter(value -> value.golds + 0.0001D >= amount).isPresent();
            }
            private static boolean add(ServerPlayer player, long amount) { return com.nexshey.huntersociety.market.PlayerGuildFunds.add(player, amount); }
            private static boolean spend(ServerPlayer player, long amount) { return com.nexshey.huntersociety.market.PlayerGuildFunds.spend(player, amount); }
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.overworld().getGameTime() % 200 != 0) return;
        for (var player : server.getPlayerList().getPlayers().stream().limit(128).toList()) claimPending(player);
    }
}
