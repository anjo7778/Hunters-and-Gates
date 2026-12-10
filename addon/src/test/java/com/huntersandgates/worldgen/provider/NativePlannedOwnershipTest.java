package com.huntersandgates.worldgen.provider;

import com.huntersandgates.country.*;
import com.huntersandgates.worldgen.*;
import net.minecraft.nbt.CompoundTag;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Original owner codec/identity controls only; no native world acceptance. */
final class NativePlannedOwnershipTest {
    private static final long SEED=9;
    private static final String POLICY="synthetic:planned/v1";
    private record Fixture(CityProviderBinding binding,CompoundTag provider,CompoundTag country,CompoundTag city,CitySitePlan geometry){}
    private static Fixture fixture(){
        var countries=new CountryState(SEED,CountryConfig.defaults());
        var geometry=CitySitePlan.of(SEED,countries.countries());
        var terrain=CityTerrainSurvey.unsupported(SEED,countries.countries());
        var binding=new CityProviderBinding("huntersgates:cityworld","synthetic",SEED,"minecraft:overworld","a".repeat(64));
        return new Fixture(binding,CityProviderSavedData.create(binding).save(new CompoundTag(),null),
                new CountrySavedData(countries).save(new CompoundTag(),null),
                WorldCitySavedData.createProviderSurvey(geometry,terrain,POLICY).save(new CompoundTag(),null),geometry);
    }
    @Test void matchingOriginalNativeOwnerCodecsRemainReadOnly(){
        var f=fixture();var p=f.provider.copy();var c=f.country.copy();var w=f.city.copy();
        var checked=NativePlannedOwnership.cityOwners(f.binding,f.binding,f.provider,f.country,f.city,POLICY,SEED,null).orElseThrow();
        assertEquals(f.geometry.fingerprint(),checked.geometry().fingerprint());
        assertEquals(0,checked.terrain().admittedSiteCount()); // Synthetic unsupported terrain proves no physical city.
        assertEquals(p,f.provider);assertEquals(c,f.country);assertEquals(w,f.city);
    }
    @Test void missingOrChangedProviderIdentityCannotAdoptTheExistingCity(){
        var f=fixture();assertTrue(NativePlannedOwnership.cityOwners(null,f.binding,f.provider,f.country,f.city,POLICY,SEED,null).isEmpty());
        for(var changed:List.of(
                new CityProviderBinding("huntersgates:other","synthetic",SEED,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("huntersgates:cityworld","different",SEED,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("huntersgates:cityworld","synthetic",SEED+1,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("huntersgates:cityworld","synthetic",SEED,"minecraft:the_nether","a".repeat(64)),
                new CityProviderBinding("huntersgates:cityworld","synthetic",SEED,"minecraft:overworld","b".repeat(64)))){
            assertTrue(NativePlannedOwnership.cityOwners(f.binding,changed,f.provider,f.country,f.city,POLICY,SEED,null).isEmpty());
            var foreign=CityProviderSavedData.create(changed).save(new CompoundTag(),null);
            assertTrue(NativePlannedOwnership.cityOwners(f.binding,f.binding,foreign,f.country,f.city,POLICY,SEED,null).isEmpty());
        }
    }
    @Test void legacyMalformedAndDifferentPolicyOrCountryOwnersStayUnavailable(){
        var f=fixture();
        var legacy=WorldCitySavedData.create(true,f.geometry).save(new CompoundTag(),null);
        assertTrue(NativePlannedOwnership.cityOwners(f.binding,f.binding,f.provider,f.country,legacy,POLICY,SEED,null).isEmpty());
        assertTrue(NativePlannedOwnership.cityOwners(f.binding,f.binding,f.provider,f.country,f.city,"synthetic:other/v1",SEED,null).isEmpty());
        assertTrue(NativePlannedOwnership.cityOwners(f.binding,f.binding,f.provider,f.country,f.city,POLICY,SEED+1,null).isEmpty());
        var malformed=f.city.copy();malformed.putBoolean("adopt",true);
        assertTrue(NativePlannedOwnership.cityOwners(f.binding,f.binding,f.provider,f.country,malformed,POLICY,SEED,null).isEmpty());
        var badCountry=f.country.copy();badCountry.putInt("schema",99);
        assertTrue(NativePlannedOwnership.cityOwners(f.binding,f.binding,f.provider,badCountry,f.city,POLICY,SEED,null).isEmpty());
        var badProvider=f.provider.copy();badProvider.putInt("schema",99);
        assertTrue(NativePlannedOwnership.cityOwners(f.binding,f.binding,badProvider,f.country,f.city,POLICY,SEED,null).isEmpty());
    }
}
