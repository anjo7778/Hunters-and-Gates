package com.huntersandgates.food.economy;

import java.util.Objects;

/** An explicitly admitted physical route in the original Food owner. This is
 * geometry and authority, never another stock, wallet or delivery ledger. */
public record RegionalSupplyRoute(String infrastructure, String district, String districtFingerprint,
        String supplier, String destination, String commodity, String originParking, String destinationParking,
        FoodEconomy.Position sourceDock, FoodEconomy.Position transfer, FoodEconomy.Position originService,
        FoodEconomy.Position destinationService, FoodEconomy.Position doorway, long maximumFare) {
    public RegionalSupplyRoute {
        for (String value : new String[]{infrastructure,district,districtFingerprint,supplier,destination,commodity})
            if (value==null || value.isBlank() || value.length()>160 || value.chars().anyMatch(c->c<32))
                throw new IllegalArgumentException("Invalid regional route identity");
        if (!parking(originParking) || !parking(destinationParking) || originParking.equals(destinationParking)
                || maximumFare<0 || maximumFare>FoodEconomy.MAX_BALANCE
                || !commodity.equals("food") && !FoodEconomy.cityGood(commodity))
            throw new IllegalArgumentException("Invalid regional terminals or commodity");
        Objects.requireNonNull(sourceDock);Objects.requireNonNull(transfer);Objects.requireNonNull(originService);
        Objects.requireNonNull(destinationService);Objects.requireNonNull(doorway);
        for (var point : new FoodEconomy.Position[]{sourceDock,transfer,originService,destinationService,doorway})
            if (!point.dimension().equals("minecraft:overworld"))throw new IllegalArgumentException("Regional supply requires the Overworld");
        if (transfer.distance(originService)>24 || doorway.distance(destinationService)>24)
            throw new IllegalArgumentException("Regional first/last mile exceeds the existing walk bound");
    }
    public String key(){return destination+"|"+commodity;}
    public boolean accepts(FoodEconomy.CitySupplyManifest manifest){
        return manifest!=null&&supplier.equals(manifest.source())&&destination.equals(manifest.destination())
                &&doorway.equals(manifest.position())
                &&(commodity.equals("food")?FoodEconomy.cityFood(manifest.commodity()):commodity.equals(manifest.commodity()));
    }
    public static boolean parking(String id){return id!=null&&id.matches("native-parking/[a-f0-9]{64}");}
}
