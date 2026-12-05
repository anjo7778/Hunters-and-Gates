package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.service.TransportService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/** Reviewed model identities and display metadata. This is not stock: every
 * native sale or fleet assignment must transfer an existing original. */
public final class RoadVehicleCatalog {
    public static final String PACK = "blue_seoul_vehicles";
    public static final String ENGINE_SHA = "1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251";
    public static final String PACK_SHA = "192438243672c060bdbfa9db173766bf409f46ce7c28c4881c71a0dfc97923c0";
    public static final String PROFILE = digest("huntersgates:blue-seoul-road:1\n" + ENGINE_SHA + "\n" + PACK_SHA);
    public record Entry(String model, String nativeKey, String name, long price,
                        int passengerSeats, Set<RegionalVehicleSelector.Role> roles,
                        int widthMilliblocks, int maximumGradeBasisPoints) {
        public Entry { roles = Set.copyOf(roles); }
        public TransportService.Offer display() {
            return new TransportService.Offer(model, name, price, passengerSeats + 1);
        }
    }
    public static final Entry SEDAN = entry("hyundai_grandeur_gn7", "Hyundai Grandeur GN7", 1200, 4,
            Set.of(RegionalVehicleSelector.Role.PRIVATE_CAR, RegionalVehicleSelector.Role.TAXI), 3000);
    public static final Entry BUS = entry("hyundai_new_county", "Hyundai New County", 6400, 19,
            Set.of(RegionalVehicleSelector.Role.BUS), 3500);
    public static final Entry VAN = entry("hyundai_grand_starex_cargo", "Hyundai Grand Starex Cargo", 2400, 2,
            Set.of(RegionalVehicleSelector.Role.PRIVATE_CAR, RegionalVehicleSelector.Role.DELIVERY_VAN), 3000);
    public static final List<Entry> NATIVE = List.of(SEDAN, BUS, VAN);
    private RoadVehicleCatalog() {}
    private static Entry entry(String system, String name, long price, int seats,
                               Set<RegionalVehicleSelector.Role> roles, int width) {
        String key = "[\"" + PACK + "\",\"" + system + "\",\"\"]";
        // Native grade acceptance starts at flat roads. A route with a rise
        // must wait for its own actual handling qualification.
        return new Entry(RoadModelBinding.mtsModelId(key), key, name, price, seats, roles, width, 0);
    }
    public static Entry nativeEntry(String model) {
        return NATIVE.stream().filter(entry -> entry.model().equals(model)).findFirst().orElse(null);
    }
    public static TransportService.Offer display(String model) {
        var legacy = TransportService.OFFERS.stream().filter(offer -> offer.model().equals(model)).findFirst().orElse(null);
        var nativeModel = nativeEntry(model);
        return legacy != null ? legacy : nativeModel == null ? null : nativeModel.display();
    }
    public static int passengerCapacity(String model) {
        if ("huntersgates:city_bus".equals(model)) return 11;
        var entry = nativeEntry(model);
        return entry == null ? 0 : entry.passengerSeats();
    }
    public static boolean bus(String model) {
        var entry = nativeEntry(model);
        return "huntersgates:city_bus".equals(model)
                || entry != null && entry.roles().contains(RegionalVehicleSelector.Role.BUS);
    }
    private static String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
