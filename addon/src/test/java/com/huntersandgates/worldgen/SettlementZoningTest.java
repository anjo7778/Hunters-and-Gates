package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryConfig;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettlementZoningTest {
    @Test void authoredSettlementPresetsRespectAdmittedRadiusAndNativeGrid(){
        for(var layout:new CountryConfig.SettlementLayout[]{CountryConfig.SettlementLayout.TOWNS,CountryConfig.SettlementLayout.CITIES,CountryConfig.SettlementLayout.LARGE_CITIES}){
            var config=new CountryConfig(1,8192,0,0,0,layout);
            int radius=(int)Math.floor(config.cityRadius(true)/1.12);
            var zoning=SettlementZoning.forRadius(radius);
            assertTrue(zoning.districts()>=1&&zoning.districts()<=32);
            assertEquals((int)Math.ceil(radius/80.0),zoning.districts());
            assertEquals(layout==CountryConfig.SettlementLayout.TOWNS?6:layout==CountryConfig.SettlementLayout.CITIES?12:24,zoning.maximumFloors());
        }
    }
    @Test void constrainedFootprintCannotKeepLargeCityTowerLimits(){
        assertEquals(4,SettlementZoning.forRadius(96).maximumFloors());
        assertEquals(SettlementZoning.Band.TOWN,SettlementZoning.forRadius(159).band());
        assertEquals(26,SettlementZoning.forRadius(2048).districts());
        assertThrows(IllegalArgumentException.class,()->SettlementZoning.forRadius(15));
        assertThrows(IllegalArgumentException.class,()->SettlementZoning.forRadius(2049));
    }
}
