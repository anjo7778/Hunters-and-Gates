package com.huntersandgates.destruction;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Conserved native funding for an already-authorized repair. The caller owns its saved journal,
 * conflict checks and receipt deduplication. These synchronous operations are not a crash-atomic
 * transaction across Minecraft's player, chunk and saved-data files.
 */
public final class DestructionFunding {
    public static final long MAX_WALLET = 9_007_199_254_740_991L;
    public record PublicQuote(UUID journalId, String dimension, long position, String facilityId,
                              String workshopId, int country, long propertyVersion, long fee, long quotedTick) {
        public PublicQuote {
            Objects.requireNonNull(journalId); Objects.requireNonNull(dimension);
            Objects.requireNonNull(facilityId); Objects.requireNonNull(workshopId);
            if (dimension.isBlank() || dimension.length() > 256 || facilityId.isBlank() || facilityId.length() > 128
                    || workshopId.isBlank() || workshopId.length() > 128 || country < 0 || propertyVersion < 0
                    || fee != 1 || quotedTick < 0) throw new IllegalArgumentException("Invalid native public repair quote");
        }
    }
    public record Receipt(boolean restored, long charged, boolean refundPending, String reason) {
        public Receipt {
            if (charged < 0 || charged > MAX_WALLET || reason == null || reason.isBlank()
                    || restored && refundPending || refundPending && charged == 0)
                throw new IllegalArgumentException("Invalid reconstruction receipt");
        }
    }
    private static volatile boolean walletDiscovered;
    private static WalletAccess walletAccess;
    private record WorkshopKey(int country, int city) {}
    private record WorkshopCache(long tick, Map<WorkshopKey,String> selected) {}
    private static final Map<MinecraftServer,WorkshopCache> WORKSHOPS = new WeakHashMap<>();
    private DestructionFunding() {}

    public static boolean available() { return wallet() != null; }
    /** Empty is unavailable, not a zero balance. */
    public static OptionalLong balance(ServerPlayer player) {
        if (!validPlayer(player)) return OptionalLong.empty();
        var api = wallet(); if (api == null) return OptionalLong.empty();
        try {
            Object value = api.balance.invoke(null,player);
            if (!(value instanceof Number amount) || amount.longValue() < 0 || amount.longValue() > MAX_WALLET)
                return OptionalLong.empty();
            return OptionalLong.of(amount.longValue());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return OptionalLong.empty(); }
    }
    public static boolean spend(ServerPlayer player, long amount) {
        var current = balance(player); var api = wallet();
        if (api == null || amount <= 0 || amount > MAX_WALLET || current.isEmpty() || current.getAsLong() < amount) return false;
        try { return Boolean.TRUE.equals(api.spend.invoke(null,player,amount)); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return false; }
    }
    /** A failed refund must remain in the caller's saved receipt; it must not trigger another debit. */
    public static boolean refund(ServerPlayer player, long amount) {
        var current = balance(player); var api = wallet();
        if (api == null || amount <= 0 || amount > MAX_WALLET || current.isEmpty()
                || current.getAsLong() > MAX_WALLET - amount) return false;
        try { return Boolean.TRUE.equals(api.add.invoke(null,player,amount)); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return false; }
    }

    public static Receipt restorePlayer(ServerPlayer player, long fee, BooleanSupplier restore) {
        return restorePlayer(player,fee,() -> true,restore);
    }
    /** Eligibility and journal ownership are checked before reserving any native wallet money. */
    public static Receipt restorePlayer(ServerPlayer player, long fee, BooleanSupplier stillOwnsJournal, BooleanSupplier restore) {
        return restorePlayer(player,fee,stillOwnsJournal,restore,() -> true);
    }
    /** The caller can retain a debit when a failed write cannot safely be rolled back. */
    public static Receipt restorePlayer(ServerPlayer player, long fee, BooleanSupplier stillOwnsJournal,
                                        BooleanSupplier restore, BooleanSupplier refundAllowed) {
        if (!validPlayer(player) || stillOwnsJournal == null || restore == null || refundAllowed == null
                || fee < 1 || fee > MAX_WALLET) return denied("invalid_request");
        if (!stillOwnsJournal.getAsBoolean()) return denied("journal_conflict");
        return receipt(DestructionPaymentRules.execute(fee,() -> spend(player,fee),
                () -> refundAllowed.getAsBoolean() && refund(player,fee),restore));
    }

    /** Quotes only the existing city's public reconstruction fee: one native unit per successful block. */
    public static Optional<PublicQuote> quotePublic(ServerLevel level, BlockPos pos, UUID journalId) {
        if (journalId == null || !DestructionCityBridge.loaded(level,pos)) return Optional.empty();
        var property = DestructionCityBridge.propertyAt(level,pos);
        if (!property.publicRepairEligible()
                || DestructionCityBridge.legacyRepairOwnership(level,pos) != DestructionCityBridge.LegacyOwnership.ABSENT)
            return Optional.empty();
        var api = DestructionCityBridge.access(); if (api == null) return Optional.empty();
        try {
            Object state = api.state.invoke(null,level.getServer());
            if (state == null || DestructionCityBridge.number(api.publicBalance.invoke(state,property.country())).longValue() < 1)
                return Optional.empty();
            String workshop = workshop(level,api,state,property.country(),property.city());
            if (workshop == null) return Optional.empty();
            return Optional.of(new PublicQuote(journalId,level.dimension().location().toString(),pos.asLong(),
                    property.facilityId(),workshop,property.country(),property.version(),1,level.getGameTime()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return Optional.empty(); }
    }

    /**
     * Reserve a conserved public-to-workshop transfer, perform one caller-owned block write, and
     * refund a denied write. Invoke only while the saved journal still owns this position. The
     * callback must perform that mutation only; its caller records the returned receipt once.
     */
    public static Receipt restorePublic(ServerLevel level, PublicQuote quote, BooleanSupplier stillOwnsJournal,
                                        BooleanSupplier restore) {
        return restorePublic(level,quote,stillOwnsJournal,restore,() -> true);
    }
    /** An uncertain rollback retains its native transfer as an explicit pending refund. */
    public static Receipt restorePublic(ServerLevel level, PublicQuote quote, BooleanSupplier stillOwnsJournal,
                                        BooleanSupplier restore, BooleanSupplier refundAllowed) {
        if (level == null || quote == null || stillOwnsJournal == null || restore == null || refundAllowed == null
                || !DestructionCityBridge.loaded(level,BlockPos.of(quote.position()))
                || !level.dimension().location().toString().equals(quote.dimension())
                || level.getGameTime() < quote.quotedTick() || level.getGameTime() - quote.quotedTick() > 20)
            return denied("invalid_or_expired_quote");
        if (!stillOwnsJournal.getAsBoolean()) return denied("journal_conflict");
        BlockPos pos = BlockPos.of(quote.position());
        var property = DestructionCityBridge.propertyAt(level,pos);
        if (!property.publicRepairEligible() || !property.facilityId().equals(quote.facilityId())
                || property.country() != quote.country() || property.version() != quote.propertyVersion())
            return denied("property_changed");
        if (DestructionCityBridge.legacyRepairOwnership(level,pos) != DestructionCityBridge.LegacyOwnership.ABSENT)
            return denied("legacy_repair_owner");
        var api = DestructionCityBridge.access(); if (api == null) return denied("city_unavailable");
        try {
            Object state = api.state.invoke(null,level.getServer());
            if (state == null || !quote.workshopId().equals(workshop(level,api,state,property.country(),property.city())))
                return denied("workshop_unavailable");
            Object business = api.business.invoke(state,quote.workshopId());
            if (business == null) return denied("workshop_unavailable");
            Object rawFunds = api.publicFunds.get(state);
            if (!(rawFunds instanceof Map<?,?> raw) || !(raw.get(quote.country()) instanceof Long))
                return denied("public_funding_unavailable");
            @SuppressWarnings("unchecked") Map<Integer,Long> funds = (Map<Integer,Long>)raw;
            // Mark the native checkpoint before touching its existing balance fields.
            api.dirty.invoke(null,level.getServer());
            var account = new PublicAccount(api,state,business,funds,quote.country());
            return receipt(DestructionPaymentRules.execute(quote.fee(),() -> account.transfer(quote.fee()),
                    () -> refundAllowed.getAsBoolean() && account.transfer(-quote.fee()),restore));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return denied("city_funding_unavailable"); }
    }

    /**
     * Return only the saved originating workshop's money to its saved country fund.
     * Old quote age, property version and workshop readiness govern the original debit,
     * not reversal of an already recorded transfer. Missing accounts retain the debt.
     */
    public static boolean refundPublic(ServerLevel level, PublicQuote origin, long amount) {
        if(origin==null||amount<1||amount>origin.fee()
                ||!DestructionCityBridge.loaded(level,BlockPos.of(origin.position()))
                ||!level.dimension().location().toString().equals(origin.dimension()))return false;
        var api=DestructionCityBridge.access();if(api==null)return false;
        try {
            Object state=api.state.invoke(null,level.getServer());
            if(state==null)return false;
            Object business=api.business.invoke(state,origin.workshopId());
            if(business==null
                    ||!origin.workshopId().equals(DestructionCityBridge.string(DestructionCityBridge.call(business,"facility")))
                    ||DestructionCityBridge.number(DestructionCityBridge.call(business,"country")).intValue()!=origin.country())return false;
            Object rawFunds=api.publicFunds.get(state);
            if(!(rawFunds instanceof Map<?,?> raw)||!(raw.get(origin.country()) instanceof Long))return false;
            @SuppressWarnings("unchecked") Map<Integer,Long> funds=(Map<Integer,Long>)raw;
            api.dirty.invoke(null,level.getServer());
            return new PublicAccount(api,state,business,funds,origin.country()).transfer(-amount);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }

    private static String workshop(ServerLevel level, DestructionCityBridge.CityAccess api, Object state,
                                   int country, int city) throws ReflectiveOperationException {
        var cache = WORKSHOPS.get(level.getServer());
        if (cache == null || cache.tick() != level.getGameTime()) {
            cache = new WorkshopCache(level.getGameTime(),new HashMap<>()); WORKSHOPS.put(level.getServer(),cache);
        }
        var key = new WorkshopKey(country,city);
        if (cache.selected().containsKey(key)) {
            String cached = cache.selected().get(key);
            if (cached.isEmpty()) return null;
            if (eligibleWorkshop(level,api,state,api.business.invoke(state,cached),country,city)) return cached;
            cache.selected().remove(key);
        }
        Object result = api.businesses.invoke(state);
        if (!(result instanceof Collection<?> businesses) || businesses.size() > 8192) return null;
        // The existing city ledger already bounds businesses. No new worker, workshop or money is created.
        for (Object business : businesses.stream().sorted(Comparator.comparing(value -> {
            try { return DestructionCityBridge.string(DestructionCityBridge.call(value,"facility")); }
            catch (ReflectiveOperationException | RuntimeException invalid) { return "~"; }
        })).toList()) {
            if (eligibleWorkshop(level,api,state,business,country,city)) {
                String id = DestructionCityBridge.string(DestructionCityBridge.call(business,"facility"));
                cache.selected().put(key,id); return id;
            }
        }
        cache.selected().put(key,"");
        return null;
    }
    private static boolean eligibleWorkshop(ServerLevel level, DestructionCityBridge.CityAccess api, Object state,
                                            Object business, int country, int city) throws ReflectiveOperationException {
        if (business == null || DestructionCityBridge.number(DestructionCityBridge.call(business,"country")).intValue() != country) return false;
        Object job = DestructionCityBridge.call(business,"job");
        if (!(job instanceof Enum<?> role) || !role.name().equals("ENGINEER")) return false;
        String id = DestructionCityBridge.string(DestructionCityBridge.call(business,"facility"));
        Object property = api.property.invoke(state,id);
        if (property == null || !"WORKSHOP".equals(DestructionCityBridge.call(property,"kind"))
                || DestructionCityBridge.number(DestructionCityBridge.call(property,"country")).intValue() != country
                || DestructionCityBridge.number(DestructionCityBridge.call(property,"city")).intValue() != city
                || !Boolean.TRUE.equals(api.ready.invoke(null,level,id))) return false;
        long cash = api.businessCash.getLong(business);
        return cash >= 0 && cash < api.maxMoney;
    }

    private record PublicAccount(DestructionCityBridge.CityAccess api, Object state, Object business,
                                 Map<Integer,Long> funds, int country) {
        boolean transfer(long amount) {
            Long publicMoney = funds.get(country);
            if (publicMoney == null || publicMoney < 0 || publicMoney > api.maxMoney) return false;
            try {
                long cash = api.businessCash.getLong(business);
                if (cash < 0 || cash > api.maxMoney || amount > 0 && (publicMoney < amount || cash > api.maxMoney - amount)
                        || amount < 0 && (cash < -amount || publicMoney > api.maxMoney + amount)) return false;
                // Resolve every potentially failing reflective method before the two balance writes.
                api.changed.invoke(state);
                api.businessCash.setLong(business,cash + amount);
                try { funds.put(country,publicMoney - amount); }
                catch (RuntimeException failed) { api.businessCash.setLong(business,cash); throw failed; }
                return true;
            } catch (ReflectiveOperationException | RuntimeException incompatible) { return false; }
        }
    }
    private static Receipt denied(String reason) { return new Receipt(false,0,false,reason); }
    private static Receipt receipt(DestructionPaymentRules.Result result) {
        return new Receipt(result.restored(),result.charged(),result.refundPending(),result.reason());
    }
    private static boolean validPlayer(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread() && !player.isRemoved();
    }
    private static final class WalletAccess {
        final Method balance, spend, add;
        WalletAccess() throws ReflectiveOperationException {
            Class<?> owner = Class.forName("com.nexshey.huntersociety.market.PlayerGuildFunds",false,DestructionFunding.class.getClassLoader());
            balance = owner.getMethod("balance",ServerPlayer.class);
            spend = owner.getMethod("spend",ServerPlayer.class,long.class);
            add = owner.getMethod("add",ServerPlayer.class,long.class);
            if (balance.getReturnType() != long.class || spend.getReturnType() != boolean.class || add.getReturnType() != boolean.class)
                throw new IllegalArgumentException("Incompatible native wallet contract");
        }
    }
    private static WalletAccess wallet() {
        if (ModList.get() == null || !ModList.get().isLoaded("hunter_society")) return null;
        if (!walletDiscovered) synchronized (DestructionFunding.class) {
            if (!walletDiscovered) {
                try { walletAccess = new WalletAccess(); }
                catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { walletAccess = null; }
                walletDiscovered = true;
            }
        }
        return walletAccess;
    }
}
