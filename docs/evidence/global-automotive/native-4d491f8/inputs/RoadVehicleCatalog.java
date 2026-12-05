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
    public record PackPin(String packId, long size, String sha256) {}
    public static final PackPin BLUE_SEOUL = new PackPin(PACK, 33_787_815, PACK_SHA);
    public static final PackPin TRIN_CIVIL = new PackPin("iv_tcp_v3_civil", 60_476_429,
            "3b846c25f691c41ebd47dbfbf961f0b5fbe0d0680b26e9ef44272f48ca1b2898");
    public static final PackPin TRIN_PARTS = new PackPin("iv_tpp", 9_989_131,
            "adfd5f9a822b1068bd8114aef8f9fc34cfd712fa4559e465f9d7f344fd8c0565");
    private static final int QUALIFIED_GRADE_BASIS_POINTS = 1250;
    public static final String PROFILE = digest("huntersgates:native-road:3\n" + ENGINE_SHA + "\n" + PACK_SHA
            + "\n" + TRIN_CIVIL.sha256() + "\n" + TRIN_PARTS.sha256()
            + "\nkia_ray:_white\nhyundai_new_county:\ntrin_econobox_van_paneled_root:_purewhite_g"
            + "\nmaximum_grade_basis_points=" + QUALIFIED_GRADE_BASIS_POINTS);
    public record Entry(String model, String nativeKey, String packId, List<PackPin> sourcePacks, String name, long price,
                        int passengerSeats, Set<RegionalVehicleSelector.Role> roles,
                        int widthMilliblocks, int maximumGradeBasisPoints) {
        public Entry { sourcePacks = List.copyOf(sourcePacks); roles = Set.copyOf(roles); }
        public TransportService.Offer display() {
            return new TransportService.Offer(model, name, price, passengerSeats + 1);
        }
    }
    public static final Entry SEDAN = entry(BLUE_SEOUL, List.of(BLUE_SEOUL), "kia_ray", "_white", "Kia Ray", 1200, 3,
            Set.of(RegionalVehicleSelector.Role.PRIVATE_CAR, RegionalVehicleSelector.Role.TAXI), 3000);
    public static final Entry BUS = entry(BLUE_SEOUL, List.of(BLUE_SEOUL), "hyundai_new_county", "", "Hyundai New County", 6400, 19,
            Set.of(RegionalVehicleSelector.Role.BUS), 3500);
    public static final Entry VAN = entry(TRIN_CIVIL, List.of(TRIN_CIVIL, TRIN_PARTS), "trin_econobox_van_paneled_root", "_purewhite_g",
            "Trin Econobox Panel Van", 2400, 1,
            Set.of(RegionalVehicleSelector.Role.PRIVATE_CAR, RegionalVehicleSelector.Role.DELIVERY_VAN), 3000);
    public static final List<Entry> NATIVE = List.of(SEDAN, BUS, VAN);
    private RoadVehicleCatalog() {}
    private static Entry entry(PackPin primary, List<PackPin> sources, String system, String variant, String name, long price, int seats,
                               Set<RegionalVehicleSelector.Role> roles, int width) {
        String key = "[\"" + primary.packId() + "\",\"" + system + "\",\"" + variant + "\"]";
        // These exact originals passed native 1:8 ascent/descent with finite
        // fuel. Route measurement separately rejects steps above half a block.
        return new Entry(RoadModelBinding.mtsModelId(key), key, primary.packId(), sources, name, price, seats, roles,
                width, QUALIFIED_GRADE_BASIS_POINTS);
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
