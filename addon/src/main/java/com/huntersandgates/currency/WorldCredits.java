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

/** One player Credits authority per world. No capability lookup, Gold conversion, or optional-mod fallback. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class WorldCredits {
    public static final long MAX_BALANCE = CreditsLedger.MAX_BALANCE;
    public static final String UNIT = WorldCreditsSavedData.UNIT;
    public static final String PERMIT_UNIT_TAG = "huntersgates:permit_currency";
    private WorldCredits() {}
    public static WorldCreditsSavedData data(MinecraftServer server) {
        requireThread(server);
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<WorldCreditsSavedData>(WorldCreditsSavedData::unreadableFile, WorldCreditsSavedData::load, null);
        var saved = storage.get(factory, WorldCreditsSavedData.NAME);
        if (saved == null) {
            var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
            if (Files.exists(directory.resolve(WorldCreditsSavedData.NAME + ".dat"))
                    || Files.exists(directory.resolve(WorldCreditsSavedData.NAME + ".dat_old")))
                saved = WorldCreditsSavedData.unreadableFile();
            else saved = new WorldCreditsSavedData(WorldCurrencyConfig.selected());
            storage.set(WorldCreditsSavedData.NAME, saved);
        }
        return saved;
    }
    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Credits require the owning server thread");
    }
    private static boolean onThread(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread();
    }
    public static boolean available(ServerPlayer player) {
        if (!onThread(player)) return false;
        var saved = data(player.getServer());
        if (!saved.usable(WorldCurrencyConfig.selected())) return false;
        return saved.ledger().backend() == CreditsLedger.Backend.BUILTIN
                || ModList.get().isLoaded("lightmanscurrency") && LightmanCredits.available(player);
    }
    public static String status(ServerPlayer player) {
        if (!onThread(player)) return "Credits require the owning server thread.";
        var saved = data(player.getServer());
        if (!saved.healthy()) return "Credits data is unreadable and preserved; payments are paused.";
        if (!saved.usable(WorldCurrencyConfig.selected())) return "Credits backend differs from this world's saved backend; payments are paused.";
        if (!available(player)) return "The selected Credits backend is unavailable; payments are paused.";
        return "Credits are separate from private System Gold. Legacy Gold-funded payments are not automatically migrated.";
    }
    public static long balance(ServerPlayer player) {
        if (!available(player)) return 0;
        var saved = data(player.getServer());
        long value = saved.ledger().backend() == CreditsLedger.Backend.BUILTIN
                ? saved.ledger().balance(player.getUUID()) : LightmanCredits.balance(player);
        return CreditsLedger.validAmount(value) ? value : 0;
    }
    public static boolean canAdd(ServerPlayer player, long amount) {
        if (!CreditsLedger.validAmount(amount) || !available(player)) return false;
        var saved = data(player.getServer());
        return saved.ledger().backend() == CreditsLedger.Backend.BUILTIN
                ? saved.ledger().canAdd(player.getUUID(), amount) : LightmanCredits.canAdd(player, amount);
    }
    public static boolean canSpend(ServerPlayer player, long amount) {
        if (!CreditsLedger.validAmount(amount) || !available(player)) return false;
        var saved = data(player.getServer());
        return saved.ledger().backend() == CreditsLedger.Backend.BUILTIN
                ? saved.ledger().canSpend(player.getUUID(), amount) : LightmanCredits.canSpend(player, amount);
    }
    public static boolean add(ServerPlayer player, long amount) {
        if (!canAdd(player, amount)) return false;
        var saved = data(player.getServer());
        if (saved.ledger().backend() != CreditsLedger.Backend.BUILTIN) return LightmanCredits.add(player, amount);
        boolean applied = saved.ledger().add(player.getUUID(), amount);
        if (applied && amount > 0) saved.setDirty(); return applied;
    }
    public static boolean spend(ServerPlayer player, long amount) {
        if (!canSpend(player, amount)) return false;
        var saved = data(player.getServer());
        if (saved.ledger().backend() != CreditsLedger.Backend.BUILTIN) return LightmanCredits.spend(player, amount);
        boolean applied = saved.ledger().spend(player.getUUID(), amount);
        if (applied && amount > 0) saved.setDirty(); return applied;
    }
    /** Reserves no funds. The native action must retain its source/claim if this preflight fails. */
    public static boolean canReceiveNativePayout(ServerPlayer player, CreditsLedger.Receipt receipt) {
        return receipt.owner().equals(player.getUUID()) && !receipt.paid() && canAdd(player, receipt.amount())
                && data(player.getServer()).ledger().canSettleReceipt()
                && data(player.getServer()).ledger().canRecord(receipt);
    }
    /** Native caller has committed ownership. Unexpected backend rejection becomes a durable Credits claim. */
    public static boolean receiveNativePayout(ServerPlayer player, CreditsLedger.Receipt receipt) {
        requireThread(player.getServer());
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
        if (!available(player)) return 0;
        var saved = data(player.getServer()); int paid = 0;
        for (var receipt : saved.ledger().pending(player.getUUID()).stream().limit(16).toList()) {
            if (!saved.ledger().canSettleReceipt()) break;
            if (!canAdd(player, receipt.amount()) || !add(player, receipt.amount())) continue;
            if (!saved.ledger().markPaid(receipt.id())) throw new IllegalStateException("Paid Credits receipt lost its owner");
            saved.setDirty(); paid++;
        }
        return paid;
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.overworld().getGameTime() % 200 != 0) return;
        for (var player : server.getPlayerList().getPlayers().stream().limit(128).toList()) claimPending(player);
    }
}
