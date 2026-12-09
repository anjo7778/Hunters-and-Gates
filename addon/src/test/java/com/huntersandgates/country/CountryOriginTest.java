package com.huntersandgates.country;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

final class CountryOriginTest {
    @Test void translationPreservesCountryAndCityIdentityAndSeededNames(){
        var base=CountryModel.generate(9,new CountryConfig(8,4096,3));
        var moved=CountryModel.generate(9,new CountryConfig(8,4096,3,468000,-148000));
        for(int i=0;i<base.size();i++){
            var a=base.get(i);var b=moved.get(i);assertEquals(a.id(),b.id());assertEquals(a.name(),b.name());assertEquals(a.policy(),b.policy());assertEquals(a.government(),b.government());
            assertEquals(a.bounds().minX()+468000,b.bounds().minX());assertEquals(a.bounds().minZ()-148000,b.bounds().minZ());
            for(int j=0;j<a.cities().size();j++){
                var x=a.cities().get(j);var y=b.cities().get(j);assertEquals(x.id(),y.id());assertEquals(x.name(),y.name());assertEquals(x.radius(),y.radius());
                assertEquals(x.x()+468000,y.x());assertEquals(x.z()-148000,y.z());
            }
        }
    }
    @Test void legacySaveWithoutOriginRetainsItsExactCountriesAndRevision(){
        var original=new CountryState(9,new CountryConfig(2,4096,1));var tree=JsonParser.parseString(CountryCodec.write(original)).getAsJsonObject();
        var config=tree.getAsJsonObject("config");config.remove("originX");config.remove("originZ");
        var restored=CountryCodec.read(tree.toString());assertEquals(original.countries(),restored.countries());assertEquals(original.revision(),restored.revision());
        assertEquals(new CountryConfig(2,4096,1),restored.config());
    }
    @Test void translatedGeographyRoundTripsThroughActualCountrySaveCodec(){
        var state=new CountryState(24,new CountryConfig(2,8192,2,468000,-148000));var restored=CountryCodec.read(CountryCodec.write(state));
        assertEquals(state.config(),restored.config());assertEquals(state.countries(),restored.countries());
        var capital=restored.country(0).cities().getFirst();assertEquals(0,restored.countryAt(capital.x(),capital.z()));
    }
    @Test void halfMissingAndNonNumericOriginsDoNotSilentlyBecomeZero(){
        var encoded=CountryCodec.write(new CountryState(9,new CountryConfig(1,4096,1)));
        var half=JsonParser.parseString(encoded).getAsJsonObject();half.getAsJsonObject("config").remove("originZ");assertThrows(IllegalArgumentException.class,()->CountryCodec.read(half.toString()));
        var text=JsonParser.parseString(encoded).getAsJsonObject();text.getAsJsonObject("config").addProperty("originX","0");assertThrows(IllegalArgumentException.class,()->CountryCodec.read(text.toString()));
    }
    @Test void wholeCountryEnvelopeMustFitBeforeAnyGeneration(){
        assertThrows(IllegalArgumentException.class,()->new CountryConfig(32,65536,3,1999999,0));
        assertThrows(IllegalArgumentException.class,()->new CountryConfig(32,65536,3,Integer.MIN_VALUE,0));
        assertThrows(IllegalArgumentException.class,()->new CountryConfig(32,65536,3,0,-2000000));
    }
}
