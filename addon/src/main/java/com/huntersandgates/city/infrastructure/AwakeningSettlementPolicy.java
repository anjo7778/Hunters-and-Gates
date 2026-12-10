package com.huntersandgates.city.infrastructure;

import java.util.List;
import java.util.Set;

/** Versioned selection over the existing facility and journey owners. */
public final class AwakeningSettlementPolicy {
    public static final String ID = "alpha1_awakened_settlements_v1";
    public static final String TEMPLATE_ID = "alpha1_awakened_furnished_v1";
    public static final long NEW_WORLD_SEED = 9L;
    public static final int COUNTRY_SIZE = 1024;
    public static final int MAX_WALK_DISTANCE = 4096;
    private static final List<FacilityKind> FACILITIES = List.of(
            FacilityKind.ASSOCIATION, FacilityKind.GUILD_HQ, FacilityKind.WORKSHOP,
            FacilityKind.SHOP, FacilityKind.CLINIC, FacilityKind.TRAINING_CENTER,
            FacilityKind.AUCTION_HOUSE, FacilityKind.LABORATORY, FacilityKind.RESTAURANT,
            FacilityKind.APARTMENT, FacilityKind.HOUSE, FacilityKind.HOUSE);
    private static final Set<String> RETIRED_ACTIONS = Set.of(
            "travel_mode", "ticket", "charter_buy", "charter_guest", "board",
            "vehicle_owner", "vehicle_buy", "vehicle_used_buy", "vehicle_used_sell",
            "aircraft_buy", "aircraft_repair", "vehicle_collect", "vehicle_store",
            "vehicle_recover", "vehicle_rent", "vehicle_return", "vehicle_lock",
            "vehicle_guest", "vehicle_repair", "freight_send", "traffic_density",
            "international_travel");

    private AwakeningSettlementPolicy() {}
    public static com.huntersandgates.country.CountryConfig newWorldConfig() {
        return new com.huntersandgates.country.CountryConfig(1,COUNTRY_SIZE,1);
    }
    public static List<FacilityKind> facilities() { return FACILITIES; }
    public static boolean permits(FacilityKind kind) { return FACILITIES.contains(kind); }
    public static boolean permitsAction(String verb) { return !RETIRED_ACTIONS.contains(verb); }
    public static boolean walkingDistance(long distance) { return distance > 0 && distance <= MAX_WALK_DISTANCE; }
    /** Real native evaluator on the Association's public ground-floor aisle. */
    public static net.minecraft.core.BlockPos evaluatorPosition(InfrastructurePlan.Facility facility) {
        if (facility.kind() != FacilityKind.ASSOCIATION || !TEMPLATE_ID.equals(facility.templateId()))
            throw new IllegalArgumentException("An Alpha 1 Association owns the evaluator reservation");
        return facility.entrance().relative(facility.facing().getOpposite(), 4);
    }

    /** A missing required site is a real admission failure, never a ready placeholder. */
    public static void validate(InfrastructurePlan plan) {
        if (plan.nativePlan() || plan.facilities().isEmpty() || !plan.coasts().isEmpty() || !plan.islands().isEmpty()
                || plan.facilities().stream().anyMatch(f -> !permits(f.kind()) || !TEMPLATE_ID.equals(f.templateId())))
            throw new IllegalStateException("Alpha 1 requires its limited generated settlement plan.");
        long hubs=plan.facilities().stream().filter(f->f.kind()==FacilityKind.ASSOCIATION).count();
        if(hubs<2||hubs>32)throw new IllegalStateException("Alpha 1 requires at least two admitted settlements for discovered Waystone travel. Use the qualified new-world setup.");
        for (var site : plan.facilities().stream().map(InfrastructurePlan.Facility::site).distinct().toList()) {
            var actual = plan.bySite(site).stream().map(InfrastructurePlan.Facility::kind).toList();
            for (var kind : FACILITIES.stream().distinct().toList()) if (java.util.Collections.frequency(actual,kind)
                    !=java.util.Collections.frequency(FACILITIES,kind))
                throw new IllegalStateException("Alpha 1 settlement lacks a reserved " + kind.label() + ". Use the qualified new-world setup.");
        }
    }
}
