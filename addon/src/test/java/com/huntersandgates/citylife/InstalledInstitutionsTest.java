package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.InstalledInstitutions.Binding;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class InstalledInstitutionsTest {
    private final String digest="a".repeat(64);
    private Binding office(String site,String id){
        return new Binding(site,id,FacilityKind.ASSOCIATION,digest);
    }
    @Test void rejectAliasedSites(){
        assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.index(List.of(office("a","one"),office("a","two"))));
        assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.index(List.of(office("a","one"),office("b","one"))));
    }
    @Test void refuseUnreviewedEntries(){
        assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.index(List.of()));
        assertThrows(IllegalArgumentException.class,()->new Binding("a","one",FacilityKind.HOTEL,digest));
        assertThrows(IllegalArgumentException.class,()->new Binding("a","one",FacilityKind.WORKSHOP,""));
        assertThrows(IllegalArgumentException.class,()->office("","one"));
    }
    @Test void manifestAndDifferentOperatorsCannotAlias(){
        var entries=new ArrayList<>(List.of(office("a","one"),
            new Binding("b","two",FacilityKind.WORKSHOP,digest),new Binding("c","three",FacilityKind.GUILD_HQ,digest)));
        var before=InstalledInstitutions.index(entries);
        entries.clear();
        assertEquals(Set.of("one","two","three"),before.keySet());
        assertThrows(UnsupportedOperationException.class,before::clear);
        assertEquals(FacilityKind.GUILD_HQ,before.get("three").kind());
    }
}