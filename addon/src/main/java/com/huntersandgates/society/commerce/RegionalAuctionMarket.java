package com.huntersandgates.society.commerce;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/**
 * Read-only local auction index over the real finite escrow. No synthetic goods,
 * second wallet, shipping or sale. A tick snapshot is a quote signal, not a
 * guarantee that a listing is still available when the native bid is attempted.
 */
public final class RegionalAuctionMarket {
    public record Entry(String itemId, long units, RegionalPricePressure pressure) {}
    private record Key(int country, String itemId) {}
    private record Counts(int lots, int funded, long units) {
        Counts add(ItemStack item, boolean funded) {
            return new Counts(lots + 1, this.funded + (funded ? 1 : 0), units + item.getCount());
        }
        RegionalPricePressure pressure() { return new RegionalPricePressure(lots, funded); }
    }
    private final CountryState countries;
    private final Map<Key, Counts> books;

    private RegionalAuctionMarket(CountryState countries, Map<Key, Counts> books) {
        this.countries = countries; this.books = Map.copyOf(books);
    }

    // A restored auction may belong to a later cycle than this observation.
    static boolean contributes(CommerceState.Lot lot, long cycle) {
        return lot.status == CommerceState.LotStatus.AUCTION && lot.openedCycle <= cycle
                && cycle < lot.endsCycle && !lot.stack.isEmpty();
    }

    public static RegionalAuctionMarket capture(MinecraftServer server, CommerceState state, long cycle) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Regional market requires server thread");
        if (state.lots.isEmpty()) return new RegionalAuctionMarket(null, Map.of());
        var saved = CountryServer.data(server);
        if (!saved.healthy()) return new RegionalAuctionMarket(null, Map.of());
        var countries = saved.state();
        var books = new HashMap<Key, Counts>();
        for (var lot : state.lots.values()) {
            if (!contributes(lot, cycle)) continue;
            int country = lot.stockCountry >= 0 ? lot.stockCountry : residence(countries, lot.owner);
            if (country >= countries.config().countryCount()) continue;
            if (country < 0) continue;
            var item = ItemStack.parseOptional(server.registryAccess(), lot.stack);
            if (item.isEmpty()) continue;
            var key = new Key(country, BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
            var counts = books.getOrDefault(key, new Counts(0, 0, 0));
            books.put(key, counts.add(item, lot.bidder != null && lot.bid > 0));
        }
        return new RegionalAuctionMarket(countries, books);
    }

    public int residence(CommerceState.Owner owner) { return residence(countries, owner); }
    private static int residence(CountryState countries, CommerceState.Owner owner) {
        if (countries == null || owner == null) return -1;
        if (owner.kind() == CommerceState.Kind.GUILD) {
            Integer country = countries.guildCountry(owner.id());
            return country == null ? -1 : country;
        }
        var citizen = countries.citizen(owner.id());
        return citizen == null ? -1 : citizen.residence();
    }

    public RegionalPricePressure pressure(int country, String itemId) {
        var counts = books.get(new Key(country, itemId));
        return counts == null ? new RegionalPricePressure(0, 0) : counts.pressure();
    }
    public long quote(CommerceState.Owner actor, ItemStack item, long nativeValue) {
        int country = residence(actor);
        return pressure(country, BuiltInRegistries.ITEM.getKey(item.getItem()).toString()).quote(nativeValue);
    }

    /** Aggregate only; never export a seller or bidder's identity, residence or wallet. */
    public List<Entry> entries(int country, int limit) {
        if (limit < 0 || limit > 32) throw new IllegalArgumentException("Invalid market view limit");
        return books.entrySet().stream().filter(e -> e.getKey().country() == country)
                .sorted(Comparator.<Map.Entry<Key, Counts>>comparingInt(e -> e.getValue().lots()).reversed()
                        .thenComparing(e -> e.getKey().itemId()))
                .limit(limit).map(e -> new Entry(e.getKey().itemId(), e.getValue().units(), e.getValue().pressure())).toList();
    }
}
