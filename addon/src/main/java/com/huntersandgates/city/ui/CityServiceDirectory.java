package com.huntersandgates.city.ui;

import com.huntersandgates.city.infrastructure.FacilityKind;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Read-only presentation policy: no facility commissioning, routing or economic ownership. */
final class CityServiceDirectory {
    enum Category {
        ALL("All"), HOUSING("Housing"), COMMERCE("Shopping"), HEALTH("Medical"),
        HUNTERS("Hunter services"), TRANSPORT("Transport"), CIVIC("Civic services");
        final String label;
        Category(String label){this.label=label;}
    }
    enum Status {
        REGISTERED("Registered facility"), CONSTRUCTED("Built; registration pending"), PLANNED("Construction pending");
        final String label;
        Status(String label){this.label=label;}
    }
    record Entry(String id,FacilityKind kind,Status status,long distanceSquared){
        Entry {
            Objects.requireNonNull(id);Objects.requireNonNull(kind);Objects.requireNonNull(status);
            if(distanceSquared<0)throw new IllegalArgumentException("Negative distance");
        }
    }
    private CityServiceDirectory(){}
    static Category category(FacilityKind kind){
        return switch(kind){
            case APARTMENT,HOUSE,HOTEL,PENTHOUSE,MANSION,ISLAND_ESTATE->Category.HOUSING;
            case SHOP,SUPERMARKET,RESTAURANT,CINEMA,BANK,AUCTION_HOUSE,INSURANCE,NEWSROOM,FOOD_DISTRICT->Category.COMMERCE;
            case HOSPITAL,CLINIC->Category.HEALTH;
            case TRAINING_CENTER,ACADEMY,GUILD_HQ,ASSOCIATION,WORKSHOP,LABORATORY,ARENA,CONTAINMENT,RESOURCE_DEPOT->Category.HUNTERS;
            case GARAGE,HANGAR,HELIPAD,DEALERSHIP,BUS_STOP,BUS_TERMINAL,RAIL_STATION,RAIL_DEPOT,METRO_STATION,AIRPORT,PORT,PARKING,SERVICE_AREA,FREIGHT_TERMINAL->Category.TRANSPORT;
            case POLICE,FIRE_STATION,SCHOOL,UNIVERSITY,PARK,GOVERNMENT,MILITARY_BASE->Category.CIVIC;
        };
    }
    static Status status(boolean built,boolean registered){
        return !built?Status.PLANNED:registered?Status.REGISTERED:Status.CONSTRUCTED;
    }
    static List<Entry> select(Collection<Entry> entries,Category choice){
        return entries.stream().filter(e->choice==Category.ALL||category(e.kind())==choice)
                .sorted(Comparator.comparing(Entry::status).thenComparingLong(Entry::distanceSquared).thenComparing(Entry::id)).toList();
    }
    static List<Integer> purchaseQuantities(int available){
        if(available<=0)return List.of();
        if(available>=16)return List.of(1,4,16);
        if(available>=4)return List.of(1,4);
        return List.of(1);
    }
}
