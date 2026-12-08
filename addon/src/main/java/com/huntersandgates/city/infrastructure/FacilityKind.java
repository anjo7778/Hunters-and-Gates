package com.huntersandgates.city.infrastructure;

/** First-party assets; dimensions include their reserved pedestrian and service access. */
public enum FacilityKind {
    APARTMENT("Apartments",32,32,3), HOUSE("House",16,16,1), HOTEL("Hotel",32,32,3),
    PENTHOUSE("Penthouse",32,32,10), MANSION("Mansion",48,48,2), ISLAND_ESTATE("Island estate",64,64,2),
    GARAGE("Garage",32,32,1), HANGAR("Hangar",64,48,2), HELIPAD("Helipad",32,32,0),
    TRAINING_CENTER("Training center",48,48,2), ACADEMY("Hunter academy",32,32,2),
    GUILD_HQ("Guild headquarters",32,32,3), ASSOCIATION("Hunter Association",32,32,3),
    HOSPITAL("Hospital",32,48,3), CLINIC("Clinic",16,32,1), POLICE("Police station",32,32,2),
    FIRE_STATION("Fire station",32,32,1), SCHOOL("School",32,32,2), UNIVERSITY("University",48,48,3),
    SHOP("Shop",16,16,1), SUPERMARKET("Supermarket",32,32,1), RESTAURANT("Restaurant",16,32,1),
    CINEMA("Cinema",32,32,2), PARK("Park",32,32,0), GOVERNMENT("Government services",32,32,2),
    WORKSHOP("Workshop",32,32,1), LABORATORY("Research laboratory",32,32,2), BANK("Bank",16,32,2),
    DEALERSHIP("Dealership",32,48,1), BUS_STOP("Bus stop",16,16,0), BUS_TERMINAL("Bus terminal",32,48,1),
    RAIL_STATION("Railway station",48,32,1), RAIL_DEPOT("Rail depot",64,32,1),
    METRO_STATION("Metro station",32,32,1), AIRPORT("Airport",192,96,2), PORT("Ferry terminal",64,32,1),
    PARKING("Parking",32,32,0), SERVICE_AREA("Roadside service area",32,32,1),
    AUCTION_HOUSE("Auction house",32,32,2), INSURANCE("Insurance office",16,32,2),
    NEWSROOM("Newsroom",16,32,2), ARENA("Tournament arena",64,64,2),
    CONTAINMENT("Gate response center",32,32,2), FREIGHT_TERMINAL("Freight terminal",48,32,1),
    // Append kinds; previous serialized enum names and ordering remain stable.
    MILITARY_BASE("Military base",32,32,2), RESOURCE_DEPOT("Gate resource depot",32,32,1),
    FOOD_DISTRICT("Food production district",92,114,1);

    private final String label;
    private final int width, depth, floors;
    FacilityKind(String label,int width,int depth,int floors) {
        this.label=label;this.width=width;this.depth=depth;this.floors=floors;
    }
    public String label(){return label;}
    public int width(){return width;}
    public int depth(){return depth;}
    public int floors(){return floors;}
    public boolean residential(){return this==APARTMENT||this==HOUSE||this==HOTEL||this==PENTHOUSE||this==MANSION||this==ISLAND_ESTATE;}
    public boolean training(){return this==TRAINING_CENTER||this==ACADEMY||this==ARENA||this==LABORATORY;}
    public boolean transit(){return this==BUS_STOP||this==BUS_TERMINAL||this==RAIL_STATION||this==RAIL_DEPOT||this==METRO_STATION||this==AIRPORT||this==PORT;}
    public boolean outdoor(){return floors==0;}
    public boolean immersionAnnex(){return this==MILITARY_BASE||this==RESOURCE_DEPOT;}
}
