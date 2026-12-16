package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.Vehicle;
import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/** Server-thread display state for one terminal visitor. No inventory or payment authority.
 * TransportState replaces its immutable Vehicle on capture, title transfer and reload.
 * Equal fields cannot revive a selection for a previous instance of that registration. */
public final class UsedVehicleSelection {
    private record Row(String target, UUID viewer, UUID guild, String dealer, String address,
                       long price, WeakReference<Vehicle> original) {}
    private final LinkedHashMap<UUID, Row> rows = new LinkedHashMap<>();

    public String show(UUID viewer, UUID guild, String dealer, String address, Vehicle original, long price) {
        var id = original.id();
        var row = rows.get(id);
        if (row != null && row.original.get() == original && row.viewer.equals(viewer)
                && Objects.equals(row.guild, guild) && row.dealer.equals(dealer)
                && row.address.equals(address) && row.price == price) return row.target;
        String target = id + ":" + UUID.randomUUID();
        rows.putLast(id, new Row(target, viewer, guild, dealer, address, price, new WeakReference<>(original)));
        if (rows.size() > 64) rows.pollFirstEntry();
        return target;
    }

    /** Only a matching selection can consume the current row. An older click cannot
     * discard a newly displayed offer for the same registration. */
    public Vehicle take(UUID viewer, UUID guild, String dealer, String target, String value,
                        Function<String, String> currentAddress) {
        if (target == null || target.length() != 73 || target.charAt(36) != ':') return null;
        UUID id;
        try { id = UUID.fromString(target.substring(0, 36)); }
        catch (IllegalArgumentException invalid) { return null; }
        var row = rows.get(id);
        if (row == null || !row.target.equals(target) || !row.viewer.equals(viewer)
                || !Objects.equals(row.guild, guild) || !row.dealer.equals(dealer)
                || !Long.toString(row.price).equals(value)) return null;
        rows.remove(id);
        Vehicle original = row.original.get();
        return original != null && row.address.equals(currentAddress.apply(original.garage())) ? original : null;
    }
}
