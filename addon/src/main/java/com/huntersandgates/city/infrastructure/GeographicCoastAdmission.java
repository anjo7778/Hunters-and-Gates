package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryGeography;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.worldgen.CitySitePlan;

/** Coastal attachment geometry, not maritime sovereignty or operational route readiness. */
public final class GeographicCoastAdmission {
    public static final String POLICY="same_landmass_coastal_attachment_v1";
    private GeographicCoastAdmission(){}
    public static boolean allows(Country owner,CitySitePlan.Site city,InfrastructurePlan.Footprint box){
        if(owner.id()!=city.countryId())return false;
        var reference=owner.geography();
        if(reference==null)return owner.bounds().contains(box.minX(),box.minZ())&&owner.bounds().contains(box.maxX(),box.maxZ());
        var projection=reference.projection();
        int component=reference.region().componentContaining(projection.longitude(city.centerX()),projection.latitude(city.centerZ()));
        if(!reference.region().componentNearRectangle(component,projection,box.minX(),box.minZ(),box.maxX(),box.maxZ(),2048))return false;
        double west=projection.longitude(box.minX()),east=projection.longitude(box.maxX()),south=projection.latitude(box.maxZ()),north=projection.latitude(box.minZ());
        // No mainland, foreign enclave or tiny unsampled island may hide inside a water reservation.
        for(var region:CountryGeography.catalogue().values())if(region.intersectsRectangle(west,south,east,north))return false;
        return true;
    }
}
