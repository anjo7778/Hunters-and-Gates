package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhonePublicTest {
    private static PhonePublic.RankSource rank(int id, String category, String name, long score) {
        return new PhonePublic.RankSource(new UUID(0,id), category, name, score, "Hunter", "Recorded native outcome");
    }
    @Test void nativeCategoryOrderTiesAndBoundsArePreserved() {
        var a = rank(1,"RAID_CLEARS","A",10);
        var rows = PhonePublic.ranks("International", List.of(rank(4,"RAID_CLEARS","D",4),
                rank(3,"RAID_CLEARS","C",5),rank(2,"RAID_CLEARS","B",10),a,a,rank(5,"RESCUES","E",2)));
        assertEquals(List.of("A","B","C","E"),rows.stream().map(PhonePublic.Rank::name).toList());
        assertEquals(List.of(1,1,3,1),rows.stream().map(PhonePublic.Rank::place).toList());
        assertEquals("RAID CLEARS",rows.getFirst().category());
    }
    @Test void crisisDisplayUsesOnlyProvidedPublicReportAndNeverContainsRawCoordinatesOrIds() {
        var id = new UUID(0,1);
        var older = new PhonePublic.CrisisSource(id,"Breach","BREACH","North",3,"Keep clear.");
        var current = new PhonePublic.CrisisSource(id,"Breach","EVACUATION","North",5,"Evacuate.");
        var reports = PhonePublic.crises(List.of(older,current));
        assertEquals(List.of(new PhonePublic.Crisis("Breach","EVACUATION","North",5,"Evacuate.")),reports);
        assertFalse(reports.toString().contains(id.toString()));
    }
    @Test void unavailableAndEmptyAreDistinct() {
        assertFalse(PhonePublic.unavailable().crisesAvailable());
        assertTrue(new PhonePublic.Snapshot(true,true,List.of(),List.of()).crisesAvailable());
        assertThrows(IllegalArgumentException.class,() -> new PhonePublic.Snapshot(false,false,List.of(),
                List.of(new PhonePublic.Crisis("Breach","BREACH","North",0,"Keep clear."))));
    }
    @Test void risingComparisonStatusNeverCreatesAFakeRankAndRetainsBoundedUnavailableReasons() {
        var unavailable = new PhonePublic.TrendStatus("International", false,
                "Unavailable: relevant disclosed achievement facts are pending archival.", "Two equal completed Society-cycle windows.");
        var view = new PhonePublic.Snapshot(true, false, List.of(), List.of(), List.of(unavailable));
        assertTrue(view.ranks().isEmpty()); assertFalse(view.rising().getFirst().available());
        assertThrows(IllegalArgumentException.class, () -> new PhonePublic.Snapshot(false, false, List.of(), List.of(), List.of(unavailable)));
        assertThrows(IllegalArgumentException.class, () -> new PhonePublic.Snapshot(true, false, List.of(), List.of(), List.of(unavailable, unavailable, unavailable)));
        assertThrows(IllegalArgumentException.class, () -> new PhonePublic.TrendStatus("International", false, "x".repeat(161), "Windows"));
    }
    @Test void ninthCategoryFitsWithoutDroppingOriginalNativeStandings() {
        var records = new java.util.ArrayList<PhonePublic.RankSource>();
        for (var category : List.of("COMPETITION_WINS", "DISCOVERIES", "EMERGENCY_RESPONSES", "GUILD_CLEARS", "GUILD_RESCUES",
                "RAID_CLEARS", "RESCUES", "RISING_HUNTERS", "SOLO_CLEARS"))
            for (int n = 1; n <= 3; n++) records.add(rank(n, category, "Hunter " + n, 4 - n));
        var projected = PhonePublic.ranks("International", records);
        assertEquals(27, projected.size()); assertEquals(9, projected.stream().map(PhonePublic.Rank::category).distinct().count());
        assertTrue(projected.stream().anyMatch(r -> r.category().equals("SOLO CLEARS")));
        assertTrue(projected.stream().anyMatch(r -> r.category().equals("RISING HUNTERS")));
    }
}
