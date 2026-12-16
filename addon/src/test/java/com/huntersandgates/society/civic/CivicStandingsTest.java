package com.huntersandgates.society.civic;

import com.huntersandgates.society.civic.CivicService.LeaderboardEntry;
import com.huntersandgates.society.civic.CivicState.LicenseStatus;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CivicStandingsTest {
    private final CivicState state = new CivicState();

    private LeaderboardEntry rescue(int i, int country, int count) {
        UUID id = new UUID(12, i);
        state.observe(id, false, "Hunter "+i, country, "E", LicenseStatus.ACTIVE, 0);
        for (int n = 1; n <= count; ++n)
            assertTrue(state.achievement(new UUID(i,n), id, country, CivicState.Topic.RESCUE, n, true));
        var profile = state.publicProfile(id).orElseThrow();
        return new LeaderboardEntry("RESCUES",id,profile.name(),country,count,profile.title(),"Disclosed rescue");
    }

    private static LeaderboardEntry change(LeaderboardEntry row, String category, long score) {
        return new LeaderboardEntry(category,row.id(),row.name(),row.country(),score,row.title(),row.source());
    }

    @Test void revokedHighScoresCannotDisplaceEligibleRowsEvenBeyondTheMaximumRequestSize() {
        var all = new ArrayList<LeaderboardEntry>();
        for (int i=1; i<=140; i++) {
            var r = rescue(i,0,3);
            all.add(r);
            assertTrue(state.conceal(r.id(),true));
        }
        var a=rescue(141,0,2);
        var b=rescue(142,0,2);
        var c=rescue(143,0,1);
        Collections.addAll(all,c,b,b,a);
        assertTrue(all.stream().limit(128).noneMatch(r->state.publicProfile(r.id()).isPresent()));
        assertEquals(List.of(a,b,c), CivicStandings.select(state,all,-1,3));
        var restored=CivicState.fromJson(state.toJson());
        assertEquals(List.of(a,b,c), CivicStandings.select(restored,all,-1,3));
        assertTrue(restored.conceal(a.id(),true));
        assertEquals(List.of(b,c), CivicStandings.select(restored,all,0,3));
        assertEquals(List.of(a,b,c), CivicStandings.select(state,all,0,3));
    }

    @Test void duplicateHolderConsumesOnePositionPerCategoryAndTiesUseNameThenIdentity() {
        var a=rescue(1,0,2);
        var b=rescue(2,0,2);
        var c=rescue(3,0,1);
        var d=rescue(4,0,1);
        var raw=List.of(d,b,a,c,a,b);
        assertEquals(List.of(a,b,c),CivicStandings.select(state,raw,0,3));
        assertEquals(List.of(a,b),CivicStandings.select(state,raw,-1,2));
        assertThrows(IllegalArgumentException.class,()->CivicStandings.select(state,raw,-1,129));
    }

    @Test void staleCountryTitleNameAndScoreCannotBeReplayed() {
        var moved=rescue(10,0,4);
        var renamed=rescue(11,0,3);
        var withdrawn=rescue(12,0,2);
        var valid=rescue(13,0,1);
        state.observe(moved.id(),false,moved.name(),1,"E",LicenseStatus.ACTIVE,5);
        state.observe(renamed.id(),false,"Changed",0,"E",LicenseStatus.ACTIVE,5);
        state.observe(withdrawn.id(),false,withdrawn.name(),0,"E",LicenseStatus.UNREGISTERED,5);
        var wrongTitle=new LeaderboardEntry(valid.category(),valid.id(),valid.name(),0,1,"Other",valid.source());
        var raw=List.of(moved,renamed,withdrawn,wrongTitle,change(valid,"RESCUES",999),valid);
        assertEquals(List.of(valid),CivicStandings.select(state,raw,-1,3));
        assertEquals(List.of(valid),CivicStandings.select(state,raw,0,3));
    }

    @Test void onlyExistingPublicCategoriesAndDisclosedCountsAreAvailable() {
        var a=rescue(5,0,1);
        assertTrue(state.achievement(new UUID(5,10),a.id(),0,CivicState.Topic.RESCUE,10,false));
        assertEquals(List.of(a),CivicStandings.select(state,List.of(a,change(a,"RESCUES",2),
                change(a,"DISCOVERIES",1),change(a,"SOLO_CLEARS",1),change(a,"EMERGENCY_RESPONSES",1),
                change(a,"COMPETITION_WINS",1),change(a,"CITY_RESCUES",1),change(a,"POWER",1)),0,3));
        assertTrue(CivicStandings.select(state,List.of(a),-2,3).isEmpty());
    }

    @Test void nationalViewKeepsBothPublicResidentsAndDoesNotInventCityScope() {
        var one=rescue(101,0,2);
        var two=rescue(102,0,1);
        var abroad=rescue(103,1,3);
        var all=List.of(two,abroad,one);
        assertEquals(List.of(one,two),CivicStandings.select(state,all,0,3));
        assertEquals(List.of(abroad),CivicStandings.select(state,all,1,3));
        assertEquals(List.of(abroad,one,two),CivicStandings.select(state,all,-1,3));
    }
}
