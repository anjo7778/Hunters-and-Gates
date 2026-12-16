package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DistrictStartupPassTest implements DistrictStartupPass.Owner {
    boolean current=true,published,terminal,conflict,replace,deny;
    int bound,release;
    final List<String> visited=new ArrayList<>(),opened=new ArrayList<>();
    final Set<String> loaded=new HashSet<>();
    public boolean current(){return current;}
    public boolean published(){return published;}
    public boolean visit(String site){
        if (conflict) throw new IllegalArgumentException("Different evidence");
        if (!loaded.contains(site)) return false;
        visited.add(site);
        if (replace) current=false;
        return true;
    }
    public void bind(){bound++;if (deny) throw new IllegalStateException("No matching review");}
    public boolean open(String office){if (!terminal) return false; opened.add(office);return true;}
    public void release(){release++;opened.clear();}
    DistrictStartupPass pass(){return new DistrictStartupPass(this,List.of("office","hospital","restaurant","hotel"),List.of("branch"));}
    void poll(DistrictStartupPass p,int n){for(int i=0;i<n;i++)p.poll();}
    void ready(){published=terminal=true;loaded.addAll(List.of("office","hospital","restaurant","hotel"));}

    @Test void noPublicationOrPartialVisitsCannotBindEvenWhenAnotherSiteIsReady(){
        var p=pass();loaded.add("office");
        poll(p,5);assertTrue(visited.isEmpty());
        published=true;poll(p,5);
        assertEquals(List.of("office"),visited);
        assertEquals(0,bound);
        loaded.addAll(List.of("hospital","hotel","restaurant"));poll(p,3);
        assertEquals(4,visited.size());assertEquals(0,bound);
        poll(p,3);assertEquals(1,bound);assertTrue(opened.isEmpty());
        terminal=true;poll(p,100);
        assertEquals(List.of("branch"),opened);assertEquals(1,bound);
    }
    @Test void conflictMustNotRetryEvenAfterRestoringAReview(){
        var p=pass();ready();conflict=true;
        assertThrows(IllegalArgumentException.class,p::poll);conflict=false;poll(p,12);
        assertEquals(0,bound);assertTrue(opened.isEmpty());assertEquals(1,release);
    }
    @Test void revokeMidVisitOrAfterBinding(){
        var p=pass();ready();replace=true;
        assertThrows(IllegalStateException.class,p::poll);
        assertEquals(0,bound);assertEquals(1,release);
        current=true;replace=false;var next=pass();poll(next,5);assertEquals(1,bound);
        current=false;assertThrows(IllegalStateException.class,next::poll);assertTrue(opened.isEmpty());
        assertEquals(2,release);
    }
    @Test void staleActiveGenerationClosesAndNewGenerationStartsWithoutPriorProgress(){
        var p=pass();ready();poll(p,6);assertEquals(List.of("branch"),opened);
        current=false;assertThrows(IllegalStateException.class,p::poll);assertTrue(opened.isEmpty());
        p.close();assertEquals(1,release);
        var reopened=pass();current=true;loaded.clear();visited.clear();poll(reopened,20);
        assertEquals(1,bound);assertTrue(opened.isEmpty());
        ready();poll(reopened,6);assertEquals(2,bound);assertEquals(4,visited.size());
        assertEquals(List.of("branch"),opened);p.close();assertEquals(List.of("branch"),opened);
        reopened.close();assertTrue(opened.isEmpty());assertEquals(2,release);
    }
    @Test void failedBindingIsTerminalAndNeverRetries(){
        var p=pass();ready();deny=true;poll(p,4);
        assertThrows(IllegalStateException.class,p::poll);deny=false;poll(p,12);
        assertEquals(1,bound);assertEquals(1,release);assertTrue(opened.isEmpty());
    }
    @Test void duplicateAndMissingSitesAreNotAStart(){
        assertThrows(IllegalArgumentException.class,()->new DistrictStartupPass(this,List.of("a","a"),List.of("b")));
        assertThrows(IllegalArgumentException.class,()->new DistrictStartupPass(this,List.of("a"),List.of()));
        assertThrows(IllegalArgumentException.class,()->new DistrictStartupPass(this,List.of(),List.of("b")));
    }
    @Test void reviewedInputsRequireAnIndependentIndexCompleteSiteSetAndExplicitOperatingPolicies(){
        var fixture=new DistrictSurveyCaptureTest();
        var q=fixture.request(fixture.index);
        var district=q.district();
        var sites=new HashMap<String,String>();
        for (var id:q.targets().keySet()) sites.put(id,"c".repeat(64));
        var manifest=List.of(new InstalledInstitutions.Binding(fixture.targets.entrySet().stream()
                .filter(e->e.getValue().office()!=null).findFirst().orElseThrow().getKey(),
                "f/0/0/association/1",FacilityKind.ASSOCIATION,"b".repeat(64)));
        var pins=Map.of(district,new InstalledCounters.Pin(q.indexSha256(),"b".repeat(64),sites));
        var requests=new HashMap<>(Map.of(district,q));
        var review=new ReviewedDistrictStartup.Review("a".repeat(64),requests,pins,manifest,
                Map.of(district,s->false),(id,entry)->false,world->false);
        assertFalse(review.authorized().test(null));
        assertThrows(IllegalArgumentException.class,()->new ReviewedDistrictStartup.Review(
                "a".repeat(64),requests,pins,manifest,Map.of(),(id,e)->false,w->false));
        assertThrows(IllegalArgumentException.class,()->new ReviewedDistrictStartup.Review(
                "a".repeat(64),requests,Map.of(district,new InstalledCounters.Pin("0".repeat(64),"b".repeat(64),sites)),
                manifest,review.operating(),review.repair(),review.authorized()));
        var original=manifest.getFirst();
        for (var wrong:List.of(
                new InstalledInstitutions.Binding(original.site(),"other",original.kind(),original.physicalDigest()),
                new InstalledInstitutions.Binding(original.site(),original.office(),FacilityKind.GUILD_HQ,original.physicalDigest()),
                new InstalledInstitutions.Binding(original.site(),original.office(),original.kind(),"0".repeat(64)))) {
            var refused=assertThrows(IllegalArgumentException.class,()->new ReviewedDistrictStartup.Review(
                    review.infrastructure(),requests,pins,List.of(wrong),review.operating(),review.repair(),review.authorized()));
            assertTrue(refused.getMessage().contains(original.site()));
        }
        var invalid=new HashMap<>(sites);
        invalid.put(original.site(),"");
        assertThrows(IllegalArgumentException.class,()->new ReviewedDistrictStartup.Review(
                review.infrastructure(),requests,Map.of(district,new InstalledCounters.Pin(
                q.indexSha256(),original.physicalDigest(),invalid)),manifest,review.operating(),review.repair(),review.authorized()));
        sites.remove(sites.keySet().iterator().next());
        assertThrows(IllegalArgumentException.class,()->new ReviewedDistrictStartup.Review(
                "a".repeat(64),requests,Map.of(district,new InstalledCounters.Pin(q.indexSha256(),"b".repeat(64),sites)),
                manifest,review.operating(),review.repair(),review.authorized()));
        requests.clear();assertEquals(1,review.requests().size());assertEquals(4,review.pins().get(district).siteDigests().size());
    }
}
