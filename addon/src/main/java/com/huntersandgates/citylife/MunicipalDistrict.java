package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.DevelopmentProject;
import com.huntersandgates.citylife.CityLifeState.HousingReservation;

/** Bounded work receipts for one admitted city, inside the original Society
 * owner. Accounts, residents and actual material inventories remain shared
 * authoritative Citylife/native objects, never copies in this record. */
final class MunicipalDistrict {
    static final int MAX_DISTRICTS=288;
    static final String SERVICES_POLICY="all_primary_v1";
    static final String DISTRIBUTION_POLICY="all_primary_road_conduits_v1";
    static final String COUNTRY_DISTRIBUTION_POLICY="all_primary_country_road_conduits_v1";
    final boolean services,distribution,partitioned;
    final String supplier;
    final int country,city;
    DevelopmentProject development,housingDevelopment;
    HousingReservation housing;
    long oreMask;
    MunicipalForestryState forestry;

    MunicipalDistrict(String supplier){this(supplier,false);}
    MunicipalDistrict(String supplier,boolean services){this(supplier,services,false);}
    MunicipalDistrict(String supplier,boolean services,boolean distribution){this(supplier,services,distribution,false);}
    MunicipalDistrict(String supplier,boolean services,boolean distribution,boolean partitioned){
        if(partitioned&&!distribution)throw new IllegalArgumentException("Country continuity requires physical distribution");
        if(distribution&&!services)throw new IllegalArgumentException("Physical distribution requires full service capability");
        this.services=services;this.distribution=distribution;this.partitioned=partitioned;
        if(supplier==null||!supplier.matches("f/(?:[0-9]|[12][0-9]|3[01])/[0-8]/workshop/0"))
            throw new IllegalArgumentException("Invalid municipal district supplier");
        this.supplier=supplier;var parts=supplier.split("/");
        country=Integer.parseInt(parts[1]);city=Integer.parseInt(parts[2]);
    }
    String prefix(){return "f/"+country+"/"+city+"/";}
    static String supplierFor(String facility){
        if(facility==null)return "";var parts=facility.split("/",4);
        return parts.length==4&&parts[0].equals("f")?"f/"+parts[1]+"/"+parts[2]+"/workshop/0":"";
    }
}
