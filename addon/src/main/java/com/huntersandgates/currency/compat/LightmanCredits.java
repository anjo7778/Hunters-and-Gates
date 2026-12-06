package com.huntersandgates.currency.compat;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Optional, bank-only World Credits authority for the exact tested Lightman's Currency release.
 * No wallet scan, shadow balance, administrative money grant, or System Gold conversion is performed.
 * A caller crediting this account must already own/debit the matching counterparty funds.
 */
public final class LightmanCredits {
    private LightmanCredits() {}
    public static final String MOD_ID = "lightmanscurrency";
    public static final String VERSION = "1.21-2.3.0.6";
    public static final String CHAIN = "main";
    public static final long MAX_BALANCE = ExactCreditsTransaction.MAX_BALANCE;
    public static final long NATIVE_EXACT_MAXIMUM = 214_748_364_799_999L;

    public static boolean available(ServerPlayer player) {
        if (!contextAvailable(player)) return false;
        try { return Native.account(player) != null; }
        catch (RuntimeException | LinkageError unavailable) { return false; }
    }

    public static long balance(ServerPlayer player) {
        if (!contextAvailable(player)) return 0;
        try {
            var account = Native.account(player);
            return account == null ? 0 : account.balance();
        } catch (RuntimeException | LinkageError unavailable) { return 0; }
    }

    public static boolean canAdd(ServerPlayer player, long amount) { return canChange(player, amount, true); }
    public static boolean canSpend(ServerPlayer player, long amount) { return canChange(player, amount, false); }
    public static boolean add(ServerPlayer player, long amount) { return change(player, amount, true); }
    public static boolean spend(ServerPlayer player, long amount) { return change(player, amount, false); }

    private static boolean canChange(ServerPlayer player, long amount, boolean credit) {
        if (!contextAvailable(player)) return false;
        try { return ExactCreditsTransaction.canApply(Native.account(player), amount, credit); }
        catch (RuntimeException | LinkageError unavailable) { return false; }
    }

    private static boolean change(ServerPlayer player, long amount, boolean credit) {
        if (!contextAvailable(player)) return false;
        // Native API resolution happens before mutation; a failed rollback must remain an error.
        final ExactCreditsTransaction.Account account;
        try { account = Native.account(player); }
        catch (RuntimeException | LinkageError unavailable) { return false; }
        return ExactCreditsTransaction.apply(account, amount, credit);
    }

    private static boolean contextAvailable(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()) return false;
        var mods = ModList.get();
        return mods != null && mods.getModContainerById(MOD_ID)
                .map(mod -> VERSION.equals(mod.getModInfo().getVersion().toString())).orElse(false);
    }

    /** Isolates every typed optional API reference until the exact mod is present. */
    private static final class Native {
        private static final Map<String,Long> EXPECTED_COINS = expectedCoins();

        private static Map<String,Long> expectedCoins() {
            var result = new LinkedHashMap<String,Long>();
            long value = 1;
            for (String metal : new String[]{"copper", "iron", "gold", "emerald", "diamond", "netherite"}) {
                result.put(MOD_ID + ":coin_" + metal, value);
                result.put(MOD_ID + ":coinpile_" + metal, value * 9);
                result.put(MOD_ID + ":coinblock_" + metal, value * 36);
                value *= 10;
            }
            return Map.copyOf(result);
        }

        private static boolean validChain() {
            var chain = io.github.lightman314.lightmanscurrency.api.money.coins.CoinAPI.getApi().ChainData(CHAIN);
            if (chain == null || !CHAIN.equals(chain.chain) || chain.isEvent || chain.getCoreChain().size() != 6) return false;
            var actual = new LinkedHashMap<String,Long>();
            for (var coin : chain.getAllEntries(true))
                if (actual.put(BuiltInRegistries.ITEM.getKey(coin.getCoin()).toString(), coin.getCoreValue()) != null) return false;
            if (!EXPECTED_COINS.equals(actual)) return false;
            long value = 1;
            for (int i = 0; i < 6; i++) {
                var coin = chain.getCoreChain().get(i);
                String id = MOD_ID + ":coin_" + new String[]{"copper", "iron", "gold", "emerald", "diamond", "netherite"}[i];
                if (!BuiltInRegistries.ITEM.getKey(coin.getCoin()).toString().equals(id) || coin.getCoreValue() != value) return false;
                value *= 10;
            }
            return true;
        }

        static NativeAccount account(ServerPlayer player) {
            if (!validChain()) return null;
            var reference = io.github.lightman314.lightmanscurrency.api.money.bank.reference.builtin.PlayerBankReference.of(player.getUUID());
            if (!reference.allowedAccess(player)) return null;
            var nativeAccount = reference.get(); // Native LC creates only an empty account if none exists.
            if (nativeAccount == null || nativeAccount.isClient()) return null;
            var result = new NativeAccount(nativeAccount);
            long value = result.balance();
            return value >= 0 && value <= MAX_BALANCE && result.represents(value) ? result : null;
        }

        private static final class NativeAccount implements ExactCreditsTransaction.Account {
            private final io.github.lightman314.lightmanscurrency.api.money.bank.IBankAccount account;
            private final String moneyType;

            NativeAccount(io.github.lightman314.lightmanscurrency.api.money.bank.IBankAccount account) {
                this.account = account;
                this.moneyType = value(1).getUniqueName();
            }

            private static io.github.lightman314.lightmanscurrency.api.money.value.MoneyValue value(long amount) {
                return io.github.lightman314.lightmanscurrency.api.money.value.builtin.CoinValue.fromNumber(CHAIN, amount);
            }

            @Override public long balance() {
                var stored = account.getMoneyStorage().valueOf(moneyType);
                if (stored.isEmpty()) return 0;
                if (!(stored instanceof io.github.lightman314.lightmanscurrency.api.money.value.builtin.CoinValue coins)
                        || !CHAIN.equals(coins.getChain()) || coins.isInvalid() || coins.isFree()) return -1;
                long amount = stored.getCoreValue();
                return amount >= 0 && amount <= MAX_BALANCE ? amount : -1;
            }

            @Override public boolean represents(long amount) {
                if (amount < 0 || amount > MAX_BALANCE || amount > NATIVE_EXACT_MAXIMUM) return false;
                var money = value(amount);
                return money.getCoreValue() == amount && (amount == 0 || money.getUniqueName().equals(moneyType));
            }

            @Override public boolean change(long amount, boolean credit, boolean simulate) {
                var money = value(amount);
                if (credit) return account.insertMoney(money, simulate).isEmpty();
                if (simulate) return account.extractMoney(money, true).isEmpty();
                var taken = account.withdrawMoney(money);
                return taken.sameType(money) && taken.getCoreValue() == amount;
            }

            @Override public Object checkpoint() { return account.getMoneyStorage().save().copy(); }

            @Override public void restore(Object checkpoint) {
                account.getMoneyStorage().load(((ListTag) checkpoint).copy());
                account.markDirty();
            }
        }
    }
}
