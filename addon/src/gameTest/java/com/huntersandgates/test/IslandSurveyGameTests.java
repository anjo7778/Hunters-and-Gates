package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class IslandSurveyGameTests {
    @GameTest(template="empty",timeoutTicks=200)
    public static void optionalOffshoreEstateRequiresBoundedExactWetFootprintAndNeverClaimsMainland(GameTestHelper helper){
        long seed=0;
        var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var ordinary=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads);
        var wetCalls=new AtomicInteger();var admitted=IslandSurvey.survey(seed,terrain.countries(),cities,terrain,roads,ordinary,List.of(),(x,z)->{
            wetCalls.incrementAndGet();return new CityTerrainSurvey.Heights(54,63);
        });
        helper.assertTrue(admitted.sites().size()==1&&admitted.rejected().isEmpty()&&wetCalls.get()<=IslandSurvey.MAX_SAMPLES_PER_COUNTRY,
                "A suitable optional offshore site must be admitted within its fixed raw-terrain sampling budget");
        var site=admitted.sites().getFirst();helper.assertTrue(site.samples().size()==9&&site.samples().stream().allMatch(s->s.surfaceHeight()==63&&s.oceanFloorHeight()==54),
                "The chosen estate preserves its exact nine actual wet-footprint observations");
        var expanded=ordinary.withIslands(admitted.sites(),admitted.rejected());var estate=expanded.facilities().stream().filter(f->f.kind()==FacilityKind.ISLAND_ESTATE).findFirst().orElseThrow();
        helper.assertTrue(estate.groundY()==64&&estate.footprint().equals(site.footprint())&&estate.rooms().stream().anyMatch(r->r.kind().equals("helipad"))
                &&estate.rooms().stream().anyMatch(r->r.kind().equals("dock")),"An accepted offshore listing must reserve both its real residence and physical air/water access");
        var dryCalls=new AtomicInteger();var rejected=IslandSurvey.survey(seed,terrain.countries(),cities,terrain,roads,ordinary,List.of(),(x,z)->{
            dryCalls.incrementAndGet();return new CityTerrainSurvey.Heights(72,72);
        });
        helper.assertTrue(rejected.sites().isEmpty()&&rejected.rejected().size()==1&&dryCalls.get()<=IslandSurvey.MAX_SAMPLES_PER_COUNTRY,
                "A mainland-only world must record an optional coastal exclusion rather than fabricate an island label");
        var excluded=ordinary.withIslands(rejected.sites(),rejected.rejected());helper.assertTrue(excluded.omissions().stream().anyMatch(o->o.kind()==FacilityKind.ISLAND_ESTATE&&o.reason().equals("no_coastal_water")),
                "The unsuitable geography must remain explicit in the frozen completion ledger");
        helper.succeed();
    }
}
