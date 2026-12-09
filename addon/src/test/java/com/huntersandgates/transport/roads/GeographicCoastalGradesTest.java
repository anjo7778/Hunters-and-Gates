package com.huntersandgates.transport.roads;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.country.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
class GeographicCoastalGradesTest {
    private static CountryModel.City city(int id,double lon,double lat){var p=new CountryGeography.Projection("mercator",30);return new CountryModel.City(id,"City "+id,(int)p.x(lon),(int)p.z(lat),64,id==0);}
    private static CountryModel.Country country(int id,String code,List<CountryModel.City> cities){var ref=new CountryGeography.Reference(code,CountryGeography.CATALOGUE_SHA256,new CountryGeography.Projection("mercator",30));return new CountryModel.Country(id,code,"Council","Hunters",ref.bounds(),cities,CountryModel.Policy.defaults(),ref);}
    @Test void foreignHighlandsAndAnotherJapaneseIslandCannotStretchTokyoHarborRamp(){
        var japan=country(0,"JPN",List.of(city(0,139.69,35.67),city(1,141.35,43.06),city(2,136.90,35.18)));
        var korea=country(1,"KOR",List.of(city(0,126.97,37.56)));
        var grades=RoadAccessPlanner.geographicCoastalGrades(List.of(japan,korea),List.of(new RoadAccessPlanner.SiteGrade(new SiteKey(0,0),71),new RoadAccessPlanner.SiteGrade(new SiteKey(0,1),101),new RoadAccessPlanner.SiteGrade(new SiteKey(0,2),77),new RoadAccessPlanner.SiteGrade(new SiteKey(1,0),119)));
        assertEquals(new RoadAccessPlanner.CoastalGrades(71,77),grades.get(new SiteKey(0,0)));
        assertEquals(new RoadAccessPlanner.CoastalGrades(101,101),grades.get(new SiteKey(0,1)));
        assertEquals(new RoadAccessPlanner.CoastalGrades(119,119),grades.get(new SiteKey(1,0)));
    }
    @Test void legacyRectangularCountriesKeepTheirOriginalGlobalGradePolicy(){
        var countries=CountryModel.generate(17,new CountryConfig(2,4096,0));
        assertTrue(RoadAccessPlanner.geographicCoastalGrades(countries,List.of(new RoadAccessPlanner.SiteGrade(new SiteKey(0,0),71),new RoadAccessPlanner.SiteGrade(new SiteKey(1,0),119))).isEmpty());
    }
}
