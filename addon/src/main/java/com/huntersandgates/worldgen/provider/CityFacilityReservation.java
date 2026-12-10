package com.huntersandgates.worldgen.provider;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import java.util.Objects;

/** Geometry derived from the existing authoritative facility record. Not a deed or completion receipt. */
public record CityFacilityReservation(String facility, int minX, int minZ, int maxX, int maxZ,
                                      int groundY, int clearTopY, int clearance) {
    public CityFacilityReservation {
        if(facility==null||!facility.matches("f/[0-9]{1,2}/[0-9]/[a-z_]{1,32}/[0-9]{1,2}")
                ||minX>maxX||minZ>maxZ||Math.abs((long)minX)>2_000_000||Math.abs((long)maxX)>2_000_000
                ||Math.abs((long)minZ)>2_000_000||Math.abs((long)maxZ)>2_000_000
                ||maxX-minX>=256||maxZ-minZ>=256||groundY<0||groundY>255
                ||clearTopY<=groundY||clearTopY>319||clearance<0||clearance>64)
            throw new IllegalArgumentException("Invalid facility reservation geometry");
    }
    public static CityFacilityReservation of(InfrastructurePlan.Facility facility) {
        Objects.requireNonNull(facility);
        // A land pad must never claim to preserve a navigable coast or offshore depth.
        if(facility.kind()==FacilityKind.PORT||facility.kind()==FacilityKind.ISLAND_ESTATE)
            throw new IllegalArgumentException("Water facilities require water-preserving coastal admission");
        int clearance=facility.kind()==FacilityKind.AIRPORT?32:facility.kind()==FacilityKind.HELIPAD?16:0;
        var box=facility.footprint();
        return new CityFacilityReservation(facility.id(),box.minX(),box.minZ(),box.maxX(),box.maxZ(),
                facility.groundY(),facility.maximumY(),clearance);
    }
    /** Native square envelope includes every footprint/clearance column, including negative chunk coordinates. */
    public Envelope envelope(int maximumRadius,int margin) {
        if(maximumRadius<0||maximumRadius>32||margin<0||margin>8)throw new IllegalArgumentException("Invalid native reservation limits");
        int left=Math.floorDiv(minX-clearance,16),right=Math.floorDiv(maxX+clearance,16);
        int top=Math.floorDiv(minZ-clearance,16),bottom=Math.floorDiv(maxZ+clearance,16);
        int x=Math.floorDiv(left+right,2),z=Math.floorDiv(top+bottom,2);
        int radius=Math.max(Math.max(x-left,right-x),Math.max(z-top,bottom-z));
        if(radius>maximumRadius)throw new IllegalArgumentException("Facility and clearance exceed the native reservation envelope");
        return new Envelope(x,z,radius,groundY,margin);
    }
    public record Envelope(int centerX,int centerZ,int radius,int groundY,int margin) {
        public Envelope {
            if(radius<0||radius>32||margin<0||margin>8||groundY<0||groundY>255
                    ||Math.abs((long)centerX)>125_040||Math.abs((long)centerZ)>125_040)
                throw new IllegalArgumentException("Invalid reservation envelope");
        }
        public boolean overlaps(Envelope other) {
            return Math.abs((long)centerX-other.centerX)<=radius+margin+other.radius+other.margin
                    &&Math.abs((long)centerZ-other.centerZ)<=radius+margin+other.radius+other.margin;
        }
    }
}
